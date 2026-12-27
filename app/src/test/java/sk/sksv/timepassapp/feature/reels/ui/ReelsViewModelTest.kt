package sk.sksv.timepassapp.feature.reels.ui

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import sk.sksv.timepassapp.core.model.ActivityType
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.ReportReason
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.notifications.FakeNotificationRepository
import sk.sksv.timepassapp.feature.notifications.domain.usecase.CreateActivityNotificationUseCase
import sk.sksv.timepassapp.feature.post.FakeBookmarkRepository
import sk.sksv.timepassapp.feature.post.FakeLikeRepository
import sk.sksv.timepassapp.feature.post.domain.usecase.GetLikedPostIdsUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.GetSavedPostIdsUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ToggleLikeUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ToggleSavePostUseCase
import sk.sksv.timepassapp.feature.profile.FakeFollowRepository
import sk.sksv.timepassapp.feature.profile.domain.usecase.ToggleFollowUseCase
import sk.sksv.timepassapp.feature.reels.FakeReelsRepository
import sk.sksv.timepassapp.feature.reels.domain.usecase.GetShortVideosFeedUseCase
import sk.sksv.timepassapp.feature.safety.FakeSafetyRepository
import sk.sksv.timepassapp.feature.safety.domain.usecase.ObserveBlockedUserIdsUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ReportContentUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ToggleBlockUserUseCase
import sk.sksv.timepassapp.testing.MainDispatcherRule

@OptIn(ExperimentalCoroutinesApi::class)
class ReelsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun buildViewModel(
        reelsRepo: FakeReelsRepository,
        likeRepo: FakeLikeRepository = FakeLikeRepository(),
        bookmarkRepo: FakeBookmarkRepository = FakeBookmarkRepository(),
        notificationRepo: FakeNotificationRepository = FakeNotificationRepository(),
        followRepo: FakeFollowRepository = FakeFollowRepository(
            mapOf(
                "u1" to User(uid = "u1", email = "u1@x.com", username = "u1", displayName = "U1"),
                "u2" to User(uid = "u2", email = "u2@x.com", username = "u2", displayName = "U2"),
                "u3" to User(uid = "u3", email = "u3@x.com", username = "u3", displayName = "U3"),
            ),
        ),
        safetyRepo: FakeSafetyRepository = FakeSafetyRepository(),
    ) = ReelsViewModel(
        getShortVideosFeedUseCase = GetShortVideosFeedUseCase(reelsRepo),
        getLikedPostIdsUseCase = GetLikedPostIdsUseCase(likeRepo),
        toggleLikeUseCase = ToggleLikeUseCase(likeRepo),
        getSavedPostIdsUseCase = GetSavedPostIdsUseCase(bookmarkRepo),
        toggleSavePostUseCase = ToggleSavePostUseCase(bookmarkRepo),
        toggleFollowUseCase = ToggleFollowUseCase(followRepo),
        createActivityNotificationUseCase = CreateActivityNotificationUseCase(notificationRepo),
        observeBlockedUserIdsUseCase = ObserveBlockedUserIdsUseCase(safetyRepo),
        toggleBlockUserUseCase = ToggleBlockUserUseCase(safetyRepo),
        reportContentUseCase = ReportContentUseCase(safetyRepo),
    )

    @Test
    fun loadMore_appendsSubsequentVideoPagesWithoutDuplicates() = runTest {
        val sampleVideos = (1..10).map { idx ->
            Post(
                id = "v$idx",
                authorId = "u2",
                caption = "Clip $idx",
                photoUrl = "",
                mediaType = MediaType.VIDEO,
                videoUrl = "https://v/$idx.mp4",
                createdAtMillis = idx * 100L,
            )
        }
        val repo = FakeReelsRepository().apply {
            seedVideos(sampleVideos, followedIds = setOf("u2"))
        }
        val viewModel = buildViewModel(repo)

        viewModel.onScreenEntered("u1")
        advanceUntilIdle()

        val initial = viewModel.uiState.value
        assertFalse(initial.isLoading)
        assertEquals(8, initial.items.size)
        assertEquals("v10", initial.items.first().id)
        assertTrue(initial.hasMore)

        viewModel.loadMore()
        advanceUntilIdle()

        val afterMore = viewModel.uiState.value
        assertEquals(10, afterMore.items.size)
        assertFalse(afterMore.hasMore)
        assertNull(afterMore.loadMoreError)
    }

    @Test
    fun likeBookmarkAndFollow_updateOptimisticallyRevertOnErrorAndEmitNotifications() = runTest {
        val repo = FakeReelsRepository().apply {
            seedVideos(
                posts = listOf(
                    Post(id = "v1", authorId = "u2", caption = "Clip 1", photoUrl = "", mediaType = MediaType.VIDEO, videoUrl = "https://v/1.mp4", createdAtMillis = 200L),
                    Post(id = "v2", authorId = "u3", caption = "Clip 2", photoUrl = "", mediaType = MediaType.VIDEO, videoUrl = "https://v/2.mp4", createdAtMillis = 100L),
                ),
                followedIds = setOf("u2"),
            )
        }
        val likeRepo = FakeLikeRepository().apply { seed("v1", likeCount = 1, likedByUsers = setOf("u1")) }
        val bookmarkRepo = FakeBookmarkRepository().apply { seedSaved("u1", "v1") }
        val notificationRepo = FakeNotificationRepository()
        val viewModel = buildViewModel(
            reelsRepo = repo,
            likeRepo = likeRepo,
            bookmarkRepo = bookmarkRepo,
            notificationRepo = notificationRepo,
        )

        viewModel.onScreenEntered("u1")
        advanceUntilIdle()
        assertEquals(setOf("v1"), viewModel.uiState.value.likedPostIds)
        assertEquals(setOf("v1"), viewModel.uiState.value.savedPostIds)
        assertEquals(setOf("u2"), viewModel.uiState.value.followedAuthorIds)

        viewModel.onDoubleTapLike("v2")
        viewModel.onToggleSave("v2")
        viewModel.onToggleFollowAuthor("u3")
        advanceUntilIdle()

        assertTrue("v2" in viewModel.uiState.value.likedPostIds)
        assertTrue("v2" in viewModel.uiState.value.savedPostIds)
        assertTrue("u3" in viewModel.uiState.value.followedAuthorIds)

        val notifications = notificationRepo.snapshotFor("u3")
        assertTrue(notifications.any { it.type == ActivityType.LIKE && it.postId == "v2" && it.actorId == "u1" })
        assertTrue(notifications.any { it.type == ActivityType.FOLLOW && it.actorId == "u1" })

        likeRepo.toggleError = "Like blocked"
        viewModel.onToggleLike("v2")
        advanceUntilIdle()
        assertTrue("v2" in viewModel.uiState.value.likedPostIds)
        assertEquals("Like blocked", viewModel.uiState.value.errorMessage)
    }

    @Test
    fun reportAndBlockAuthor_filterBlockedCreatorReelsLive() = runTest {
        val v2 = Post(id = "v2", authorId = "u2", authorUsername = "maya", caption = "Clip 2", photoUrl = "", mediaType = MediaType.VIDEO, videoUrl = "https://v/2.mp4", createdAtMillis = 200L)
        val v3 = Post(id = "v3", authorId = "u3", authorUsername = "sam", caption = "Clip 3", photoUrl = "", mediaType = MediaType.VIDEO, videoUrl = "https://v/3.mp4", createdAtMillis = 100L)
        val repo = FakeReelsRepository().apply {
            seedVideos(posts = listOf(v2, v3), followedIds = setOf("u2", "u3"))
        }
        val safetyRepo = FakeSafetyRepository()
        val viewModel = buildViewModel(reelsRepo = repo, safetyRepo = safetyRepo)

        viewModel.onScreenEntered("u1")
        advanceUntilIdle()
        assertEquals(listOf("v2", "v3"), viewModel.uiState.value.items.map { it.id })

        viewModel.onOpenReportReel(v2)
        viewModel.onSubmitReelReport(ReportReason.INAPPROPRIATE, "Explicit content")
        advanceUntilIdle()
        assertEquals(1, safetyRepo.submittedReports.size)

        viewModel.onOpenBlockAuthor("u2", "maya")
        viewModel.onConfirmBlockAuthor()
        advanceUntilIdle()
        assertEquals(listOf("v3"), viewModel.uiState.value.items.map { it.id })
        assertEquals("Blocked @maya", viewModel.uiState.value.actionFeedback)
    }
}
