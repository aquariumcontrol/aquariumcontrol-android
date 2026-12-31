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

package com.laimburggasse.aquariumcontrol.e2e

import com.laimburggasse.aquariumcontrol.balling.data.remote.BallingProfileReader
import com.laimburggasse.aquariumcontrol.balling.data.remote.KtorBallingHistoryApiService
import com.laimburggasse.aquariumcontrol.balling.data.remote.KtorBallingProfileApiService
import com.laimburggasse.aquariumcontrol.common.data.remote.DataFetchResult
import com.laimburggasse.aquariumcontrol.common.data.remote.WebApiParams
import com.laimburggasse.aquariumcontrol.common.data.remote.WebApiUrls
import com.laimburggasse.aquariumcontrol.common.di.IoDispatcher
import com.laimburggasse.aquariumcontrol.common.domain.model.SetValsSanityCheckResult
import com.laimburggasse.aquariumcontrol.feed.data.remote.FeedProfileReader
import com.laimburggasse.aquariumcontrol.feed.data.remote.FeedScheduleEntryReader
import com.laimburggasse.aquariumcontrol.feed.data.remote.KtorFeedHistoryApiService
import com.laimburggasse.aquariumcontrol.feed.data.remote.KtorFeedProfileApiService
import com.laimburggasse.aquariumcontrol.feed.data.remote.KtorFeedScheduleEntryApiService
import com.laimburggasse.aquariumcontrol.feed.domain.model.FeedProfileMapper
import com.laimburggasse.aquariumcontrol.feed.domain.model.FeedScheduleEntry
import com.laimburggasse.aquariumcontrol.heating.data.remote.HeatingSetValsReader
import com.laimburggasse.aquariumcontrol.heating.data.remote.HeatingStatsReader
import com.laimburggasse.aquariumcontrol.heating.data.remote.KtorHeatingSetValsApiService
import com.laimburggasse.aquariumcontrol.heating.data.remote.KtorHeatingStatsApiService
import com.laimburggasse.aquariumcontrol.heating.domain.heatingSetValsSanityCheck
import com.laimburggasse.aquariumcontrol.heating.domain.model.HeatingSetVals
import com.laimburggasse.aquariumcontrol.refill.data.remote.KtorRefillHistoryApiService
import com.laimburggasse.aquariumcontrol.refill.data.remote.KtorRefillStateApiService
import com.laimburggasse.aquariumcontrol.refill.data.remote.RefillStateReader
import com.laimburggasse.aquariumcontrol.refill.domain.model.RefillState
import com.laimburggasse.aquariumcontrol.schedule.data.remote.KtorScheduleApiService
import com.laimburggasse.aquariumcontrol.schedule.data.repository.ScheduleRepositoryImpl
import com.laimburggasse.aquariumcontrol.overview.data.remote.KtorOverviewDataApiService
import com.laimburggasse.aquariumcontrol.overview.data.remote.OverviewDataReader
import com.laimburggasse.aquariumcontrol.timedata.data.remote.KtorTimeDataApiService
import com.laimburggasse.aquariumcontrol.timedata.data.remote.TimeDataReader
import com.laimburggasse.aquariumcontrol.ventilation.data.remote.KtorVentilationSetValsApiService
import com.laimburggasse.aquariumcontrol.ventilation.data.remote.VentilationSetValsReader
import com.laimburggasse.aquariumcontrol.ventilation.domain.model.VentilationSetVals
import com.laimburggasse.aquariumcontrol.ventilation.domain.ventilationSetValsSanityCheck
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Phase 1 Cross-Repository End-to-End (E2E) System Test Suite.
 *
 * Exercises production KMP ``:shared`` Ktor services, readers, DTO mappers,
 * Basic Auth, and domain sanity checks on JVM against the live PHP REST API
 * (``aquariumcontrol-api``) backed by MariaDB initialized from
 * ``aquariumcontrol-database/aquarium.sql``.
 */
class SystemE2eTest {

    private lateinit var client: HttpClient
    private lateinit var logger: RecordingLogger

    @Before
    fun setUp() = runBlocking {
        client = E2eTestEnvironment.createHttpClient()
        logger = RecordingLogger()
        E2eTestEnvironment.resetDatabase(client)
    }

    @After
    fun tearDown() {
        client.close()
    }

    /**
     * Verifies HTTP Basic Auth against live PHP/bcrypt authentication: valid credentials
     * return HTTP 200, invalid credentials return HTTP 401, and KMP readers map HTTP 401
     * cleanly to DataFetchResult.Error.
     */
    // [stest->SYS_REQ__api__authenticate_requests]
    @Test
    fun testAuthenticationValidAndInvalidCredentials() = runBlocking {
        val validResp = client.get(E2eTestEnvironment.endpoint("/api.php?action=check_auth")) {
            header("Authorization", E2eTestEnvironment.authHeader())
        }
        assertEquals(HttpStatusCode.OK, validResp.status)

        val invalidResp = client.get(E2eTestEnvironment.endpoint("/api.php?action=check_auth")) {
            header("Authorization", E2eTestEnvironment.authHeader(pwd = "wrong-password"))
        }
        assertEquals(HttpStatusCode.Unauthorized, invalidResp.status)

        // Verify KMP reader converts HTTP 401 into DataFetchResult.Error cleanly
        val badReader = HeatingSetValsReader(
            logger = logger,
            apiService = KtorHeatingSetValsApiService(client),
            url = E2eTestEnvironment.endpoint(WebApiUrls.HEATING_LOAD_SET_VALS),
            username = E2eTestEnvironment.user,
            password = "wrong-password"
        )
        val result = badReader.readHeatingSetVals()
        assertTrue("Expected Error on HTTP 401, got $result", result is DataFetchResult.Error)
    }

    /**
     * Verifies KMP OverviewDataReader and RefillStateReader deserialize live RAM-disk
     * overview telemetry (temperature, pH, conductivity, level switch, heater/ventilation
     * status) and refill controller state from the PHP REST API.
     */
    // [stest->SYS_REQ__api__expose_telemetry_and_config]
    @Test
    fun testOverviewLiveTelemetryAndRefillState() = runBlocking {
        val overviewReader = OverviewDataReader(
            logger = logger,
            apiService = KtorOverviewDataApiService(client),
            url = E2eTestEnvironment.endpoint(WebApiUrls.OVERVIEW_GET_DATA),
            username = E2eTestEnvironment.user,
            password = E2eTestEnvironment.password
        )
        val overviewResult = overviewReader.readOverviewData()
        assertTrue("Expected OverviewData Success, got $overviewResult", overviewResult is DataFetchResult.Success)
        val overview = (overviewResult as DataFetchResult.Success).data
        assertEquals(25.3, overview.waterTemperature, 0.01)
        assertEquals(25.2, overview.filteredWaterTemperature, 0.01)
        assertEquals(8.12, overview.phValue, 0.01)
        assertEquals(52300.0, overview.conductivity, 1.0)
        assertEquals("HIGH", overview.tankLevelSwitchPosition)
        assertEquals("OFF", overview.heatingStatus)
        assertEquals("OFF", overview.surfaceVentilationStatus)

        val refillReader = RefillStateReader(
            logger = logger,
            apiService = KtorRefillStateApiService(client),
            url = E2eTestEnvironment.endpoint(WebApiUrls.REFILL_LOAD_STATE),
            username = E2eTestEnvironment.user,
            password = E2eTestEnvironment.password
        )
        val refillResult = refillReader.readRefillState()
        assertTrue("Expected RefillState Success, got $refillResult", refillResult is DataFetchResult.Success)
        assertEquals(RefillState.ACTIVE, (refillResult as DataFetchResult.Success).data)
    }

    /**
     * Verifies reading seeded heating thresholds from MariaDB, rejecting inverted or
     * out-of-range thresholds via KMP heatingSetValsSanityCheck, persisting valid
     * heating thresholds through the PHP API, and reading them back.
     */
    // [stest->SYS_REQ__thermal__read_heating_window]
    // [stest->SYS_REQ__thermal__distinct_temperature_windows]
    @Test
    fun testHeatingSetpointsCrudAndSanityGuard() = runBlocking {
        val apiService = KtorHeatingSetValsApiService(client)
        val reader = HeatingSetValsReader(
            logger = logger,
            apiService = apiService,
            url = E2eTestEnvironment.endpoint(WebApiUrls.HEATING_LOAD_SET_VALS),
            username = E2eTestEnvironment.user,
            password = E2eTestEnvironment.password
        )

        // 1. Verify seeded MariaDB defaults (25.0 ON / 26.0 OFF)
        val initial = reader.readHeatingSetVals() as DataFetchResult.Success
        assertEquals(1, initial.data.size)
        assertEquals(25.0, initial.data.first().heatingSwitchOnTemp, 0.01)
        assertEquals(26.0, initial.data.first().heatingSwitchOffTemp, 0.01)

        // 2. Verify KMP sanity guard rejects inverted / out-of-range thresholds
        assertTrue(
            heatingSetValsSanityCheck(HeatingSetVals(26.0, 25.0)) is SetValsSanityCheckResult.Error
        )
        assertTrue(
            heatingSetValsSanityCheck(HeatingSetVals(18.0, 25.0)) is SetValsSanityCheckResult.Error
        )

        // 3. Persist valid heating window via API -> MariaDB and read back
        val updated = HeatingSetVals(heatingSwitchOnTemp = 24.5, heatingSwitchOffTemp = 25.5)
        assertTrue(heatingSetValsSanityCheck(updated) is SetValsSanityCheckResult.Success)

        val ok = apiService.updateHeatingSetVals(
            url = E2eTestEnvironment.endpoint(WebApiUrls.HEATING_UPDATE_SET_VALS),
            authHeader = E2eTestEnvironment.authHeader(),
            params = mapOf(
                WebApiParams.HEATING_SWITCH_ON_TEMPERATURE to updated.heatingSwitchOnTemp.toString(),
                WebApiParams.HEATING_SWITCH_OFF_TEMPERATURE to updated.heatingSwitchOffTemp.toString()
            )
        )
        assertTrue("updateHeatingSetVals should return true", ok)

        val reloaded = reader.readHeatingSetVals() as DataFetchResult.Success
        assertEquals(24.5, reloaded.data.first().heatingSwitchOnTemp, 0.01)
        assertEquals(25.5, reloaded.data.first().heatingSwitchOffTemp, 0.01)
    }

    /**
     * Verifies reading seeded ventilation thresholds from MariaDB, rejecting inverted
     * thresholds via KMP ventilationSetValsSanityCheck, persisting valid ventilation
     * thresholds through the PHP API, and reading them back.
     */
    // [stest->SYS_REQ__thermal__read_ventilation_window]
    // [stest->SYS_REQ__thermal__distinct_temperature_windows]
    @Test
    fun testVentilationSetpointsCrudAndSanityGuard() = runBlocking {
        val apiService = KtorVentilationSetValsApiService(client)
        val reader = VentilationSetValsReader(
            logger = logger,
            apiService = apiService,
            url = E2eTestEnvironment.endpoint(WebApiUrls.VENTILATION_LOAD_SET_VALS),
            username = E2eTestEnvironment.user,
            password = E2eTestEnvironment.password
        )

        // 1. Verify seeded MariaDB defaults (27.0 OFF / 28.0 ON)
        val initial = reader.readVentilationSetVals() as DataFetchResult.Success
        assertEquals(1, initial.data.size)
        assertEquals(27.0, initial.data.first().ventilationSwitchOffTemp, 0.01)
        assertEquals(28.0, initial.data.first().ventilationSwitchOnTemp, 0.01)

        // 2. Verify KMP sanity guard rejects inverted thresholds
        assertTrue(
            ventilationSetValsSanityCheck(VentilationSetVals(28.0, 27.0)) is SetValsSanityCheckResult.Error
        )

        // 3. Persist valid ventilation window via API -> MariaDB and read back
        val updated = VentilationSetVals(ventilationSwitchOffTemp = 26.5, ventilationSwitchOnTemp = 27.5)
        assertTrue(ventilationSetValsSanityCheck(updated) is SetValsSanityCheckResult.Success)

        val ok = apiService.updateVentilationSetVals(
            url = E2eTestEnvironment.endpoint(WebApiUrls.VENTILATION_UPDATE_SET_VALS),
            authHeader = E2eTestEnvironment.authHeader(),
            params = mapOf(
                WebApiParams.VENTILATION_SWITCH_OFF_TEMPERATURE to updated.ventilationSwitchOffTemp.toString(),
                WebApiParams.VENTILATION_SWITCH_ON_TEMPERATURE to updated.ventilationSwitchOnTemp.toString()
            )
        )
        assertTrue("updateVentilationSetVals should return true", ok)

        val reloaded = reader.readVentilationSetVals() as DataFetchResult.Success
        assertEquals(26.5, reloaded.data.first().ventilationSwitchOffTemp, 0.01)
        assertEquals(27.5, reloaded.data.first().ventilationSwitchOnTemp, 0.01)
    }

    /**
     * Verifies KMP BallingProfileReader and KtorBallingProfileApiService read seeded
     * Balling dosing profiles from MariaDB, update pump 1 dosing volume via the PHP API,
     * persist the change without altering other pumps, and dispatch manual execution via
     * execute_balling_profile (accepting valid pumpId=1 and rejecting unknown pumpId=9999).
     */
    // [stest->SYS_REQ__mineral__read_profiles]
    // [stest->SYS_REQ__mineral__execute_manual_dosing]
    // [stest->SYS_REQ__api__expose_telemetry_and_config]
    @Test
    fun testBallingProfilesReadAndUpdatePersistence() = runBlocking {
        val apiService = KtorBallingProfileApiService(client)
        val reader = BallingProfileReader(
            logger = logger,
            apiService = apiService,
            url = E2eTestEnvironment.endpoint(WebApiUrls.BALLING_LOAD_SET_VALS),
            username = E2eTestEnvironment.user,
            password = E2eTestEnvironment.password
        )

        val initial = reader.readBallingProfiles() as DataFetchResult.Success
        assertEquals(2, initial.data.size)
        val pump1 = initial.data.first { it.pumpId == 1 }
        assertEquals("Ca", pump1.label)
        assertEquals(0.6, pump1.volume, 0.01)

        val updatedOk = apiService.updateBallingProfile(
            url = E2eTestEnvironment.endpoint(WebApiUrls.BALLING_UPDATE_SET_VALS),
            authHeader = E2eTestEnvironment.authHeader(),
            params = mapOf(
                WebApiParams.PUMP_ID to "1",
                WebApiParams.DOSING_VOLUME to "1.25"
            )
        )
        assertTrue("updateBallingProfile should return true", updatedOk)

        val reloaded = reader.readBallingProfiles() as DataFetchResult.Success
        assertEquals(1.25, reloaded.data.first { it.pumpId == 1 }.volume, 0.01)
        assertEquals(0.5, reloaded.data.first { it.pumpId == 2 }.volume, 0.01)

        // Trigger execute_balling_profile (Phase 1 exercises API dispatch in simulation mode)
        val execOk = apiService.executeBallingProfile(
            url = E2eTestEnvironment.endpoint(WebApiUrls.BALLING_EXECUTE_PROFILE + "1"),
            authHeader = E2eTestEnvironment.authHeader()
        )
        assertTrue("executeBallingProfile should return true for pumpId=1", execOk)

        val execUnknown = apiService.executeBallingProfile(
            url = E2eTestEnvironment.endpoint(WebApiUrls.BALLING_EXECUTE_PROFILE + "9999"),
            authHeader = E2eTestEnvironment.authHeader()
        )
        assertFalse("executeBallingProfile should return false for unknown pumpId=9999", execUnknown)
    }

    /**
     * Verifies full feed profile CRUD and execution dispatch across KMP, PHP REST API,
     * and MariaDB: reading seeded profiles, creating a profile, updating phase durations
     * via FeedProfileMapper, triggering execute_feed_profile, and deleting the profile.
     */
    // [stest->SYS_REQ__food__read_profiles]
    // [stest->SYS_REQ__food__execute_remote_profile]
    @Test
    fun testFeedProfileCreateUpdateExecuteAndDeleteLifecycle() = runBlocking {
        val apiService = KtorFeedProfileApiService(client)
        val reader = FeedProfileReader(
            logger = logger,
            apiService = apiService,
            url = E2eTestEnvironment.endpoint(WebApiUrls.FEED_LOAD_PROFILES),
            username = E2eTestEnvironment.user,
            password = E2eTestEnvironment.password
        )

        // 1. Read seeded 'mock' profile
        val initial = reader.readFeedProfiles() as DataFetchResult.Success
        assertTrue(initial.data.any { it.profileName == "mock" })

        // 2. Create a new profile in MariaDB via API
        val createdOk = apiService.addFeedProfile(
            url = E2eTestEnvironment.endpoint(WebApiUrls.FEED_PROFILE_CREATE),
            authHeader = E2eTestEnvironment.authHeader(),
            params = mapOf(WebApiParams.PROFILE_NAME to "E2E Reef Mix")
        )
        assertTrue("addFeedProfile should return true", createdOk)

        val afterCreate = reader.readFeedProfiles() as DataFetchResult.Success
        val createdImport = afterCreate.data.find { it.profileName == "E2E Reef Mix" }
        assertNotNull("Created profile 'E2E Reef Mix' not found in DB", createdImport)

        // 3. Map DTO -> domain model, modify phase 0 duration, and persist update
        val domainProfile = FeedProfileMapper.fromFeedProfileImport(createdImport!!)
        val modifiedPhases = domainProfile.feedProfilePhases.mapIndexed { idx, phase ->
            if (idx == 0) phase.copy(duration = 120.0) else phase
        }
        val modifiedProfile = domainProfile.copy(feedProfilePhases = modifiedPhases)

        val updateOk = apiService.updateFeedProfile(
            url = E2eTestEnvironment.endpoint(WebApiUrls.FEED_PROFILE_UPDATE),
            authHeader = E2eTestEnvironment.authHeader(),
            params = modifiedProfile.getFeedProfileApiCallParameters()
        )
        assertTrue("updateFeedProfile should return true", updateOk)

        val afterUpdate = reader.readFeedProfiles() as DataFetchResult.Success
        val updatedImport = afterUpdate.data.first { it.profileId == domainProfile.profileID }
        val reloadedDomain = FeedProfileMapper.fromFeedProfileImport(updatedImport)
        assertEquals(120.0, reloadedDomain.feedProfilePhases[0].duration, 0.01)

        // 4. Trigger execute_feed_profile (Phase 1 exercises API dispatch in simulation mode)
        val execOk = apiService.executeFeedProfile(
            url = E2eTestEnvironment.endpoint(WebApiUrls.FEED_EXECUTE_PROFILE + domainProfile.profileID),
            authHeader = E2eTestEnvironment.authHeader()
        )
        assertTrue("executeFeedProfile should return true", execOk)

        // 5. Delete profile and confirm removal from MariaDB
        val deleteOk = apiService.deleteFeedProfile(
            url = E2eTestEnvironment.endpoint(WebApiUrls.FEED_DELETE_PROFILE + domainProfile.profileID),
            authHeader = E2eTestEnvironment.authHeader()
        )
        assertTrue("deleteFeedProfile should return true", deleteOk)

        val afterDelete = reader.readFeedProfiles() as DataFetchResult.Success
        assertFalse(afterDelete.data.any { it.profileId == domainProfile.profileID })
    }

    /**
     * Verifies full feed schedule CRUD across KMP, PHP REST API, and MariaDB: creating
     * a daily schedule entry, updating its timestamp and recurrence flag transactionally,
     * and deleting the entry.
     */
    // [stest->SYS_REQ__food__read_schedule]
    @Test
    fun testFeedScheduleCreateUpdateAndDeleteLifecycle() = runBlocking {
        val apiService = KtorFeedScheduleEntryApiService(client)
        val reader = FeedScheduleEntryReader(
            logger = logger,
            apiService = apiService,
            url = E2eTestEnvironment.endpoint(WebApiUrls.FEED_LOAD_SCHEDULE),
            username = E2eTestEnvironment.user,
            password = E2eTestEnvironment.password
        )

        val initialCount = (reader.readFeedScheduleEntries() as DataFetchResult.Success).data.size

        val entry = FeedScheduleEntry(
            timestamp = 0L,
            profileId = 1,
            profileName = "mock",
            isDaily = true
        )

        val addOk = apiService.addFeedScheduleEntry(
            url = E2eTestEnvironment.endpoint(WebApiUrls.FEED_PROFILE_SCHEDULE_NEW),
            authHeader = E2eTestEnvironment.authHeader(),
            params = entry.getApiParameters("2026-12-28 08:30:00")
        )
        assertTrue("addFeedScheduleEntry should return true", addOk)

        val afterAdd = reader.readFeedScheduleEntries() as DataFetchResult.Success
        assertEquals(initialCount + 1, afterAdd.data.size)
        val addedEntry = afterAdd.data.find { it.timestampString == "2026-12-28 08:30:00" }
        assertNotNull("Expected added schedule entry at 2026-12-28 08:30:00", addedEntry)
        assertEquals(1, addedEntry!!.profileId)

        val updateOk = apiService.updateFeedScheduleEntry(
            url = E2eTestEnvironment.endpoint(WebApiUrls.FEED_UPDATE_SCHEDULE),
            authHeader = E2eTestEnvironment.authHeader(),
            params = entry.copy(isDaily = false).getApiParametersForUpdating(
                timestampOldString = "2026-12-28 08:30:00",
                timestampNewString = "2026-12-28 18:15:00"
            )
        )
        assertTrue("updateFeedScheduleEntry should return true", updateOk)

        val afterUpdate = reader.readFeedScheduleEntries() as DataFetchResult.Success
        assertEquals(initialCount + 1, afterUpdate.data.size)
        val updatedEntry = afterUpdate.data.find { it.timestampString == "2026-12-28 18:15:00" }
        assertNotNull("Expected updated schedule entry at 2026-12-28 18:15:00", updatedEntry)
        assertEquals(0, updatedEntry!!.isDaily)

        val deleteOk = apiService.deleteFeedScheduleEntry(
            url = E2eTestEnvironment.endpoint(WebApiUrls.FEED_SCHEDULE_DELETE_ENTRY),
            authHeader = E2eTestEnvironment.authHeader(),
            params = entry.getApiParameters("2026-12-28 18:15:00")
        )
        assertTrue("deleteFeedScheduleEntry should return true", deleteOk)

        val afterDelete = reader.readFeedScheduleEntries() as DataFetchResult.Success
        assertEquals(initialCount, afterDelete.data.size)
        assertFalse(afterDelete.data.any { it.timestampString == "2026-12-28 18:15:00" })
    }

    /**
     * Verifies ScheduleRepositoryImpl and KtorScheduleApiService read all four actuator
     * schedule entries from MariaDB, toggle activation flags and heating start/stop
     * times transactionally, and read the updated schedule back.
     */
    // [stest->SYS_REQ__schedule__read_entries]
    @Test
    fun testActuatorScheduleReadAndUpdateRoundTrip() = runBlocking {
        val apiService = KtorScheduleApiService(client)
        val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val repo = ScheduleRepositoryImpl(
                logger = logger,
                sessionManager = InMemorySessionManager(),
                apiService = apiService,
                repositoryScope = repoScope,
                context = IoDispatcher(Dispatchers.IO)
            )

            // 1. Read seeded actuator schedules via production ScheduleRepositoryImpl
            val initialResult = repo.fetchScheduleSetVals(
                username = E2eTestEnvironment.user,
                password = E2eTestEnvironment.password
            )
            assertTrue("Expected ScheduleEntries Success, got $initialResult", initialResult is DataFetchResult.Success)
            val entries = (initialResult as DataFetchResult.Success).data
            assertTrue(entries.ballingLimitationActive)
            assertFalse(entries.refillLimitationActive)
            assertTrue(entries.ventilationLimitationActive)
            assertFalse(entries.heatingLimitationActive)

            // 2. Flip flags and update time window via ScheduleEntries.getApiParams()
            entries.ballingLimitationActive = false
            entries.refillLimitationActive = true
            entries.heatingStartTime = 6.5f
            entries.heatingStopTime = 22.0f
            entries.heatingLimitationActive = true

            val ok = apiService.updateScheduleData(
                url = E2eTestEnvironment.endpoint(WebApiUrls.ACTUATOR_SCHEDULE_UPDATE),
                authHeader = E2eTestEnvironment.authHeader(),
                params = entries.getApiParams()
            )
            assertTrue("updateScheduleData should return true", ok)

            // 3. Re-read from MariaDB and verify persisted changes
            val reloadedResult = repo.fetchScheduleSetVals(
                username = E2eTestEnvironment.user,
                password = E2eTestEnvironment.password
            ) as DataFetchResult.Success
            val reloaded = reloadedResult.data
            assertFalse(reloaded.ballingLimitationActive)
            assertTrue(reloaded.refillLimitationActive)
            assertTrue(reloaded.heatingLimitationActive)
            assertEquals(6.5f, reloaded.heatingStartTime, 0.02f)
            assertEquals(22.0f, reloaded.heatingStopTime, 0.02f)
        } finally {
            repoScope.cancel()
        }
    }

    /**
     * Verifies KMP HeatingStatsReader retrieves daily heating statistics (date, energy,
     * average water temperature, and control runtime) from MariaDB via the PHP REST API.
     */
    // [stest->SYS_REQ__recorder__record_measurements]
    // [stest->SYS_REQ__api__expose_telemetry_and_config]
    @Test
    fun testHeatingStatsReadFromDatabase() = runBlocking {
        val reader = HeatingStatsReader(
            logger = logger,
            apiService = KtorHeatingStatsApiService(client),
            url = E2eTestEnvironment.endpoint(WebApiUrls.HEATING_LOAD_STATS),
            username = E2eTestEnvironment.user,
            password = E2eTestEnvironment.password
        )
        val result = reader.readStatsEntry()
        assertTrue("Expected HeatingStats Success, got $result", result is DataFetchResult.Success)
        val entries = (result as DataFetchResult.Success).data
        assertEquals(1, entries.size)
        assertEquals("2025-11-25", entries.first().dateString)
        assertEquals(1.1, entries.first().energy, 0.01)
        assertEquals(25.5, entries.first().waterTemperatureAverage, 0.01)
        assertEquals(72000, entries.first().heatingControlRuntime)
    }

    /**
     * Verifies KMP TimeDataReader loads and deserializes multi-sample historical sensor
     * time-series rows from MariaDB via the PHP REST API after seeding telemetry data.
     */
    // [stest->SYS_REQ__recorder__record_measurements]
    // [stest->SYS_REQ__database__low_level_interface]
    @Test
    fun testTimeDataSeriesReadFromDatabase() = runBlocking {
        E2eTestEnvironment.seedMockTimeData(client)

        val reader = TimeDataReader(
            logger = logger,
            apiService = KtorTimeDataApiService(client),
            url = E2eTestEnvironment.endpoint(WebApiUrls.LOAD_TIME_DATA),
            username = E2eTestEnvironment.user,
            password = E2eTestEnvironment.password
        )
        val result = reader.readTimeDataSeries()
        assertTrue("Expected TimeData Success, got $result", result is DataFetchResult.Success)
        val samples = (result as DataFetchResult.Success).data
        assertTrue("Expected > 100 seeded telemetry samples, got ${samples.size}", samples.size > 100)
        val firstTemp = samples.first().temperature
        assertTrue("Expected realistic water temp (15..35 °C), got $firstTemp", firstTemp in 15.0..35.0)
    }

    /**
     * Verifies KMP history API services deserialize the boolean `aborted` flag for
     * Balling, Feed, and Refill log entries returned by the PHP REST API.
     */
    // [stest->SYS_REQ__water__log_refill_database]
    // [stest->SYS_REQ__food__log_database]
    // [stest->SYS_REQ__mineral__log_database]
    @Test
    fun testHistoryLogsIncludeAbortedFlag() = runBlocking {
        val todayMillis = System.currentTimeMillis()
        val auth = E2eTestEnvironment.authHeader()

        val ballingEntries = KtorBallingHistoryApiService(client).getHistory(
            url = E2eTestEnvironment.endpoint(WebApiUrls.BALLING_LOAD_EVENTS),
            authHeader = auth,
            date = todayMillis
        )
        assertEquals(1, ballingEntries.size)
        assertFalse("Seeded balling_log entry should have aborted=false", ballingEntries.first().aborted)

        val feedEntries = KtorFeedHistoryApiService(client).getHistory(
            url = E2eTestEnvironment.endpoint(WebApiUrls.FEED_LOAD_EVENTS),
            authHeader = auth,
            date = todayMillis
        )
        assertEquals(1, feedEntries.size)
        assertFalse("Seeded feed_log entry should have aborted=false", feedEntries.first().aborted)

        val refillEntries = KtorRefillHistoryApiService(client).getHistory(
            url = E2eTestEnvironment.endpoint(WebApiUrls.REFILL_LOAD_EVENTS),
            authHeader = auth,
            date = todayMillis
        )
        assertEquals(1, refillEntries.size)
        assertTrue("Seeded refill_log entry with error_code=1 should have aborted=true", refillEntries.first().aborted)
    }
}
