package sk.sksv.timepassapp.feature.auth.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.auth.domain.repository.AuthRepository
import sk.sksv.timepassapp.feature.auth.domain.validation.AuthInputValidator
import javax.inject.Inject

/** Validates inputs, reserves a unique lowercase username, and creates an email/password account. */
class SignUpWithEmailUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(
        email: String,
        password: String,
        username: String,
        displayName: String,
    ): AppResult<User> {
        val normalizedDisplayName = AuthInputValidator.normalizeDisplayName(displayName)
        val normalizedUsername = AuthInputValidator.normalizeUsername(username)
        val normalizedEmail = AuthInputValidator.normalizeEmail(email)

        val validationError = AuthInputValidator.validateDisplayName(normalizedDisplayName)
            ?: AuthInputValidator.validateUsername(normalizedUsername)
            ?: AuthInputValidator.validateEmail(normalizedEmail)
            ?: AuthInputValidator.validatePassword(password)
        if (validationError != null) {
            return AppResult.Error(validationError)
        }

        when (val availability = authRepository.checkUsernameAvailability(normalizedUsername)) {
            is AppResult.Error -> return availability
            is AppResult.Success -> if (!availability.data) {
                return AppResult.Error("Username @$normalizedUsername is already taken")
            }
        }

        return authRepository.signUpWithEmail(
            email = normalizedEmail,
            password = password,
            username = normalizedUsername,
            displayName = normalizedDisplayName,
        )
    }
}
