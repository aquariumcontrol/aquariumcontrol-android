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

package com.laimburggasse.aquariumcontrol

 import android.app.Application
 import com.laimburggasse.aquariumcontrol.di.AppComponent
 import com.laimburggasse.aquariumcontrol.di.create
 import com.laimburggasse.aquariumcontrol.overview.domain.repository.OverviewRepository
 import kotlinx.coroutines.CoroutineScope
 import kotlinx.coroutines.delay
 import kotlinx.coroutines.isActive
 import kotlinx.coroutines.launch
 import kotlin.time.Duration.Companion.minutes

/**
 * Custom [Application] class for the AquariumControl app.
 * Responsible for initializing the dependency injection component and starting global background tasks.
 */
class AquariumControlApplication : Application() {

     
    /**
     * The root dependency injection component for the application.
     */
     lateinit var appComponent: AppComponent

     
    /**
     * A [CoroutineScope] tied to the application lifecycle.
     */
     private val applicationScope: CoroutineScope by lazy { appComponent.provideApplicationScope() }

     
    /**
     * The repository responsible for fetching and providing overview data.
     */
     private val overviewRepository: OverviewRepository by lazy { appComponent.overviewRepository }

     
    /**
     * Called when the application is starting, before any activity, service, or receiver objects (excluding content providers) have been created.
     * Initializes the [appComponent] and starts the overview synchronization task.
     */
     override fun onCreate() {
         super.onCreate()
         appComponent = AppComponent::class.create(this)
         startOverviewSyncTask()
     }

     
    /**
     * Starts a background task that periodically fetches overview data from the controller.
     * The task runs as long as the application is active.
     * This retrieves the timestamp of the server which is then used for certain API calls.
     */
     private fun startOverviewSyncTask() {
         applicationScope.launch {
             while (isActive) {
                 try {
                     overviewRepository.fetchOverviewData()
                 } catch (_: Exception) {
                     // Log error if necessary
                 }
                 delay(5.minutes)
             }
         }
     }
 }