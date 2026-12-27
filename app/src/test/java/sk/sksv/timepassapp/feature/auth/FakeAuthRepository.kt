package sk.sksv.timepassapp.feature.auth

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.AccountSecurityStatus
import sk.sksv.timepassapp.core.model.AuthSessionState
import sk.sksv.timepassapp.core.model.GoogleSignInResult
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.auth.domain.repository.AuthRepository

class FakeAuthRepository(
    initialSession: AuthSessionState = AuthSessionState.Unauthenticated,
) : AuthRepository {

    private val sessionFlow = MutableStateFlow(initialSession)
    val takenUsernames = mutableSetOf<String>()
    var checkUsernameError: String? = null
    var signUpError: String? = null
    var signInError: String? = null
    var googleSignInError: String? = null
    var googleNeedsProfileSetup: Boolean = false
    var completeProfileSetupError: String? = null
    var signOutError: String? = null
    var securityStatus: AccountSecurityStatus = AccountSecurityStatus(
        email = "user@example.com",
        isEmailVerified = false,
        hasPasswordProvider = true,
        providerIds = listOf("password"),
    )
    var refreshedSecurityStatus: AccountSecurityStatus? = null
    var securityStatusError: String? = null
    var sendVerificationError: String? = null
    var changePasswordError: String? = null
    var deleteAccountError: String? = null
    var sendVerificationCalls = 0
    var lastChangedPasswordArgs: Pair<String, String>? = null
    var lastDeleteAccountPassword: String? = null
    var deleteAccountCalls = 0
    var lastSignUpArgs: SignUpArgs? = null
    var lastGoogleIdToken: String? = null
    var lastProfileSetupArgs: Pair<String, String>? = null
    var signInCalls = 0

    data class SignUpArgs(
        val email: String,
        val password: String,
        val username: String,
        val displayName: String,
    )

    override fun observeAuthSession(): Flow<AuthSessionState> = sessionFlow.asStateFlow()

    fun setSession(state: AuthSessionState) {
        sessionFlow.value = state
    }

    override suspend fun checkUsernameAvailability(username: String): AppResult<Boolean> {
        checkUsernameError?.let { return AppResult.Error(it) }
        return AppResult.Success(username !in takenUsernames)
    }

    override suspend fun signUpWithEmail(
        email: String,
        password: String,
        username: String,
        displayName: String,
    ): AppResult<User> {
        lastSignUpArgs = SignUpArgs(email, password, username, displayName)
        signUpError?.let { return AppResult.Error(it) }
        takenUsernames += username
        val user = User(
            uid = "uid-$username",
            email = email,
            username = username,
            displayName = displayName,
        )
        sessionFlow.value = AuthSessionState.Authenticated(uid = user.uid, email = user.email)
        return AppResult.Success(user)
    }

    override suspend fun signInWithEmail(email: String, password: String): AppResult<Unit> {
        signInCalls++
        signInError?.let { return AppResult.Error(it) }
        sessionFlow.value = AuthSessionState.Authenticated(uid = "uid-login", email = email)
        return AppResult.Success(Unit)
    }

    override suspend fun signInWithGoogle(idToken: String): AppResult<GoogleSignInResult> {
        lastGoogleIdToken = idToken
        googleSignInError?.let { return AppResult.Error(it) }
        val uid = "uid-google"
        sessionFlow.value = if (googleNeedsProfileSetup) {
            AuthSessionState.NeedsProfileSetup(
                uid = uid,
                email = "google@example.com",
                suggestedDisplayName = "Google User",
            )
        } else {
            AuthSessionState.Authenticated(uid = uid, email = "google@example.com")
        }
        return AppResult.Success(
            GoogleSignInResult(uid = uid, needsProfileSetup = googleNeedsProfileSetup),
        )
    }

    override suspend fun completeProfileSetup(
        username: String,
        displayName: String,
    ): AppResult<User> {
        lastProfileSetupArgs = username to displayName
        completeProfileSetupError?.let { return AppResult.Error(it) }
        takenUsernames += username
        val user = User(
            uid = "uid-google",
            email = "google@example.com",
            username = username,
            displayName = displayName,
        )
        sessionFlow.value = AuthSessionState.Authenticated(uid = user.uid, email = user.email)
        return AppResult.Success(user)
    }

    override suspend fun getAccountSecurityStatus(
        refreshFromServer: Boolean,
    ): AppResult<AccountSecurityStatus> {
        securityStatusError?.let { return AppResult.Error(it) }
        val resolved = if (refreshFromServer && refreshedSecurityStatus != null) {
            securityStatus = refreshedSecurityStatus!!
            securityStatus
        } else {
            securityStatus
        }
        return AppResult.Success(resolved)
    }

    override suspend fun sendEmailVerification(): AppResult<Unit> {
        sendVerificationCalls++
        sendVerificationError?.let { return AppResult.Error(it) }
        if (securityStatus.isEmailVerified) {
            return AppResult.Error("Your email is already verified")
        }
        return AppResult.Success(Unit)
    }

    override suspend fun changePassword(
        currentPassword: String,
        newPassword: String,
    ): AppResult<Unit> {
        lastChangedPasswordArgs = currentPassword to newPassword
        changePasswordError?.let { return AppResult.Error(it) }
        return AppResult.Success(Unit)
    }

    override suspend fun deleteAccount(currentPassword: String?): AppResult<Unit> {
        deleteAccountCalls++
        lastDeleteAccountPassword = currentPassword
        deleteAccountError?.let { return AppResult.Error(it) }
        sessionFlow.value = AuthSessionState.Unauthenticated
        return AppResult.Success(Unit)
    }

    override suspend fun signOut(): AppResult<Unit> {
        signOutError?.let { return AppResult.Error(it) }
        sessionFlow.value = AuthSessionState.Unauthenticated
        return AppResult.Success(Unit)
    }
}
