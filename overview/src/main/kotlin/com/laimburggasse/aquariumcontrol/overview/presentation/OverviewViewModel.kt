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

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.laimburggasse.aquariumcontrol.common.data.remote.DataFetchResult
import com.laimburggasse.aquariumcontrol.overview.domain.model.OverviewData
import com.laimburggasse.aquariumcontrol.overview.domain.repository.OverviewRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import me.tatarka.inject.annotations.Inject

/**
 * ViewModel for the Overview screen.
 * Responsible for managing the UI state of the dashboard by observing the latest sensor and actuator data.
 *
 * Keeps the last successful [OverviewData] visible during periodic background polls to avoid
 * full-screen loading flicker, while exposing [OverviewUiState.Success.isRefreshing] for explicit
 * user-initiated pull-to-refresh gestures.
 *
 * @property overviewRepository The repository for fetching and refreshing overview data.
 */
// [impl->SW_REQ__android__ui_overview_dashboard]
class OverviewViewModel @Inject constructor(
    private val overviewRepository: OverviewRepository
) : ViewModel() {
    private var lastSuccessData: OverviewData? = null
    private var isManualRefresh: Boolean = false

    /** The reactive UI state for the overview dashboard, derived from the repository flow. */
    val overviewUiState: StateFlow<OverviewUiState> = overviewRepository.overviewData
        .map { result ->
            when (result) {
                is DataFetchResult.Error -> {
                    isManualRefresh = false
                    OverviewUiState.Error(errorMessage = result.errorMessage)
                }
                is DataFetchResult.Success -> {
                    lastSuccessData = result.data
                    isManualRefresh = false
                    OverviewUiState.Success(
                        overviewData = result.data,
                        isRefreshing = false,
                    )
                }
                DataFetchResult.Loading -> {
                    val previous = lastSuccessData
                    if (previous != null) {
                        OverviewUiState.Success(
                            overviewData = previous,
                            isRefreshing = isManualRefresh,
                        )
                    } else {
                        OverviewUiState.Loading
                    }
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = OverviewUiState.Loading
        )

    /**
     * Triggers a fetch of the latest overview data from the remote source.
     */
    fun loadData() {
        viewModelScope.launch {
            overviewRepository.fetchOverviewData()
        }
    }

    init {
        loadData()
    }

    /**
     * Central event handler for UI interactions on the overview screen.
     *
     * @param event The specific [OverviewUiEvent] to process (e.g., Refresh, PollRefresh).
     */
    fun onOverviewEvent(event: OverviewUiEvent) {
        when (event) {
            is OverviewUiEvent.Refresh -> {
                isManualRefresh = true
                loadData()
            }
            is OverviewUiEvent.PollRefresh -> {
                isManualRefresh = false
                loadData()
            }
        }
    }
}
