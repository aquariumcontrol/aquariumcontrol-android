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

package com.laimburggasse.aquariumcontrol.common.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.laimburggasse.aquariumcontrol.common.data.local.AquariumDatabase
import com.laimburggasse.aquariumcontrol.common.data.local.getDatabaseBuilder
import com.laimburggasse.aquariumcontrol.common.data.local.getRoomDatabase
import com.laimburggasse.aquariumcontrol.common.util.AndroidLogger
import com.laimburggasse.aquariumcontrol.common.util.Logger
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.android.Android
import me.tatarka.inject.annotations.Provides

interface AndroidPlatformModule : PlatformModule {
    val context: Context

    @Provides
    @ApplicationScope
    override fun provideLogger(): Logger = AndroidLogger()

    @Provides
    @ApplicationScope
    override fun provideHttpClientEngine(): HttpClientEngine = Android.create()

    @Provides
    @ApplicationScope
    override fun provideDataStore(): DataStore<Preferences> {
        return PreferenceDataStoreFactory.create(
            produceFile = { context.preferencesDataStoreFile("aquarium_control_prefs") }
        )
    }

    @Provides
    @ApplicationScope
    override fun provideAquariumDatabase(): AquariumDatabase {
        return getRoomDatabase(getDatabaseBuilder(context))
    }
}
