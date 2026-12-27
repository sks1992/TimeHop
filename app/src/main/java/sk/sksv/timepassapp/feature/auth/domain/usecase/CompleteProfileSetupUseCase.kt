package sk.sksv.timepassapp.feature.auth.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.auth.domain.repository.AuthRepository
import sk.sksv.timepassapp.feature.auth.domain.validation.AuthInputValidator
import javax.inject.Inject

/** Validates display name and unique lowercase username to complete a first-time Google sign-in. */
class CompleteProfileSetupUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(
        username: String,
        displayName: String,
    ): AppResult<User> {
        val normalizedDisplayName = AuthInputValidator.normalizeDisplayName(displayName)
        val normalizedUsername = AuthInputValidator.normalizeUsername(username)

        val validationError = AuthInputValidator.validateDisplayName(normalizedDisplayName)
            ?: AuthInputValidator.validateUsername(normalizedUsername)
        if (validationError != null) {
            return AppResult.Error(validationError)
        }

        when (val availability = authRepository.checkUsernameAvailability(normalizedUsername)) {
            is AppResult.Error -> return availability
            is AppResult.Success -> if (!availability.data) {
                return AppResult.Error("Username @$normalizedUsername is already taken")
            }
        }

        return authRepository.completeProfileSetup(
            username = normalizedUsername,
            displayName = normalizedDisplayName,
        )
    }
}
