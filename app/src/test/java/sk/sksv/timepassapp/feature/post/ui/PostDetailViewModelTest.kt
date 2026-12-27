package sk.sksv.timepassapp.feature.post.ui

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.ReportReason
import sk.sksv.timepassapp.core.model.ReportTargetType
import sk.sksv.timepassapp.feature.create.FakePostRepository
import sk.sksv.timepassapp.feature.create.domain.validation.PostValidator
import sk.sksv.timepassapp.feature.notifications.FakeNotificationRepository
import sk.sksv.timepassapp.feature.notifications.domain.usecase.CreateActivityNotificationUseCase
import sk.sksv.timepassapp.feature.post.FakeBookmarkRepository
import sk.sksv.timepassapp.feature.post.FakeLikeRepository
import sk.sksv.timepassapp.feature.post.domain.usecase.DeletePostUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.GetPostByIdUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ObservePostLikeStatusUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ObservePostSavedStatusUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ToggleLikeUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ToggleSavePostUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.UpdatePostCaptionUseCase
import sk.sksv.timepassapp.feature.safety.FakeSafetyRepository
import sk.sksv.timepassapp.feature.safety.domain.usecase.ObserveBlockedUserIdsUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ReportContentUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ToggleBlockUserUseCase
import sk.sksv.timepassapp.testing.MainDispatcherRule

@OptIn(ExperimentalCoroutinesApi::class)
class PostDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun buildViewModel(
        postRepo: FakePostRepository,
        likeRepo: FakeLikeRepository = FakeLikeRepository(),
        bookmarkRepo: FakeBookmarkRepository = FakeBookmarkRepository(),
        notificationRepo: FakeNotificationRepository = FakeNotificationRepository(),
        safetyRepo: FakeSafetyRepository = FakeSafetyRepository(),
    ) = PostDetailViewModel(
        getPostByIdUseCase = GetPostByIdUseCase(postRepo),
        updatePostCaptionUseCase = UpdatePostCaptionUseCase(postRepo),
        deletePostUseCase = DeletePostUseCase(postRepo),
        observePostLikeStatusUseCase = ObservePostLikeStatusUseCase(likeRepo),
        toggleLikeUseCase = ToggleLikeUseCase(likeRepo),
        observePostSavedStatusUseCase = ObservePostSavedStatusUseCase(bookmarkRepo),
        toggleSavePostUseCase = ToggleSavePostUseCase(bookmarkRepo),
        createActivityNotificationUseCase = CreateActivityNotificationUseCase(notificationRepo),
        observeBlockedUserIdsUseCase = ObserveBlockedUserIdsUseCase(safetyRepo),
        toggleBlockUserUseCase = ToggleBlockUserUseCase(safetyRepo),
        reportContentUseCase = ReportContentUseCase(safetyRepo),
    )

    @Test
    fun loadPost_identifiesOwnPost_andDeletesSuccessfully() = runTest {
        val repo = FakePostRepository().apply {
            seedPosts(
                Post(
                    id = "p1",
                    authorId = "u1",
                    authorUsername = "alex",
                    caption = "Sunset",
                    photoUrl = "data:image/jpeg;base64,p1",
                    createdAtMillis = 1_700_000_000_000L,
                ),
            )
        }
        val viewModel = buildViewModel(repo)

        viewModel.loadPost(postId = "p1", viewerUid = "u1")
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.isOwnPost)
        assertEquals("Sunset", viewModel.uiState.value.post?.caption)
        assertNull(viewModel.uiState.value.errorMessage)

        viewModel.onDeleteConfirmed()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isDeleting)
        assertTrue(viewModel.uiState.value.isDeleted)
        assertNull(viewModel.uiState.value.deleteError)
    }

    @Test
    fun loadPost_otherUserPost_isNotOwnPost_andDeleteErrorSurfaces() = runTest {
        val repo = FakePostRepository().apply {
            seedPosts(Post(id = "p2", authorId = "u2", caption = "Maya photo", photoUrl = "data:image/jpeg;base64,p2"))
        }
        val viewModel = buildViewModel(repo)

        viewModel.loadPost(postId = "p2", viewerUid = "u1")
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isOwnPost)
        assertNotNull(viewModel.uiState.value.post)

        repo.deleteError = "Permission denied"
        viewModel.onDeleteConfirmed()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isDeleted)
        assertEquals("Permission denied", viewModel.uiState.value.deleteError)
    }

    @Test
    fun loadPost_errorThenRetry_recoversWhenErrorClears() = runTest {
        val repo = FakePostRepository().apply {
            postDetailError = "Network error"
            seedPosts(Post(id = "p3", authorId = "u1", caption = "Recovered", photoUrl = "data:image/jpeg;base64,p3"))
        }
        val viewModel = buildViewModel(repo)

        viewModel.loadPost(postId = "p3", viewerUid = "u1")
        advanceUntilIdle()
        assertEquals("Network error", viewModel.uiState.value.errorMessage)

        repo.postDetailError = null
        viewModel.retry()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals("Recovered", viewModel.uiState.value.post?.caption)
    }

    @Test
    fun toggleAndDoubleTapLike_updateState_andRevertOnError() = runTest {
        val postRepo = FakePostRepository().apply {
            seedPosts(Post(id = "p1", authorId = "u2", caption = "Lake", photoUrl = "img", likeCount = 1))
        }
        val likeRepo = FakeLikeRepository().apply {
            seed(postId = "p1", likeCount = 1)
        }
        val viewModel = buildViewModel(postRepo, likeRepo)

        viewModel.loadPost(postId = "p1", viewerUid = "u1")
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isLiked)
        assertEquals(1, viewModel.uiState.value.post?.likeCount)

        // First double-tap likes immediately (synchronously); second double-tap unlikes
        viewModel.onDoubleTapLike()
        assertTrue(viewModel.uiState.value.isLiked)
        assertEquals(2, viewModel.uiState.value.post?.likeCount)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isLiked)
        assertEquals(2, viewModel.uiState.value.post?.likeCount)

        viewModel.onDoubleTapLike()
        assertFalse(viewModel.uiState.value.isLiked)
        assertEquals(1, viewModel.uiState.value.post?.likeCount)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isLiked)
        assertEquals(1, viewModel.uiState.value.post?.likeCount)

        // Heart toggle likes and then error reverts optimistic update cleanly
        viewModel.onToggleLike()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isLiked)
        assertEquals(2, viewModel.uiState.value.post?.likeCount)

        likeRepo.toggleError = "Offline"
        viewModel.onToggleLike()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isLiked)
        assertEquals(2, viewModel.uiState.value.post?.likeCount)
        assertEquals("Offline", viewModel.uiState.value.likeError)
    }

    @Test
    fun editCaption_validatesSavesAndHandlesError() = runTest {
        val repo = FakePostRepository().apply {
            seedPosts(Post(id = "p1", authorId = "u1", caption = "Initial", photoUrl = "img"))
        }
        val viewModel = buildViewModel(repo)

        viewModel.loadPost(postId = "p1", viewerUid = "u1")
        advanceUntilIdle()

        viewModel.onStartEditCaption()
        assertTrue(viewModel.uiState.value.isEditingCaption)
        assertEquals("Initial", viewModel.uiState.value.editCaptionInput)

        viewModel.onEditCaptionChanged("x".repeat(PostValidator.MAX_CAPTION_LENGTH + 1))
        viewModel.onSaveCaption()
        assertNotNull(viewModel.uiState.value.editCaptionError)
        assertTrue(viewModel.uiState.value.isEditingCaption)

        repo.updateCaptionError = "Network timeout"
        viewModel.onEditCaptionChanged("Updated title")
        viewModel.onSaveCaption()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isEditingCaption)
        assertEquals("Network timeout", viewModel.uiState.value.editCaptionError)

        repo.updateCaptionError = null
        viewModel.onSaveCaption()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isEditingCaption)
        assertNull(viewModel.uiState.value.editCaptionError)
        assertEquals("Updated title", viewModel.uiState.value.post?.caption)
    }

    @Test
    fun toggleSave_updatesSavedState_andRevertsOnError() = runTest {
        val postRepo = FakePostRepository().apply {
            seedPosts(Post(id = "p1", authorId = "u2", caption = "Lake", photoUrl = "img"))
        }
        val bookmarkRepo = FakeBookmarkRepository()
        val viewModel = buildViewModel(postRepo, bookmarkRepo = bookmarkRepo)

        viewModel.loadPost(postId = "p1", viewerUid = "u1")
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isSaved)

        viewModel.onToggleSave()
        assertTrue(viewModel.uiState.value.isSaved)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isSaved)
        assertNull(viewModel.uiState.value.saveError)

        bookmarkRepo.toggleError = "Offline"
        viewModel.onToggleSave()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isSaved)
        assertEquals("Offline", viewModel.uiState.value.saveError)
    }

    @Test
    fun reportAndBlockAuthor_submitModerationReportAndToggleBlockState() = runTest {
        val postRepo = FakePostRepository().apply {
            seedPosts(Post(id = "p1", authorId = "u2", authorUsername = "maya", caption = "Spam", photoUrl = "img"))
        }
        val safetyRepo = FakeSafetyRepository()
        val viewModel = buildViewModel(postRepo, safetyRepo = safetyRepo)

        viewModel.loadPost(postId = "p1", viewerUid = "u1")
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isAuthorBlocked)

        viewModel.onOpenReportDialog()
        assertTrue(viewModel.uiState.value.isReportDialogOpen)
        viewModel.onSubmitReport(ReportReason.SPAM, "Repeated links")
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isReportDialogOpen)
        assertEquals(1, safetyRepo.submittedReports.size)
        assertEquals(ReportTargetType.POST, safetyRepo.submittedReports.first().targetType)

        viewModel.onOpenBlockDialog()
        assertTrue(viewModel.uiState.value.isBlockDialogOpen)
        viewModel.onConfirmToggleBlock()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isAuthorBlocked)
        assertFalse(viewModel.uiState.value.isBlockDialogOpen)
    }
}
