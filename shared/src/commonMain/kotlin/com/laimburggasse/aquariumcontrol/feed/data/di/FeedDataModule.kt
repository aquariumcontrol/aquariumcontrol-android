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

package com.laimburggasse.aquariumcontrol.feed.data.di

import androidx.paging.ExperimentalPagingApi
import androidx.paging.*

import com.laimburggasse.aquariumcontrol.common.data.local.AquariumDatabase
import com.laimburggasse.aquariumcontrol.common.data.remote.HistoryRemoteMediator
import com.laimburggasse.aquariumcontrol.common.data.remote.WebApiUrls
import com.laimburggasse.aquariumcontrol.common.di.ApplicationScope
import com.laimburggasse.aquariumcontrol.common.domain.SessionManager
import com.laimburggasse.aquariumcontrol.feed.data.remote.FeedHistoryApiService
import com.laimburggasse.aquariumcontrol.feed.data.remote.FeedProfileApiService
import com.laimburggasse.aquariumcontrol.feed.data.remote.FeedScheduleEntryApiService
import com.laimburggasse.aquariumcontrol.feed.data.remote.KtorFeedHistoryApiService
import com.laimburggasse.aquariumcontrol.feed.data.remote.KtorFeedProfileApiService
import com.laimburggasse.aquariumcontrol.feed.data.remote.KtorFeedScheduleEntryApiService
import com.laimburggasse.aquariumcontrol.feed.data.repository.FeedHistoryRepositoryImpl
import com.laimburggasse.aquariumcontrol.feed.data.repository.FeedProfilesRepositoryImpl
import com.laimburggasse.aquariumcontrol.feed.data.repository.FeedScheduleRepositoryImpl
import com.laimburggasse.aquariumcontrol.feed.domain.model.FeedHistoryLogEntry
import com.laimburggasse.aquariumcontrol.feed.domain.repository.FeedHistoryRepository
import com.laimburggasse.aquariumcontrol.feed.domain.repository.FeedProfilesRepository
import com.laimburggasse.aquariumcontrol.feed.domain.repository.FeedScheduleRepository
import io.ktor.client.HttpClient
import me.tatarka.inject.annotations.Provides

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences

interface FeedDataModule {
    @Provides
    @ApplicationScope
    fun provideFeedProfileApiService(httpClient: HttpClient): FeedProfileApiService = KtorFeedProfileApiService(httpClient)

    @Provides
    @ApplicationScope
    fun provideFeedScheduleEntryApiService(httpClient: HttpClient): FeedScheduleEntryApiService = KtorFeedScheduleEntryApiService(httpClient)

    @Provides
    @ApplicationScope
    fun provideFeedHistoryApiService(httpClient: HttpClient): FeedHistoryApiService = KtorFeedHistoryApiService(httpClient)

    @Provides
    @ApplicationScope
    fun bindFeedProfilesRepository(impl: FeedProfilesRepositoryImpl): FeedProfilesRepository = impl

    @Provides
    @ApplicationScope
    fun bindFeedScheduleRepository(impl: FeedScheduleRepositoryImpl): FeedScheduleRepository = impl

    @Provides
    @ApplicationScope
    fun bindFeedHistoryRepository(impl: FeedHistoryRepositoryImpl): FeedHistoryRepository = impl

    @Provides
    @ApplicationScope
    fun provideFeedHistoryRemoteMediator(
        logger: com.laimburggasse.aquariumcontrol.common.util.Logger,
        database: AquariumDatabase,
        apiService: FeedHistoryApiService,
        sessionManager: SessionManager,
        dataStore: DataStore<Preferences>
    ): HistoryRemoteMediator<FeedHistoryLogEntry> {
        return HistoryRemoteMediator(
            database = database,
            dao = database.feedHistoryDao(),
            apiService = apiService,
            sessionManager = sessionManager,
            loadEventsUrlPath = WebApiUrls.FEED_LOAD_EVENTS,
            loadFirstEventUrlPath = WebApiUrls.FEED_LOAD_FIRST_EVENT,
            dataStore = dataStore,
            logType = "feed"
        )
    }

    @OptIn(ExperimentalPagingApi::class)
    @Provides
    @ApplicationScope
    fun provideFeedHistoryPager(
        database: AquariumDatabase,
        remoteMediator: HistoryRemoteMediator<FeedHistoryLogEntry>
    ): Pager<Int, FeedHistoryLogEntry> {
        return Pager(
            config = PagingConfig(pageSize = 20, prefetchDistance = 10, initialLoadSize = 40),
            remoteMediator = remoteMediator,
            pagingSourceFactory = { database.feedHistoryDao().pagingSource() }
        )
    }
}
