package com.aurikqq.planify

import androidx.activity.ComponentActivity
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.aurikqq.planify.ui.theme.PlanifyTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ToolbarNavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun planTabsReturnWhenNavigationReversesMidTransition() {
        val route = mutableStateOf(MAIN_SCREEN)
        compose.setContent {
            PlanifyTheme {
                val pager = rememberPagerState(pageCount = { 2 })
                val history = remember { SeekableTransitionState(false) }
                val controls = remember { SummaryControls() }
                RetainedScreens(route.value, vertical = false, onBack = {}, topBar = { sections ->
                    val toolbar = rememberToolbarTransition(route.value, false, history, sections, null)
                    AppTopBar(toolbar, "25_12_2026", pager, false, controls, {}, {})
                }) {}
            }
        }

        val daily = compose.onNodeWithText(compose.activity.getString(R.string.label_daily))
        val notes = compose.onNodeWithText(compose.activity.getString(R.string.label_notes))
        daily.assertIsDisplayed()
        notes.assertIsDisplayed()
        compose.mainClock.autoAdvance = false
        for (elapsed in 16L..304L step 16) {
            compose.runOnIdle { route.value = SUMMARY_SCREEN }
            compose.mainClock.advanceTimeBy(600L)
            repeat(3) {
                compose.runOnIdle { route.value = MAIN_SCREEN }
                compose.mainClock.advanceTimeBy(elapsed)
                compose.runOnIdle { route.value = SUMMARY_SCREEN }
                compose.mainClock.advanceTimeBy(elapsed)
            }
            compose.runOnIdle { route.value = MAIN_SCREEN }
            compose.mainClock.advanceTimeBy(800)
            daily.assertIsDisplayed()
            notes.assertIsDisplayed()
        }
    }
}
