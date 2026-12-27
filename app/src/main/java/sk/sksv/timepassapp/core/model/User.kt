package sk.sksv.timepassapp.core.model

/** Pure Kotlin domain representation of a TimeHop user profile. */
data class User(
    val uid: String,
    val email: String,
    val username: String,
    val displayName: String,
    val bio: String = "",
    val photoUrl: String = "",
    val postsCount: Int = 0,
    val followersCount: Int = 0,
    val followingCount: Int = 0,
    val createdAtMillis: Long = 0L,
)

/** Authentication session state observed at the root of the app. */
sealed interface AuthSessionState {
    data object Loading : AuthSessionState
    data object Unauthenticated : AuthSessionState
    data class NeedsProfileSetup(
        val uid: String,
        val email: String? = null,
        val suggestedDisplayName: String? = null,
    ) : AuthSessionState
    data class Authenticated(
        val uid: String,
        val email: String? = null,
    ) : AuthSessionState
}

/** Result returned after exchanging a Google ID token with Firebase Auth. */
data class GoogleSignInResult(
    val uid: String,
    val needsProfileSetup: Boolean,
)
