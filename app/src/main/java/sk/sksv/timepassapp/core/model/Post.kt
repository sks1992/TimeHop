package sk.sksv.timepassapp.core.model

/** Pure Kotlin domain representation of a TimeHop photo, carousel, or short video post. */
data class Post(
    val id: String,
    val authorId: String,
    val caption: String,
    val photoUrl: String,
    val photoUrls: List<String> = emptyList(),
    val mediaType: MediaType = MediaType.IMAGE,
    val videoUrl: String = "",
    val thumbnailUrl: String = "",
    val durationMs: Long = 0L,
    val hashtags: List<String> = emptyList(),
    val likeCount: Int = 0,
    val commentCount: Int = 0,
    val createdAtMillis: Long = 0L,
    val authorUsername: String = "",
    val authorDisplayName: String = "",
    val authorPhotoUrl: String = "",
) {
    val isVideo: Boolean
        get() = mediaType == MediaType.VIDEO && videoUrl.isNotBlank()

    val mediaUrls: List<String>
        get() = photoUrls.ifEmpty {
            if (photoUrl.isNotBlank()) listOf(photoUrl) else emptyList()
        }

    val isCarousel: Boolean
        get() = !isVideo && mediaUrls.size > 1

    val displayImageUrl: String
        get() = thumbnailUrl.ifBlank { mediaUrls.firstOrNull().orEmpty().ifBlank { photoUrl } }
}
