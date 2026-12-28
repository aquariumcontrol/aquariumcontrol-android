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

package com.laimburggasse.aquariumcontrol.refill.data.di

import androidx.paging.ExperimentalPagingApi
import androidx.paging.*

import com.laimburggasse.aquariumcontrol.common.data.local.AquariumDatabase
import com.laimburggasse.aquariumcontrol.common.data.remote.HistoryRemoteMediator
import com.laimburggasse.aquariumcontrol.common.data.remote.WebApiUrls
import com.laimburggasse.aquariumcontrol.common.di.ApplicationScope
import com.laimburggasse.aquariumcontrol.common.domain.SessionManager
import com.laimburggasse.aquariumcontrol.refill.data.remote.KtorRefillHistoryApiService
import com.laimburggasse.aquariumcontrol.refill.data.remote.KtorRefillStateApiService
import com.laimburggasse.aquariumcontrol.refill.data.remote.RefillHistoryApiService
import com.laimburggasse.aquariumcontrol.refill.data.remote.RefillStateApiService
import com.laimburggasse.aquariumcontrol.refill.data.repository.RefillHistoryRepositoryImpl
import com.laimburggasse.aquariumcontrol.refill.data.repository.RefillRepositoryImpl
import com.laimburggasse.aquariumcontrol.refill.domain.model.RefillHistoryLogEntry
import com.laimburggasse.aquariumcontrol.refill.domain.repository.RefillHistoryRepository
import com.laimburggasse.aquariumcontrol.refill.domain.repository.RefillRepository
import io.ktor.client.HttpClient
import me.tatarka.inject.annotations.Provides

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences

interface RefillDataModule {
    @Provides
    @ApplicationScope
    fun provideRefillStateApiService(httpClient: HttpClient): RefillStateApiService = KtorRefillStateApiService(httpClient)

    @Provides
    @ApplicationScope
    fun provideRefillHistoryApiService(httpClient: HttpClient): RefillHistoryApiService = KtorRefillHistoryApiService(httpClient)

    @Provides
    @ApplicationScope
    fun bindRefillRepository(impl: RefillRepositoryImpl): RefillRepository = impl

    @Provides
    @ApplicationScope
    fun bindRefillHistoryRepository(impl: RefillHistoryRepositoryImpl): RefillHistoryRepository = impl

    @Provides
    @ApplicationScope
    fun provideRefillHistoryRemoteMediator(
        database: AquariumDatabase,
        apiService: RefillHistoryApiService,
        sessionManager: SessionManager,
        dataStore: DataStore<Preferences>
    ): HistoryRemoteMediator<RefillHistoryLogEntry> {
        return HistoryRemoteMediator(
            database = database,
            dao = database.refillHistoryDao(),
            apiService = apiService,
            sessionManager = sessionManager,
            loadEventsUrlPath = WebApiUrls.REFILL_LOAD_EVENTS,
            loadFirstEventUrlPath = WebApiUrls.REFILL_LOAD_FIRST_EVENT,
            dataStore = dataStore,
            logType = "refill"
        )
    }

    @OptIn(ExperimentalPagingApi::class)
    @Provides
    @ApplicationScope
    fun provideRefillHistoryPager(
        database: AquariumDatabase,
        remoteMediator: HistoryRemoteMediator<RefillHistoryLogEntry>
    ): Pager<Int, RefillHistoryLogEntry> {
        return Pager(
            config = PagingConfig(pageSize = 20, prefetchDistance = 10, initialLoadSize = 40),
            remoteMediator = remoteMediator,
            pagingSourceFactory = { database.refillHistoryDao().pagingSource() }
        )
    }
}
