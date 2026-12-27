package sk.sksv.timepassapp.feature.auth.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.auth.domain.repository.AuthRepository
import sk.sksv.timepassapp.feature.auth.domain.validation.AuthInputValidator
import javax.inject.Inject

/** Validates and checks whether a lowercase username is available for registration. */
class CheckUsernameAvailabilityUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(rawUsername: String): AppResult<Boolean> {
        val normalized = AuthInputValidator.normalizeUsername(rawUsername)
        val validationError = AuthInputValidator.validateUsername(normalized)
        if (validationError != null) {
            return AppResult.Error(validationError)
        }
        return authRepository.checkUsernameAvailability(normalized)
    }
}
