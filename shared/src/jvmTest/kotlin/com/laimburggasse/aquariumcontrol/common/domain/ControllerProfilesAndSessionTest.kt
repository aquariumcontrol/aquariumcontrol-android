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

package com.laimburggasse.aquariumcontrol.common.domain

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.laimburggasse.aquariumcontrol.common.data.local.AquariumDatabase
import com.laimburggasse.aquariumcontrol.common.data.repository.ServerProfileRepositoryImpl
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Verifies Room-backed controller profile CRUD in ServerProfileRepositoryImpl and reactive
 * session management in SessionManagerImpl (controller selection, credential accessors,
 * DataStore persistence of defaultControllerProfileId, startup auto-selection, server timestamp
 * updates, first-load auto-navigation suppression, and default ID revert).
 */
// [utest->SW_REQ__android__kmp_controller_profiles_and_session]
class ControllerProfilesAndSessionTest {

    private lateinit var tempDir: File
    private lateinit var database: AquariumDatabase
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var sessionScope: CoroutineScope

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("aquarium-session-test").toFile()
        database = Room.inMemoryDatabaseBuilder<AquariumDatabase>()
            .setDriver(BundledSQLiteDriver())
            .build()
        val prefsFile = File(tempDir, "test_prefs.preferences_pb")
        dataStore = PreferenceDataStoreFactory.createWithPath {
            prefsFile.absolutePath.toPath()
        }
        sessionScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    @After
    fun tearDown() {
        sessionScope.cancel()
        database.close()
        tempDir.deleteRecursively()
    }

    /**
     * Verifies ServerProfileRepositoryImpl performs Room-backed create, update, and delete
     * operations and emits updated controller profile lists through allProfiles.
     */
    @Test
    fun server_profile_repository_performs_crud_and_emits_updates() = runBlocking {
        val repository = ServerProfileRepositoryImpl(database.controllerProfileDao())
        assertTrue(repository.allProfiles.first().isEmpty())

        val id = repository.addProfile(
            ControllerProfile(
                name = "Main Reef",
                address = "192.168.1.10",
                port = 8080,
                user = "admin",
                password = "secret"
            )
        )
        assertTrue(id > 0L)

        val afterAdd = repository.allProfiles.first()
        assertEquals(1, afterAdd.size)
        assertEquals("Main Reef", afterAdd[0].name)
        assertEquals(8080, afterAdd[0].port)

        val updated = afterAdd[0].copy(name = "Main Reef Updated", port = 8081)
        repository.updateProfile(updated)
        val afterUpdate = repository.allProfiles.first()
        assertEquals(1, afterUpdate.size)
        assertEquals("Main Reef Updated", afterUpdate[0].name)
        assertEquals(8081, afterUpdate[0].port)

        repository.deleteProfile(afterUpdate[0])
        assertTrue(repository.allProfiles.first().isEmpty())
    }

    /**
     * Verifies SessionManagerImpl selects stored controller profiles, exposes connection
     * credentials and server timestamps, persists the default profile ID to DataStore,
     * suppresses first-load auto-navigation, and reverts default selection on unset.
     */
    @Test
    fun session_manager_selects_profile_exposes_credentials_and_persists_default() = runBlocking {
        val dao = database.controllerProfileDao()
        val id1 = dao.upsertControllerProfile(
            ControllerProfile(
                name = "Tank 1",
                address = "10.0.0.1",
                port = 80,
                user = "u1",
                password = "p1"
            )
        )
        val id2 = dao.upsertControllerProfile(
            ControllerProfile(
                name = "Tank 2",
                address = "10.0.0.2",
                port = 8080,
                user = "u2",
                password = "p2"
            )
        )

        val sessionManager = SessionManagerImpl(dataStore, dao, sessionScope, database)
        assertNull(sessionManager.selectedControllerProfile.value)
        assertNull(sessionManager.getControllerAddress())
        assertTrue(sessionManager.isFirstLoad.value)

        // Selecting a nonexistent ID returns false and leaves selection empty
        assertFalse(sessionManager.selectControllerById(9999L))
        assertNull(sessionManager.selectedControllerProfile.value)

        // Select first controller and verify credential accessors
        assertTrue(sessionManager.selectControllerById(id1))
        assertEquals("10.0.0.1", sessionManager.getControllerAddress())
        assertEquals(80, sessionManager.getControllerPort())
        assertEquals("u1", sessionManager.getControllerUser())
        assertEquals("p1", sessionManager.getControllerPassword())
        assertTrue(sessionManager.isControllerLoaded.first { it })

        // Persist default profile ID to DataStore
        sessionManager.saveDefaultControllerProfileId(id1)
        assertEquals(id1, sessionManager.defaultControllerProfileId.value)
        val defaultKey = longPreferencesKey(GlobalConstants.KEY_DEFAULT_PROFILE_ID)
        assertEquals(id1, dataStore.data.first { it[defaultKey] == id1 }[defaultKey])

        // Select second controller, change default, then revert via unsetDefaultControllerId
        assertTrue(sessionManager.selectControllerById(id2))
        assertEquals("10.0.0.2", sessionManager.getControllerAddress())
        sessionManager.saveDefaultControllerProfileId(id2)
        assertEquals(id2, sessionManager.defaultControllerProfileId.value)
        sessionManager.unsetDefaultControllerId()
        assertEquals(id1, sessionManager.defaultControllerProfileId.value)

        // Server timestamp and auto-navigation suppression
        sessionManager.updateServerTimestamp(1_742_000_000_000L)
        assertEquals(1_742_000_000_000L, sessionManager.serverTimestamp.value)
        sessionManager.suppressAutoNavigation()
        assertFalse(sessionManager.isFirstLoad.value)
    }

    /**
     * Verifies SessionManagerImpl reads a previously persisted default controller profile ID
     * from DataStore at startup and automatically selects that profile from Room.
     */
    @Test
    fun session_manager_auto_selects_persisted_default_profile_on_startup() = runBlocking {
        val dao = database.controllerProfileDao()
        val persistedId = dao.upsertControllerProfile(
            ControllerProfile(
                name = "Default Reef",
                address = "192.168.1.42",
                port = 8080,
                user = "reef",
                password = "pw"
            )
        )
        val defaultKey = longPreferencesKey(GlobalConstants.KEY_DEFAULT_PROFILE_ID)
        dataStore.edit { prefs ->
            prefs[defaultKey] = persistedId
        }

        val sessionManager = SessionManagerImpl(dataStore, dao, sessionScope, database)
        val selected = sessionManager.selectedControllerProfile.first { it != null }
        assertEquals(persistedId, selected?.id)
        assertEquals("Default Reef", selected?.name)
        assertEquals(persistedId, sessionManager.defaultControllerProfileId.value)
    }
}
