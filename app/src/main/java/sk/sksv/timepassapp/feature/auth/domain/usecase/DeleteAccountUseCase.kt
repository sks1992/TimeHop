package sk.sksv.timepassapp.feature.auth.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.auth.domain.repository.AuthRepository
import javax.inject.Inject

/** Validates confirmation input and deletes the current user's account and reservation metadata. */
class DeleteAccountUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(
        currentPassword: String? = null,
        requiresPassword: Boolean = true,
        confirmationText: String = REQUIRED_CONFIRMATION_WORD,
    ): AppResult<Unit> {
        if (requiresPassword) {
            if (currentPassword.isNullOrBlank()) {
                return AppResult.Error("Enter your current password to delete your account")
            }
            return authRepository.deleteAccount(currentPassword = currentPassword)
        }
        if (confirmationText.trim().uppercase() != REQUIRED_CONFIRMATION_WORD) {
            return AppResult.Error("Type $REQUIRED_CONFIRMATION_WORD to confirm account deletion")
        }
        return authRepository.deleteAccount(currentPassword = null)
    }

    companion object {
        const val REQUIRED_CONFIRMATION_WORD = "DELETE"
    }
}
