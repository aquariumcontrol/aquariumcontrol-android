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

import com.laimburggasse.aquariumcontrol.common.data.local.AquariumDatabase
import com.laimburggasse.aquariumcontrol.common.data.local.ControllerProfileDao
import com.laimburggasse.aquariumcontrol.common.domain.SessionManager
import com.laimburggasse.aquariumcontrol.common.domain.SessionManagerImpl
import com.laimburggasse.aquariumcontrol.common.domain.repository.ServerProfileRepository
import com.laimburggasse.aquariumcontrol.common.data.repository.ServerProfileRepositoryImpl
import me.tatarka.inject.annotations.Provides
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences

interface AppModule {
    @Provides
    @ApplicationScope
    fun provideControllerProfileDao(db: AquariumDatabase): ControllerProfileDao {
        return db.controllerProfileDao()
    }

    @Provides
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope {
        return CoroutineScope(context = SupervisorJob() + Dispatchers.Default)
    }

    @Provides
    @ApplicationScope
    fun provideSessionManager(
        dataStore: DataStore<Preferences>,
        dao: ControllerProfileDao,
        externalScope: CoroutineScope,
        database: AquariumDatabase
    ): SessionManager {
        return SessionManagerImpl(dataStore, dao, externalScope, database)
    }

    @Provides
    @ApplicationScope
    fun provideServerProfileRepository(dao: ControllerProfileDao): ServerProfileRepository {
        return ServerProfileRepositoryImpl(dao)
    }
}
