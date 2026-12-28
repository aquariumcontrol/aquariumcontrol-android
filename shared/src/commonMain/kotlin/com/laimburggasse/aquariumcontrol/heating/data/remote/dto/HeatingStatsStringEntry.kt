/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Uwe Martin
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

package com.laimburggasse.aquariumcontrol.heating.data.remote.dto

import com.laimburggasse.aquariumcontrol.common.data.remote.WebApiParams
import com.laimburggasse.aquariumcontrol.common.util.DateTimeUtil
import com.laimburggasse.aquariumcontrol.heating.domain.model.HeatingStatsEntry
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Data Transfer Object (DTO) for parsing heating statistics from the remote API.
 * Uses string types for timestamps as received from the server.
 *
 * @property dateString The raw date string from the API.
 * @property energy The energy consumption value.
 * @property ambientTemperatureAverage The average ambient temperature during the period.
 * @property waterTemperatureAverage The average water temperature during the period.
 * @property heatingControlRuntime The duration in seconds the heating was active.
 */
@Serializable
data class HeatingStatsStringEntry(
    @SerialName(value = WebApiParams.DATE)
    val dateString: String,

    @SerialName(value = WebApiParams.ENERGY)
    val energy: Double,

    @SerialName(value = WebApiParams.AMBIENT_TEMP_AVERAGE)
    val ambientTemperatureAverage: Double,

    @SerialName(value = WebApiParams.WATER_TEMP_AVERAGE)
    val waterTemperatureAverage: Double,

    @SerialName(value = WebApiParams.HEATING_CONTROL_RUNTIME)
    val heatingControlRuntime: Int
) {
    /**
     * Converts this DTO into a domain-level [HeatingStatsEntry].
     * Parses the [dateString] into epoch milliseconds.
     *
     * @return A domain model representation of the heating statistics.
     */
    fun transformToHeatingStatsEntry(): HeatingStatsEntry {
        
        val timestampMillis = try {
            DateTimeUtil.parseApiTimestamp(dateString)
        } catch (_: Exception) {
            0L
        }
        return HeatingStatsEntry(
            timestamp = timestampMillis,
            energy = energy,
            ambientTemperatureAverage = ambientTemperatureAverage,
            waterTemperatureAverage = waterTemperatureAverage,
            heatingControlRuntime = heatingControlRuntime
        )
    }
}