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

package com.laimburggasse.aquariumcontrol.balling.data.repository

import androidx.paging.*

import com.laimburggasse.aquariumcontrol.balling.data.remote.BallingHistoryApiService
import com.laimburggasse.aquariumcontrol.balling.domain.model.BallingHistoryLogEntry
import com.laimburggasse.aquariumcontrol.balling.domain.repository.BallingHistoryRepository
import com.laimburggasse.aquariumcontrol.common.data.remote.WebApiUrls
import com.laimburggasse.aquariumcontrol.common.data.repository.HistoryRepositoryImpl
import com.laimburggasse.aquariumcontrol.common.domain.SessionManager
import kotlinx.coroutines.flow.Flow
import me.tatarka.inject.annotations.Inject

/**
 * Implementation of [BallingHistoryRepository] for fetching Balling history logs.
 * Inherits generic paging logic from [HistoryRepositoryImpl].
 *
 * @param sessionManager The manager for active session state.
 * @param pager The Pager instance used for loading paged history data.
 * @param apiService The Ktor API service used for direct date-based history lookups.
 */
open class BallingHistoryRepositoryImpl @Inject constructor(
    sessionManager: SessionManager,
    pager: Pager<Int, BallingHistoryLogEntry>,
    private val apiService: BallingHistoryApiService
) : HistoryRepositoryImpl<BallingHistoryLogEntry>(sessionManager, pager), BallingHistoryRepository {

    /**
     * A flow of paged Balling dosing history events.
     */
    override val ballingHistoryDosingEventFlow: Flow<PagingData<BallingHistoryLogEntry>> = historyEventFlow

    /**
     * Fetches history entries for a specific calendar date via Ktor.
     *
     * @param date The date in epoch milliseconds.
     * @return A list of [BallingHistoryLogEntry] for the given date.
     */
    override suspend fun getHistory(date: Long): List<BallingHistoryLogEntry> {
        val [url, authHeader] = resolveEndpoint(WebApiUrls.BALLING_LOAD_EVENTS) ?: return emptyList()
        return apiService.getHistory(url, authHeader, date)
    }

    /**
     * Fetches the earliest recorded Balling history timestamp (epoch milliseconds).
     */
    override suspend fun getHistoryStart(): Long? {
        val [url, authHeader] = resolveEndpoint(WebApiUrls.BALLING_LOAD_FIRST_EVENT) ?: return null
        return apiService.getHistoryStart(url, authHeader).transformToTimestamp().takeIf { it > 0L }
    }
}