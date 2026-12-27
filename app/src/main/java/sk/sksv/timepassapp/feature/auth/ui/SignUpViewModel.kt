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
import sk.sksv.timepassapp.feature.auth.domain.usecase.SignUpWithEmailUseCase
import sk.sksv.timepassapp.feature.auth.domain.validation.AuthInputValidator
import javax.inject.Inject

/** UI state for creating a new email/password account with a unique username. */
data class SignUpUiState(
    val displayName: String = "",
    val username: String = "",
    val email: String = "",
    val password: String = "",
    val displayNameError: String? = null,
    val usernameError: String? = null,
    val usernameHint: String? = null,
    val isUsernameAvailable: Boolean = false,
    val isCheckingUsername: Boolean = false,
    val emailError: String? = null,
    val passwordError: String? = null,
    val errorMessage: String? = null,
    val isSubmitting: Boolean = false,
)

@HiltViewModel
class SignUpViewModel @Inject constructor(
    checkUsernameAvailabilityUseCase: CheckUsernameAvailabilityUseCase,
    private val signUpWithEmailUseCase: SignUpWithEmailUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SignUpUiState())
    val uiState: StateFlow<SignUpUiState> = _uiState.asStateFlow()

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

    fun onDisplayNameChanged(value: String) {
        _uiState.update {
            it.copy(displayName = value, displayNameError = null, errorMessage = null)
        }
    }

    fun onUsernameChanged(value: String) {
        usernameChecker.onUsernameChanged(value)
    }

    fun onEmailChanged(value: String) {
        _uiState.update {
            it.copy(email = value, emailError = null, errorMessage = null)
        }
    }

    fun onPasswordChanged(value: String) {
        _uiState.update {
            it.copy(password = value, passwordError = null, errorMessage = null)
        }
    }

    fun onSubmit() {
        val current = _uiState.value
        if (current.isSubmitting) return

        val displayNameError = AuthInputValidator.validateDisplayName(current.displayName)
        val usernameError = AuthInputValidator.validateUsername(current.username)
        val emailError = AuthInputValidator.validateEmail(current.email)
        val passwordError = AuthInputValidator.validatePassword(current.password)

        if (displayNameError != null || usernameError != null || emailError != null || passwordError != null) {
            _uiState.update {
                it.copy(
                    displayNameError = displayNameError,
                    usernameError = usernameError,
                    emailError = emailError,
                    passwordError = passwordError,
                    errorMessage = null,
                )
            }
            return
        }

        usernameChecker.cancelPendingCheck()
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val result = signUpWithEmailUseCase(
                email = current.email,
                password = current.password,
                username = current.username,
                displayName = current.displayName,
            )
            when (result) {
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
