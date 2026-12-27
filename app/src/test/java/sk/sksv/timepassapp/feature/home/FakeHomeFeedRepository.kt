package sk.sksv.timepassapp.feature.home

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.feature.home.domain.model.FeedSectionType
import sk.sksv.timepassapp.feature.home.domain.model.HomeFeedItem
import sk.sksv.timepassapp.feature.home.domain.model.HomeFeedPage
import sk.sksv.timepassapp.feature.home.domain.repository.HomeFeedRepository

class FakeHomeFeedRepository : HomeFeedRepository {

    var feedError: String? = null
    var loadMoreError: String? = null
    var defaultPageSizeOverride: Int? = null
    var refreshCallCount: Int = 0
        private set

    private var followedIds: Set<String> = emptySet()
    private var allPosts: List<Post> = emptyList()

    fun seedFeed(
        followedUserIds: Set<String> = emptySet(),
        posts: List<Post>,
    ) {
        followedIds = followedUserIds
        allPosts = posts
    }

    override suspend fun getHomeFeed(
        viewerUid: String,
        cursorSection: FeedSectionType?,
        cursorMillis: Long?,
        cursorPostId: String?,
        pageSize: Int,
    ): AppResult<HomeFeedPage> {
        val effectiveSize = defaultPageSizeOverride ?: pageSize
        if (cursorSection != null && cursorMillis != null && cursorPostId != null) {
            loadMoreError?.let { return AppResult.Error(it) }
        } else {
            feedError?.let { return AppResult.Error(it) }
        }
        return AppResult.Success(
            slice(
                viewerUid = viewerUid,
                cursorSection = cursorSection,
                cursorMillis = cursorMillis,
                cursorPostId = cursorPostId,
                pageSize = effectiveSize,
            ),
        )
    }

    override suspend fun refreshHomeFeed(
        viewerUid: String,
        pageSize: Int,
    ): AppResult<HomeFeedPage> {
        refreshCallCount += 1
        val effectiveSize = defaultPageSizeOverride ?: pageSize
        feedError?.let { return AppResult.Error(it) }
        return AppResult.Success(
            slice(
                viewerUid = viewerUid,
                cursorSection = null,
                cursorMillis = null,
                cursorPostId = null,
                pageSize = effectiveSize,
            ),
        )
    }

    private fun slice(
        viewerUid: String,
        cursorSection: FeedSectionType?,
        cursorMillis: Long?,
        cursorPostId: String?,
        pageSize: Int,
    ): HomeFeedPage {
        val recencyComparator = compareByDescending<Post> { it.createdAtMillis }.thenByDescending { it.id }
        val followedItems = allPosts
            .filter { it.authorId in followedIds }
            .sortedWith(recencyComparator)
            .map { HomeFeedItem(post = it, section = FeedSectionType.FOLLOWING) }

        val discoveryItems = allPosts
            .filter { it.authorId != viewerUid && it.authorId !in followedIds }
            .sortedWith(recencyComparator)
            .map { HomeFeedItem(post = it, section = FeedSectionType.DISCOVERY) }

        val ordered = (followedItems + discoveryItems).distinctBy { it.post.id }
        val remaining = if (cursorSection != null && cursorMillis != null && cursorPostId != null) {
            ordered.filter { item ->
                item.section.ordinal > cursorSection.ordinal ||
                    (
                        item.section == cursorSection && (
                            item.post.createdAtMillis < cursorMillis ||
                                (item.post.createdAtMillis == cursorMillis && item.post.id < cursorPostId)
                            )
                        )
            }
        } else {
            ordered
        }

        val page = remaining.take(pageSize)
        val hasMore = remaining.size > page.size
        val last = page.lastOrNull()
        return HomeFeedPage(
            items = page,
            isFollowingAnyUsers = followedIds.isNotEmpty(),
            hasMore = hasMore,
            nextCursorSection = if (hasMore) last?.section else null,
            nextCursorMillis = if (hasMore) last?.post?.createdAtMillis else null,
            nextCursorPostId = if (hasMore) last?.post?.id else null,
        )
    }
}
