package com.aurikqq.planify.viewmodels

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.aurikqq.planify.AccountReviewChanged
import com.aurikqq.planify.AccountSignInReview
import com.aurikqq.planify.R
import com.aurikqq.planify.Repository
import com.aurikqq.planify.SignInRecords
import com.aurikqq.planify.SignOutRecords
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.aurikqq.planify.screens.SettingsScreenUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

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

internal data class SignInReviewState(
    val loading: Boolean = false,
    val email: String? = null,
    val review: AccountSignInReview? = null,
    val failed: Boolean = false
)

open class SettingsScreenViewModel(private val repo: Repository, initialDarkTheme: Boolean = false) : ViewModel() {
    private val _uiState = MutableStateFlow(
        SettingsScreenUiState(
            isDarkThemeOn = initialDarkTheme,
            seasonalEffectsEnabled = repo.getSeasonalEffectsEnabled()
        )
    )
    val uiState: StateFlow<SettingsScreenUiState> = _uiState.asStateFlow()

    val syncConflicts = repo.syncConflicts
    private val _signInReview = MutableStateFlow(SignInReviewState())
    internal val signInReview = _signInReview.asStateFlow()
    private val _signingOut = MutableStateFlow(false)
    internal val signingOut = _signingOut.asStateFlow()

    fun resolveCloudConflicts(useLocal: Boolean) {
        val owner = repo.accountChanged.value
        viewModelScope.launch { repo.resolveCloudConflicts(useLocal, owner) }
    }

    private val guestCleanup = viewModelScope.launch(Dispatchers.IO) {
        repo.clearGuestSession()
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
                    seasonalEffectsEnabled = repo.getSeasonalEffectsEnabled(),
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

    fun setSeasonalEffectsEnabled(enabled: Boolean) {
        repo.setSeasonalEffectsEnabled(enabled)
        _uiState.update { it.copy(seasonalEffectsEnabled = enabled) }
    }

    fun authenticate(idToken: String) {
        if (_signInReview.value.loading || _signInReview.value.email != null || _uiState.value.isSignedIn) return
        _signInReview.value = SignInReviewState(loading = true)
        viewModelScope.launch {
            guestCleanup.join()
            startAuthentication(idToken)
        }
    }

    private fun startAuthentication(idToken: String) {
        val auth = FirebaseAuth.getInstance()
        auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).addOnCompleteListener { task ->
            val email = if (task.isSuccessful) task.result.user?.email else null
            if (email.isNullOrBlank()) {
                Log.w("Sign In", "Firebase sign in failed", task.exception)
                auth.signOut()
                _signInReview.value = SignInReviewState()
                repo.sendToast(R.string.toast_sign_in_failed, android.widget.Toast.LENGTH_SHORT)
            } else {
                loadSignInReview(email)
            }
        }
    }

    private fun loadSignInReview(email: String) {
        _signInReview.value = SignInReviewState(loading = true, email = email)
        viewModelScope.launch {
            try {
                val review = withTimeoutOrNull(20_000) {
                    withContext(Dispatchers.IO) {
                        // A cached account with expired auth stays on disk while reviewing guest data.
                        if (repo.getEmail().isNotBlank()) repo.setUserEmail("")
                        repo.prepareSignIn(email)
                    }
                }
                _signInReview.value = SignInReviewState(email = email, review = review, failed = review == null)
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                Log.w("Sign In", "Could not read account data for review", error)
                _signInReview.value = SignInReviewState(email = email, failed = true)
            }
        }
    }

    internal fun retrySignInReview() {
        val state = _signInReview.value
        if (!state.loading) state.email?.let(::loadSignInReview)
    }

    internal fun cancelSignInReview() {
        if (_signInReview.value.loading) return
        if (repo.getEmail().isBlank()) FirebaseAuth.getInstance().signOut()
        _signInReview.value = SignInReviewState()
    }

    internal fun completeSignIn(choice: SignInRecords) {
        val state = _signInReview.value
        val review = state.review ?: return
        if (state.loading) return
        _signInReview.value = state.copy(loading = true)
        viewModelScope.launch {
            try {
                repo.finishSignIn(review, choice)
                refreshAccountSettings()
                _signInReview.value = SignInReviewState()
                repo.sendToast(R.string.toast_sign_in_success, android.widget.Toast.LENGTH_SHORT)
            } catch (_: AccountReviewChanged) {
                repo.sendToast(R.string.account_records_changed, android.widget.Toast.LENGTH_LONG)
                loadSignInReview(review.email)
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                Log.w("Sign In", "Could not save chosen account data", error)
                _signInReview.value = state
                repo.sendToast(R.string.account_records_save_failed, android.widget.Toast.LENGTH_LONG)
            }
        }
    }

    internal fun logOut(choice: SignOutRecords, onComplete: () -> Unit) {
        if (_signingOut.value) return
        _signingOut.value = true
        viewModelScope.launch {
            try {
                repo.finishSignOut(choice)
                refreshAccountSettings()
                onComplete()
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                Log.w("Sign Out", "Could not save chosen guest data", error)
                repo.sendToast(R.string.account_records_save_failed, android.widget.Toast.LENGTH_LONG)
            } finally {
                _signingOut.value = false
            }
        }
    }

    private fun refreshAccountSettings() {
        _uiState.update {
            it.copy(
                isSignedIn = repo.getIsSignedIn(),
                email = repo.getEmail(),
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