package com.aurikqq.planify.viewmodels

import android.util.Log
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.aurikqq.planify.ActivityDefinition
import com.aurikqq.planify.togglePlanLine
import com.aurikqq.planify.replaceActivityInput
import com.aurikqq.planify.R
import com.aurikqq.planify.Repository
import com.aurikqq.planify.screens.PlansScreenUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Suppress("UNCHECKED_CAST")
class PlansScreenViewModelFactory(
    private val repo: Repository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(PlansScreenViewModel::class.java)) {
            return PlansScreenViewModel(repo) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
class PlansScreenViewModel(private val repo: Repository) : ViewModel() {
    private val _uiState = MutableStateFlow(PlansScreenUiState())
    val uiState = _uiState.asStateFlow()
    // Text edits are consumed by the daily editor only.
    val navigationState = uiState.map { it.copy(tempPlanInput = "") }.distinctUntilChanged()

    // Only the main thread publishes and reads this snapshot. An empty list is
    // valid, so distinguish it from an account or revision that is still loading.
    private var activitySnapshot: ActivitySnapshot? = null
    private data class ActivitySnapshot(val owner: String, val revision: Int, val items: List<ActivityDefinition>)

    internal fun cachedActivities(owner: String, revision: Int): List<ActivityDefinition>? =
        activitySnapshot?.takeIf { it.owner == owner && it.revision == revision }?.items

    private val dateFormat = DateTimeFormatter.ofPattern("dd_MM_uuuu", Locale.ROOT)
    private val maintenance = kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED)
    private val dayRemoval = kotlinx.coroutines.sync.Mutex()
    private val selectionHistory = DaySelectionHistory()
    private val savingDrafts = mutableSetOf<Pair<String, String>>()

    init {
        loadInitialData()
        observeRepositoryChanges()
        viewModelScope.launch {
            for (request in maintenance) {
                val owner = repo.accountChanged.value
                val revision = repo.activitiesUpdatedFlow.value
                repo.addUpcomingActivities()
                val activities = withContext(Dispatchers.IO) { repo.getActivities() }
                if (owner == repo.accountChanged.value && revision == repo.activitiesUpdatedFlow.value) {
                    activitySnapshot = ActivitySnapshot(owner, revision, activities)
                }
                val days = repo.pruneDayList(LocalDate.now())
                if (owner != repo.accountChanged.value || revision != repo.activitiesUpdatedFlow.value) continue
                _uiState.update {
                    val date = it.selectedPickerDate
                    it.copy(activities = activities, days = days,
                        plansForSelectedDate = repo.getPlansForDate(date), havePlans = repo.havePlansForDate(date))
                }
            }
        }
        viewModelScope.launch {
            repo.daysUpdatedFlow.collect {
                if (!_uiState.value.loaded) return@collect
                val owner = repo.accountChanged.value
                val days = repo.pruneDayList(LocalDate.now())
                if (owner != repo.accountChanged.value) return@collect
                _uiState.update { state -> state.copy(days = days) }
            }
        }
        viewModelScope.launch {
            var lastAccount = repo.accountChanged.value
            repo.accountChanged.collect { account ->
                if (account != lastAccount) {
                    lastAccount = account
                    activitySnapshot = null
                    selectionHistory.clear()
                    val today = LocalDate.now().format(dateFormat)
                    _uiState.update { it.copy(
                        selectedPickerDate = today, currentDate = today,
                        plansForSelectedDate = repo.getPlansForDate(today), havePlans = repo.havePlansForDate(today),
                        tempPlanInput = repo.getTempPlans(today), isPlanEditing = repo.isEditingPlans(today),
                        activities = emptyList(), days = emptyList(), isDaysListEditing = false,
                        plansPrefix = repo.getPlansPrefix(),
                        isSignedIn = repo.getIsSignedIn(), email = account
                    ) }
                }
            }
        }
    }

    private fun observeRepositoryChanges() {
        viewModelScope.launch {
            repo.plansUpdatedFlow.collect {
                if (!_uiState.value.loaded) return@collect
                val newPrefix = repo.getPlansPrefix()
                val newPlans = repo.getPlansForDate(_uiState.value.selectedPickerDate)

                _uiState.update {
                    it.copy(
                        plansPrefix = newPrefix,
                        plansForSelectedDate = newPlans,
                        havePlans = repo.havePlansForDate(it.selectedPickerDate),
                        isSignedIn = repo.getIsSignedIn(),
                        email = repo.getEmail()
                    )
                }
            }
        }
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            val today = LocalDate.now().format(dateFormat)
            val initial = withContext(Dispatchers.IO) {
                PlansScreenUiState(
                    loaded = true,
                    currentDate = today,
                    selectedPickerDate = today,
                    plansForSelectedDate = repo.getPlansForDate(today),
                    havePlans = repo.havePlansForDate(today),
                    tempPlanInput = repo.getTempPlans(today),
                    isPlanEditing = repo.isEditingPlans(today),
                    isFirstLaunch = repo.getIsFirstLaunch(),
                    isUpdatePopupShown = repo.getIsUpdatePopupShown(),
                    plansNotificationsEnabled = repo.getPlansNotificationsEnabled(),
                    resetNotificationsEnabled = repo.getResetNotificationsEnabled(),
                    plansPrefix = repo.getPlansPrefix(),
                    isSignedIn = repo.getIsSignedIn(),
                    email = repo.getEmail()
                )
            }
            _uiState.value = initial
        }
    }

    fun refreshCurrentDay() {
        val current = LocalDate.now().format(dateFormat)
        val previous = _uiState.value.currentDate
        if (previous.isEmpty() || current == previous) return
        _uiState.update { state ->
            val selected = if (state.selectedPickerDate == previous && !state.isPlanEditing &&
                state.tempPlanInput.isBlank()) current else state.selectedPickerDate
            state.copy(currentDate = current, selectedPickerDate = selected,
                plansForSelectedDate = repo.getPlansForDate(selected), havePlans = repo.havePlansForDate(selected),
                tempPlanInput = repo.getTempPlans(selected), isPlanEditing = repo.isEditingPlans(selected))
        }
        refreshActivities()
    }

    fun updateAccount() {
        _uiState.update {
            it.copy (
                isSignedIn = repo.getIsSignedIn(),
                email = repo.getEmail()
            )
        }
    }

    fun selectDate(date: String) {
        val state = _uiState.value
        if (date.isBlank() || date == state.selectedPickerDate || state.email != repo.accountChanged.value) return
        selectionHistory.onSelection(state.selectedPickerDate, date)
        showSelectedDay(date)
    }

    private fun showSelectedDay(date: String) {
        _uiState.update {
            it.copy(
                selectedPickerDate = date,
                plansForSelectedDate = repo.getPlansForDate(date),
                havePlans = repo.havePlansForDate(date),
                isPlanEditing = repo.isEditingPlans(date),
                tempPlanInput = repo.getTempPlans(date)
            )
        }
    }

    fun refreshActivities() {
        // Finish the active generation, keeping at most one newer request.
        maintenance.trySend(Unit)
    }

    fun insertActivitySuggestion(title: String) {
        onTempPlanInputChange(replaceActivityInput(_uiState.value.tempPlanInput, _uiState.value.plansPrefix, title))
    }

    fun onTempPlanInputChange(new: String) {
        val state = _uiState.value
        if (state.email != repo.accountChanged.value) return
        repo.setTempPlans(state.selectedPickerDate, new, state.isPlanEditing, state.email)

        _uiState.update { it.copy(tempPlanInput = new) }
    }

    fun saveNewPlans() = saveDraft(R.string.toast_set_plans, append = true)

    fun addPlans() = saveDraft(R.string.toast_added_plans, append = true)

    private fun saveDraft(message: Int, append: Boolean) {
        val state = _uiState.value
        val date = state.selectedPickerDate
        val owner = state.email
        if (owner != repo.accountChanged.value) return
        val key = owner to date
        val draft = state.tempPlanInput
        if (draft.isBlank() || date.isBlank() || !savingDrafts.add(key)) return
        viewModelScope.launch {
            try {
                val updated = repo.mutatePlans(date, owner, draft) { current ->
                    if (append && current.isNotBlank()) "$current\n$draft" else draft
                } ?: return@launch
                if (owner != repo.accountChanged.value) return@launch
                _uiState.update {
                    if (it.selectedPickerDate != date) it
                    else it.copy(plansForSelectedDate = updated, havePlans = updated.isNotBlank(),
                        tempPlanInput = repo.getTempPlans(date), isPlanEditing = repo.isEditingPlans(date))
                }
                repo.sendToast(message, Toast.LENGTH_SHORT)
            } finally {
                savingDrafts.remove(key)
            }
        }
    }

    fun startEditingPlans() {
        val plans = _uiState.value.plansForSelectedDate
        repo.setTempPlans(_uiState.value.selectedPickerDate, plans, true, _uiState.value.email)

        _uiState.update {
            it.copy(
                isPlanEditing = true,
                tempPlanInput = plans
            )
        }
    }

    fun endEditingPlans() = saveDraft(R.string.toast_edited_plans, append = false)

    fun showDatePicker() {
        _uiState.update {
            it.copy(
                isDatePickerShown = true
            )
        }
    }

    fun hideDatePicker() {
        _uiState.update {
            it.copy(
                isDatePickerShown = false
            )
        }
    }

    fun showPermissionDialog() {
        _uiState.update {
            it.copy(
                isPermissionDialogShown = true
            )
        }
    }

    fun hidePermissionDialog() {
        _uiState.update {
            it.copy(
                isPermissionDialogShown = false
            )
        }
    }

    fun getDateFromPicker(date: String) {
        val parsed = runCatching { LocalDate.parse(date, dateFormat) }.getOrNull() ?: return
        val owner = repo.accountChanged.value
        viewModelScope.launch {
            repo.addDateFromPicker(date, owner)
            repo.addActivitiesForDate(parsed, owner)
        }
    }

    fun setIsDaysListEditing(value: Boolean) {
        _uiState.update {
            it.copy(
                isDaysListEditing = value
            )
        }
    }

    fun removeDay(day: Pair<String, String>, removePlansForCurrentDate: Boolean = true) {
        val owner = _uiState.value.email
        if (owner != repo.accountChanged.value) return
        viewModelScope.launch {
            dayRemoval.withLock {
                val remaining = repo.removeSelectedDay(day.second, removePlansForCurrentDate, owner) ?: return@withLock
                if (owner != repo.accountChanged.value) return@withLock
                val state = _uiState.value
                selectionHistory.onRemoval(day.second, state.selectedPickerDate, state.currentDate,
                    remaining.mapTo(mutableSetOf()) { it.second })?.let(::showSelectedDay)
                if (remaining.isEmpty()) setIsDaysListEditing(false)
            }
        }
    }

    fun tempPlans(plans: String) {
        repo.setTempPlans(_uiState.value.selectedPickerDate, plans, _uiState.value.isPlanEditing, _uiState.value.email)
        _uiState.update {
            it.copy(
                tempPlanInput = plans
            )
        }
    }

    fun updatePopupShown(value: Boolean) {
        repo.setIsUpdatePopupShown(value)

        _uiState.update {
            it.copy(
                isUpdatePopupShown = value
            )
        }
    }

    fun toggleSummaryPlanCompletion(date: String, index: Int, displayedPlans: String) {
        toggleLine(date, index, displayedPlans)
    }

    fun togglePlanCompletion(index: Int) {
        toggleLine(_uiState.value.selectedPickerDate, index, "")
    }

    private fun toggleLine(date: String, index: Int, fallback: String) {
        val owner = _uiState.value.email
        if (owner != repo.accountChanged.value) return
        viewModelScope.launch {
            repo.mutatePlans(date, owner) { current ->
                val lines = current.ifBlank { fallback }.lines().toMutableList()
                val line = lines.getOrNull(index) ?: return@mutatePlans current
                val modified = togglePlanLine(line, repo.getPlansPrefix())
                if (modified == line) return@mutatePlans current
                lines[index] = modified
                lines.joinToString("\n")
            }
        }
    }

    fun isOnline() : Boolean {
        return repo.isOnline()
    }
}

internal class DaySelectionHistory {
    private val previous = linkedSetOf<String>()

    fun onSelection(from: String, to: String) {
        previous.remove(to)
        if (from.isNotEmpty()) {
            previous.remove(from)
            previous.add(from)
        }
    }

    fun onRemoval(removed: String, selected: String, today: String, remaining: Set<String>): String? {
        previous.retainAll(remaining + today)
        if (removed != selected) return null
        return previous.lastOrNull()?.also { previous.remove(it) } ?: today
    }

    fun clear() = previous.clear()
}
