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

package com.laimburggasse.aquariumcontrol.feed.presentation.entry

import com.laimburggasse.aquariumcontrol.feed.presentation.schedule.FeedScheduleEntryUiEvent

import com.laimburggasse.aquariumcontrol.common.data.remote.DataFetchResult
import com.laimburggasse.aquariumcontrol.common.di.IoDispatcher
import com.laimburggasse.aquariumcontrol.common.domain.SessionManager
import com.laimburggasse.aquariumcontrol.common.testing.ControllerMockData.mockControllerProfileList
import com.laimburggasse.aquariumcontrol.common.testing.MockSessionManagerImpl
import com.laimburggasse.aquariumcontrol.common.util.Logger
import com.laimburggasse.aquariumcontrol.feed.data.repository.FeedProfilesRepositoryImpl
import com.laimburggasse.aquariumcontrol.feed.data.repository.FeedScheduleRepositoryImpl
import com.laimburggasse.aquariumcontrol.feed.domain.model.FeedProfile
import com.laimburggasse.aquariumcontrol.feed.domain.model.FeedScheduleEntry
import com.laimburggasse.aquariumcontrol.feed.domain.repository.FeedProfilesRepository
import com.laimburggasse.aquariumcontrol.feed.domain.repository.FeedScheduleRepository
import com.laimburggasse.aquariumcontrol.feed.testing.*
import com.laimburggasse.aquariumcontrol.feed.testing.FeedMockData.mockFeedProfile
import com.laimburggasse.aquariumcontrol.feed.testing.FeedMockData.mockFeedProfiles
import io.mockk.*
import java.util.Calendar








import app.cash.turbine.test
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import com.google.firebase.crashlytics.FirebaseCrashlytics

/**
 * Verifies FeedScheduleViewModel schedule parameter binding, Loading/Success/Empty UI state
 * transitions, adding vs. updating vs. deleting schedule entries via repository, and resolving feed
 * profile IDs by name.
 */
// [utest->SW_REQ__android__ui_feed_manager]
@OptIn(ExperimentalCoroutinesApi::class)
class FeedScheduleViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var scheduleRepository: FeedScheduleRepository
    private lateinit var profilesRepository: FeedProfilesRepository
    private lateinit var viewModel: FeedScheduleViewModel

    private val scheduleFlow = MutableStateFlow<DataFetchResult<List<FeedScheduleEntry>>>(DataFetchResult.Loading)

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)

        scheduleRepository = mockk(relaxed = true)
        profilesRepository = mockk(relaxed = true)

        // Mock the schedule flow from repository
        every { scheduleRepository.scheduleFlow } returns scheduleFlow

        coEvery { profilesRepository.findProfileById(5) } returns mockFeedProfile

        viewModel = FeedScheduleViewModel(
            scheduleRepository,
            profilesRepository
        )
        viewModel.setScheduleParams(profileId = 5, isNewEntry = true, millis = 123456L)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `setScheduleParams correctly sets state`() = runTest {
        // Wait for setScheduleParams and loadDataForProfile(5) to finish
        testDispatcher.scheduler.advanceUntilIdle()

        // Assert values
        assertEquals(true, viewModel.isNewScheduleEntry.value)
        assertEquals(123456L, viewModel.millisSinceEpoch.value)
        assertEquals(mockFeedProfile, viewModel.feedProfile.value)
    }

    @Test
    fun `UI state transitions from Loading to Success when repository emits data`() = runTest {
        viewModel.feedScheduleSelectionUiState.test {
            // Initial state
            assertEquals(FeedScheduleSelectionUiState.Loading, awaitItem())

            // Act: Emit data
            val mockEntries = listOf(mockk<FeedScheduleEntry>())
            scheduleFlow.value = DataFetchResult.Success(mockEntries)

            val state = awaitItem()
            assertTrue(state is FeedScheduleSelectionUiState.Success)
            assertEquals(mockEntries, (state as FeedScheduleSelectionUiState.Success).feedScheduleEntries)
        }
    }

    @Test
    fun `UI state transitions to Empty when repository emits empty list`() = runTest {
        viewModel.feedScheduleSelectionUiState.test {
            awaitItem() // Skip loading

            // Act: Emit empty
            scheduleFlow.value = DataFetchResult.Success(emptyList())

            assertEquals(FeedScheduleSelectionUiState.Empty, awaitItem())
        }
    }

    @Test
    fun `DeleteFeedScheduleEntry event calls repository`() = runTest {
        val entry = mockk<FeedScheduleEntry>()

        // Act
        viewModel.onFeedScheduleUiEvent(FeedScheduleUiEvent.DeleteFeedScheduleEntry(entry))
        testDispatcher.scheduler.advanceUntilIdle()

        // Assert
        coVerify(exactly = 1) { scheduleRepository.deleteFeedScheduleEntry(entry) }
    }

    @Test
    fun `UpdateFeedScheduleEntry event with isNewEntry true calls addFeedScheduleEntry`() = runTest {
        val calendar = Calendar.getInstance()
        val event = FeedScheduleEntryUiEvent.UpdateFeedScheduleEntry(
            feedProfile = mockFeedProfile,
            feedScheduleEntry = mockk { every { isDaily } returns true },
            selectedCalendar = calendar,
            millisSinceEpoch = 0L,
            isNewEntry = true
        )

        // Act
        viewModel.onFeedScheduleEntryUiEvent(event)
        testDispatcher.scheduler.advanceUntilIdle()

        // Assert
        coVerify(exactly = 1) {
            scheduleRepository.addFeedScheduleEntry(
                mockFeedProfile.profileID,
                mockFeedProfile.profileName,
                true,
                calendar.timeInMillis
            )
        }
    }

    @Test
    fun `UpdateFeedScheduleEntry event with isNewEntry false calls updateFeedScheduleEntry`() = runTest {
        val calendar = Calendar.getInstance()
        val event = FeedScheduleEntryUiEvent.UpdateFeedScheduleEntry(
            feedProfile = mockFeedProfile,
            feedScheduleEntry = mockk { every { isDaily } returns false },
            selectedCalendar = calendar,
            millisSinceEpoch = 999L,
            isNewEntry = false
        )

        // Act
        viewModel.onFeedScheduleEntryUiEvent(event)
        testDispatcher.scheduler.advanceUntilIdle()

        // Assert
        coVerify(exactly = 1) {
            scheduleRepository.updateFeedScheduleEntry(
                mockFeedProfile.profileID,
                mockFeedProfile.profileName,
                false,
                calendar.timeInMillis,
                999L
            )
        }
    }

    @Test
    fun `GetFeedProfileIdByName returns correct ID from profiles repository`() {
        // Arrange
        val name = "Afternoon"
        every { profilesRepository.findProfileByName(name) } returns mockFeedProfile

        // Act
        val result = viewModel.onFeedScheduleUiEvent(
            FeedScheduleUiEvent.GetFeedProfileIdByName(name)
        )

        // Assert
        assertEquals(mockFeedProfile.profileID, result)
    }
}