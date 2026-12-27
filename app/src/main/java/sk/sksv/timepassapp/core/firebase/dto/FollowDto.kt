package sk.sksv.timepassapp.core.firebase.dto

import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/** Firestore document schema for `follows/{followerId}_{followingId}`. */
@IgnoreExtraProperties
data class FollowDto(
    val followerId: String = "",
    val followingId: String = "",
    @ServerTimestamp
    val createdAt: Timestamp? = null,
)
