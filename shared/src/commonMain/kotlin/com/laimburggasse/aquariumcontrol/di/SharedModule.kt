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

import com.laimburggasse.aquariumcontrol.balling.data.di.BallingDataModule
import com.laimburggasse.aquariumcontrol.common.di.AppModule
import com.laimburggasse.aquariumcontrol.common.di.CommonNetwork
import com.laimburggasse.aquariumcontrol.common.di.DispatchersModule
import com.laimburggasse.aquariumcontrol.common.di.Network
import com.laimburggasse.aquariumcontrol.feed.data.di.FeedDataModule
import com.laimburggasse.aquariumcontrol.heating.data.di.HeatingDataModule
import com.laimburggasse.aquariumcontrol.refill.data.di.RefillDataModule
import com.laimburggasse.aquariumcontrol.schedule.data.di.ScheduleDataModule
import com.laimburggasse.aquariumcontrol.overview.data.di.OverviewDataModule
import com.laimburggasse.aquariumcontrol.timedata.data.di.TimeDataDataModule
import com.laimburggasse.aquariumcontrol.ventilation.data.di.VentilationDataModule

interface SharedModule : AppModule, CommonNetwork, Network, DispatchersModule,
    BallingDataModule, FeedDataModule, HeatingDataModule, RefillDataModule,
    ScheduleDataModule, OverviewDataModule, TimeDataDataModule, VentilationDataModule
