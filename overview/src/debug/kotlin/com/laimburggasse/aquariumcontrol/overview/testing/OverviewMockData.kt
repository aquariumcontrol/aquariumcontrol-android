/*
 *  Copyright 2026 Uwe Martin
 *
 *  Permission is hereby granted, free of charge, to any person obtaining a copy
 *  of this software and associated documentation files (the "Software"), to deal
 *  in the Software without restriction, including without limitation the rights
 *  to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 *  copies of the Software, and to permit persons to whom the Software is
 *  furnished to do so, subject to the following conditions:
 *
 *  The above copyright notice and this permission notice shall be included in all
 *  copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package com.laimburggasse.aquariumcontrol.overview.testing

import com.laimburggasse.aquariumcontrol.common.domain.ControllerProfile
import com.laimburggasse.aquariumcontrol.overview.domain.model.OverviewData
import com.laimburggasse.aquariumcontrol.overview.presentation.OverviewUiState

object OverviewMockData {
    val mockOverviewData = OverviewData(
        timestamp = 1682942400000L,
        waterTemperature = 25.0,
        filteredWaterTemperature = 25.5,
        phValue = 7.0,
        filteredPhValue = 7.5,
        conductivity = 52.3,
        filteredConductivity = 52.4,
        tankLevelSwitchPosition = "HIGH",
        surfaceVentilationStatus = "ON",
        ambientTemperature = 22.0,
        ambientHumidity = 60.0,
        heatingStatus = "ON"
    )
    val mockOverviewDataLowLevelOff = OverviewData(
        timestamp = 1682942400000L,
        waterTemperature = 25.2,
        filteredWaterTemperature = 25.2,
        phValue = 8.15,
        filteredPhValue = 8.15,
        conductivity = 52.0,
        filteredConductivity = 52.0,
        tankLevelSwitchPosition = "LOW",
        surfaceVentilationStatus = "OFF",
        ambientTemperature = 22.0,
        ambientHumidity = 60.0,
        heatingStatus = "OFF"
    )
    val mockControllerProfile = ControllerProfile(
        name = "Reef Tank",
        address = "192.168.1.1",
        port = 80,
        user = "user",
    )
    val mockOverviewUiStateSuccess = OverviewUiState.Success(mockOverviewData)
    val mockOverviewUiStateLowLevelOff = OverviewUiState.Success(mockOverviewDataLowLevelOff)
    val mockOverviewUiStateError = OverviewUiState.Error(errorMessage = "Mock Error loading data")
}
