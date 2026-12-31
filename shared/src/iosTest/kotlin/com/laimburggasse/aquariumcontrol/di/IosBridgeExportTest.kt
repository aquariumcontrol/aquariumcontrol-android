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

package com.laimburggasse.aquariumcontrol.di

import kotlin.test.Test
import kotlin.test.assertNotNull

/**
 * Verifies the iOS Kotlin/Native DI bridge factory (createIosComponent) resolves the complete
 * kotlin-inject object graph on iOS and exposes non-null SessionManager and all domain
 * repositories exported via the SharedAquariumControl framework.
 */
// [utest->SW_REQ__android__kmp_ios_bridge_export]
class IosBridgeExportTest {

    @Test
    fun createIosComponent_instantiates_all_exported_repositories_and_session_manager() {
        val component = createIosComponent()

        assertNotNull(component.sessionManager)
        assertNotNull(component.serverProfileRepository)
        assertNotNull(component.overviewRepository)
        assertNotNull(component.refillRepository)
        assertNotNull(component.refillHistoryRepository)
        assertNotNull(component.ballingProfilesRepository)
        assertNotNull(component.ballingHistoryRepository)
        assertNotNull(component.feedProfilesRepository)
        assertNotNull(component.feedScheduleRepository)
        assertNotNull(component.feedHistoryRepository)
        assertNotNull(component.heatingSetValsRepository)
        assertNotNull(component.heatingStatsRepository)
        assertNotNull(component.scheduleRepository)
        assertNotNull(component.timeDataRepository)
        assertNotNull(component.ventilationSetValsRepository)
    }
}
