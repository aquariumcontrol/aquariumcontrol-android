/*
 * Copyright 2026 Uwe Martin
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

package com.laimburggasse.aquariumcontrol.overview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.laimburggasse.aquariumcontrol.overview.presentation.ConductivityTileDarkPreview
import com.laimburggasse.aquariumcontrol.overview.presentation.ConductivityTileLightPreview
import com.laimburggasse.aquariumcontrol.overview.presentation.HeatingOffTileDarkPreview
import com.laimburggasse.aquariumcontrol.overview.presentation.HeatingOffTileLightPreview
import com.laimburggasse.aquariumcontrol.overview.presentation.HeatingOnTileDarkPreview
import com.laimburggasse.aquariumcontrol.overview.presentation.HeatingOnTileLightPreview
import com.laimburggasse.aquariumcontrol.overview.presentation.PhTileDarkPreview
import com.laimburggasse.aquariumcontrol.overview.presentation.PhTileLightPreview
import com.laimburggasse.aquariumcontrol.overview.presentation.VentilationOffTileDarkPreview
import com.laimburggasse.aquariumcontrol.overview.presentation.VentilationOffTileLightPreview
import com.laimburggasse.aquariumcontrol.overview.presentation.VentilationOnTileDarkPreview
import com.laimburggasse.aquariumcontrol.overview.presentation.VentilationOnTileLightPreview
import com.laimburggasse.aquariumcontrol.overview.presentation.WaterLevelHighTileDarkPreview
import com.laimburggasse.aquariumcontrol.overview.presentation.WaterLevelHighTileLightPreview
import com.laimburggasse.aquariumcontrol.overview.presentation.WaterLevelLowTileDarkPreview
import com.laimburggasse.aquariumcontrol.overview.presentation.WaterLevelLowTileLightPreview
import com.laimburggasse.aquariumcontrol.overview.presentation.WaterLevelNeutralTileDarkPreview
import com.laimburggasse.aquariumcontrol.overview.presentation.WaterLevelNeutralTileLightPreview
import com.laimburggasse.aquariumcontrol.overview.presentation.WaterTemperatureTileDarkPreview
import com.laimburggasse.aquariumcontrol.overview.presentation.WaterTemperatureTileLightPreview

class OverviewTileTest {
    @PreviewTest
    @Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
    @Composable
    fun WaterTemperatureTileLightTest() = WaterTemperatureTileLightPreview()

    @PreviewTest
    @Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
    @Composable
    fun WaterTemperatureTileDarkTest() = WaterTemperatureTileDarkPreview()

    @PreviewTest
    @Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
    @Composable
    fun PhTileLightTest() = PhTileLightPreview()

    @PreviewTest
    @Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
    @Composable
    fun PhTileDarkTest() = PhTileDarkPreview()

    @PreviewTest
    @Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
    @Composable
    fun ConductivityTileLightTest() = ConductivityTileLightPreview()

    @PreviewTest
    @Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
    @Composable
    fun ConductivityTileDarkTest() = ConductivityTileDarkPreview()

    @PreviewTest
    @Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
    @Composable
    fun WaterLevelHighTileLightTest() = WaterLevelHighTileLightPreview()

    @PreviewTest
    @Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
    @Composable
    fun WaterLevelHighTileDarkTest() = WaterLevelHighTileDarkPreview()

    @PreviewTest
    @Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
    @Composable
    fun WaterLevelLowTileLightTest() = WaterLevelLowTileLightPreview()

    @PreviewTest
    @Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
    @Composable
    fun WaterLevelLowTileDarkTest() = WaterLevelLowTileDarkPreview()

    @PreviewTest
    @Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
    @Composable
    fun WaterLevelNeutralTileLightTest() = WaterLevelNeutralTileLightPreview()

    @PreviewTest
    @Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
    @Composable
    fun WaterLevelNeutralTileDarkTest() = WaterLevelNeutralTileDarkPreview()

    @PreviewTest
    @Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
    @Composable
    fun HeatingOnTileLightTest() = HeatingOnTileLightPreview()

    @PreviewTest
    @Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
    @Composable
    fun HeatingOnTileDarkTest() = HeatingOnTileDarkPreview()

    @PreviewTest
    @Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
    @Composable
    fun HeatingOffTileLightTest() = HeatingOffTileLightPreview()

    @PreviewTest
    @Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
    @Composable
    fun HeatingOffTileDarkTest() = HeatingOffTileDarkPreview()

    @PreviewTest
    @Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
    @Composable
    fun VentilationOnTileLightTest() = VentilationOnTileLightPreview()

    @PreviewTest
    @Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
    @Composable
    fun VentilationOnTileDarkTest() = VentilationOnTileDarkPreview()

    @PreviewTest
    @Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
    @Composable
    fun VentilationOffTileLightTest() = VentilationOffTileLightPreview()

    @PreviewTest
    @Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
    @Composable
    fun VentilationOffTileDarkTest() = VentilationOffTileDarkPreview()
}
