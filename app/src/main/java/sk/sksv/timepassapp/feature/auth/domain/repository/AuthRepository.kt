package sk.sksv.timepassapp.feature.auth.domain.repository

import kotlinx.coroutines.flow.Flow
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.AccountSecurityStatus
import sk.sksv.timepassapp.core.model.AuthSessionState
import sk.sksv.timepassapp.core.model.GoogleSignInResult
import sk.sksv.timepassapp.core.model.User

/** Contract for authentication, registration, and account security operations. */
interface AuthRepository {
    fun observeAuthSession(): Flow<AuthSessionState>
    suspend fun checkUsernameAvailability(username: String): AppResult<Boolean>
    suspend fun signUpWithEmail(
        email: String,
        password: String,
        username: String,
        displayName: String,
    ): AppResult<User>
    suspend fun signInWithEmail(email: String, password: String): AppResult<Unit>
    suspend fun signInWithGoogle(idToken: String): AppResult<GoogleSignInResult>
    suspend fun completeProfileSetup(
        username: String,
        displayName: String,
    ): AppResult<User>
    suspend fun getAccountSecurityStatus(refreshFromServer: Boolean = false): AppResult<AccountSecurityStatus>
    suspend fun sendEmailVerification(): AppResult<Unit>
    suspend fun changePassword(currentPassword: String, newPassword: String): AppResult<Unit>
    suspend fun deleteAccount(currentPassword: String?): AppResult<Unit>
    suspend fun signOut(): AppResult<Unit>
}
