package sk.sksv.timepassapp.feature.auth.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.GoogleSignInResult
import sk.sksv.timepassapp.feature.auth.domain.repository.AuthRepository
import javax.inject.Inject

/** Validates a Google ID token and signs into Firebase Auth. */
class SignInWithGoogleUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(idToken: String): AppResult<GoogleSignInResult> {
        if (idToken.isBlank()) {
            return AppResult.Error("Google sign-in did not return a valid token")
        }
        return authRepository.signInWithGoogle(idToken)
    }
}
