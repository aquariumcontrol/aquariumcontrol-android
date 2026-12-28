/*
 * Copyright 2026 Uwe Martin
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package com.laimburggasse.aquariumcontrol.common.data.remote

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.paging.ExperimentalPagingApi
import androidx.paging.LoadType
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.RemoteMediator
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.laimburggasse.aquariumcontrol.balling.data.remote.dto.BallingHistoryLogEntryDto
import com.laimburggasse.aquariumcontrol.common.data.local.AquariumDatabase
import com.laimburggasse.aquariumcontrol.common.data.local.MIGRATION_5_6
import com.laimburggasse.aquariumcontrol.common.data.remote.dto.TimestampJsonObject
import com.laimburggasse.aquariumcontrol.common.domain.BaseHistoryLogEntry
import com.laimburggasse.aquariumcontrol.common.domain.ControllerProfile
import com.laimburggasse.aquariumcontrol.common.domain.SessionManagerImpl
import com.laimburggasse.aquariumcontrol.feed.data.remote.dto.FeedHistoryLogEntryDto
import com.laimburggasse.aquariumcontrol.refill.data.remote.dto.RefillHistoryLogEntryDto
import com.laimburggasse.aquariumcontrol.refill.domain.model.RefillHistoryLogEntry
import kotlinx.serialization.json.Json
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okio.Path.Companion.toPath
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Verifies HistoryRemoteMediator Room-backed Paging 3 caching: day-by-day REFRESH and APPEND
 * loading with DataStore date-range persistence, PREPEND completion, stopping at the controller's
 * earliest history timestamp, cache invalidation on controller profile switch, graceful empty
 * completion without an active session, and MediatorResult.Error propagation on API failure.
 */
// [utest->SW_REQ__android__kmp_paginated_history_cache]
@OptIn(ExperimentalPagingApi::class)
class HistoryRemoteMediatorTest {

    private companion object {
        const val MS_IN_DAY = 86_400_000L
        // 2026-04-10 00:00:00 UTC (exact multiple of MS_IN_DAY)
        const val DAY_0_UTC = 1_775_779_200_000L
        const val DAY_MINUS_1_UTC = DAY_0_UTC - MS_IN_DAY
        const val DAY_MINUS_2_UTC = DAY_0_UTC - 2 * MS_IN_DAY
    }

    private lateinit var tempDir: File
    private lateinit var database: AquariumDatabase
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var sessionScope: CoroutineScope
    private lateinit var sessionManager: SessionManagerImpl

    private class FakeHistoryApiService(
        var historyStartString: String = "2026-04-08 00:00:00",
        var entriesByDay: Map<Long, List<RefillHistoryLogEntry>> = emptyMap(),
        var failWith: Exception? = null
    ) : BaseHistoryApiService {
        val requestedDates = mutableListOf<Long>()
        val requestedUrls = mutableListOf<String>()

        override suspend fun getHistory(
            url: String,
            authHeader: String,
            date: Long
        ): List<BaseHistoryLogEntry> {
            failWith?.let { throw it }
            requestedUrls.add(url)
            requestedDates.add(date)
            return entriesByDay[date].orEmpty()
        }

        override suspend fun getHistoryStart(
            url: String,
            authHeader: String
        ): TimestampJsonObject {
            failWith?.let { throw it }
            return TimestampJsonObject(historyStartString)
        }
    }

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("aquarium-mediator-test").toFile()
        database = Room.inMemoryDatabaseBuilder<AquariumDatabase>()
            .setDriver(BundledSQLiteDriver())
            .build()
        val prefsFile = File(tempDir, "mediator_prefs.preferences_pb")
        dataStore = PreferenceDataStoreFactory.createWithPath {
            prefsFile.absolutePath.toPath()
        }
        sessionScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        sessionManager = SessionManagerImpl(
            dataStore = dataStore,
            dao = database.controllerProfileDao(),
            externalScope = sessionScope,
            database = database
        )
        sessionManager.updateServerTimestamp(DAY_0_UTC + 3_600_000L)
    }

    @After
    fun tearDown() {
        sessionScope.cancel()
        database.close()
        tempDir.deleteRecursively()
    }

    private suspend fun readAllCachedRefillEntries(): List<RefillHistoryLogEntry> {
        val page = database.refillHistoryDao().pagingSource().load(
            PagingSource.LoadParams.Refresh(
                key = null,
                loadSize = 100,
                placeholdersEnabled = false
            )
        )
        return (page as PagingSource.LoadResult.Page).data
    }

    private fun emptyPagingState(pageSize: Int = 2): PagingState<Int, RefillHistoryLogEntry> {
        return PagingState(
            pages = emptyList(),
            anchorPosition = null,
            config = PagingConfig(pageSize = pageSize),
            leadingPlaceholderCount = 0
        )
    }

    /**
     * Verifies HistoryRemoteMediator caches day-by-day history pages into Room on REFRESH and APPEND,
     * tracks covered date boundaries in DataStore, handles PREPEND as immediately complete,
     * and stops pagination once the controller's earliest history timestamp is reached.
     */
    @Test
    fun remote_mediator_refresh_and_append_cache_entries_and_stop_at_history_start() = runBlocking {
        val profile = ControllerProfile(
            id = 1L,
            name = "Reef A",
            address = "192.168.1.20",
            port = 8080,
            user = "admin",
            password = "secret"
        )
        sessionManager.updateSelectedControllerProfile(profile)

        val day0Entries = listOf(
            RefillHistoryLogEntry(timestamp = DAY_0_UTC + 1_000L, duration = 12.0, volume = 0.8, aborted = false),
            RefillHistoryLogEntry(timestamp = DAY_0_UTC + 2_000L, duration = 10.0, volume = 0.6, aborted = true)
        )
        val dayMinus1Entries = listOf(
            RefillHistoryLogEntry(timestamp = DAY_MINUS_1_UTC + 1_000L, duration = 9.0, volume = 0.5)
        )
        val dayMinus2Entries = listOf(
            RefillHistoryLogEntry(timestamp = DAY_MINUS_2_UTC + 1_000L, duration = 8.0, volume = 0.4)
        )

        val fakeApi = FakeHistoryApiService(
            historyStartString = "2026-04-08 00:00:00",
            entriesByDay = mapOf(
                DAY_0_UTC to day0Entries,
                DAY_MINUS_1_UTC to dayMinus1Entries,
                DAY_MINUS_2_UTC to dayMinus2Entries
            )
        )

        val mediator = HistoryRemoteMediator(
            database = database,
            dao = database.refillHistoryDao(),
            apiService = fakeApi,
            sessionManager = sessionManager,
            loadEventsUrlPath = WebApiUrls.REFILL_LOAD_EVENTS,
            loadFirstEventUrlPath = WebApiUrls.REFILL_LOAD_FIRST_EVENT,
            dataStore = dataStore,
            logType = "refill"
        )

        // REFRESH fetches DAY_0_UTC (pageSize = 2 already satisfied by day0Entries)
        val refreshResult = mediator.load(LoadType.REFRESH, emptyPagingState(pageSize = 2))
        assertTrue(refreshResult is RemoteMediator.MediatorResult.Success)
        assertFalse((refreshResult as RemoteMediator.MediatorResult.Success).endOfPaginationReached)
        val cachedAfterRefresh = readAllCachedRefillEntries().sortedBy { it.timestamp }
        assertEquals(2, cachedAfterRefresh.size)
        assertFalse(cachedAfterRefresh[0].aborted)
        assertTrue(cachedAfterRefresh[1].aborted)

        val prefsAfterRefresh = dataStore.data.first()
        assertEquals(DAY_0_UTC, prefsAfterRefresh[longPreferencesKey("refill_start_date")])
        assertEquals(DAY_0_UTC, prefsAfterRefresh[longPreferencesKey("refill_end_date")])

        // PREPEND immediately signals end of pagination
        val prependResult = mediator.load(LoadType.PREPEND, emptyPagingState(pageSize = 2))
        assertTrue(prependResult is RemoteMediator.MediatorResult.Success)
        assertTrue((prependResult as RemoteMediator.MediatorResult.Success).endOfPaginationReached)

        // APPEND fetches older days until reaching historyLogStart (2026-04-08)
        val stateWithDay0 = PagingState(
            pages = listOf(
                PagingSource.LoadResult.Page(
                    data = listOf(RefillHistoryLogEntry(DAY_0_UTC, 12.0, 0.8)),
                    prevKey = null,
                    nextKey = 1
                )
            ),
            anchorPosition = null,
            config = PagingConfig(pageSize = 5),
            leadingPlaceholderCount = 0
        )
        val appendResult = mediator.load(LoadType.APPEND, stateWithDay0)
        assertTrue(appendResult is RemoteMediator.MediatorResult.Success)
        assertTrue((appendResult as RemoteMediator.MediatorResult.Success).endOfPaginationReached)
        assertEquals(4, readAllCachedRefillEntries().size)
        assertNotNull(dataStore.data.first()[longPreferencesKey("refill_start_date")])
    }

    /**
     * Verifies switching the active controller profile causes HistoryRemoteMediator to clear
     * cached Room rows and DataStore date bounds from the previous server before populating
     * history for the newly selected controller.
     */
    @Test
    fun remote_mediator_clears_cache_on_controller_profile_switch() = runBlocking {
        val controllerA = ControllerProfile(1L, "Reef A", "10.0.0.1", 8080, "a", "pa")
        val controllerB = ControllerProfile(2L, "Reef B", "10.0.0.2", 8080, "b", "pb")

        val fakeApi = FakeHistoryApiService(
            historyStartString = "2026-04-10 00:00:00",
            entriesByDay = mapOf(
                DAY_0_UTC to listOf(RefillHistoryLogEntry(DAY_0_UTC + 1_000L, 11.0, 0.7))
            )
        )
        val mediator = HistoryRemoteMediator(
            database = database,
            dao = database.refillHistoryDao(),
            apiService = fakeApi,
            sessionManager = sessionManager,
            loadEventsUrlPath = WebApiUrls.REFILL_LOAD_EVENTS,
            loadFirstEventUrlPath = WebApiUrls.REFILL_LOAD_FIRST_EVENT,
            dataStore = dataStore,
            logType = "refill"
        )

        sessionManager.updateSelectedControllerProfile(controllerA)
        val resA = mediator.load(LoadType.REFRESH, emptyPagingState(pageSize = 5))
        assertTrue(resA is RemoteMediator.MediatorResult.Success)
        assertEquals(listOf(DAY_0_UTC + 1_000L), readAllCachedRefillEntries().map { it.timestamp })

        // Switch controller and serve a distinct entry from Controller B
        fakeApi.entriesByDay = mapOf(
            DAY_0_UTC to listOf(RefillHistoryLogEntry(DAY_0_UTC + 9_000L, 5.0, 0.3))
        )
        sessionManager.updateSelectedControllerProfile(controllerB)
        val resB = mediator.load(LoadType.REFRESH, emptyPagingState(pageSize = 5))
        assertTrue(resB is RemoteMediator.MediatorResult.Success)
        assertEquals(listOf(DAY_0_UTC + 9_000L), readAllCachedRefillEntries().map { it.timestamp })
    }

    /**
     * Verifies HistoryRemoteMediator returns MediatorResult.Success(endOfPaginationReached = true)
     * when no controller session is active and surfaces API exceptions as MediatorResult.Error.
     */
    @Test
    fun remote_mediator_returns_error_on_api_failure_and_empty_success_without_session() = runBlocking {
        val fakeApi = FakeHistoryApiService()
        val mediator = HistoryRemoteMediator(
            database = database,
            dao = database.refillHistoryDao(),
            apiService = fakeApi,
            sessionManager = sessionManager,
            loadEventsUrlPath = WebApiUrls.REFILL_LOAD_EVENTS,
            loadFirstEventUrlPath = WebApiUrls.REFILL_LOAD_FIRST_EVENT,
            dataStore = dataStore,
            logType = "refill"
        )

        // No controller selected -> graceful empty completion
        val noSessionResult = mediator.load(LoadType.REFRESH, emptyPagingState())
        assertTrue(noSessionResult is RemoteMediator.MediatorResult.Success)
        assertTrue((noSessionResult as RemoteMediator.MediatorResult.Success).endOfPaginationReached)

        // Active controller with failing API -> MediatorResult.Error
        sessionManager.updateSelectedControllerProfile(
            ControllerProfile(1L, "Reef A", "10.0.0.1", 8080, "a", "pa")
        )
        fakeApi.failWith = IllegalStateException("simulated network timeout")
        val errorResult = mediator.load(LoadType.REFRESH, emptyPagingState())
        assertTrue(errorResult is RemoteMediator.MediatorResult.Error)
        assertEquals("simulated network timeout", (errorResult as RemoteMediator.MediatorResult.Error).throwable.message)
    }

    /**
     * Verifies history DTO deserialization maps the boolean `aborted` field for Balling, Feed,
     * and Refill logs (including default `false` when omitted) and that `MIGRATION_5_6` adds the
     * `aborted` column to all three Room tables without losing existing rows.
     */
    @Test
    fun history_dtos_parse_aborted_and_migration_5_6_adds_aborted_column() {
        val json = Json { ignoreUnknownKeys = true }

        val ballingEntry = json.decodeFromString<BallingHistoryLogEntryDto>(
            """{"timestamp":"2026-04-10 12:00:00","pumpId":1,"dosingVolume":2.5,"label":"Ca","aborted":true}"""
        ).toBallingHistoryLogEntry()
        assertTrue(ballingEntry.aborted)

        val feedEntry = json.decodeFromString<FeedHistoryLogEntryDto>(
            """{"timestamp":"2026-04-10 12:00:00","feederOnTime":5.0,"profileName":"Morning","profileId":1,"aborted":false}"""
        ).toFeedHistoryLogEntry()
        assertFalse(feedEntry.aborted)

        val refillEntry = json.decodeFromString<RefillHistoryLogEntryDto>(
            """{"timestamp":"2026-04-10 12:00:00","duration":12.0,"volume":0.8,"aborted":true}"""
        ).toRefillHistoryLogEntry()
        assertTrue(refillEntry.aborted)

        val refillDefault = json.decodeFromString<RefillHistoryLogEntryDto>(
            """{"timestamp":"2026-04-10 12:00:00","duration":12.0,"volume":0.8}"""
        ).toRefillHistoryLogEntry()
        assertFalse(refillDefault.aborted)

        // Verify MIGRATION_5_6 on a v5 SQLite schema preserves existing data and defaults aborted = 0
        val driver = BundledSQLiteDriver()
        val conn = driver.open(":memory:")
        try {
            conn.execSQL("CREATE TABLE BALLING_LOG (timestamp INTEGER NOT NULL PRIMARY KEY, pumpId INTEGER NOT NULL, volume REAL NOT NULL, label TEXT NOT NULL)")
            conn.execSQL("CREATE TABLE FEED_LOG (timestamp INTEGER NOT NULL PRIMARY KEY, feederOnTime REAL NOT NULL, profileName TEXT NOT NULL, idx INTEGER NOT NULL)")
            conn.execSQL("CREATE TABLE REFILL_LOG (timestamp INTEGER NOT NULL PRIMARY KEY, duration REAL NOT NULL, volume REAL NOT NULL)")
            conn.execSQL("INSERT INTO REFILL_LOG (timestamp, duration, volume) VALUES (1000, 5.0, 0.5)")

            MIGRATION_5_6.migrate(conn)

            conn.prepare("SELECT aborted FROM REFILL_LOG WHERE timestamp = 1000").use { stmt ->
                assertTrue(stmt.step())
                assertEquals(0L, stmt.getLong(0))
            }
            conn.execSQL("INSERT INTO BALLING_LOG (timestamp, pumpId, volume, label, aborted) VALUES (2000, 1, 1.0, 'Ca', 1)")
            conn.execSQL("INSERT INTO FEED_LOG (timestamp, feederOnTime, profileName, idx, aborted) VALUES (3000, 4.0, 'Test', 1, 1)")
        } finally {
            conn.close()
        }
    }
}
