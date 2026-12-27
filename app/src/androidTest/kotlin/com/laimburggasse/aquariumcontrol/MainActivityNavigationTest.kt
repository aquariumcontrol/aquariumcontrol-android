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

package com.laimburggasse.aquariumcontrol

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.laimburggasse.aquariumcontrol.common.R as CommonR
import com.laimburggasse.aquariumcontrol.controller.R as ControllerR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented Compose UI tests verifying MainActivity's Jetpack Navigation shell: launching on
 * the ControllerSelection start destination, navigating through the shared MainScaffold dropdown
 * menu between ControllerSelection and Info screens, and opening the ControllerAdd route from
 * the floating action button.
 */
// [itest->SW_REQ__android__app_navigation_shell]
@RunWith(AndroidJUnit4::class)
class MainActivityNavigationTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun app_launches_on_controller_selection_and_exposes_main_dropdown_menu() {
        val activity = composeTestRule.activity
        val listHeadline = activity.getString(ControllerR.string.list_of_controllers)
        val moreOptions = activity.getString(CommonR.string.more_options)
        val infoLabel = activity.getString(CommonR.string.info)

        composeTestRule.onNodeWithText(listHeadline).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(moreOptions).performClick()
        composeTestRule.onNodeWithText(infoLabel).assertIsDisplayed().assertIsEnabled()
    }

    @Test
    fun navigates_via_main_dropdown_between_controller_selection_and_info() {
        val activity = composeTestRule.activity
        val listHeadline = activity.getString(ControllerR.string.list_of_controllers)
        val moreOptions = activity.getString(CommonR.string.more_options)
        val infoLabel = activity.getString(CommonR.string.info)
        val selectControllerLabel = activity.getString(CommonR.string.select_controller)

        // Navigate from start destination (ControllerSelection) to Info via MainScaffold dropdown
        composeTestRule.onNodeWithContentDescription(moreOptions).performClick()
        composeTestRule.onNodeWithText(infoLabel).performClick()

        // On InfoScreen, Select Controller becomes enabled in the dropdown menu
        composeTestRule.onNodeWithContentDescription(moreOptions).performClick()
        composeTestRule.onNodeWithText(selectControllerLabel).assertIsEnabled().performClick()

        // Verify navigation returned to ControllerSelection
        composeTestRule.onNodeWithText(listHeadline).assertIsDisplayed()
    }

    @Test
    fun navigates_to_controller_add_screen_from_selection_fab() {
        val activity = composeTestRule.activity
        val createNewProfileDesc = activity.getString(ControllerR.string.create_new_profile)
        val addProfileHeadline = activity.getString(ControllerR.string.add_profile)

        composeTestRule.onNodeWithContentDescription(createNewProfileDesc).performClick()
        composeTestRule.onNodeWithText(addProfileHeadline).assertIsDisplayed()
    }
}
