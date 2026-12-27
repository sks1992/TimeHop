package sk.sksv.timepassapp.feature.auth.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.auth.domain.repository.AuthRepository
import sk.sksv.timepassapp.feature.auth.domain.validation.AuthInputValidator
import javax.inject.Inject

/** Validates email and password and signs an existing user into TimeHop. */
class SignInWithEmailUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(email: String, password: String): AppResult<Unit> {
        val normalizedEmail = AuthInputValidator.normalizeEmail(email)
        val validationError = AuthInputValidator.validateEmail(normalizedEmail)
            ?: if (password.isEmpty()) "Password is required" else null
        if (validationError != null) {
            return AppResult.Error(validationError)
        }
        return authRepository.signInWithEmail(normalizedEmail, password)
    }
}
