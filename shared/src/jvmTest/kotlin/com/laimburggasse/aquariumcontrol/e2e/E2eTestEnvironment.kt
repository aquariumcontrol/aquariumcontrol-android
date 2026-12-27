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

import com.laimburggasse.aquariumcontrol.common.domain.ControllerProfile
import com.laimburggasse.aquariumcontrol.common.domain.SessionManager
import com.laimburggasse.aquariumcontrol.common.util.Base64
import com.laimburggasse.aquariumcontrol.common.util.Logger
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json

internal object E2eTestEnvironment {
    val host: String = System.getProperty("e2e.host") ?: "127.0.0.1"
    val port: Int = (System.getProperty("e2e.port") ?: "18080").toInt()
    val user: String = System.getProperty("e2e.user") ?: "admin"
    val password: String = System.getProperty("e2e.password") ?: "password123"

    val baseUrl: String get() = "http://$host:$port"

    fun authHeader(username: String = user, pwd: String = password): String =
        "Basic " + Base64.encode("$username:$pwd".encodeToByteArray())

    fun endpoint(pathAndQuery: String): String = "$baseUrl$pathAndQuery"

    fun createHttpClient(): HttpClient = HttpClient(CIO) {
        install(ContentNegotiation) {
            json(
                Json {
                    ignoreUnknownKeys = true
                    coerceInputValues = true
                    isLenient = true
                    allowSpecialFloatingPointValues = true
                }
            )
        }
    }

    suspend fun resetDatabase(client: HttpClient) {
        val response = client.get("$baseUrl/test_reset_db.php")
        check(response.status.isSuccess()) {
            "test_reset_db.php failed with HTTP ${response.status}"
        }
    }

    suspend fun seedMockTimeData(client: HttpClient) {
        val response = client.get("$baseUrl/test_generate_mock_data.php")
        check(response.status.isSuccess()) {
            "test_generate_mock_data.php failed with HTTP ${response.status}"
        }
    }

    fun defaultProfile(
        username: String = user,
        pwd: String = password
    ): ControllerProfile = ControllerProfile(
        id = 1L,
        name = "E2E Docker Controller",
        address = host,
        port = port,
        user = username,
        password = pwd
    )
}

internal class RecordingLogger : Logger {
    val exceptions: MutableList<Exception> = mutableListOf()
    override fun recordException(e: Exception) {
        exceptions += e
    }
}

internal class InMemorySessionManager(
    initialProfile: ControllerProfile? = E2eTestEnvironment.defaultProfile()
) : SessionManager {
    private val _selected = MutableStateFlow(initialProfile)
    override val selectedControllerProfile: StateFlow<ControllerProfile?> = _selected.asStateFlow()

    private val _isLoaded = MutableStateFlow(initialProfile != null)
    override val isControllerLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    private val _defaultId = MutableStateFlow(initialProfile?.id)
    override val defaultControllerProfileId: StateFlow<Long?> = _defaultId.asStateFlow()

    private val _isFirstLoad = MutableStateFlow(false)
    override val isFirstLoad: StateFlow<Boolean> = _isFirstLoad.asStateFlow()

    private val _serverTimestamp = MutableStateFlow<Long?>(null)
    override val serverTimestamp: StateFlow<Long?> = _serverTimestamp.asStateFlow()

    override suspend fun selectControllerById(id: Long): Boolean = _selected.value?.id == id
    override fun saveDefaultControllerProfileId(id: Long) { _defaultId.value = id }
    override fun updateSelectedControllerProfile(controllerProfile: ControllerProfile) {
        _selected.value = controllerProfile
        _isLoaded.value = true
    }
    override fun updateServerTimestamp(timestamp: Long?) { _serverTimestamp.value = timestamp }
    override fun getControllerAddress(): String? = _selected.value?.address
    override fun getControllerUser(): String? = _selected.value?.user
    override fun getControllerPassword(): String? = _selected.value?.password
    override fun getControllerPort(): Int? = _selected.value?.port
    override fun suppressAutoNavigation() { _isFirstLoad.value = false }
    override fun unsetDefaultControllerId() { _defaultId.value = null }
}
