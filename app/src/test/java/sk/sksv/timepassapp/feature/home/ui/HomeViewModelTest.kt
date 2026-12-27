package sk.sksv.timepassapp.feature.home.ui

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
import sk.sksv.timepassapp.core.model.Story
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.chat.FakeChatRepository
import sk.sksv.timepassapp.feature.chat.domain.usecase.ObserveChatUnreadCountUseCase
import sk.sksv.timepassapp.feature.create.FakeMediaStorageRepository
import sk.sksv.timepassapp.feature.create.FakeUploadQueueRepository
import sk.sksv.timepassapp.feature.create.domain.model.MediaValidationMetadata
import sk.sksv.timepassapp.feature.create.domain.usecase.ManagePendingUploadUseCase
import sk.sksv.timepassapp.feature.create.domain.usecase.ObservePendingUploadsUseCase
import sk.sksv.timepassapp.feature.create.domain.usecase.ValidateAndUploadMediaUseCase
import sk.sksv.timepassapp.feature.home.FakeHomeFeedRepository
import sk.sksv.timepassapp.feature.home.domain.model.FeedSectionType
import sk.sksv.timepassapp.feature.home.domain.usecase.GetHomeFeedUseCase
import sk.sksv.timepassapp.feature.home.domain.usecase.RefreshHomeFeedUseCase
import sk.sksv.timepassapp.feature.notifications.FakeNotificationRepository
import sk.sksv.timepassapp.feature.notifications.domain.usecase.CreateActivityNotificationUseCase
import sk.sksv.timepassapp.feature.notifications.domain.usecase.ObserveUnreadNotificationsCountUseCase
import sk.sksv.timepassapp.feature.post.FakeBookmarkRepository
import sk.sksv.timepassapp.feature.post.FakeLikeRepository
import sk.sksv.timepassapp.feature.post.domain.usecase.GetLikedPostIdsUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.GetSavedPostIdsUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ToggleLikeUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ToggleSavePostUseCase
import sk.sksv.timepassapp.feature.profile.FakeFollowRepository
import sk.sksv.timepassapp.feature.profile.FakeProfileRepository
import sk.sksv.timepassapp.feature.profile.domain.usecase.GetUserProfileUseCase
import sk.sksv.timepassapp.feature.profile.domain.usecase.ToggleFollowUseCase
import sk.sksv.timepassapp.feature.safety.FakeSafetyRepository
import sk.sksv.timepassapp.feature.safety.domain.usecase.ObserveBlockedUserIdsUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ReportContentUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ToggleBlockUserUseCase
import sk.sksv.timepassapp.feature.stories.FakeStoryRepository
import sk.sksv.timepassapp.feature.stories.domain.usecase.GetActiveStoriesUseCase
import sk.sksv.timepassapp.feature.stories.domain.usecase.PublishStoryUseCase
import sk.sksv.timepassapp.testing.MainDispatcherRule

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun buildViewModel(
        feedRepo: FakeHomeFeedRepository,
        likeRepo: FakeLikeRepository = FakeLikeRepository(),
        bookmarkRepo: FakeBookmarkRepository = FakeBookmarkRepository(),
        notificationRepo: FakeNotificationRepository = FakeNotificationRepository(),
        storyRepo: FakeStoryRepository = FakeStoryRepository(),
        chatRepo: FakeChatRepository = FakeChatRepository(),
        uploadQueueRepo: FakeUploadQueueRepository = FakeUploadQueueRepository(),
        mediaStorageRepo: FakeMediaStorageRepository = FakeMediaStorageRepository(),
        profileRepo: FakeProfileRepository = FakeProfileRepository(
            User(uid = "u1", email = "u1@x.com", username = "u1", displayName = "U1"),
        ),
        followRepo: FakeFollowRepository = FakeFollowRepository(
            mapOf(
                "u1" to User(uid = "u1", email = "u1@x.com", username = "u1", displayName = "U1"),
                "u2" to User(uid = "u2", email = "u2@x.com", username = "u2", displayName = "U2"),
                "u3" to User(uid = "u3", email = "u3@x.com", username = "u3", displayName = "U3"),
            ),
        ),
        safetyRepo: FakeSafetyRepository = FakeSafetyRepository(),
    ) = HomeViewModel(
        getHomeFeedUseCase = GetHomeFeedUseCase(feedRepo),
        refreshHomeFeedUseCase = RefreshHomeFeedUseCase(feedRepo),
        getLikedPostIdsUseCase = GetLikedPostIdsUseCase(likeRepo),
        toggleLikeUseCase = ToggleLikeUseCase(likeRepo),
        getSavedPostIdsUseCase = GetSavedPostIdsUseCase(bookmarkRepo),
        toggleSavePostUseCase = ToggleSavePostUseCase(bookmarkRepo),
        toggleFollowUseCase = ToggleFollowUseCase(followRepo),
        observeUnreadNotificationsCountUseCase = ObserveUnreadNotificationsCountUseCase(notificationRepo),
        createActivityNotificationUseCase = CreateActivityNotificationUseCase(notificationRepo),
        getActiveStoriesUseCase = GetActiveStoriesUseCase(storyRepo),
        validateAndUploadMediaUseCase = ValidateAndUploadMediaUseCase(mediaStorageRepo),
        publishStoryUseCase = PublishStoryUseCase(storyRepo),
        getUserProfileUseCase = GetUserProfileUseCase(profileRepo),
        observeChatUnreadCountUseCase = ObserveChatUnreadCountUseCase(chatRepo),
        observePendingUploadsUseCase = ObservePendingUploadsUseCase(uploadQueueRepo),
        managePendingUploadUseCase = ManagePendingUploadUseCase(uploadQueueRepo),
        observeBlockedUserIdsUseCase = ObserveBlockedUserIdsUseCase(safetyRepo),
        toggleBlockUserUseCase = ToggleBlockUserUseCase(safetyRepo),
        reportContentUseCase = ReportContentUseCase(safetyRepo),
    )

    @Test
    fun followingNobody_showsDiscoveryPosts_soHomeIsNotBlank() = runTest {
        val repo = FakeHomeFeedRepository().apply {
            seedFeed(
                followedUserIds = emptySet(),
                posts = listOf(
                    Post(id = "p1", authorId = "u1", caption = "Own", photoUrl = "img0", createdAtMillis = 500L),
                    Post(id = "p2", authorId = "u3", caption = "Public post", photoUrl = "img1", createdAtMillis = 300L),
                ),
            )
        }
        val followRepo = FakeFollowRepository(
            mapOf(
                "u1" to User(uid = "u1", email = "u1@x.com", username = "u1", displayName = "U1"),
                "u3" to User(uid = "u3", email = "u3@x.com", username = "u3", displayName = "U3"),
            ),
        )
        val viewModel = buildViewModel(repo, followRepo = followRepo)

        viewModel.onScreenEntered("u1")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertTrue(state.hasLoadedOnce)
        assertFalse(state.isFollowingAnyUsers)
        assertEquals(listOf("p2"), state.items.map { it.post.id })
        assertEquals(listOf(FeedSectionType.DISCOVERY), state.items.map { it.section })

        // Inline follow on discovery post marks creator as followed
        viewModel.onToggleFollowAuthor("u3")
        advanceUntilIdle()
        assertTrue("u3" in viewModel.uiState.value.followedDiscoveryAuthorIds)
        assertTrue(viewModel.uiState.value.isFollowingAnyUsers)
    }

    @Test
    fun loadInitial_paginatesAcrossFollowingAndDiscovery_thenRefreshes() = runTest {
        val repo = FakeHomeFeedRepository().apply {
            defaultPageSizeOverride = 2
            seedFeed(
                followedUserIds = setOf("u2"),
                posts = listOf(
                    Post(id = "p1", authorId = "u2", caption = "One", photoUrl = "img1", createdAtMillis = 100L),
                    Post(id = "p2", authorId = "u2", caption = "Two", photoUrl = "img2", createdAtMillis = 200L),
                    Post(id = "p3", authorId = "u3", caption = "Three (discovery)", photoUrl = "img3", createdAtMillis = 900L),
                ),
            )
        }
        val viewModel = buildViewModel(repo)

        viewModel.onScreenEntered("u1")
        advanceUntilIdle()
        assertEquals(listOf("p2", "p1"), viewModel.uiState.value.items.map { it.post.id })
        assertTrue(viewModel.uiState.value.hasMore)

        viewModel.loadMore()
        advanceUntilIdle()
        assertEquals(listOf("p2", "p1", "p3"), viewModel.uiState.value.items.map { it.post.id })
        assertEquals(FeedSectionType.DISCOVERY, viewModel.uiState.value.items.last().section)
        assertFalse(viewModel.uiState.value.hasMore)

        // Add a newer followed post and trigger pull-to-refresh
        repo.seedFeed(
            followedUserIds = setOf("u2"),
            posts = listOf(
                Post(id = "p1", authorId = "u2", caption = "One", photoUrl = "img1", createdAtMillis = 100L),
                Post(id = "p2", authorId = "u2", caption = "Two", photoUrl = "img2", createdAtMillis = 200L),
                Post(id = "p3", authorId = "u3", caption = "Three", photoUrl = "img3", createdAtMillis = 900L),
                Post(id = "p4", authorId = "u2", caption = "Four (followed newest)", photoUrl = "img4", createdAtMillis = 400L),
            ),
        )
        viewModel.refresh()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isRefreshing)
        assertEquals(listOf("p4", "p2"), viewModel.uiState.value.items.map { it.post.id })
        assertTrue(viewModel.uiState.value.hasMore)
    }

    @Test
    fun loadMoreError_preservesItems_andRecoversOnRetry() = runTest {
        val repo = FakeHomeFeedRepository().apply {
            defaultPageSizeOverride = 1
            seedFeed(
                followedUserIds = setOf("u2"),
                posts = listOf(
                    Post(id = "p1", authorId = "u2", caption = "First", photoUrl = "img1", createdAtMillis = 100L),
                    Post(id = "p2", authorId = "u2", caption = "Second", photoUrl = "img2", createdAtMillis = 200L),
                ),
            )
            loadMoreError = "Timeout"
        }
        val viewModel = buildViewModel(repo)

        viewModel.onScreenEntered("u1")
        advanceUntilIdle()
        assertEquals(listOf("p2"), viewModel.uiState.value.items.map { it.post.id })

        viewModel.loadMore()
        advanceUntilIdle()
        assertEquals("Timeout", viewModel.uiState.value.loadMoreError)
        assertEquals(listOf("p2"), viewModel.uiState.value.items.map { it.post.id })

        repo.loadMoreError = null
        viewModel.loadMore()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.loadMoreError)
        assertEquals(listOf("p2", "p1"), viewModel.uiState.value.items.map { it.post.id })
    }

    @Test
    fun likesHydrateOnLoad_andToggleOrDoubleTapSynchronizesCount() = runTest {
        val feedRepo = FakeHomeFeedRepository().apply {
            seedFeed(
                followedUserIds = setOf("u2"),
                posts = listOf(
                    Post(id = "p1", authorId = "u2", caption = "A", photoUrl = "img1", likeCount = 2, createdAtMillis = 200L),
                    Post(id = "p2", authorId = "u3", caption = "B", photoUrl = "img2", likeCount = 0, createdAtMillis = 100L),
                ),
            )
        }
        val likeRepo = FakeLikeRepository().apply {
            seed(postId = "p1", likeCount = 2, likedByUsers = setOf("u1"))
            seed(postId = "p2", likeCount = 0)
        }
        val viewModel = buildViewModel(feedRepo, likeRepo)

        viewModel.onScreenEntered("u1")
        advanceUntilIdle()
        assertEquals(setOf("p1"), viewModel.uiState.value.likedPostIds)

        // First double tap p2 likes immediately; second double tap unlikes it
        viewModel.onDoubleTapLike("p2")
        assertTrue("p2" in viewModel.uiState.value.likedPostIds)
        assertEquals(1, viewModel.uiState.value.items.first { it.post.id == "p2" }.post.likeCount)
        advanceUntilIdle()
        assertEquals(setOf("p1", "p2"), viewModel.uiState.value.likedPostIds)
        assertEquals(1, viewModel.uiState.value.items.first { it.post.id == "p2" }.post.likeCount)

        viewModel.onDoubleTapLike("p2")
        advanceUntilIdle()
        assertEquals(setOf("p1"), viewModel.uiState.value.likedPostIds)
        assertEquals(0, viewModel.uiState.value.items.first { it.post.id == "p2" }.post.likeCount)

        // Toggle p1 unlikes it
        viewModel.onToggleLike("p1")
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.likedPostIds.isEmpty())
        assertEquals(1, viewModel.uiState.value.items.first { it.post.id == "p1" }.post.likeCount)

        // Error reverts optimistic state
        likeRepo.toggleError = "Permission denied"
        viewModel.onToggleLike("p2")
        advanceUntilIdle()
        assertFalse("p2" in viewModel.uiState.value.likedPostIds)
        assertEquals(0, viewModel.uiState.value.items.first { it.post.id == "p2" }.post.likeCount)
        assertEquals("Permission denied", viewModel.uiState.value.errorMessage)
    }

    @Test
    fun bookmarksHydrateOnLoad_andToggleOptimisticallyWithRevertOnError() = runTest {
        val feedRepo = FakeHomeFeedRepository().apply {
            seedFeed(
                followedUserIds = setOf("u2"),
                posts = listOf(
                    Post(id = "p1", authorId = "u2", caption = "A", photoUrl = "img1", createdAtMillis = 200L),
                    Post(id = "p2", authorId = "u3", caption = "B", photoUrl = "img2", createdAtMillis = 100L),
                ),
            )
        }
        val bookmarkRepo = FakeBookmarkRepository().apply {
            seedSaved("u1", "p1")
        }
        val viewModel = buildViewModel(feedRepo = feedRepo, bookmarkRepo = bookmarkRepo)

        viewModel.onScreenEntered("u1")
        advanceUntilIdle()
        assertEquals(setOf("p1"), viewModel.uiState.value.savedPostIds)

        viewModel.onToggleSave("p2")
        assertTrue("p2" in viewModel.uiState.value.savedPostIds)
        advanceUntilIdle()
        assertEquals(setOf("p1", "p2"), viewModel.uiState.value.savedPostIds)

        viewModel.onToggleSave("p1")
        advanceUntilIdle()
        assertEquals(setOf("p2"), viewModel.uiState.value.savedPostIds)

        bookmarkRepo.toggleError = "Bookmark failed"
        viewModel.onToggleSave("p1")
        advanceUntilIdle()
        assertFalse("p1" in viewModel.uiState.value.savedPostIds)
        assertEquals("Bookmark failed", viewModel.uiState.value.errorMessage)
    }

    @Test
    fun homeActions_emitLikeAndFollowNotifications_andObserveUnreadCount() = runTest {
        val feedRepo = FakeHomeFeedRepository().apply {
            seedFeed(
                followedUserIds = emptySet(),
                posts = listOf(
                    Post(id = "p2", authorId = "u3", caption = "B", photoUrl = "img2", createdAtMillis = 100L),
                ),
            )
        }
        val likeRepo = FakeLikeRepository().apply {
            seed(postId = "p2", likeCount = 0)
        }
        val notificationRepo = FakeNotificationRepository()
        val viewModel = buildViewModel(
            feedRepo = feedRepo,
            likeRepo = likeRepo,
            notificationRepo = notificationRepo,
        )

        viewModel.onScreenEntered("u1")
        advanceUntilIdle()
        assertEquals(0, viewModel.uiState.value.unreadNotificationsCount)

        viewModel.onToggleLike("p2")
        viewModel.onToggleFollowAuthor("u3")
        advanceUntilIdle()

        val u3Notifications = notificationRepo.snapshotFor("u3")
        assertTrue(u3Notifications.any { it.type == ActivityType.LIKE && it.postId == "p2" && it.actorId == "u1" })
        assertTrue(u3Notifications.any { it.type == ActivityType.FOLLOW && it.actorId == "u1" })
    }

    @Test
    fun homeStories_loadAndPublishNewStory_andRejectVideoOver30Seconds() = runTest {
        val future = System.currentTimeMillis() + 60_000L
        val feedRepo = FakeHomeFeedRepository().apply {
            seedFeed(followedUserIds = setOf("u2"), posts = emptyList())
        }
        val storyRepo = FakeStoryRepository().apply {
            seedUsers(
                User(uid = "u1", email = "u1@x.com", username = "u1", displayName = "U1"),
                User(uid = "u2", email = "u2@x.com", username = "u2", displayName = "U2"),
            )
            seedFollowing("u1", setOf("u2"))
            seedStories(
                listOf(
                    Story(id = "s-u2", authorId = "u2", mediaUrl = "https://img/u2", createdAtMillis = 100L, expiresAtMillis = future),
                ),
            )
        }
        val mediaRepo = FakeMediaStorageRepository()
        val viewModel = buildViewModel(
            feedRepo = feedRepo,
            storyRepo = storyRepo,
            mediaStorageRepo = mediaRepo,
        )

        viewModel.onScreenEntered("u1")
        advanceUntilIdle()
        assertEquals(listOf("u2"), viewModel.uiState.value.storyGroups.map { it.authorId })

        // Reject video > 30 seconds before uploading
        mediaRepo.inspectResult = sk.sksv.timepassapp.core.common.AppResult.Success(
            MediaValidationMetadata(
                mediaType = MediaType.VIDEO,
                sizeBytes = 5_000_000L,
                durationMs = 35_000L,
            ),
        )
        viewModel.onUploadStory("content://story/long_video.mp4", MediaType.VIDEO)
        advanceUntilIdle()
        assertEquals("Story videos must be 30 seconds or less", viewModel.uiState.value.storyUploadError)
        assertNull(viewModel.uiState.value.storyUploadProgress)

        // Upload valid photo story -> own story appears first in storyGroups
        mediaRepo.inspectResult = null
        viewModel.onDismissStoryError()
        viewModel.onUploadStory("content://story/photo.jpg", MediaType.IMAGE)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.storyUploadError)
        assertNull(viewModel.uiState.value.storyUploadProgress)
        assertEquals(listOf("u1", "u2"), viewModel.uiState.value.storyGroups.map { it.authorId })
    }
}
