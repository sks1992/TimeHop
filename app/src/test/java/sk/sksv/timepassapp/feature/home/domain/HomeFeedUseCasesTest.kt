package sk.sksv.timepassapp.feature.home.domain

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.feature.home.FakeHomeFeedRepository
import sk.sksv.timepassapp.feature.home.domain.model.FeedSectionType
import sk.sksv.timepassapp.feature.home.domain.usecase.GetHomeFeedUseCase
import sk.sksv.timepassapp.feature.home.domain.usecase.RefreshHomeFeedUseCase

class HomeFeedUseCasesTest {

    @Test
    fun getAndRefreshHomeFeed_rejectBlankUidAndInvalidPageSize() = runTest {
        val repo = FakeHomeFeedRepository()
        val getFeed = GetHomeFeedUseCase(repo)
        val refreshFeed = RefreshHomeFeedUseCase(repo)

        assertTrue(getFeed("  ") is AppResult.Error)
        assertTrue(getFeed("u1", pageSize = 0) is AppResult.Error)
        assertTrue(refreshFeed("") is AppResult.Error)
        assertTrue(refreshFeed("u1", pageSize = -2) is AppResult.Error)
    }

    @Test
    fun getHomeFeed_prioritizesFollowedAheadOfNewerDiscovery_andPaginatesAcrossSections() = runTest {
        val repo = FakeHomeFeedRepository().apply {
            seedFeed(
                followedUserIds = setOf("u2"),
                posts = listOf(
                    Post(id = "p1", authorId = "u2", caption = "Followed older", photoUrl = "img1", createdAtMillis = 100L),
                    Post(id = "p2", authorId = "u2", caption = "Followed newer", photoUrl = "img2", createdAtMillis = 200L),
                    Post(id = "p3", authorId = "u3", caption = "Discovery newest", photoUrl = "img3", createdAtMillis = 900L),
                    Post(id = "p4", authorId = "u1", caption = "Own post excluded from discovery", photoUrl = "img4", createdAtMillis = 950L),
                ),
            )
        }
        val getFeed = GetHomeFeedUseCase(repo)
        val refreshFeed = RefreshHomeFeedUseCase(repo)

        val page1 = getFeed(viewerUid = " u1 ", pageSize = 2) as AppResult.Success
        assertEquals(listOf("p2", "p1"), page1.data.items.map { it.post.id })
        assertEquals(listOf(FeedSectionType.FOLLOWING, FeedSectionType.FOLLOWING), page1.data.items.map { it.section })
        assertTrue(page1.data.hasMore)

        val page2 = getFeed(
            viewerUid = "u1",
            cursorSection = page1.data.nextCursorSection,
            cursorMillis = page1.data.nextCursorMillis,
            cursorPostId = page1.data.nextCursorPostId,
            pageSize = 2,
        ) as AppResult.Success
        assertEquals(listOf("p3"), page2.data.items.map { it.post.id })
        assertEquals(listOf(FeedSectionType.DISCOVERY), page2.data.items.map { it.section })
        assertFalse(page2.data.hasMore)

        val refreshed = refreshFeed(viewerUid = "u1", pageSize = 1) as AppResult.Success
        assertEquals(listOf("p2"), refreshed.data.items.map { it.post.id })
        assertEquals(1, repo.refreshCallCount)
    }
}
