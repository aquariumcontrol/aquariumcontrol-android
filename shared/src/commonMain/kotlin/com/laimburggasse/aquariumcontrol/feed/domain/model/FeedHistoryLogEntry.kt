/*
 * Copyright 2025 Uwe Martin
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

package com.laimburggasse.aquariumcontrol.feed.domain.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.laimburggasse.aquariumcontrol.common.data.remote.WebApiParams
import com.laimburggasse.aquariumcontrol.common.domain.BaseHistoryLogEntry
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Room Entity and Domain model representing a single feed event log entry.
 *
 * @property timestamp The primary key, representing the event time in epoch milliseconds.
 * @property feederOnTime The duration the feeder was active.
 * @property profileName The name of the feed profile that was executed.
 * @property idx The unique identifier for the feed profile.
 * @property aborted `false` if the feed operation completed without interruption, `true` otherwise.
 */
@Entity(tableName = "FEED_LOG")
@Serializable
data class FeedHistoryLogEntry(
    // This data class represents a feed event.
    @PrimaryKey
    @SerialName(value = WebApiParams.TIMESTAMP)
    override val timestamp: Long,
    @SerialName(value = WebApiParams.FEEDER_ON_TIME)
    val feederOnTime: Double,
    @SerialName(value = WebApiParams.PROFILE_NAME)
    val profileName: String,
    @SerialName(WebApiParams.PROFILE_ID)
    val idx: Int,
    @SerialName(value = WebApiParams.ABORTED)
    override val aborted: Boolean = false
) : BaseHistoryLogEntry