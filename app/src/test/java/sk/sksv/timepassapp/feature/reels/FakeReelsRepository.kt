package sk.sksv.timepassapp.feature.reels

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.feature.reels.domain.model.ShortVideosPage
import sk.sksv.timepassapp.feature.reels.domain.repository.ReelsRepository

class FakeReelsRepository : ReelsRepository {

    private var videos = emptyList<Post>()
    private var followedAuthorIds = emptySet<String>()

    var nextError: String? = null
    var lastRequestedPageSize: Int = 0
    var refreshCallCount: Int = 0

    fun seedVideos(
        posts: List<Post>,
        followedIds: Set<String> = emptySet(),
    ) {
        videos = posts
            .filter { it.mediaType == MediaType.VIDEO && it.videoUrl.isNotBlank() }
            .sortedWith(compareByDescending<Post> { it.createdAtMillis }.thenByDescending { it.id })
        followedAuthorIds = followedIds
    }

    override suspend fun getShortVideosFeed(
        viewerUid: String,
        cursorMillis: Long?,
        cursorPostId: String?,
        pageSize: Int,
    ): AppResult<ShortVideosPage> {
        lastRequestedPageSize = pageSize
        nextError?.let { return AppResult.Error(it) }
        val eligible = if (cursorMillis != null && cursorPostId != null) {
            videos.filter { post ->
                post.createdAtMillis < cursorMillis ||
                    (post.createdAtMillis == cursorMillis && post.id < cursorPostId)
            }
        } else {
            videos
        }
        val slice = eligible.take(pageSize)
        val hasMore = eligible.size > slice.size
        val last = slice.lastOrNull()
        return AppResult.Success(
            ShortVideosPage(
                items = slice,
                followedAuthorIds = followedAuthorIds,
                hasMore = hasMore,
                nextCursorMillis = if (hasMore) last?.createdAtMillis else null,
                nextCursorPostId = if (hasMore) last?.id else null,
            ),
        )
    }

    override suspend fun refreshShortVideosFeed(
        viewerUid: String,
        pageSize: Int,
    ): AppResult<ShortVideosPage> {
        refreshCallCount++
        return getShortVideosFeed(
            viewerUid = viewerUid,
            cursorMillis = null,
            cursorPostId = null,
            pageSize = pageSize,
        )
    }
}
