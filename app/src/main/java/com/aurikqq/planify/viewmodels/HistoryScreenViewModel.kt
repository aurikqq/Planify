package com.aurikqq.planify.viewmodels

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.aurikqq.planify.Repository
import com.aurikqq.planify.screens.HistoryScreenUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Suppress("UNCHECKED_CAST")
class HistoryScreenViewModelFactory(
    private val repo: Repository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(HistoryScreenViewModel::class.java)) {
            return HistoryScreenViewModel(repo) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}

class HistoryScreenViewModel(private val repo: Repository) : ViewModel() {
    private val _uiState = MutableStateFlow(HistoryScreenUiState())
    val uiState: StateFlow<HistoryScreenUiState> = _uiState.asStateFlow()


    init {
        observeRepositoryChanges()
    }

    private fun observeRepositoryChanges() {
        viewModelScope.launch {
            repo.historyUpdatedFlow.collect {
                val owner = repo.accountChanged.value
                val sorted = withContext(Dispatchers.IO) {
                    val format = DateTimeFormatter.ofPattern("dd_MM_uuuu", Locale.ROOT)
                    repo.getPlansList().map { row ->
                        val date = runCatching { LocalDate.parse(row.second.substringBefore('#'), format) }
                            .getOrDefault(LocalDate.MIN)
                        date to row
                    }.sortedByDescending { it.first }.map { it.second }.toMutableList()
                }
                if (owner != repo.accountChanged.value) return@collect
                _uiState.value = HistoryScreenUiState(
                    loaded = true,
                    plansPrefix = repo.getPlansPrefix(),
                    isSignedIn = repo.getIsSignedIn(),
                    email = owner,
                    plansList = sorted
                )
            }
        }
    }

    fun removeFromHistory(date: String, plans: String? = null) {
        val owner = _uiState.value.email
        if (owner != repo.accountChanged.value) return
        viewModelScope.launch { repo.removeFromHistory(date, plans, owner) }
    }

    fun toggleHistoryPlanCompletion(formattedDate: String, index: Int) {
        val owner = _uiState.value.email
        if (owner != repo.accountChanged.value) return
        viewModelScope.launch { repo.toggleHistoryLine(formattedDate, index, owner) }
    }

    fun isOnline() : Boolean {
        return repo.isOnline()
    }
}