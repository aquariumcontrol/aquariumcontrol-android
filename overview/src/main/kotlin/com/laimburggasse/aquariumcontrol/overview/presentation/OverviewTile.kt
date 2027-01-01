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

package com.laimburggasse.aquariumcontrol.overview.presentation

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DeviceThermostat
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Waves
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.laimburggasse.aquariumcontrol.common.presentation.theme.AquariumControllerTheme
import com.laimburggasse.aquariumcontrol.overview.R

internal val OverviewStatusGreen = Color(0xFF22C55E)
internal val OverviewStatusYellow = Color(0xFFEAB308)
internal val OverviewStatusRed = Color(0xFFEF4444)
internal val OverviewStatusBlue = Color(0xFF0EA5E9)

/**
 * Icon source for [OverviewTile], supporting both Material [ImageVector]s and local vector drawables.
 */
sealed interface OverviewTileIcon {
    data class Vector(val imageVector: ImageVector) : OverviewTileIcon
    data class Drawable(@param:DrawableRes val drawableRes: Int) : OverviewTileIcon
}

/**
 * A single live status tile styled after the AquariumControl web and iOS dashboards.
 */
// [impl->SW_REQ__android__ui_overview_dashboard]
@Composable
fun OverviewTile(
    icon: OverviewTileIcon,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    borderColor: Color? = null,
) {
    val iconTint = borderColor ?: MaterialTheme.colorScheme.onSurfaceVariant
    val strokeColor = borderColor ?: MaterialTheme.colorScheme.outlineVariant
    val strokeWidth = if (borderColor != null) 2.dp else 1.dp

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(width = strokeWidth, color = strokeColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            when (icon) {
                is OverviewTileIcon.Vector -> Icon(
                    imageVector = icon.imageVector,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(24.dp),
                )
                is OverviewTileIcon.Drawable -> Icon(
                    painter = painterResource(id = icon.drawableRes),
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(24.dp),
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = value,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.alignByBaseline(),
                )
                if (!unit.isNullOrEmpty()) {
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = unit,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                        maxLines = 1,
                        modifier = Modifier.alignByBaseline(),
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = label.uppercase(),
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TilePreviewFrame(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    AquariumControllerTheme(darkTheme = darkTheme) {
        Box(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(16.dp)
                .width(120.dp),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
internal fun WaterTemperatureTileLightPreview() {
    TilePreviewFrame(darkTheme = false) {
        OverviewTile(
            icon = OverviewTileIcon.Vector(Icons.Outlined.DeviceThermostat),
            value = "25.0",
            unit = "°C",
            label = "Temp",
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun WaterTemperatureTileDarkPreview() {
    TilePreviewFrame(darkTheme = true) {
        OverviewTile(
            icon = OverviewTileIcon.Vector(Icons.Outlined.DeviceThermostat),
            value = "25.0",
            unit = "°C",
            label = "Temp",
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
internal fun PhTileLightPreview() {
    TilePreviewFrame(darkTheme = false) {
        OverviewTile(
            icon = OverviewTileIcon.Vector(Icons.Outlined.Science),
            value = "7.00",
            label = "pH",
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun PhTileDarkPreview() {
    TilePreviewFrame(darkTheme = true) {
        OverviewTile(
            icon = OverviewTileIcon.Vector(Icons.Outlined.Science),
            value = "7.00",
            label = "pH",
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
internal fun ConductivityTileLightPreview() {
    TilePreviewFrame(darkTheme = false) {
        OverviewTile(
            icon = OverviewTileIcon.Vector(Icons.Outlined.Bolt),
            value = "52.3",
            unit = "mS/cm",
            label = "Conductivity",
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun ConductivityTileDarkPreview() {
    TilePreviewFrame(darkTheme = true) {
        OverviewTile(
            icon = OverviewTileIcon.Vector(Icons.Outlined.Bolt),
            value = "52.3",
            unit = "mS/cm",
            label = "Conductivity",
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
internal fun WaterLevelHighTileLightPreview() {
    TilePreviewFrame(darkTheme = false) {
        OverviewTile(
            icon = OverviewTileIcon.Vector(Icons.Outlined.Waves),
            value = "HIGH",
            label = "Level",
            borderColor = OverviewStatusGreen,
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun WaterLevelHighTileDarkPreview() {
    TilePreviewFrame(darkTheme = true) {
        OverviewTile(
            icon = OverviewTileIcon.Vector(Icons.Outlined.Waves),
            value = "HIGH",
            label = "Level",
            borderColor = OverviewStatusGreen,
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
internal fun WaterLevelLowTileLightPreview() {
    TilePreviewFrame(darkTheme = false) {
        OverviewTile(
            icon = OverviewTileIcon.Vector(Icons.Outlined.Waves),
            value = "LOW",
            label = "Level",
            borderColor = OverviewStatusYellow,
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun WaterLevelLowTileDarkPreview() {
    TilePreviewFrame(darkTheme = true) {
        OverviewTile(
            icon = OverviewTileIcon.Vector(Icons.Outlined.Waves),
            value = "LOW",
            label = "Level",
            borderColor = OverviewStatusYellow,
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
internal fun WaterLevelNeutralTileLightPreview() {
    TilePreviewFrame(darkTheme = false) {
        OverviewTile(
            icon = OverviewTileIcon.Vector(Icons.Outlined.Waves),
            value = "NA",
            label = "Level",
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun WaterLevelNeutralTileDarkPreview() {
    TilePreviewFrame(darkTheme = true) {
        OverviewTile(
            icon = OverviewTileIcon.Vector(Icons.Outlined.Waves),
            value = "NA",
            label = "Level",
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
internal fun HeatingOnTileLightPreview() {
    TilePreviewFrame(darkTheme = false) {
        OverviewTile(
            icon = OverviewTileIcon.Drawable(R.drawable.ic_heating_coil),
            value = "ON",
            label = "Heating",
            borderColor = OverviewStatusRed,
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun HeatingOnTileDarkPreview() {
    TilePreviewFrame(darkTheme = true) {
        OverviewTile(
            icon = OverviewTileIcon.Drawable(R.drawable.ic_heating_coil),
            value = "ON",
            label = "Heating",
            borderColor = OverviewStatusRed,
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
internal fun HeatingOffTileLightPreview() {
    TilePreviewFrame(darkTheme = false) {
        OverviewTile(
            icon = OverviewTileIcon.Drawable(R.drawable.ic_heating_coil),
            value = "OFF",
            label = "Heating",
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun HeatingOffTileDarkPreview() {
    TilePreviewFrame(darkTheme = true) {
        OverviewTile(
            icon = OverviewTileIcon.Drawable(R.drawable.ic_heating_coil),
            value = "OFF",
            label = "Heating",
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
internal fun VentilationOnTileLightPreview() {
    TilePreviewFrame(darkTheme = false) {
        OverviewTile(
            icon = OverviewTileIcon.Drawable(R.drawable.ic_ventilation_fan),
            value = "ON",
            label = "Ventilation",
            borderColor = OverviewStatusBlue,
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun VentilationOnTileDarkPreview() {
    TilePreviewFrame(darkTheme = true) {
        OverviewTile(
            icon = OverviewTileIcon.Drawable(R.drawable.ic_ventilation_fan),
            value = "ON",
            label = "Ventilation",
            borderColor = OverviewStatusBlue,
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
internal fun VentilationOffTileLightPreview() {
    TilePreviewFrame(darkTheme = false) {
        OverviewTile(
            icon = OverviewTileIcon.Drawable(R.drawable.ic_ventilation_fan),
            value = "OFF",
            label = "Ventilation",
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun VentilationOffTileDarkPreview() {
    TilePreviewFrame(darkTheme = true) {
        OverviewTile(
            icon = OverviewTileIcon.Drawable(R.drawable.ic_ventilation_fan),
            value = "OFF",
            label = "Ventilation",
        )
    }
}
