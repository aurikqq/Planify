package com.aurikqq.planify

import androidx.activity.ComponentActivity
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import com.aurikqq.planify.components.CardPlacement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.aurikqq.planify.screens.MainScreen
import com.aurikqq.planify.viewmodels.PlansScreenViewModel
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.aurikqq.planify.screens.DaysListItem
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ScreenPerformanceTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun backRestoresPlansWithoutRecreatingThePage() {
        val route = mutableStateOf(MAIN_SCREEN)
        var instances = 0
        compose.setContent {
            RetainedScreens(route.value, false, { route.value = MAIN_SCREEN }) { page ->
                val id = remember { ++instances }
                Text("$page/$id")
            }
        }
        compose.onNodeWithText("$MAIN_SCREEN/1").assertIsDisplayed()
        listOf(ACTIVITIES_SCREEN, SUMMARY_SCREEN, SETTINGS_SCREEN).forEachIndexed { index, page ->
            compose.runOnIdle { route.value = page }
            compose.onNodeWithText("$page/${index + 2}").assertIsDisplayed()
            compose.onNodeWithText("$MAIN_SCREEN/1").assertDoesNotExist()
        }
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("$MAIN_SCREEN/1").assertIsDisplayed()
        compose.runOnIdle { assertEquals(4, instances) }
    }

    @Test fun preparedActivitiesStayHiddenAndReuseRowsWhenSelected() {
        val route = mutableStateOf(MAIN_SCREEN)
        var created = 0
        var rows = 0
        compose.setContent {
            RetainedScreens(route.value, false, {}, prepareActivities = true) { page ->
                if (page == ACTIVITIES_SCREEN) {
                    remember { ++created }
                    LazyColumn {
                        item {
                            remember { ++rows }
                            Text("First activity")
                        }
                    }
                } else Text(page)
            }
        }
        compose.onNodeWithText("First activity").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(1, created)
            assertEquals(1, rows)
            route.value = ACTIVITIES_SCREEN
        }
        compose.onNodeWithText("First activity").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(1, created)
            assertEquals(1, rows)
        }
    }

    @Test fun preparedSettingsStayHiddenAndReuseRowsWhenSelected() {
        val route = mutableStateOf(MAIN_SCREEN)
        val prepare = mutableStateOf(true)
        var rows = 0
        compose.setContent {
            RetainedScreens(route.value, false, {}, prepareSettings = prepare.value) { page ->
                if (page == SETTINGS_SCREEN) {
                    LazyColumn {
                        item {
                            remember { ++rows }
                            Text("First setting")
                        }
                    }
                } else Text(page)
            }
        }
        compose.onNodeWithText("First setting").assertDoesNotExist()
        compose.runOnIdle { prepare.value = false }
        compose.onNodeWithText("First setting").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(1, rows)
            route.value = SETTINGS_SCREEN
        }
        compose.onNodeWithText("First setting").assertIsDisplayed()
        compose.runOnIdle { assertEquals(1, rows) }
    }

    @Test fun historyHidesTabsAndRestoresSelectedPage() {
        val activity = compose.activity
        val notes = activity.getString(R.string.label_notes)
        val history = mutableStateOf(false)
        val model = PlansScreenViewModel((activity.application as PlanifyApp).repository)
        compose.waitUntil(5000) { model.uiState.value.loaded }
        lateinit var pager: androidx.compose.foundation.pager.PagerState
        compose.setContent {
            pager = rememberPagerState(initialPage = 1) { 2 }
            val historyState = remember { SeekableTransitionState(false) }
            val transition = rememberScreenTransition(history.value, backEnabled = true, state = historyState) {
                history.value = false
            }
            val scope = rememberCoroutineScope()
            val controls = remember { SummaryControls() }
            val uiState = model.uiState.value.copy(isUpdatePopupShown = true)
            RetainedScreens(MAIN_SCREEN, false, {}, topBar = { sections ->
                val toolbar = rememberToolbarTransition(
                    MAIN_SCREEN, history.value, historyState, sections, null
                )
                AppTopBar(toolbar, uiState.selectedPickerDate, pager, false, controls, {}) {
                    history.value = !history.value
                }
            }) {
                MainScreen(activity, model, uiState, scope, pager, history.value, transition, { null }, { null })
            }
        }
        val notesTab = compose.onNode(hasText(notes) and hasAnyAncestor(hasClickAction()), useUnmergedTree = true)
        notesTab.assertIsDisplayed()
        compose.runOnIdle { history.value = true }
        notesTab.assertDoesNotExist()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        notesTab.assertIsDisplayed()
        compose.runOnIdle { assertEquals(1, pager.settledPage) }
    }

    @Test fun drawerDeleteActionIsAvailableOnlyInEditMode() {
        val editing = mutableStateOf(false)
        var removals = 0
        val label = compose.activity.getString(R.string.a11y_delete)
        compose.setContent {
            DaysListItem(true, "Tomorrow", isDaysListEditing = editing.value,
                onRemove = { removals++ }, onClick = {})
        }
        compose.onNodeWithContentDescription(label).assertDoesNotExist()
        compose.runOnIdle { editing.value = true }
        compose.onNodeWithContentDescription(label).assertIsDisplayed().performClick()
        compose.runOnIdle {
            assertEquals(1, removals)
            editing.value = false
        }
        compose.onNodeWithContentDescription(label).assertDoesNotExist()
    }

    @Test fun restoredNotesUseFullHeightOnFirstFrame() {
        compose.mainClock.autoAdvance = false
        try {
            compose.setContent {
                val pager = rememberPagerState(initialPage = 1) { 2 }
                Box(Modifier.size(240.dp).then(noteViewport(pager, 1)).testTag("notes"))
            }
            compose.onNodeWithTag("notes").assertHeightIsEqualTo(240.dp)
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    // Keep the observer and the scrolling row in independent restart scopes.
    @Composable
    private fun PlacementNeighbor(placement: CardPlacement, updates: MutableList<Boolean>) {
        val moves = placement.spec != null
        SideEffect { updates.add(moves) }
    }

    @Composable
    private fun ScrollingRow(
        placement: CardPlacement,
        row: MutableTransitionState<Boolean>,
        visible: androidx.compose.runtime.State<Boolean>
    ) {
        if (visible.value) placement.Track(row)
    }

    @Test fun idleHistoryRowsDoNotInvalidateNeighborPlacement() {
        val placement = CardPlacement()
        val row = MutableTransitionState(false)
        val visible = mutableStateOf(false)
        val updates = mutableListOf<Boolean>()

        compose.setContent {
            PlacementNeighbor(placement, updates)
            ScrollingRow(placement, row, visible)
        }
        compose.runOnIdle { visible.value = true }
        compose.runOnIdle { visible.value = false }
        compose.runOnIdle { visible.value = true }
        compose.runOnIdle {
            assertEquals(listOf(true), updates)
            row.targetState = true
        }
        compose.runOnIdle {
            assertEquals(listOf(true, false), updates)
            visible.value = false
        }
        compose.runOnIdle { assertEquals(listOf(true, false, true), updates) }
    }

    @Test fun longCardPreservesSourceLineNumbersAcrossBlankLines() {
        val lines = CardLines((0..999).joinToString("\n\n") { "- Task $it" })
        val sections = CardSections(3, mapOf(1 to lines.extra))
        assertEquals(126, sections.start(2))
        assertEquals(1, sections.index(125))
        assertEquals(2, sections.index(126))
        var toggled = -1
        compose.setContent {
            LazyColumn {
                items(sections.size) { slot ->
                    if (sections.index(slot) == 1) {
                        CardSection(slot == 1, slot == 125) {
                            lines.Rows(slot - 1, "-") { toggled = it }
                        }
                    } else Text("other")
                }
            }
        }
        compose.onNodeWithText("Task 997").assertDoesNotExist()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(125)
        compose.onNodeWithText("Task 997").performClick()
        compose.runOnIdle { assertEquals(1994, toggled) }
    }
}
