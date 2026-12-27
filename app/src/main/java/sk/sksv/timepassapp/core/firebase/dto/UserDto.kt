package sk.sksv.timepassapp.core.firebase.dto

import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import sk.sksv.timepassapp.core.model.User

/** Firestore document schema for `users/{uid}`. */
@IgnoreExtraProperties
data class UserDto(
    val uid: String = "",
    val email: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val photoUrl: String = "",
    val postsCount: Int = 0,
    val followersCount: Int = 0,
    val followingCount: Int = 0,
    @ServerTimestamp
    val createdAt: Timestamp? = null,
) {
    fun toDomain(): User = User(
        uid = uid,
        email = email,
        username = username,
        displayName = displayName,
        bio = bio,
        photoUrl = photoUrl,
        postsCount = postsCount,
        followersCount = followersCount,
        followingCount = followingCount,
        createdAtMillis = createdAt?.toDate()?.time ?: 0L,
    )
}
