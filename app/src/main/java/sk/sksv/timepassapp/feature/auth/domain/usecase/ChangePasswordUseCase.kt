package sk.sksv.timepassapp.feature.auth.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.auth.domain.repository.AuthRepository
import sk.sksv.timepassapp.feature.auth.domain.validation.AuthInputValidator
import javax.inject.Inject

/** Validates current/new password fields and updates the user's password after re-authentication. */
class ChangePasswordUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String,
    ): AppResult<Unit> {
        if (currentPassword.isEmpty()) {
            return AppResult.Error("Current password is required")
        }
        AuthInputValidator.validatePassword(newPassword)?.let { error ->
            return AppResult.Error(error)
        }
        if (newPassword != confirmPassword) {
            return AppResult.Error("New passwords do not match")
        }
        if (newPassword == currentPassword) {
            return AppResult.Error("New password must be different from your current password")
        }
        return authRepository.changePassword(
            currentPassword = currentPassword,
            newPassword = newPassword,
        )
    }
}
