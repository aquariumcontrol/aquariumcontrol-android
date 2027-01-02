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

import com.laimburggasse.aquariumcontrol.balling.data.remote.KtorBallingHistoryApiService
import com.laimburggasse.aquariumcontrol.balling.data.remote.KtorBallingProfileApiService
import com.laimburggasse.aquariumcontrol.common.data.remote.DataFetchResult
import com.laimburggasse.aquariumcontrol.common.data.remote.WebApiParams
import com.laimburggasse.aquariumcontrol.common.data.remote.WebApiUrls
import com.laimburggasse.aquariumcontrol.common.di.IoDispatcher
import com.laimburggasse.aquariumcontrol.common.util.DateTimeUtil
import com.laimburggasse.aquariumcontrol.feed.data.remote.FeedProfileReader
import com.laimburggasse.aquariumcontrol.feed.data.remote.KtorFeedHistoryApiService
import com.laimburggasse.aquariumcontrol.feed.data.remote.KtorFeedProfileApiService
import com.laimburggasse.aquariumcontrol.feed.domain.model.FeedProfileMapper
import com.laimburggasse.aquariumcontrol.heating.data.remote.KtorHeatingSetValsApiService
import com.laimburggasse.aquariumcontrol.refill.data.remote.KtorRefillStateApiService
import com.laimburggasse.aquariumcontrol.refill.data.remote.RefillStateReader
import com.laimburggasse.aquariumcontrol.refill.domain.model.RefillState
import com.laimburggasse.aquariumcontrol.schedule.data.remote.KtorScheduleApiService
import com.laimburggasse.aquariumcontrol.schedule.data.repository.ScheduleRepositoryImpl
import com.laimburggasse.aquariumcontrol.overview.data.remote.KtorOverviewDataApiService
import com.laimburggasse.aquariumcontrol.overview.data.remote.OverviewDataReader
import com.laimburggasse.aquariumcontrol.overview.domain.model.OverviewData
import com.laimburggasse.aquariumcontrol.timedata.data.remote.KtorTimeDataApiService
import com.laimburggasse.aquariumcontrol.timedata.data.remote.TimeDataReader
import com.laimburggasse.aquariumcontrol.ventilation.data.remote.KtorVentilationSetValsApiService
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.math.round
import kotlin.time.Duration.Companion.milliseconds

/**
 * Phase 2 Cross-Repository Closed-Loop End-to-End (E2E) System Test Suite.
 *
 * Exercises the full multi-repository runtime loop:
 *   KMP ``:shared`` (JVM + Ktor CIO)
 *     <-> PHP REST API (``aquariumcontrol-api`` + live ``aquarium_client`` over ``/dev/mqueue``)
 *     <-> MariaDB (``aquariumcontrol-database/aquarium.sql``)
 *     <-> ``aquarium_control`` (simulator mode) <-> ``aquarium_test_server`` (TCP physics/Controllino emulator).
 */
class SystemE2ePhase2Test {

    private lateinit var client: HttpClient
    private lateinit var logger: RecordingLogger

    @Before
    fun setUp() {
        client = E2eTestEnvironment.createHttpClient()
        logger = RecordingLogger()
    }

    @After
    fun tearDown() {
        client.close()
    }

    private suspend fun <T> pollUntil(
        timeoutMs: Long = 15_000L,
        intervalMs: Long = 500L,
        description: String,
        predicate: (T) -> Boolean,
        fetcher: suspend () -> T
    ): T {
        val deadline = System.currentTimeMillis() + timeoutMs
        var lastValue: T
        while (true) {
            lastValue = fetcher()
            if (predicate(lastValue)) {
                return lastValue
            }
            if (System.currentTimeMillis() >= deadline) {
                throw AssertionError("Timed out after ${timeoutMs}ms waiting for $description; last value=$lastValue")
            }
            delay(intervalMs.milliseconds)
        }
    }

    private suspend fun readLiveOverview(): OverviewData {
        val reader = OverviewDataReader(
            logger = logger,
            apiService = KtorOverviewDataApiService(client),
            url = E2eTestEnvironment.endpoint(WebApiUrls.OVERVIEW_GET_DATA),
            username = E2eTestEnvironment.user,
            password = E2eTestEnvironment.password
        )
        val result = reader.readOverviewData()
        assertTrue("Expected OverviewData Success, got $result", result is DataFetchResult.Success)
        return (result as DataFetchResult.Success).data
    }

    private suspend fun setDisjointThermalSetpoints(
        heatingOn: Double,
        heatingOff: Double,
        ventOff: Double,
        ventOn: Double
    ) {
        val heatingApi = KtorHeatingSetValsApiService(client)
        val ventApi = KtorVentilationSetValsApiService(client)
        assertTrue(
            heatingApi.updateHeatingSetVals(
                url = E2eTestEnvironment.endpoint(WebApiUrls.HEATING_UPDATE_SET_VALS),
                authHeader = E2eTestEnvironment.authHeader(),
                params = mapOf(
                    WebApiParams.HEATING_SWITCH_ON_TEMPERATURE to round1(heatingOn).toString(),
                    WebApiParams.HEATING_SWITCH_OFF_TEMPERATURE to round1(heatingOff).toString()
                )
            )
        )
        assertTrue(
            ventApi.updateVentilationSetVals(
                url = E2eTestEnvironment.endpoint(WebApiUrls.VENTILATION_UPDATE_SET_VALS),
                authHeader = E2eTestEnvironment.authHeader(),
                params = mapOf(
                    WebApiParams.VENTILATION_SWITCH_OFF_TEMPERATURE to round1(ventOff).toString(),
                    WebApiParams.VENTILATION_SWITCH_ON_TEMPERATURE to round1(ventOn).toString()
                )
            )
        )
    }

    private suspend fun setScheduleLimitations(
        heatingActive: Boolean = false,
        heatingStartHour: Float = 8.0f,
        heatingStopHour: Float = 20.0f,
        ventilationActive: Boolean = false
    ) {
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
            val current = repo.fetchScheduleSetVals(
                username = E2eTestEnvironment.user,
                password = E2eTestEnvironment.password
            ) as DataFetchResult.Success
            val entries = current.data
            entries.ballingLimitationActive = false
            entries.refillLimitationActive = false
            entries.ventilationLimitationActive = ventilationActive
            entries.heatingLimitationActive = heatingActive
            entries.heatingStartTime = heatingStartHour
            entries.heatingStopTime = heatingStopHour

            val ok = apiService.updateScheduleData(
                url = E2eTestEnvironment.endpoint(WebApiUrls.ACTUATOR_SCHEDULE_UPDATE),
                authHeader = E2eTestEnvironment.authHeader(),
                params = entries.getApiParams()
            )
            assertTrue("updateScheduleData should return true", ok)
        } finally {
            repoScope.cancel()
        }
    }

    private fun round1(value: Double): Double = round(value * 10.0) / 10.0

    /**
     * Verifies live end-to-end sensor acquisition and logging: aquarium_test_server feeds
     * simulated water/ambient/level readings to aquarium_control, which publishes live
     * RAM-disk files read via KMP OverviewDataReader and continuously inserts new rows
     * into MariaDB read back via TimeDataReader.
     */
    // [stest->SYS_REQ__simulator__virtual_sensor_readings]
    // [stest->SYS_REQ__sensors__read_aquarium_sensors]
    // [stest->SYS_REQ__recorder__record_measurements]
    // [stest->SYS_REQ__recorder__iir_filter_readings]
    // [stest->SYS_REQ__utilities__publish_pid_file]
    @Test
    fun testLiveSimulatorTelemetryAndDatabaseRecording() = runBlocking {
        val overview = readLiveOverview()
        assertTrue("Expected positive SQL timestamp from live core, got ${overview.timestamp}", overview.timestamp > 0L)
        assertTrue("Expected simulated waterTemperature in 22..28 °C, got ${overview.waterTemperature}", overview.waterTemperature in 22.0..28.0)
        assertTrue("Expected filteredWaterTemperature in 22..28 °C, got ${overview.filteredWaterTemperature}", overview.filteredWaterTemperature in 22.0..28.0)
        assertTrue("Expected simulated pH in 7.5..9.0, got ${overview.phValue}", overview.phValue in 7.5..9.0)
        assertTrue("Expected simulated conductivity in 40000..60000, got ${overview.conductivity}", overview.conductivity in 40_000.0..60_000.0)
        assertTrue("Expected simulated ambientTemperature in 20..26 °C, got ${overview.ambientTemperature}", overview.ambientTemperature in 20.0..26.0)
        assertTrue("Expected simulated ambientHumidity in 50..70 %, got ${overview.ambientHumidity}", overview.ambientHumidity in 50.0..70.0)
        assertEquals("HIGH", overview.tankLevelSwitchPosition)

        // Confirm aquarium_control DataLogger is actively inserting new rows into MariaDB `data`
        val timeReader = TimeDataReader(
            logger = logger,
            apiService = KtorTimeDataApiService(client),
            url = E2eTestEnvironment.endpoint(WebApiUrls.LOAD_TIME_DATA),
            username = E2eTestEnvironment.user,
            password = E2eTestEnvironment.password
        )
        val initialSamples = (timeReader.readTimeDataSeries() as DataFetchResult.Success).data
        val laterSamples = pollUntil(
            timeoutMs = 12_000L,
            intervalMs = 1_000L,
            description = "DataLogger to insert a new live telemetry row into MariaDB",
            predicate = { it.size > initialSamples.size }
        ) {
            (timeReader.readTimeDataSeries() as DataFetchResult.Success).data
        }
        assertTrue(
            "Expected live MariaDB time-series rows to grow (${initialSamples.size} -> ${laterSamples.size})",
            laterSamples.size > initialSamples.size
        )
    }

    /**
     * Verifies the full remote refill IPC loop: KMP sends STOP and START commands to
     * api.php, which invokes the real Linux aquarium_client over the shared POSIX message
     * queue to toggle aquarium_control's Refill controller between ACTIVE and STOPPED.
     */
    // [stest->SYS_REQ__water__stop_remotely]
    // [stest->SYS_REQ__water__start_remotely]
    // [stest->SYS_REQ__dispatch__receive_posix_messages]
    // [stest->SYS_REQ__tools__shell_client]
    @Test
    fun testRemoteRefillStopAndStartViaPosixMqIpc() = runBlocking {
        val refillApi = KtorRefillStateApiService(client)
        val refillReader = RefillStateReader(
            logger = logger,
            apiService = refillApi,
            url = E2eTestEnvironment.endpoint(WebApiUrls.REFILL_LOAD_STATE),
            username = E2eTestEnvironment.user,
            password = E2eTestEnvironment.password
        )

        // 1. Ensure refill starts in ACTIVE state
        val initial = pollUntil(
            timeoutMs = 10_000L,
            description = "initial RefillState.ACTIVE",
            predicate = { it == RefillState.ACTIVE }
        ) {
            (refillReader.readRefillState() as DataFetchResult.Success).data
        }
        assertEquals(RefillState.ACTIVE, initial)

        // 2. Send STOP over REST API -> real aquarium_client -> /dev/mqueue -> aquarium_control -> RAM disk
        val stopOk = refillApi.resetRefillErrors(
            url = E2eTestEnvironment.endpoint(WebApiUrls.REFILL_CONTROL_STOP),
            authHeader = E2eTestEnvironment.authHeader()
        )
        assertTrue("REFILL_CONTROL_STOP API call should succeed", stopOk)

        val stopped = pollUntil(
            timeoutMs = 12_000L,
            description = "RefillState.STOPPED via POSIX MQ IPC",
            predicate = { it == RefillState.STOPPED }
        ) {
            (refillReader.readRefillState() as DataFetchResult.Success).data
        }
        assertEquals(RefillState.STOPPED, stopped)

        // 3. Send START over REST API -> real aquarium_client -> /dev/mqueue -> aquarium_control -> RAM disk
        val startOk = refillApi.resetRefillErrors(
            url = E2eTestEnvironment.endpoint(WebApiUrls.REFILL_CONTROL_START),
            authHeader = E2eTestEnvironment.authHeader()
        )
        assertTrue("REFILL_CONTROL_START API call should succeed", startOk)

        val restarted = pollUntil(
            timeoutMs = 12_000L,
            description = "RefillState.ACTIVE after POSIX MQ start",
            predicate = { it == RefillState.ACTIVE }
        ) {
            (refillReader.readRefillState() as DataFetchResult.Success).data
        }
        assertEquals(RefillState.ACTIVE, restarted)
    }

    /**
     * Verifies end-to-end remote feed execution: creates a short 3-second feed profile via
     * KMP/API, triggers execute_feed_profile through aquarium_client and POSIX MQ so
     * aquarium_control actuates simulated feeder relays over TCP, and confirms the new
     * feed_log entry appears in MariaDB via KtorFeedHistoryApiService.
     */
    // [stest->SYS_REQ__food__execute_remote_profile]
    // [stest->SYS_REQ__food__log_database]
    // [stest->SYS_REQ__relays__control_actuators]
    // [stest->SYS_REQ__simulator__virtual_actuator_commands]
    @Test
    fun testRemoteFeedExecutionViaPosixMqLogsToDatabase() = runBlocking {
        val profileApi = KtorFeedProfileApiService(client)
        val profileReader = FeedProfileReader(
            logger = logger,
            apiService = profileApi,
            url = E2eTestEnvironment.endpoint(WebApiUrls.FEED_LOAD_PROFILES),
            username = E2eTestEnvironment.user,
            password = E2eTestEnvironment.password
        )
        val historyApi = KtorFeedHistoryApiService(client)

        val profileName = "E2E Loop ${System.currentTimeMillis() % 10000}"
        assertTrue(
            profileApi.addFeedProfile(
                url = E2eTestEnvironment.endpoint(WebApiUrls.FEED_PROFILE_CREATE),
                authHeader = E2eTestEnvironment.authHeader(),
                params = mapOf(WebApiParams.PROFILE_NAME to profileName)
            )
        )

        val createdImport = (profileReader.readFeedProfiles() as DataFetchResult.Success)
            .data
            .firstOrNull { it.profileName == profileName }
        assertNotNull("Newly created feed profile '$profileName' not found", createdImport)

        val domainProfile = FeedProfileMapper.fromFeedProfileImport(createdImport!!)
        val shortPhases = domainProfile.feedProfilePhases.mapIndexed { idx, phase ->
            when (idx) {
                0 -> phase.copy(duration = 1.0) // pause_01 = 1s
                1 -> phase.copy(duration = 2.0) // feed_01  = 2s
                else -> phase.copy(duration = 0.0)
            }
        }
        assertTrue(
            profileApi.updateFeedProfile(
                url = E2eTestEnvironment.endpoint(WebApiUrls.FEED_PROFILE_UPDATE),
                authHeader = E2eTestEnvironment.authHeader(),
                params = domainProfile.copy(feedProfilePhases = shortPhases).getFeedProfileApiCallParameters()
            )
        )

        try {
            val serverDateMillis = readLiveOverview().timestamp

            // Trigger remote feed execution over POSIX MQ -> aquarium_control -> aquarium_test_server -> feed_log
            val execOk = profileApi.executeFeedProfile(
                url = E2eTestEnvironment.endpoint(WebApiUrls.FEED_EXECUTE_PROFILE + domainProfile.profileID),
                authHeader = E2eTestEnvironment.authHeader()
            )
            assertTrue("executeFeedProfile should succeed", execOk)

            val matchingEntry = pollUntil(
                timeoutMs = 20_000L,
                intervalMs = 500L,
                description = "feed_log entry for profileId=${domainProfile.profileID}",
                predicate = { entries -> entries.any { it.idx == domainProfile.profileID } }
            ) {
                historyApi.getHistory(
                    url = E2eTestEnvironment.endpoint(WebApiUrls.FEED_LOAD_EVENTS),
                    authHeader = E2eTestEnvironment.authHeader(),
                    date = serverDateMillis
                )
            }.first { it.idx == domainProfile.profileID }

            assertEquals(profileName, matchingEntry.profileName)
            assertFalse("Completed remote feed operation must log aborted=false", matchingEntry.aborted)
            assertTrue(
                "Expected feederOnTime >= 1.5s for 2s feed phase, got ${matchingEntry.feederOnTime}",
                matchingEntry.feederOnTime >= 1.5
            )
        } finally {
            profileApi.deleteFeedProfile(
                url = E2eTestEnvironment.endpoint(WebApiUrls.FEED_DELETE_PROFILE + domainProfile.profileID),
                authHeader = E2eTestEnvironment.authHeader()
            )
        }
    }

    /**
     * Verifies end-to-end manual Balling dosing execution: updates pump 1 dosing volume to a
     * distinctive value via KMP/API, triggers execute_balling_profile through aquarium_client
     * and POSIX MQ so aquarium_control actuates the simulated peristaltic pump over TCP, and
     * confirms a new balling_log entry appears in MariaDB via KtorBallingHistoryApiService.
     */
    // [stest->SYS_REQ__mineral__execute_manual_dosing]
    // [stest->SYS_REQ__mineral__log_database]
    // [stest->SYS_REQ__relays__control_actuators]
    // [stest->SYS_REQ__simulator__virtual_actuator_commands]
    @Test
    fun testRemoteBallingExecutionViaPosixMqLogsToDatabase() = runBlocking {
        val ballingApi = KtorBallingProfileApiService(client)
        val historyApi = KtorBallingHistoryApiService(client)
        val targetPumpId = 1
        val targetVolume = 0.75

        try {
            assertTrue(
                "updateBallingProfile should succeed before manual execution",
                ballingApi.updateBallingProfile(
                    url = E2eTestEnvironment.endpoint(WebApiUrls.BALLING_UPDATE_SET_VALS),
                    authHeader = E2eTestEnvironment.authHeader(),
                    params = mapOf(
                        WebApiParams.PUMP_ID to targetPumpId.toString(),
                        WebApiParams.DOSING_VOLUME to targetVolume.toString()
                    )
                )
            )

            val serverDateMillis = readLiveOverview().timestamp
            val beforeCount = historyApi.getHistory(
                url = E2eTestEnvironment.endpoint(WebApiUrls.BALLING_LOAD_EVENTS),
                authHeader = E2eTestEnvironment.authHeader(),
                date = serverDateMillis
            ).count { it.pumpId == targetPumpId }

            // Trigger manual Balling dosing over POSIX MQ -> aquarium_control -> aquarium_test_server -> balling_log
            val execOk = ballingApi.executeBallingProfile(
                url = E2eTestEnvironment.endpoint(WebApiUrls.BALLING_EXECUTE_PROFILE + targetPumpId),
                authHeader = E2eTestEnvironment.authHeader()
            )
            assertTrue("executeBallingProfile should succeed", execOk)

            val updatedEntries = pollUntil(
                timeoutMs = 20_000L,
                intervalMs = 500L,
                description = "new balling_log entry for pumpId=$targetPumpId (beforeCount=$beforeCount)",
                predicate = { entries ->
                    entries.count { it.pumpId == targetPumpId } > beforeCount
                }
            ) {
                historyApi.getHistory(
                    url = E2eTestEnvironment.endpoint(WebApiUrls.BALLING_LOAD_EVENTS),
                    authHeader = E2eTestEnvironment.authHeader(),
                    date = serverDateMillis
                )
            }

            val newest = updatedEntries
                .filter { it.pumpId == targetPumpId }
                .maxByOrNull { it.timestamp }
            assertNotNull("Expected a newly logged Balling entry for pump $targetPumpId", newest)
            assertEquals("Ca", newest!!.label)
            assertEquals(targetVolume, newest.volume, 0.05)
            assertFalse("Completed manual Balling dosing must log aborted=false", newest.aborted)
        } finally {
            ballingApi.updateBallingProfile(
                url = E2eTestEnvironment.endpoint(WebApiUrls.BALLING_UPDATE_SET_VALS),
                authHeader = E2eTestEnvironment.authHeader(),
                params = mapOf(
                    WebApiParams.PUMP_ID to targetPumpId.toString(),
                    WebApiParams.DOSING_VOLUME to "0.6"
                )
            )
        }
    }

    /**
     * Verifies closed-loop heating setpoint reaction: raising heating_set_vals above the
     * live simulated water temperature via KMP/API causes aquarium_control to switch the
     * heater ON in RAM-disk telemetry, and lowering setpoints below water temperature
     * switches it back OFF.
     */
    // [stest->SYS_REQ__thermal__heater_heating]
    // [stest->SYS_REQ__thermal__read_heating_window]
    @Test
    fun testClosedLoopHeatingSetpointReaction() = runBlocking {
        setScheduleLimitations(heatingActive = false, ventilationActive = false)
        val currentTemp = readLiveOverview().waterTemperature

        try {
            // 1. Raise heating window strictly above current simulated water temperature -> heater must turn ON
            setDisjointThermalSetpoints(
                heatingOn = currentTemp + 2.0,
                heatingOff = currentTemp + 3.0,
                ventOff = currentTemp + 4.0,
                ventOn = currentTemp + 5.0
            )
            val heated = pollUntil(
                timeoutMs = 15_000L,
                description = "heatingStatus == ON after raising heating setpoints",
                predicate = { it.heatingStatus == "ON" }
            ) {
                readLiveOverview()
            }
            assertEquals("ON", heated.heatingStatus)

            // 2. Lower heating window strictly below current simulated water temperature -> heater must turn OFF
            setDisjointThermalSetpoints(
                heatingOn = currentTemp - 3.0,
                heatingOff = currentTemp - 2.0,
                ventOff = currentTemp + 2.0,
                ventOn = currentTemp + 3.0
            )
            val cooled = pollUntil(
                timeoutMs = 15_000L,
                description = "heatingStatus == OFF after lowering heating setpoints",
                predicate = { it.heatingStatus == "OFF" }
            ) {
                readLiveOverview()
            }
            assertEquals("OFF", cooled.heatingStatus)
        } finally {
            setDisjointThermalSetpoints(heatingOn = 24.0, heatingOff = 25.5, ventOff = 26.0, ventOn = 27.0)
        }
    }

    /**
     * Verifies closed-loop surface ventilation setpoint reaction: lowering
     * ventilation_set_vals below the live simulated water temperature via KMP/API causes
     * aquarium_control to switch ventilation ON, and raising setpoints above water
     * temperature switches it back OFF.
     */
    // [stest->SYS_REQ__thermal__ventilation_cooling]
    // [stest->SYS_REQ__thermal__read_ventilation_window]
    @Test
    fun testClosedLoopVentilationSetpointReaction() = runBlocking {
        setScheduleLimitations(heatingActive = false, ventilationActive = false)
        val currentTemp = readLiveOverview().waterTemperature

        try {
            // 1. Lower ventilation window strictly below current simulated water temperature -> ventilation must turn ON
            setDisjointThermalSetpoints(
                heatingOn = currentTemp - 4.0,
                heatingOff = currentTemp - 3.0,
                ventOff = currentTemp - 2.0,
                ventOn = currentTemp - 1.0
            )
            val venting = pollUntil(
                timeoutMs = 15_000L,
                description = "surfaceVentilationStatus == ON after lowering ventilation setpoints",
                predicate = { it.surfaceVentilationStatus == "ON" }
            ) {
                readLiveOverview()
            }
            assertEquals("ON", venting.surfaceVentilationStatus)

            // 2. Raise ventilation window strictly above current simulated water temperature -> ventilation must turn OFF
            setDisjointThermalSetpoints(
                heatingOn = currentTemp - 3.0,
                heatingOff = currentTemp - 2.0,
                ventOff = currentTemp + 2.0,
                ventOn = currentTemp + 3.0
            )
            val stopped = pollUntil(
                timeoutMs = 15_000L,
                description = "surfaceVentilationStatus == OFF after raising ventilation setpoints",
                predicate = { it.surfaceVentilationStatus == "OFF" }
            ) {
                readLiveOverview()
            }
            assertEquals("OFF", stopped.surfaceVentilationStatus)
        } finally {
            setDisjointThermalSetpoints(heatingOn = 24.0, heatingOff = 25.5, ventOff = 26.0, ventOn = 27.0)
        }
    }

    /**
     * Verifies closed-loop heating schedule inhibition: drives the heater ON with
     * schedule limitation disabled, then activates a MariaDB heating schedule excluding
     * the current server hour via KMP/API and confirms aquarium_control inhibits heating
     * back to OFF.
     */
    // [stest->SYS_REQ__schedule__inhibit_heating]
    // [stest->SYS_REQ__schedule__read_entries]
    @Test
    fun testHeatingScheduleInhibitionClosesControlLoop() = runBlocking {
        setScheduleLimitations(heatingActive = false, ventilationActive = false)
        val overview = readLiveOverview()
        val currentTemp = overview.waterTemperature

        try {
            // 1. Force heater ON with schedule limitation disabled
            setDisjointThermalSetpoints(
                heatingOn = currentTemp + 2.0,
                heatingOff = currentTemp + 3.0,
                ventOff = currentTemp + 4.0,
                ventOn = currentTemp + 5.0
            )
            val onOverview = pollUntil(
                timeoutMs = 15_000L,
                description = "heatingStatus == ON prior to schedule inhibition",
                predicate = { it.heatingStatus == "ON" }
            ) {
                readLiveOverview()
            }
            assertEquals("ON", onOverview.heatingStatus)

            // 2. Enable a heating schedule window guaranteed to exclude the current server hour
            val serverTimestampStr = DateTimeUtil.formatToApiTimestamp(onOverview.timestamp)
            val serverHour = serverTimestampStr.substringAfter(" ").substringBefore(":").toInt()
            val windowStart = if (serverHour in 2..20) 0.0f else 10.0f
            val windowStop = windowStart + 1.0f
            setScheduleLimitations(
                heatingActive = true,
                heatingStartHour = windowStart,
                heatingStopHour = windowStop,
                ventilationActive = false
            )

            val inhibited = pollUntil(
                timeoutMs = 15_000L,
                description = "heatingStatus == OFF once outside active heating schedule",
                predicate = { it.heatingStatus == "OFF" }
            ) {
                readLiveOverview()
            }
            assertEquals("OFF", inhibited.heatingStatus)
        } finally {
            setScheduleLimitations(heatingActive = false, ventilationActive = false)
            setDisjointThermalSetpoints(heatingOn = 24.0, heatingOff = 25.5, ventOff = 26.0, ventOn = 27.0)
        }
    }
}
