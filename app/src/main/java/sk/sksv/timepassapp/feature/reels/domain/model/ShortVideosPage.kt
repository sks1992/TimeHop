package sk.sksv.timepassapp.feature.reels.domain.model

import sk.sksv.timepassapp.core.model.Post

/** Cursor-paginated slice of short video posts for the full-screen Reels feed. */
data class ShortVideosPage(
    val items: List<Post>,
    val followedAuthorIds: Set<String> = emptySet(),
    val hasMore: Boolean = false,
    val nextCursorMillis: Long? = null,
    val nextCursorPostId: String? = null,
)
