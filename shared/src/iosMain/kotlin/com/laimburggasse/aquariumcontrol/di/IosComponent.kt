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

package com.laimburggasse.aquariumcontrol.di

import com.laimburggasse.aquariumcontrol.common.di.ApplicationScope
import com.laimburggasse.aquariumcontrol.common.di.IosPlatformModule
import com.laimburggasse.aquariumcontrol.common.domain.SessionManager
import com.laimburggasse.aquariumcontrol.common.domain.repository.ServerProfileRepository
import com.laimburggasse.aquariumcontrol.overview.domain.repository.OverviewRepository
import com.laimburggasse.aquariumcontrol.refill.domain.repository.RefillRepository
import com.laimburggasse.aquariumcontrol.refill.domain.repository.RefillHistoryRepository
import com.laimburggasse.aquariumcontrol.balling.domain.repository.BallingProfilesRepository
import com.laimburggasse.aquariumcontrol.balling.domain.repository.BallingHistoryRepository
import com.laimburggasse.aquariumcontrol.feed.domain.repository.FeedProfilesRepository
import com.laimburggasse.aquariumcontrol.feed.domain.repository.FeedScheduleRepository
import com.laimburggasse.aquariumcontrol.feed.domain.repository.FeedHistoryRepository
import com.laimburggasse.aquariumcontrol.heating.domain.repository.HeatingSetValsRepository
import com.laimburggasse.aquariumcontrol.heating.domain.repository.HeatingStatsRepository
import com.laimburggasse.aquariumcontrol.schedule.domain.repository.ScheduleRepository
import com.laimburggasse.aquariumcontrol.timedata.domain.repository.TimeDataRepository
import com.laimburggasse.aquariumcontrol.ventilation.domain.repository.VentilationSetValsRepository
import me.tatarka.inject.annotations.Component

// [impl->SW_REQ__android__kmp_ios_bridge_export]
@Component
@ApplicationScope
abstract class IosComponent : SharedModule, IosPlatformModule {
    abstract val sessionManager: SessionManager
    abstract val serverProfileRepository: ServerProfileRepository
    abstract val overviewRepository: OverviewRepository
    abstract val refillRepository: RefillRepository
    abstract val refillHistoryRepository: RefillHistoryRepository
    abstract val ballingProfilesRepository: BallingProfilesRepository
    abstract val ballingHistoryRepository: BallingHistoryRepository
    abstract val feedProfilesRepository: FeedProfilesRepository
    abstract val feedScheduleRepository: FeedScheduleRepository
    abstract val feedHistoryRepository: FeedHistoryRepository
    abstract val heatingSetValsRepository: HeatingSetValsRepository
    abstract val heatingStatsRepository: HeatingStatsRepository
    abstract val scheduleRepository: ScheduleRepository
    abstract val timeDataRepository: TimeDataRepository
    abstract val ventilationSetValsRepository: VentilationSetValsRepository

    companion object
}
