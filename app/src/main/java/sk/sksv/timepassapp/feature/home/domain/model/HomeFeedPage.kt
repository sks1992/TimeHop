package sk.sksv.timepassapp.feature.home.domain.model

import sk.sksv.timepassapp.core.model.Post

/** Priority tier for a post card shown in the Home feed. */
enum class FeedSectionType {
    /** Posts from accounts the viewer already follows (always shown first). */
    FOLLOWING,

    /** Suggested public posts from non-followed creators so Home is never empty. */
    DISCOVERY,
}

/** Single feed entry pairing a hydrated [Post] with its feed priority [section]. */
data class HomeFeedItem(
    val post: Post,
    val section: FeedSectionType,
)

/**
 * Single page of prioritized Home feed items paired with follow state and cursor
 * metadata for deterministic pagination across Following -> Discovery sections.
 */
data class HomeFeedPage(
    val items: List<HomeFeedItem>,
    val isFollowingAnyUsers: Boolean,
    val hasMore: Boolean,
    val nextCursorSection: FeedSectionType? = null,
    val nextCursorMillis: Long? = null,
    val nextCursorPostId: String? = null,
)
