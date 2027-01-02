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

import com.laimburggasse.aquariumcontrol.common.di.CommonNetwork
import com.laimburggasse.aquariumcontrol.common.domain.GlobalConstants
import com.laimburggasse.aquariumcontrol.common.util.Base64
import com.laimburggasse.aquariumcontrol.common.util.Logger
import com.laimburggasse.aquariumcontrol.heating.data.remote.HeatingSetValsReader
import com.laimburggasse.aquariumcontrol.heating.data.remote.KtorHeatingSetValsApiService
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies the shared KMP Ktor REST transport layer: Base64 Basic Auth codec (0-, 1-, and 2-byte
 * padding plus special characters), GET request URL/Authorization header wiring and JSON decoding
 * with ignoreUnknownKeys, HTTP 401/500 and malformed JSON mapping to DataFetchResult.Error with
 * Logger recording, and POST JSON mutation status handling.
 */
// [utest->SW_REQ__android__kmp_ktor_rest_transport]
class KtorRestTransportTest {

    private class RecordingLogger : Logger {
        val exceptions = mutableListOf<Exception>()
        override fun recordException(e: Exception) {
            exceptions.add(e)
        }
    }

    private fun buildMockHttpClient(engine: MockEngine): HttpClient {
        val commonNetwork = object : CommonNetwork {}
        return HttpClient(engine) {
            install(ContentNegotiation) {
                json(commonNetwork.provideJson())
            }
        }
    }

    /**
     * Verifies the shared KMP Base64 codec encodes and decodes 0-, 1-, and 2-byte
     * padding cases as well as HTTP Basic Auth credentials with special characters.
     */
    @Test
    fun base64_encodes_and_decodes_all_padding_cases_and_credentials() {
        assertEquals("", Base64.encode(ByteArray(0)))
        assertEquals("YQ==", Base64.encode("a".encodeToByteArray()))
        assertEquals("YWI=", Base64.encode("ab".encodeToByteArray()))
        assertEquals("YWJj", Base64.encode("abc".encodeToByteArray()))
        assertEquals("YWRtaW46c2VjcmV0", Base64.encode("admin:secret".encodeToByteArray()))

        val samples = listOf("", "a", "ab", "abc", "aquarium:p@ssw0rd!#42")
        for (sample in samples) {
            val encoded = Base64.encode(sample.encodeToByteArray())
            assertEquals(sample, Base64.decode(encoded).decodeToString())
        }
        // Decoding ignores embedded whitespace/newlines
        assertEquals("admin:secret", Base64.decode("YWRt\naW46 c2VjcmV0").decodeToString())
    }

    /**
     * Verifies Ktor GET transport sends the expected WebApiUrls path and Basic Auth header,
     * decodes JSON payloads while ignoring unknown keys, and handles empty list responses.
     */
    @Test
    fun ktor_get_sends_basic_auth_and_decodes_json_ignoring_unknown_keys() = runTest {
        var capturedUrl = ""
        var capturedAuth: String? = null
        var callCount = 0

        val engine = MockEngine { request ->
            callCount++
            capturedUrl = request.url.toString()
            capturedAuth = request.headers[HttpHeaders.Authorization]
            val body = if (callCount == 1) {
                """[{"heatingSwitchOnTemp": 24.5, "heatingSwitchOffTemp": 25.0, "future_field": "ignored"}]"""
            } else {
                "[]"
            }
            respond(
                content = body,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            )
        }

        val client = buildMockHttpClient(engine)
        val logger = RecordingLogger()
        val apiService = KtorHeatingSetValsApiService(client)
        val url = "http://192.168.1.50:8080${WebApiUrls.HEATING_LOAD_SET_VALS}"
        val reader = HeatingSetValsReader(logger, apiService, url, "admin", "secret")

        val first = reader.readHeatingSetVals()
        assertTrue(first is DataFetchResult.Success)
        val items = (first as DataFetchResult.Success).data
        assertEquals(1, items.size)
        assertEquals(24.5, items[0].heatingSwitchOnTemp, 1e-6)
        assertEquals(25.0, items[0].heatingSwitchOffTemp, 1e-6)
        assertEquals(url, capturedUrl)
        assertEquals("Basic YWRtaW46c2VjcmV0", capturedAuth)
        assertTrue(logger.exceptions.isEmpty())

        val second = reader.readHeatingSetVals()
        assertTrue(second is DataFetchResult.Success)
        assertTrue((second as DataFetchResult.Success).data.isEmpty())
        client.close()
    }

    /**
     * Verifies HTTP 401/500 responses and malformed JSON payloads are converted into
     * DataFetchResult.Error and recorded through the shared Logger interface.
     */
    @Test
    fun ktor_get_maps_http_and_deserialization_errors_to_error_result_and_logs() = runTest {
        val responses = listOf(
            Triple(HttpStatusCode.Unauthorized, """{"error":"unauthorized"}""", ContentType.Application.Json),
            Triple(HttpStatusCode.InternalServerError, "server failure", ContentType.Text.Plain),
            Triple(HttpStatusCode.OK, "{not valid json", ContentType.Application.Json)
        )

        for ([status, body, contentType] in responses) {
            val engine = MockEngine {
                respond(
                    content = body,
                    status = status,
                    headers = headersOf(HttpHeaders.ContentType, contentType.toString())
                )
            }
            val client = buildMockHttpClient(engine)
            val logger = RecordingLogger()
            val reader = HeatingSetValsReader(
                logger = logger,
                apiService = KtorHeatingSetValsApiService(client),
                url = "http://controller.local${WebApiUrls.HEATING_LOAD_SET_VALS}",
                username = "user",
                password = "wrong"
            )

            val result = reader.readHeatingSetVals()
            assertTrue("Expected DataFetchResult.Error for status $status", result is DataFetchResult.Error)
            val err = result as DataFetchResult.Error
            assertTrue(err.errorMessage.startsWith(GlobalConstants.ERR_MSG_UNEXPECTED_ERR_DURING_PREP))
            assertEquals(1, logger.exceptions.size)
            client.close()
        }
    }

    /**
     * Verifies Ktor POST mutations attach JSON Content-Type and Basic Auth headers
     * and map 2xx vs. 4xx/5xx HTTP status codes to boolean success flags.
     */
    @Test
    fun ktor_post_mutation_sends_json_body_and_reflects_http_status() = runTest {
        var capturedMethod: HttpMethod? = null
        var capturedAuth: String? = null
        var capturedContentType: ContentType? = null
        var nextStatus = HttpStatusCode.OK

        val engine = MockEngine { request ->
            capturedMethod = request.method
            capturedAuth = request.headers[HttpHeaders.Authorization]
            capturedContentType = request.body.contentType
            respond(
                content = """{"status":"ok"}""",
                status = nextStatus,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            )
        }

        val client = buildMockHttpClient(engine)
        val apiService = KtorHeatingSetValsApiService(client)
        val url = "http://controller.local${WebApiUrls.HEATING_UPDATE_SET_VALS}"
        val auth = "Basic " + Base64.encode("admin:secret".encodeToByteArray())
        val payload = mapOf(
            WebApiParams.HEATING_SWITCH_ON_TEMPERATURE to "24.5",
            WebApiParams.HEATING_SWITCH_OFF_TEMPERATURE to "25.0"
        )

        assertTrue(apiService.updateHeatingSetVals(url, auth, payload))
        assertEquals(HttpMethod.Post, capturedMethod)
        assertEquals(auth, capturedAuth)
        assertEquals(ContentType.Application.Json, capturedContentType)

        nextStatus = HttpStatusCode.Unauthorized
        assertFalse(apiService.updateHeatingSetVals(url, auth, payload))

        nextStatus = HttpStatusCode.InternalServerError
        assertFalse(apiService.updateHeatingSetVals(url, auth, payload))
        client.close()
    }
}
