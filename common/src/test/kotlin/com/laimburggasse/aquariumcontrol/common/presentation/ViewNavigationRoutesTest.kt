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

package com.laimburggasse.aquariumcontrol.common.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies the shared Android UI framework navigation route catalog (ViewNavigationRoutes):
 * static destination identifiers, argument placeholder templates, and parameterized route
 * builders for feed, balling, controller management, and overview screens.
 */
// [utest->SW_REQ__android__common_ui_framework]
class ViewNavigationRoutesTest {

    @Test
    fun parameterized_route_builders_format_expected_destinations() {
        assertEquals(
            "feedSchedule/3/true/1742000000000",
            ViewNavigationRoutes.feedSchedule(
                feedProfileId = 3,
                isNewScheduleEntry = true,
                millisSinceEpoch = 1_742_000_000_000L
            )
        )
        assertEquals("ballingEdit/2", ViewNavigationRoutes.ballingEdit(ballingProfileId = 2))
        assertEquals("feedEdit/7", ViewNavigationRoutes.feedEdit(feedProfileId = 7))
        assertEquals("controllerEdit/42", ViewNavigationRoutes.controllerEdit(controllerProfileId = 42L))
        assertEquals("controllerSelection/42", ViewNavigationRoutes.controllerSelection(controllerProfileId = 42L))
        assertEquals("overview/42", ViewNavigationRoutes.overview(controllerProfileId = 42L))
    }

    @Test
    fun route_templates_include_declared_argument_placeholders_and_unique_destinations() {
        assertTrue(ViewNavigationRoutes.feedEdit.contains("{${ViewNavigationRoutes.FEED_ARG_PROFILE_ID}}"))
        assertTrue(ViewNavigationRoutes.feedSchedule.contains("{${ViewNavigationRoutes.FEED_ARG_PROFILE_ID}}"))
        assertTrue(ViewNavigationRoutes.feedSchedule.contains("{${ViewNavigationRoutes.FEED_ARG_IS_NEW_SCHEDULE_ENTRY}}"))
        assertTrue(ViewNavigationRoutes.feedSchedule.contains("{${ViewNavigationRoutes.FEED_ARG_MILLIS_SINCE_EPOCH}}"))
        assertTrue(ViewNavigationRoutes.controllerSelection.contains("{${ViewNavigationRoutes.CONTROLLER_ARG_ID}}"))
        assertTrue(ViewNavigationRoutes.controllerEdit.contains("{${ViewNavigationRoutes.CONTROLLER_ARG_ID}}"))
        assertTrue(ViewNavigationRoutes.overview.contains("{${ViewNavigationRoutes.CONTROLLER_ARG_ID}}"))

        val staticRoutes = listOf(
            ViewNavigationRoutes.feed,
            ViewNavigationRoutes.feedHistory,
            ViewNavigationRoutes.feedAddProfile,
            ViewNavigationRoutes.balling,
            ViewNavigationRoutes.ballingHistory,
            ViewNavigationRoutes.refill,
            ViewNavigationRoutes.refillHistory,
            ViewNavigationRoutes.ventilation,
            ViewNavigationRoutes.heating,
            ViewNavigationRoutes.schedule,
            ViewNavigationRoutes.timeData,
            ViewNavigationRoutes.info,
            ViewNavigationRoutes.controllerAdd
        )
        assertEquals(staticRoutes.size, staticRoutes.toSet().size)
    }
}
