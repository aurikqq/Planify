package com.aurikqq.planify

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.aurikqq.planify.screens.AccountComparisonContent
import com.aurikqq.planify.ui.theme.PlanifyTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AccountComparisonNavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun backFromNewDataReturnsToOldData() {
        val oldData = compose.activity.getString(R.string.account_old)
        val newData = compose.activity.getString(R.string.account_new)
        compose.setContent {
            PlanifyTheme {
                AccountComparisonContent(AccountRecords(), AccountRecords(), onExit = {})
            }
        }

        compose.onNodeWithText(oldData).assertIsDisplayed()
        compose.onNodeWithContentDescription(newData).performClick()
        compose.onNodeWithText(newData).assertIsDisplayed()

        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText(oldData).assertIsDisplayed()
        compose.onNodeWithText(newData).assertDoesNotExist()
    }
}
