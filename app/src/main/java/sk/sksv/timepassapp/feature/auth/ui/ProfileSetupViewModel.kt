package sk.sksv.timepassapp.feature.auth.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.auth.domain.usecase.CheckUsernameAvailabilityUseCase
import sk.sksv.timepassapp.feature.auth.domain.usecase.CompleteProfileSetupUseCase
import sk.sksv.timepassapp.feature.auth.domain.validation.AuthInputValidator
import javax.inject.Inject

/** UI state for completing username and display name setup after a first-time Google sign-in. */
data class ProfileSetupUiState(
    val displayName: String = "",
    val username: String = "",
    val displayNameError: String? = null,
    val usernameError: String? = null,
    val usernameHint: String? = null,
    val isUsernameAvailable: Boolean = false,
    val isCheckingUsername: Boolean = false,
    val errorMessage: String? = null,
    val isSubmitting: Boolean = false,
)

@HiltViewModel
class ProfileSetupViewModel @Inject constructor(
    checkUsernameAvailabilityUseCase: CheckUsernameAvailabilityUseCase,
    private val completeProfileSetupUseCase: CompleteProfileSetupUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileSetupUiState())
    val uiState: StateFlow<ProfileSetupUiState> = _uiState.asStateFlow()

    private var prefilledOnce = false

    private val usernameChecker = UsernameAvailabilityChecker(
        scope = viewModelScope,
        checkUsernameAvailabilityUseCase = checkUsernameAvailabilityUseCase,
    ) { checkState ->
        _uiState.update {
            it.copy(
                username = checkState.username,
                usernameError = checkState.usernameError,
                usernameHint = checkState.usernameHint,
                isUsernameAvailable = checkState.isUsernameAvailable,
                isCheckingUsername = checkState.isCheckingUsername,
                errorMessage = null,
            )
        }
    }

    fun seedDisplayNameIfEmpty(suggestedDisplayName: String?) {
        if (prefilledOnce || suggestedDisplayName.isNullOrBlank()) return
        prefilledOnce = true
        _uiState.update { current ->
            if (current.displayName.isBlank()) {
                current.copy(displayName = suggestedDisplayName)
            } else {
                current
            }
        }
    }

    fun onDisplayNameChanged(value: String) {
        _uiState.update {
            it.copy(displayName = value, displayNameError = null, errorMessage = null)
        }
    }

    fun onUsernameChanged(value: String) {
        usernameChecker.onUsernameChanged(value)
    }

    fun onSubmit() {
        val current = _uiState.value
        if (current.isSubmitting) return

        val displayNameError = AuthInputValidator.validateDisplayName(current.displayName)
        val usernameError = AuthInputValidator.validateUsername(current.username)
        if (displayNameError != null || usernameError != null) {
            _uiState.update {
                it.copy(
                    displayNameError = displayNameError,
                    usernameError = usernameError,
                    errorMessage = null,
                )
            }
            return
        }

        usernameChecker.cancelPendingCheck()
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            when (
                val result = completeProfileSetupUseCase(
                    username = current.username,
                    displayName = current.displayName,
                )
            ) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(isSubmitting = false, errorMessage = result.message)
                    }
                }
            }
        }
    }
}
