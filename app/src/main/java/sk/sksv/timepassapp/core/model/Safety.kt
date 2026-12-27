package sk.sksv.timepassapp.core.model

/** Supported moderation report reasons. */
enum class ReportReason(val label: String) {
    SPAM("Spam"),
    HARASSMENT("Harassment or bullying"),
    INAPPROPRIATE("Inappropriate content"),
}

/** Target type for a user moderation report stored in Firestore. */
enum class ReportTargetType {
    POST,
    COMMENT,
}

/** Submitted content report document model (`reports/{reportId}`). */
data class ContentReport(
    val id: String,
    val reporterId: String,
    val targetType: ReportTargetType,
    val targetId: String,
    val targetAuthorId: String = "",
    val reason: ReportReason,
    val details: String = "",
    val createdAtMillis: Long = 0L,
)

/** Account blocked by the signed-in user (`users/{uid}/blockedUsers/{blockedUid}`). */
data class BlockedUser(
    val uid: String,
    val username: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val blockedAtMillis: Long = 0L,
)

/** Supported inbound URL / custom scheme deep-link destinations. */
sealed interface DeepLinkTarget {
    data class PostDetail(val postId: String) : DeepLinkTarget

    data class UserProfile(val userId: String) : DeepLinkTarget

    data class UserMention(val username: String) : DeepLinkTarget
}

/** Builds shareable HTTPS and custom-scheme URLs for TimeHop posts and profiles. */
object TimeHopShareLinks {
    private const val WEB_HOST = "https://timehop.app"

    fun postShareUrl(postId: String): String = "$WEB_HOST/post/${postId.trim()}"

    fun userShareUrl(userId: String): String = "$WEB_HOST/user/${userId.trim()}"
}
