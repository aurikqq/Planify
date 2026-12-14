package com.aurikqq.planify

import androidx.activity.ComponentActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.aurikqq.planify.screens.DailyPlansScreen
import com.aurikqq.planify.screens.PlansScreenUiState
import com.aurikqq.planify.viewmodels.PlansScreenViewModel
import com.aurikqq.planify.viewmodels.SettingsScreenViewModel
import org.junit.Rule
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import com.aurikqq.planify.viewmodels.Note
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4

import org.junit.Test
import org.junit.runner.RunWith

import org.junit.Assert.*

/**
 * Instrumented test, which will execute on an Android device.
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
@RunWith(AndroidJUnit4::class)
class ExampleInstrumentedTest {
    @Test
    fun migrationAndAccountSwitchKeepPlansAndDraftsSeparate() = runBlocking {
        val context = isolatedContext()
        val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
        val today = LocalDate.now().format(DateTimeFormatter.ofPattern("dd_MM_uuuu", Locale.ROOT))
        val tomorrow = LocalDate.now().plusDays(1).format(DateTimeFormatter.ofPattern("dd_MM_uuuu", Locale.ROOT))
        val first = "first@example.invalid"
        val second = "second@example.invalid"
        preferences.edit().putString(USER_EMAIL, first)
            .putString("${KEY_PLANS}_$today", "-- Original")
            .putString(KEY_DAILY_PLANS_HISTORY, Json.encodeToString(listOf("-- Original" to today))).commit()

        val repo = Repository(preferences, context)
        assertEquals("-- Original", repo.getPlansForDate(today))
        assertEquals(listOf("-- Original" to today), repo.getPlansList())
        repo.setTempPlans(today, "Today's draft", true)
        repo.setTempPlans(tomorrow, "Tomorrow's draft", false)

        repo.setUserEmail(second)
        assertFalse(repo.havePlansForDate(today))
        assertTrue(repo.getPlansList().isEmpty())
        assertEquals("", repo.getTempPlans(today))
        assertNull(repo.mutatePlans(today, first) { "-- Late write from first account" })

        repo.setUserEmail(first)
        assertEquals("-- Original", repo.getPlansForDate(today))
        assertEquals("Today's draft", repo.getTempPlans(today))
        assertEquals("Tomorrow's draft", repo.getTempPlans(tomorrow))
        assertTrue(repo.isEditingPlans(today))
        assertFalse(repo.isEditingPlans(tomorrow))
    }

    @Test
    fun parallelWritesAndRemovalByIdKeepTheLatestLocalData() = runBlocking {
        val context = isolatedContext()
        val repo = Repository(context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE), context)
        val today = LocalDate.now().format(DateTimeFormatter.ofPattern("dd_MM_uuuu", Locale.ROOT))
        repo.savePlansForDate(today, "-- First\n-- Second")
        (0..1).map { index ->
            async {
                repo.mutatePlans(today, "") { plans ->
                    val lines = plans.lines().toMutableList()
                    lines[index] = togglePlanLine(lines[index], "--")
                    lines.joinToString("\n")
                }
            }
        }.awaitAll()
        assertEquals("--* First\n--* Second", repo.getPlansForDate(today))
        assertEquals("--* First\n--* Second", repo.getPlansList().single().first)

        val note = Note("id", "Original", "-- Item")
        repo.saveNote(note.copy(title = "Changed"))
        repo.removeNote(note)
        assertTrue(repo.getNotesList().isEmpty())
    }

    @Test
    fun trackedActivitiesRenameWithoutChangingUnrelatedPlans() = runBlocking {
        val context = isolatedContext()
        val repo = Repository(context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE), context)
        val today = LocalDate.now()
        val tomorrow = today.plusDays(1)
        val format = DateTimeFormatter.ofPattern("dd_MM_uuuu", Locale.ROOT)
        repo.savePlansForDate(today.format(format), "-- Run")
        val schedule = ActivityDefinition("routine", "Run", listOf(tomorrow.dayOfWeek.value),
            emptyList(), tomorrow.toString())
        repo.saveActivities(listOf(schedule), "")
        repo.addActivitiesForDate(tomorrow)
        assertEquals("-- Run", repo.getPlansForDate(tomorrow.format(format)))
        repo.updateActivity(schedule, schedule.copy(title = "Jog"), false, "")
        assertEquals("-- Jog", repo.getPlansForDate(tomorrow.format(format)))
        assertEquals("-- Run", repo.getPlansForDate(today.format(format)))
    }

    @Test
    fun savingACapturedDraftLeavesNewerInputIntact() = runBlocking {
        val context = isolatedContext()
        val repo = Repository(context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE), context)
        val date = LocalDate.now().format(DateTimeFormatter.ofPattern("dd_MM_uuuu", Locale.ROOT))
        repo.setTempPlans(date, "newer draft", false)
        repo.mutatePlans(date, "", draft = "captured") { "captured" }
        assertEquals("captured", repo.getPlansForDate(date))
        assertEquals("newer draft", repo.getTempPlans(date))
        repo.mutatePlans(date, "", draft = "newer draft") { "$it\nnewer draft" }
        assertEquals("", repo.getTempPlans(date))
    }

    @Test
    fun savedDarkThemeIsInTheFirstSettingsState() {
        val context = isolatedContext()
        val repo = Repository(context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE), context)
        repo.setIsInDarkTheme(true)
        val startupTheme = repo.getIsInDarkTheme()
        assertTrue(SettingsScreenViewModel(repo, startupTheme).uiState.value.isDarkThemeOn)
    }

    @Test
    fun useAppContext() {
        // Context of the app under test.
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(BuildConfig.APPLICATION_ID, appContext.packageName)
    }
}

private fun isolatedContext(): Context {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    val area = "test_${UUID.randomUUID()}_"
    return object : ContextWrapper(context) {
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
            baseContext.getSharedPreferences(area + name, mode)
    }
}


@RunWith(AndroidJUnit4::class)
class PlanStartupInstrumentedTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun loadingDoesNotShowAnEmptyDayAndSavedPlansAppear() {
        val context = isolatedContext()
        val repo = Repository(context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE), context)
        val format = DateTimeFormatter.ofPattern("dd_MM_uuuu", Locale.ROOT)
        val today = LocalDate.now().format(format)
        val tomorrow = LocalDate.now().plusDays(1).format(format)
        runBlocking {
            repo.savePlansForDate(today, "-- Fixture for today")
            repo.savePlansForDate(tomorrow, "-- Fixture for tomorrow")
            repo.setTempPlans(tomorrow, "Unsubmitted tomorrow input", false)
        }

        val model = PlansScreenViewModel(repo)
        val showLoadedState = mutableStateOf(false)
        compose.setContent {
            val loaded by model.uiState.collectAsState()
            DailyPlansScreen(context, if (showLoadedState.value) loaded else PlansScreenUiState(), model)
        }
        compose.onNodeWithText(context.getString(R.string.label_set_plans)).assertDoesNotExist()
        compose.onNodeWithText("Fixture for today").assertDoesNotExist()
        compose.runOnIdle { showLoadedState.value = true }
        compose.waitUntil(5000) { compose.onAllNodesWithText("Fixture for today").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Fixture for today").assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.label_set_plans)).assertDoesNotExist()
        compose.runOnIdle { model.selectDate(tomorrow) }
        compose.onNodeWithText("Fixture for tomorrow").assertIsDisplayed()
        compose.onNodeWithText("Unsubmitted tomorrow input").assertIsDisplayed()
        compose.onNodeWithText("Fixture for today").assertDoesNotExist()
    }
}
