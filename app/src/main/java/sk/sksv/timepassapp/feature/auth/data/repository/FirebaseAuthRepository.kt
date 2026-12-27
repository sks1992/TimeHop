package sk.sksv.timepassapp.feature.auth.data.repository

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.common.DispatcherProvider
import sk.sksv.timepassapp.core.firebase.dto.UserDto
import sk.sksv.timepassapp.core.model.AccountSecurityStatus
import sk.sksv.timepassapp.core.model.AuthSessionState
import sk.sksv.timepassapp.core.model.GoogleSignInResult
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.auth.domain.repository.AuthRepository
import javax.inject.Inject
import javax.inject.Singleton

private class UsernameTakenException(username: String) :
    IllegalStateException("Username @$username is already taken")

/** Firebase Auth + Firestore implementation of [AuthRepository]. */
@Singleton
class FirebaseAuthRepository @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val dispatchers: DispatcherProvider,
) : AuthRepository {

    private val isEmailSignUpInProgress = MutableStateFlow(false)

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeAuthSession(): Flow<AuthSessionState> {
        val firebaseUserFlow = callbackFlow<FirebaseUser?> {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                trySend(auth.currentUser)
            }
            trySend(firebaseAuth.currentUser)
            firebaseAuth.addAuthStateListener(listener)
            awaitClose { firebaseAuth.removeAuthStateListener(listener) }
        }

        return combine(firebaseUserFlow, isEmailSignUpInProgress) { user, signingUp ->
            user to signingUp
        }.flatMapLatest { (user, signingUp) ->
            when {
                user == null -> flowOf(AuthSessionState.Unauthenticated)
                signingUp -> flowOf(AuthSessionState.Loading)
                else -> observeUserProfilePresence(user)
            }
        }.distinctUntilChanged()
    }

    private fun observeUserProfilePresence(user: FirebaseUser): Flow<AuthSessionState> = callbackFlow {
        val registration = firestore.collection(COLLECTION_USERS)
            .document(user.uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    return@addSnapshotListener
                }
                if (snapshot != null && snapshot.exists()) {
                    trySend(
                        AuthSessionState.Authenticated(
                            uid = user.uid,
                            email = user.email,
                        ),
                    )
                } else if (snapshot != null && !snapshot.metadata.isFromCache) {
                    trySend(
                        AuthSessionState.NeedsProfileSetup(
                            uid = user.uid,
                            email = user.email,
                            suggestedDisplayName = user.displayName,
                        ),
                    )
                }
            }
        awaitClose { registration.remove() }
    }

    override suspend fun checkUsernameAvailability(username: String): AppResult<Boolean> =
        withContext(dispatchers.io) {
            try {
                val snapshot = firestore.collection(COLLECTION_USERNAMES)
                    .document(username)
                    .get(Source.SERVER)
                    .await()
                AppResult.Success(!snapshot.exists())
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                AppResult.Error(mapFirebaseError(throwable), throwable)
            }
        }

    override suspend fun signUpWithEmail(
        email: String,
        password: String,
        username: String,
        displayName: String,
    ): AppResult<User> = withContext(dispatchers.io) {
        isEmailSignUpInProgress.value = true
        try {
            val createdUser = try {
                firebaseAuth.createUserWithEmailAndPassword(email, password).await().user
                    ?: return@withContext AppResult.Error("Could not create account")
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                return@withContext AppResult.Error(mapFirebaseError(throwable), throwable)
            }

            try {
                val user = createUserProfileTransaction(
                    uid = createdUser.uid,
                    email = email,
                    username = username,
                    displayName = displayName,
                )
                AppResult.Success(user)
            } catch (cancellation: CancellationException) {
                rollbackCreatedUser(createdUser)
                throw cancellation
            } catch (throwable: Throwable) {
                rollbackCreatedUser(createdUser)
                AppResult.Error(mapFirebaseError(throwable), throwable)
            }
        } finally {
            isEmailSignUpInProgress.value = false
        }
    }

    override suspend fun signInWithEmail(email: String, password: String): AppResult<Unit> =
        withContext(dispatchers.io) {
            try {
                firebaseAuth.signInWithEmailAndPassword(email, password).await()
                AppResult.Success(Unit)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                AppResult.Error(mapFirebaseError(throwable), throwable)
            }
        }

    override suspend fun signInWithGoogle(idToken: String): AppResult<GoogleSignInResult> =
        withContext(dispatchers.io) {
            try {
                val credential = GoogleAuthProvider.getCredential(idToken, null)
                val firebaseUser = firebaseAuth.signInWithCredential(credential).await().user
                    ?: return@withContext AppResult.Error("Google sign-in did not return a user")
                val profileDoc = firestore.collection(COLLECTION_USERS)
                    .document(firebaseUser.uid)
                    .get(Source.SERVER)
                    .await()
                AppResult.Success(
                    GoogleSignInResult(
                        uid = firebaseUser.uid,
                        needsProfileSetup = !profileDoc.exists(),
                    ),
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                AppResult.Error(mapFirebaseError(throwable), throwable)
            }
        }

    override suspend fun completeProfileSetup(
        username: String,
        displayName: String,
    ): AppResult<User> = withContext(dispatchers.io) {
        val currentUser = firebaseAuth.currentUser
            ?: return@withContext AppResult.Error("No signed-in user found. Please sign in again.")
        try {
            val user = createUserProfileTransaction(
                uid = currentUser.uid,
                email = currentUser.email.orEmpty(),
                username = username,
                displayName = displayName,
                photoUrl = currentUser.photoUrl?.toString().orEmpty(),
            )
            AppResult.Success(user)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapFirebaseError(throwable), throwable)
        }
    }

    override suspend fun getAccountSecurityStatus(
        refreshFromServer: Boolean,
    ): AppResult<AccountSecurityStatus> = withContext(dispatchers.io) {
        val currentUser = firebaseAuth.currentUser
            ?: return@withContext AppResult.Error("Sign in required")
        try {
            if (refreshFromServer) {
                currentUser.reload().await()
            }
            val providerIds = currentUser.providerData.map { it.providerId }.distinct()
            AppResult.Success(
                AccountSecurityStatus(
                    email = currentUser.email.orEmpty(),
                    isEmailVerified = currentUser.isEmailVerified,
                    hasPasswordProvider = EmailAuthProvider.PROVIDER_ID in providerIds,
                    providerIds = providerIds,
                ),
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapFirebaseError(throwable), throwable)
        }
    }

    override suspend fun sendEmailVerification(): AppResult<Unit> = withContext(dispatchers.io) {
        val currentUser = firebaseAuth.currentUser
            ?: return@withContext AppResult.Error("Sign in required")
        try {
            currentUser.reload().await()
            if (currentUser.isEmailVerified) {
                return@withContext AppResult.Error("Your email is already verified")
            }
            currentUser.sendEmailVerification().await()
            AppResult.Success(Unit)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapFirebaseError(throwable), throwable)
        }
    }

    override suspend fun changePassword(
        currentPassword: String,
        newPassword: String,
    ): AppResult<Unit> = withContext(dispatchers.io) {
        val currentUser = firebaseAuth.currentUser
            ?: return@withContext AppResult.Error("Sign in required")
        val email = currentUser.email.orEmpty()
        val hasPasswordProvider = currentUser.providerData.any {
            it.providerId == EmailAuthProvider.PROVIDER_ID
        }
        if (!hasPasswordProvider || email.isBlank()) {
            return@withContext AppResult.Error("Password changes are only available for email/password accounts")
        }
        try {
            val credential = EmailAuthProvider.getCredential(email, currentPassword)
            currentUser.reauthenticate(credential).await()
            currentUser.updatePassword(newPassword).await()
            AppResult.Success(Unit)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapFirebaseError(throwable), throwable)
        }
    }

    override suspend fun deleteAccount(currentPassword: String?): AppResult<Unit> =
        withContext(dispatchers.io) {
            val currentUser = firebaseAuth.currentUser
                ?: return@withContext AppResult.Error("Sign in required")
            val hasPasswordProvider = currentUser.providerData.any {
                it.providerId == EmailAuthProvider.PROVIDER_ID
            }
            val email = currentUser.email.orEmpty()
            try {
                if (hasPasswordProvider) {
                    val password = currentPassword.orEmpty()
                    if (password.isBlank() || email.isBlank()) {
                        return@withContext AppResult.Error("Enter your current password to delete your account")
                    }
                    val credential = EmailAuthProvider.getCredential(email, password)
                    currentUser.reauthenticate(credential).await()
                } else {
                    val lastSignInMs = currentUser.metadata?.lastSignInTimestamp ?: 0L
                    if (lastSignInMs > 0L && (System.currentTimeMillis() - lastSignInMs) > RECENT_LOGIN_WINDOW_MS) {
                        return@withContext AppResult.Error(
                            "For security, please log out and sign back in with Google before deleting your account.",
                        )
                    }
                }

                cleanupUserMetadata(currentUser.uid)
                currentUser.delete().await()
                AppResult.Success(Unit)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                AppResult.Error(mapFirebaseError(throwable), throwable)
            }
        }

    private suspend fun cleanupUserMetadata(uid: String) {
        val userRef = firestore.collection(COLLECTION_USERS).document(uid)
        val userSnapshot = userRef.get().await()
        val username = userSnapshot.getString("username").orEmpty().trim()
        if (username.isNotEmpty()) {
            try {
                firestore.collection(COLLECTION_USERNAMES).document(username).delete().await()
            } catch (_: Throwable) {
                // Best-effort reservation release.
            }
        }
        try {
            val tokens = userRef.collection(SUBCOLLECTION_FCM_TOKENS).get().await()
            tokens.documents.forEach { doc ->
                doc.reference.delete().await()
            }
        } catch (_: Throwable) {
            // Best-effort token cleanup.
        }
        if (userSnapshot.exists()) {
            userRef.delete().await()
        }
    }

    override suspend fun signOut(): AppResult<Unit> = withContext(dispatchers.io) {
        try {
            firebaseAuth.signOut()
            AppResult.Success(Unit)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(mapFirebaseError(throwable), throwable)
        }
    }

    private suspend fun createUserProfileTransaction(
        uid: String,
        email: String,
        username: String,
        displayName: String,
        photoUrl: String = "",
    ): User {
        val userDto = UserDto(
            uid = uid,
            email = email,
            username = username,
            displayName = displayName,
            photoUrl = photoUrl,
        )
        firestore.runTransaction { transaction ->
            val usernameRef = firestore.collection(COLLECTION_USERNAMES).document(username)
            if (transaction.get(usernameRef).exists()) {
                throw UsernameTakenException(username)
            }
            val userRef = firestore.collection(COLLECTION_USERS).document(uid)
            transaction.set(userRef, userDto)
            transaction.set(
                usernameRef,
                mapOf(
                    "uid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
        }.await()

        return userDto.toDomain().copy(createdAtMillis = System.currentTimeMillis())
    }

    private suspend fun rollbackCreatedUser(user: FirebaseUser) {
        try {
            user.delete().await()
        } catch (_: Throwable) {
            // Best-effort cleanup; ignore secondary failures during rollback.
        }
        try {
            firebaseAuth.signOut()
        } catch (_: Throwable) {
            // Best-effort cleanup.
        }
    }

    private fun mapFirebaseError(throwable: Throwable): String = when (throwable) {
        is UsernameTakenException -> throwable.message ?: "Username is already taken"
        is FirebaseNetworkException -> "Network error. Check your internet connection."
        is FirebaseAuthWeakPasswordException -> "Password must be at least 6 characters"
        is FirebaseAuthUserCollisionException -> "An account with this email already exists"
        is FirebaseAuthInvalidUserException -> "No account found with this email"
        is FirebaseAuthInvalidCredentialsException -> "Incorrect credentials. Please try again."
        is FirebaseAuthRecentLoginRequiredException ->
            "For security, please log out and sign back in before completing this action."
        is FirebaseAuthException -> when (throwable.errorCode) {
            "ERROR_OPERATION_NOT_ALLOWED" -> "This sign-in method is disabled in Firebase"
            "ERROR_TOO_MANY_REQUESTS" -> "Too many attempts. Please try again later."
            else -> throwable.localizedMessage ?: "Authentication failed"
        }
        else -> throwable.localizedMessage ?: "Something went wrong. Please try again."
    }

    private companion object {
        const val COLLECTION_USERS = "users"
        const val COLLECTION_USERNAMES = "usernames"
        const val SUBCOLLECTION_FCM_TOKENS = "fcmTokens"
        const val RECENT_LOGIN_WINDOW_MS = 5 * 60_000L
    }
}
