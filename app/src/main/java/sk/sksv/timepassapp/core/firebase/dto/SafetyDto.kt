package sk.sksv.timepassapp.core.firebase.dto

import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import sk.sksv.timepassapp.core.model.ReportReason
import sk.sksv.timepassapp.core.model.ReportTargetType

/** Firestore schema for `reports/{reportId}`. */
@IgnoreExtraProperties
data class ContentReportDto(
    val id: String = "",
    val reporterId: String = "",
    val targetType: String = ReportTargetType.POST.name,
    val targetId: String = "",
    val targetAuthorId: String = "",
    val reason: String = ReportReason.SPAM.name,
    val details: String = "",
    @ServerTimestamp
    val createdAt: Timestamp? = null,
)

/** Firestore schema for `users/{uid}/blockedUsers/{blockedUid}`. */
@IgnoreExtraProperties
data class BlockedUserDto(
    val blockedUid: String = "",
    @ServerTimestamp
    val blockedAt: Timestamp? = null,
)
