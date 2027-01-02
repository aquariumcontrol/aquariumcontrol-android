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

package com.laimburggasse.aquariumcontrol.common.util

import kotlinx.datetime.*
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.toInstant
import kotlin.time.Instant

/**
 * Common utility for parsing and formatting timestamps used by the Aquarium controller.
 */
object DateTimeUtil {
    /** Cached system timezone for performance on iOS. */
    private val systemTz = TimeZoneContext.System.currentTimeZone()

    /**
     * Parses a string timestamp from the API into epoch milliseconds.
     * Supports "yyyy-MM-dd HH:mm:ss" and "yyyy-MM-dd" formats.
     *
     * @param timestamp The raw string from the server.
     * @return The epoch milliseconds, or 0L if parsing fails.
     */
    fun parseApiTimestamp(timestamp: String): Long {
        if (timestamp.isEmpty()) return 0L
        return try {
            val iso = timestamp.replace(" ", "T")
            if (iso.contains("T")) {
                LocalDateTime.parse(iso).toInstant(systemTz, TransitionHandler.USE_OFFSET_BEFORE).toEpochMilliseconds()
            } else {
                // Try as LocalDate (yyyy-MM-dd or yyyy-M-d)
                val parts = iso.split("-")
                if (parts.size == 3) {
                    val year = parts[0].toInt()
                    val month = parts[1].toInt()
                    val day = parts[2].toInt()
                    LocalDate(year, month, day).atStartOfDayIn(systemTz).toEpochMilliseconds()
                } else {
                    0L
                }
            }
        } catch (e: Exception) {
            0L
        }
    }

    /**
     * Formats epoch milliseconds into the string format expected by the API.
     *
     * @param epochMillis The timestamp in milliseconds.
     * @return A string formatted as "yyyy-MM-dd HH:mm:ss".
     */
    fun formatToApiTimestamp(epochMillis: Long): String {
        val instant = Instant.fromEpochMilliseconds(epochMillis)
        val localDateTime = instant.toLocalDateTime(systemTz)
        return localDateTime.toString().replace("T", " ").substringBefore(".")
    }

    /**
     * Formats epoch milliseconds into the date string expected by the API (yyyy-MM-dd).
     *
     * @param epochMillis The timestamp in milliseconds.
     * @return A string formatted as "yyyy-MM-dd".
     */
    fun formatDateToApi(epochMillis: Long): String {
        val instant = Instant.fromEpochMilliseconds(epochMillis)
        return instant.toLocalDateTime(systemTz).date.toString()
    }
}
