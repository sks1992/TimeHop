package sk.sksv.timepassapp.feature.reels.domain

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.feature.reels.FakeReelsRepository
import sk.sksv.timepassapp.feature.reels.domain.usecase.GetShortVideosFeedUseCase

class GetShortVideosFeedUseCaseTest {

    @Test
    fun invoke_validatesViewerAndPageSizeBounds_andPaginatesWithRefresh() = runTest {
        val repo = FakeReelsRepository().apply {
            seedVideos(
                posts = listOf(
                    Post(id = "photo-1", authorId = "u2", caption = "Photo", mediaType = MediaType.IMAGE, photoUrl = "img", createdAtMillis = 500L),
                    Post(id = "v1", authorId = "u2", caption = "Reel 1", photoUrl = "", mediaType = MediaType.VIDEO, videoUrl = "https://v/1.mp4", createdAtMillis = 100L),
                    Post(id = "v2", authorId = "u3", caption = "Reel 2", photoUrl = "", mediaType = MediaType.VIDEO, videoUrl = "https://v/2.mp4", createdAtMillis = 200L),
                    Post(id = "v3", authorId = "u2", caption = "Reel 3", photoUrl = "", mediaType = MediaType.VIDEO, videoUrl = "https://v/3.mp4", createdAtMillis = 300L),
                ),
                followedIds = setOf("u2"),
            )
        }
        val useCase = GetShortVideosFeedUseCase(repo)

        val unauthenticated = useCase(viewerUid = "  ")
        assertTrue(unauthenticated is AppResult.Error)

        val firstPage = useCase(viewerUid = "u1", pageSize = 2) as AppResult.Success
        assertEquals(listOf("v3", "v2"), firstPage.data.items.map { it.id })
        assertTrue(firstPage.data.hasMore)
        assertEquals(setOf("u2"), firstPage.data.followedAuthorIds)

        val secondPage = useCase(
            viewerUid = "u1",
            cursorMillis = firstPage.data.nextCursorMillis,
            cursorPostId = firstPage.data.nextCursorPostId,
            pageSize = 2,
        ) as AppResult.Success
        assertEquals(listOf("v1"), secondPage.data.items.map { it.id })
        assertFalse(secondPage.data.hasMore)

        useCase(viewerUid = "u1", pageSize = 999, forceRefresh = true)
        assertEquals(1, repo.refreshCallCount)
        assertEquals(30, repo.lastRequestedPageSize)
    }
}
