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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DeviceThermostat
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Waves
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.laimburggasse.aquariumcontrol.common.domain.ControllerProfile
import com.laimburggasse.aquariumcontrol.common.presentation.MainScaffold
import com.laimburggasse.aquariumcontrol.common.presentation.ScreenHeadlineComposable
import com.laimburggasse.aquariumcontrol.common.presentation.ViewNavigationRoutes
import com.laimburggasse.aquariumcontrol.overview.R
import com.laimburggasse.aquariumcontrol.overview.domain.model.OverviewData
import com.laimburggasse.aquariumcontrol.overview.preview.OverviewPreviewData.mockControllerProfile
import com.laimburggasse.aquariumcontrol.overview.preview.OverviewPreviewData.mockOverviewUiStateError
import com.laimburggasse.aquariumcontrol.overview.preview.OverviewPreviewData.mockOverviewUiStateLowLevelOff
import com.laimburggasse.aquariumcontrol.overview.preview.OverviewPreviewData.mockOverviewUiStateSuccess
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.time.Duration.Companion.milliseconds

/** Automatic polling interval for live overview updates (10 seconds, matching the web dashboard). */
internal const val OVERVIEW_POLL_INTERVAL_MS = 10_000L

@Composable
fun OverviewScreen(
    controllerProfile: ControllerProfile?,
    overviewUiState: OverviewUiState,
    onOverviewEvent: (OverviewUiEvent) -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val isInPreview = LocalInspectionMode.current
    val currentOnOverviewEvent by rememberUpdatedState(onOverviewEvent)

    if (!isInPreview && controllerProfile != null) {
        LaunchedEffect(lifecycleOwner, controllerProfile.id) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    delay(OVERVIEW_POLL_INTERVAL_MS.milliseconds)
                    currentOnOverviewEvent(OverviewUiEvent.PollRefresh)
                }
            }
        }
    }

    val isPullRefreshing = (overviewUiState as? OverviewUiState.Success)?.isRefreshing == true

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ScreenHeadlineComposable(text = stringResource(id = R.string.overview))

        Text(
            text = stringResource(
                id = R.string.selected_profile,
                controllerProfile?.name ?: stringResource(id = R.string.no_profile_selected),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        )

        PullToRefreshBox(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            state = rememberPullToRefreshState(),
            isRefreshing = isPullRefreshing,
            onRefresh = { onOverviewEvent(OverviewUiEvent.Refresh) },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(state = rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when (overviewUiState) {
                    is OverviewUiState.Error -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(all = 16.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = stringResource(id = R.string.error_loading_overview_data) +
                                    overviewUiState.errorMessage,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    OverviewUiState.Loading -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Text(text = stringResource(id = R.string.loading_overview_data))
                        }
                    }

                    is OverviewUiState.Success -> {
                        OverviewTilesCard(
                            overviewData = overviewUiState.overviewData,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 560.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewTilesCard(
    overviewData: OverviewData,
    modifier: Modifier = Modifier,
) {
    val waterLevelBorderColor: Color? = when (overviewData.tankLevelSwitchPosition.trim().uppercase(Locale.US)) {
        "HIGH" -> OverviewStatusGreen
        "LOW" -> OverviewStatusYellow
        else -> null
    }
    val heatingBorderColor: Color? =
        if (overviewData.heatingStatus.trim().uppercase(Locale.US) == "ON") OverviewStatusRed else null
    val ventilationBorderColor: Color? =
        if (overviewData.surfaceVentilationStatus.trim().uppercase(Locale.US) == "ON") OverviewStatusBlue else null

    val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    val formattedTimestamp = dateFormat.format(Date(overviewData.timestamp))

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Row 1: Water temperature, pH, Conductivity
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OverviewTile(
                    icon = OverviewTileIcon.Vector(Icons.Outlined.DeviceThermostat),
                    value = String.format(Locale.US, "%.1f", overviewData.waterTemperature),
                    unit = stringResource(id = R.string.unit_celsius),
                    label = stringResource(id = R.string.tile_temp),
                    modifier = Modifier.weight(1f),
                )
                OverviewTile(
                    icon = OverviewTileIcon.Vector(Icons.Outlined.Science),
                    value = String.format(Locale.US, "%.2f", overviewData.phValue),
                    label = stringResource(id = R.string.tile_ph),
                    modifier = Modifier.weight(1f),
                )
                OverviewTile(
                    icon = OverviewTileIcon.Vector(Icons.Outlined.Bolt),
                    value = formatConductivity(overviewData.conductivity),
                    unit = stringResource(id = R.string.unit_ms_per_cm),
                    label = stringResource(id = R.string.tile_conductivity),
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Row 2: Water level, Heating, Ventilation
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OverviewTile(
                    icon = OverviewTileIcon.Vector(Icons.Outlined.Waves),
                    value = overviewData.tankLevelSwitchPosition,
                    label = stringResource(id = R.string.tile_level),
                    borderColor = waterLevelBorderColor,
                    modifier = Modifier.weight(1f),
                )
                OverviewTile(
                    icon = OverviewTileIcon.Drawable(R.drawable.ic_heating_coil),
                    value = overviewData.heatingStatus,
                    label = stringResource(id = R.string.tile_heating),
                    borderColor = heatingBorderColor,
                    modifier = Modifier.weight(1f),
                )
                OverviewTile(
                    icon = OverviewTileIcon.Drawable(R.drawable.ic_ventilation_fan),
                    value = overviewData.surfaceVentilationStatus,
                    label = stringResource(id = R.string.tile_ventilation),
                    borderColor = ventilationBorderColor,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(id = R.string.updated_timestamp, formattedTimestamp),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun formatConductivity(value: Double): String =
    if (value % 1.0 == 0.0) {
        String.format(Locale.US, "%.0f", value)
    } else {
        String.format(Locale.US, "%.1f", value)
    }

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    device = "spec:width=800dp,height=400dp,orientation=landscape"
)
@Composable
fun OverviewScreenSuccessDarkPreview() {
    MainScaffold(
        isControllerLoaded = true,
        navigationRouteSource = ViewNavigationRoutes.overview,
        screenContent = {
            OverviewScreen(
                controllerProfile = mockControllerProfile,
                overviewUiState = mockOverviewUiStateSuccess,
                onOverviewEvent = {},
            )
        },
        onNavigate = {},
        darkTheme = true
    )
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO,
    device = "spec:width=800dp,height=400dp,orientation=landscape"
)
@Composable
fun OverviewScreenSuccessLightPreview() {
    MainScaffold(
        isControllerLoaded = true,
        navigationRouteSource = ViewNavigationRoutes.overview,
        screenContent = {
            OverviewScreen(
                controllerProfile = mockControllerProfile,
                overviewUiState = mockOverviewUiStateSuccess,
                onOverviewEvent = {},
            )
        },
        onNavigate = {},
        darkTheme = false
    )
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun OverviewScreenLowLevelOffDarkPreview() {
    MainScaffold(
        isControllerLoaded = true,
        navigationRouteSource = ViewNavigationRoutes.overview,
        screenContent = {
            OverviewScreen(
                controllerProfile = mockControllerProfile,
                overviewUiState = mockOverviewUiStateLowLevelOff,
                onOverviewEvent = {},
            )
        },
        onNavigate = {},
        darkTheme = true
    )
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun OverviewScreenLowLevelOffLightPreview() {
    MainScaffold(
        isControllerLoaded = true,
        navigationRouteSource = ViewNavigationRoutes.overview,
        screenContent = {
            OverviewScreen(
                controllerProfile = mockControllerProfile,
                overviewUiState = mockOverviewUiStateLowLevelOff,
                onOverviewEvent = {},
            )
        },
        onNavigate = {},
        darkTheme = false
    )
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun OverviewScreenErrorDarkPreview() {
    MainScaffold(
        isControllerLoaded = true,
        navigationRouteSource = ViewNavigationRoutes.overview,
        screenContent = {
            OverviewScreen(
                controllerProfile = mockControllerProfile,
                overviewUiState = mockOverviewUiStateError,
                onOverviewEvent = {},
            )
        },
        onNavigate = {},
        darkTheme = true
    )
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun OverviewScreenErrorLightPreview() {
    MainScaffold(
        isControllerLoaded = true,
        navigationRouteSource = ViewNavigationRoutes.overview,
        screenContent = {
            OverviewScreen(
                controllerProfile = mockControllerProfile,
                overviewUiState = mockOverviewUiStateError,
                onOverviewEvent = {},
            )
        },
        onNavigate = {},
        darkTheme = false
    )
}
