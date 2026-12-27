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

package com.laimburggasse.aquariumcontrol.balling.data

import app.cash.turbine.test
import com.laimburggasse.aquariumcontrol.balling.data.repository.BallingProfilesRepositoryImpl
import com.laimburggasse.aquariumcontrol.balling.domain.model.BallingProfile
import com.laimburggasse.aquariumcontrol.balling.domain.repository.BallingProfilesRepository
import com.laimburggasse.aquariumcontrol.balling.testing.BallingMockData
import com.laimburggasse.aquariumcontrol.balling.testing.MockBallingProfileApiServiceImpl
import com.laimburggasse.aquariumcontrol.common.data.remote.DataFetchResult
import com.laimburggasse.aquariumcontrol.common.di.IoDispatcher
import com.laimburggasse.aquariumcontrol.common.domain.SessionManager
import com.laimburggasse.aquariumcontrol.common.testing.ControllerMockData.mockControllerProfileList
import com.laimburggasse.aquariumcontrol.common.testing.MockSessionManagerImpl
import com.laimburggasse.aquariumcontrol.common.util.Logger
import io.mockk.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Verifies BallingProfilesRepositoryImpl coroutine flow emissions (Loading to Success when a
 * controller is selected), optimistic dosing-volume updates with subsequent refresh, manual
 * Balling profile execution dispatch, and Error emission on API update or execution failure.
 */
// [utest->SW_REQ__android__kmp_balling_repository]
@OptIn(ExperimentalCoroutinesApi::class)
class BallingProfilesRepositoryImplTest {

    private lateinit var repository: BallingProfilesRepositoryImpl
    private val testDispatcher = StandardTestDispatcher()
    private val testScope = TestScope(testDispatcher)
    private val mockBallingProfileApiService = MockBallingProfileApiServiceImpl(
        BallingMockData.mockBallingProfiles
    )
    private val mockSessionManagerImpl = MockSessionManagerImpl(
        controllerProfiles = mockControllerProfileList
    )

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        repository = BallingProfilesRepositoryImpl(
            logger = mockk(relaxed = true),
            sessionManager = mockSessionManagerImpl,
            apiService = mockBallingProfileApiService,
            repositoryScope = testScope,
            ioDispatcher = IoDispatcher(testDispatcher)
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    @Test
    fun `ballingProfiles emits Loading then Success when controller is selected`() = runTest {

        repository.ballingProfiles.test {
            // Initial state from stateIn
            assertEquals(DataFetchResult.Loading, awaitItem())

            // Act: Select a controller
            mockSessionManagerImpl.selectControllerById(0)

            testDispatcher.scheduler.advanceUntilIdle()

            // Assert
            val result = awaitItem()

            assertTrue(result is DataFetchResult.Success)
            assertEquals(BallingMockData.mockBallingProfiles, (result as DataFetchResult.Success).data)

            // Ensure no further emissions (like a second refresh or an error) occur
            expectNoEvents()
        }
    }

    @Test
    fun `updateBallingProfile performs optimistic update then refreshes`() = runTest {
        mockSessionManagerImpl.selectControllerById(0)
        val updatedVolume = 2.0
        val updatedBallingProfile = BallingMockData.mockBallingProfiles[0].copy(volume = updatedVolume)
        repository.ballingProfiles.test {
            assertTrue(awaitItem() is DataFetchResult.Loading)
            assertTrue(awaitItem() is DataFetchResult.Success)

            // Act
            mockBallingProfileApiService.updateMockBallingProfile(updatedBallingProfile)
            repository.updateBallingProfile(updatedBallingProfile)

            // Skip until we see a Success with the updated volume
            var foundOptimistic = false
            for (i in 0..10) {
                val item = awaitItem()
                if (item is DataFetchResult.Success && item.data.first().volume == updatedVolume) {
                    foundOptimistic = true
                    break
                }
            }
            assertTrue("Optimistic update failed", foundOptimistic)

            testDispatcher.scheduler.advanceUntilIdle()

            // Skip until we see the final refreshed Success (might be the same)
            // Actually just check if it's still Success
            assertTrue(awaitItem() is DataFetchResult.Loading)
            val finalResult = awaitItem()
            assertTrue(finalResult is DataFetchResult.Success)
            assertEquals(updatedVolume, (finalResult as DataFetchResult.Success).data.first().volume, 0.0)

            expectNoEvents()
        }
    }

    @Test
    fun `updateBallingProfile failure emits Error result`() = runTest {
        mockSessionManagerImpl.selectControllerById(0)

        repository.ballingProfiles.test {
            assertTrue(awaitItem() is DataFetchResult.Loading)
            assertTrue(awaitItem() is DataFetchResult.Success)

            // Act: induce error
            mockBallingProfileApiService.updateMockBallingProfile(null)
            repository.updateBallingProfile(BallingMockData.mockBallingProfiles[0])

            testDispatcher.scheduler.advanceUntilIdle()

            // Skip until we see an Error
            var foundError = false
            for (i in 0..20) {
                val item = awaitItem()
                if (item is DataFetchResult.Error) {
                    foundError = true
                    break
                }
            }
            assertTrue("Expected DataFetchResult.Error but never received one", foundError)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `executeBallingProfile calls API endpoint with pumpId and keeps Success state`() = runTest {
        mockSessionManagerImpl.selectControllerById(0)
        val pumpId = BallingMockData.mockBallingProfiles[0].pumpId

        repository.ballingProfiles.test {
            assertTrue(awaitItem() is DataFetchResult.Loading)
            assertTrue(awaitItem() is DataFetchResult.Success)

            repository.executeBallingProfile(pumpId)
            testDispatcher.scheduler.advanceUntilIdle()

            assertTrue(
                "Expected execute_balling_profile URL with pumpId=$pumpId, got ${mockBallingProfileApiService.lastExecutedUrl}",
                mockBallingProfileApiService.lastExecutedUrl?.endsWith("execute_balling_profile&pumpId=$pumpId") == true
            )
            expectNoEvents()
        }
    }

    @Test
    fun `executeBallingProfile failure emits Error result`() = runTest {
        mockSessionManagerImpl.selectControllerById(0)

        repository.ballingProfiles.test {
            assertTrue(awaitItem() is DataFetchResult.Loading)
            assertTrue(awaitItem() is DataFetchResult.Success)

            mockBallingProfileApiService.executeSucceeds = false
            repository.executeBallingProfile(BallingMockData.mockBallingProfiles[0].pumpId)
            testDispatcher.scheduler.advanceUntilIdle()

            var foundError = false
            for (i in 0..10) {
                val item = awaitItem()
                if (item is DataFetchResult.Error) {
                    foundError = true
                    break
                }
            }
            assertTrue("Expected DataFetchResult.Error on execute failure", foundError)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
