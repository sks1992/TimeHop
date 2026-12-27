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
import sk.sksv.timepassapp.feature.auth.domain.usecase.SignInWithEmailUseCase
import sk.sksv.timepassapp.feature.auth.domain.usecase.SignInWithGoogleUseCase
import sk.sksv.timepassapp.feature.auth.domain.validation.AuthInputValidator
import javax.inject.Inject

/** UI state for the email/password and Google login screen. */
data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val emailError: String? = null,
    val passwordError: String? = null,
    val errorMessage: String? = null,
    val isSubmitting: Boolean = false,
    val isGoogleSubmitting: Boolean = false,
) {
    val isBusy: Boolean get() = isSubmitting || isGoogleSubmitting
}

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val signInWithEmailUseCase: SignInWithEmailUseCase,
    private val signInWithGoogleUseCase: SignInWithGoogleUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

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
        if (current.isBusy) return

        val emailError = AuthInputValidator.validateEmail(current.email)
        val passwordError = if (current.password.isEmpty()) "Password is required" else null
        if (emailError != null || passwordError != null) {
            _uiState.update {
                it.copy(
                    emailError = emailError,
                    passwordError = passwordError,
                    errorMessage = null,
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            when (val result = signInWithEmailUseCase(current.email, current.password)) {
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

    fun onGoogleSignInStarted() {
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(isGoogleSubmitting = true, errorMessage = null) }
    }

    fun onGoogleSignInCancelled() {
        _uiState.update { it.copy(isGoogleSubmitting = false) }
    }

    fun onGoogleSignInFailed(message: String) {
        _uiState.update {
            it.copy(isGoogleSubmitting = false, errorMessage = message)
        }
    }

    fun onGoogleIdTokenReceived(idToken: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isGoogleSubmitting = true, errorMessage = null) }
            when (val result = signInWithGoogleUseCase(idToken)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isGoogleSubmitting = false) }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(isGoogleSubmitting = false, errorMessage = result.message)
                    }
                }
            }
        }
    }
}
