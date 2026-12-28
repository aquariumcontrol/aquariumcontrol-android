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

package com.laimburggasse.aquariumcontrol.heating.data.di

import com.laimburggasse.aquariumcontrol.common.di.ApplicationScope
import com.laimburggasse.aquariumcontrol.heating.data.remote.HeatingSetValsApiService
import com.laimburggasse.aquariumcontrol.heating.data.remote.HeatingStatsApiService
import com.laimburggasse.aquariumcontrol.heating.data.remote.KtorHeatingSetValsApiService
import com.laimburggasse.aquariumcontrol.heating.data.remote.KtorHeatingStatsApiService
import com.laimburggasse.aquariumcontrol.heating.data.repository.HeatingSetValsRepositoryImpl
import com.laimburggasse.aquariumcontrol.heating.data.repository.HeatingStatsRepositoryImpl
import com.laimburggasse.aquariumcontrol.heating.domain.repository.HeatingSetValsRepository
import com.laimburggasse.aquariumcontrol.heating.domain.repository.HeatingStatsRepository
import io.ktor.client.HttpClient
import me.tatarka.inject.annotations.Provides

interface HeatingDataModule {
    @Provides
    @ApplicationScope
    fun provideHeatingSetValsApiService(httpClient: HttpClient): HeatingSetValsApiService = KtorHeatingSetValsApiService(httpClient)

    @Provides
    @ApplicationScope
    fun provideHeatingStatsApiService(httpClient: HttpClient): HeatingStatsApiService = KtorHeatingStatsApiService(httpClient)

    @Provides
    @ApplicationScope
    fun bindHeatingSetValsRepository(impl: HeatingSetValsRepositoryImpl): HeatingSetValsRepository = impl

    @Provides
    @ApplicationScope
    fun bindHeatingStatsRepository(impl: HeatingStatsRepositoryImpl): HeatingStatsRepository = impl
}
