package com.aurikqq.planify

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.aurikqq.planify.screens.DaysList
import com.aurikqq.planify.screens.PlansScreenUiState
import com.aurikqq.planify.ui.theme.PlanifyTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DayRemovalConfirmationTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun deletingDayRequiresConfirmation() {
        val day = "" to "26_12_2026"
        val removals = mutableListOf<Pair<String, String>>()
        compose.setContent {
            PlanifyTheme {
                DaysList(
                    uiState = PlansScreenUiState(
                        currentDate = "25_12_2026",
                        days = listOf(day),
                        isDaysListEditing = true
                    ),
                    modifier = Modifier.fillMaxSize(),
                    onRemoveDay = { removals.add(it) },
                    onDateSelected = {}
                )
            }
        }

        val deleteLabel = compose.activity.getString(R.string.a11y_delete)
        val deleteDay = compose.onNodeWithContentDescription(deleteLabel)
        val dialogTitle = compose.onNodeWithText(compose.activity.getString(R.string.day_delete_title))
        deleteDay.performClick()
        dialogTitle.assertIsDisplayed()
        compose.runOnIdle { assertEquals(emptyList<Pair<String, String>>(), removals) }

        compose.onNodeWithText(compose.activity.getString(R.string.button_cancel)).performClick()
        dialogTitle.assertDoesNotExist()
        compose.runOnIdle { assertEquals(emptyList<Pair<String, String>>(), removals) }

        deleteDay.performClick()
        compose.onNodeWithText(deleteLabel).performClick()
        dialogTitle.assertDoesNotExist()
        compose.runOnIdle { assertEquals(listOf(day), removals) }
    }
}
