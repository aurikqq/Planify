package com.aurikqq.planify.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.aurikqq.planify.Repository
import com.aurikqq.planify.screens.SettingsScreenUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Suppress("UNCHECKED_CAST")
class SettingsScreenViewModelFactory(
    private val repo: Repository,
    private val initialDarkTheme: Boolean = false
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SettingsScreenViewModel::class.java)) {
            return SettingsScreenViewModel(repo, initialDarkTheme) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}

open class SettingsScreenViewModel(private val repo: Repository, initialDarkTheme: Boolean = false) : ViewModel() {
    private val _uiState = MutableStateFlow(SettingsScreenUiState(isDarkThemeOn = initialDarkTheme))
    val uiState: StateFlow<SettingsScreenUiState> = _uiState.asStateFlow()

    val syncConflicts = repo.syncConflicts

    fun resolveCloudConflicts(useLocal: Boolean) {
        val owner = repo.accountChanged.value
        viewModelScope.launch { repo.resolveCloudConflicts(useLocal, owner) }
    }

    init {
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            val initial = withContext(Dispatchers.IO) {
                SettingsScreenUiState(
                    plansNotificationsEnabled = repo.getPlansNotificationsEnabled(),
                    plansNotificationsCooldown = repo.getPlansNotificationsCooldown(),
                    resetNotificationsEnabled = repo.getResetNotificationsEnabled(),
                    isDarkThemeOn = repo.getIsInDarkTheme(),
                    isSignedIn = repo.getIsSignedIn(),
                    email = repo.getEmail(),
                    plansPrefix = repo.getPlansPrefix(),
                    isPrefixHintShown = repo.getIsPrefixHintShown(),
                    isNotesButtonAtEnd = repo.getNotesButtonPlacement()
                )
            }
            _uiState.value = initial
        }
    }

    fun setPlansNotificationsEnabled(value: Boolean) {
        repo.plansNotificationsEnabled(value)
        _uiState.update {
            it.copy (
                plansNotificationsEnabled = value
            )
        }
    }
    fun setResetNotificationsEnabled(value: Boolean) {
        repo.resetNotificationsEnabled(value)
        _uiState.update {
            it.copy (
                resetNotificationsEnabled = value
            )
        }
    }
    fun setPlansNotificationCooldown(value: Float) {
        repo.notificationsCooldown(value)
        _uiState.update {
            it.copy (
                plansNotificationsCooldown = value
            )
        }
    }
    fun setIsInDarkTheme(value: Boolean) {
        repo.setIsInDarkTheme(value)
        _uiState.update {
            it.copy (
                isDarkThemeOn = value
            )
        }
    }

    fun logIn(email: String) {
        repo.setUserEmail(email)

        _uiState.update {
            it.copy(
                isSignedIn = true,
                email = email,
                plansPrefix = repo.getPlansPrefix(),
                isPrefixHintShown = repo.getIsPrefixHintShown()
            )
        }
    }

    fun logOut() {
        com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
        repo.setUserEmail("")

        _uiState.update {
            it.copy(
                isSignedIn = false,
                email = "",
                plansPrefix = repo.getPlansPrefix(),
                isPrefixHintShown = repo.getIsPrefixHintShown()
            )
        }
    }

    fun setPlansPrefix(prefix: String) {
        val oldPrefix = repo.getPlansPrefix()
        val owner = repo.accountChanged.value
        viewModelScope.launch {
            repo.updatePrefixInAllPlans(oldPrefix, prefix, owner)
            if (owner != repo.accountChanged.value) return@launch

            _uiState.update {
                it.copy(
                    plansPrefix = prefix
                )
            }
        }
    }

    fun hidePrefixHint() {
        repo.setIsPrefixHintShown(false)
        _uiState.update {
            it.copy(
                isPrefixHintShown = false
            )
        }
    }

    fun setNotesButtonPlacement(atEnd: Boolean) {
        repo.setNotesButtonPlacement(atEnd)
        _uiState.update {
            it.copy(
                isNotesButtonAtEnd = atEnd
            )
        }
    }

    fun getPlansPrefix(): String {
        return repo.getPlansPrefix()
    }
}