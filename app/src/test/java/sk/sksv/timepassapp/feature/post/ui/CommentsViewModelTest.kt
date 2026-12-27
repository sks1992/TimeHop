package sk.sksv.timepassapp.feature.post.ui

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
import sk.sksv.timepassapp.core.model.Comment
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.ReportReason
import sk.sksv.timepassapp.core.model.ReportTargetType
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.create.FakePostRepository
import sk.sksv.timepassapp.feature.notifications.FakeNotificationRepository
import sk.sksv.timepassapp.feature.notifications.domain.usecase.CreateActivityNotificationUseCase
import sk.sksv.timepassapp.feature.post.FakeCommentRepository
import sk.sksv.timepassapp.feature.post.domain.usecase.AddCommentReplyUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.AddCommentUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.DeleteCommentUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ExtractMentionsUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.GetPostByIdUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.GetPostCommentsUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.SuggestMentionUsersUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ToggleCommentLikeUseCase
import sk.sksv.timepassapp.feature.safety.FakeSafetyRepository
import sk.sksv.timepassapp.feature.safety.domain.usecase.ObserveBlockedUserIdsUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ReportContentUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ToggleBlockUserUseCase
import sk.sksv.timepassapp.feature.search.FakeSearchRepository
import sk.sksv.timepassapp.feature.search.domain.usecase.GetUserByUsernameUseCase
import sk.sksv.timepassapp.testing.MainDispatcherRule

@OptIn(ExperimentalCoroutinesApi::class)
class CommentsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun buildViewModel(
        commentRepo: FakeCommentRepository,
        postRepo: FakePostRepository = FakePostRepository().apply {
            seedPosts(Post(id = "p1", authorId = "post-owner", caption = "Post", photoUrl = "img"))
        },
        notificationRepo: FakeNotificationRepository = FakeNotificationRepository(),
        searchRepo: FakeSearchRepository = FakeSearchRepository(
            users = listOf(
                User(uid = "u2", email = "u2@x.com", username = "maya", displayName = "Maya"),
                User(uid = "u3", email = "u3@x.com", username = "alex", displayName = "Alex"),
            ),
        ),
        safetyRepo: FakeSafetyRepository = FakeSafetyRepository(),
    ) = CommentsViewModel(
        getPostCommentsUseCase = GetPostCommentsUseCase(commentRepo),
        getPostByIdUseCase = GetPostByIdUseCase(postRepo),
        addCommentUseCase = AddCommentUseCase(commentRepo),
        addCommentReplyUseCase = AddCommentReplyUseCase(commentRepo),
        toggleCommentLikeUseCase = ToggleCommentLikeUseCase(commentRepo),
        deleteCommentUseCase = DeleteCommentUseCase(commentRepo),
        extractMentionsUseCase = ExtractMentionsUseCase(),
        suggestMentionUsersUseCase = SuggestMentionUsersUseCase(searchRepo),
        getUserByUsernameUseCase = GetUserByUsernameUseCase(searchRepo),
        createActivityNotificationUseCase = CreateActivityNotificationUseCase(notificationRepo),
        observeBlockedUserIdsUseCase = ObserveBlockedUserIdsUseCase(safetyRepo),
        toggleBlockUserUseCase = ToggleBlockUserUseCase(safetyRepo),
        reportContentUseCase = ReportContentUseCase(safetyRepo),
    )

    @Test
    fun loadComments_submitsNewComment_andClearsInput() = runTest {
        val repo = FakeCommentRepository().apply {
            seedComments(
                Comment(
                    id = "c1",
                    postId = "p1",
                    authorId = "u2",
                    text = "Lovely view!",
                    createdAtMillis = 100L,
                    authorUsername = "maya",
                ),
            )
        }
        val viewModel = buildViewModel(repo)

        viewModel.loadComments(postId = "p1", viewerUid = "u1")
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(listOf("Lovely view!"), viewModel.uiState.value.comments.map { it.text })

        viewModel.onInputChanged("  Thanks!  ")
        viewModel.onSubmitComment()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isSubmitting)
        assertEquals("", viewModel.uiState.value.inputText)
        assertNull(viewModel.uiState.value.submitError)
        assertEquals(
            listOf("Lovely view!", "Thanks!"),
            viewModel.uiState.value.comments.map { it.text },
        )
    }

    @Test
    fun submitComment_triggersCommentNotificationForPostOwner() = runTest {
        val commentRepo = FakeCommentRepository()
        val notificationRepo = FakeNotificationRepository()
        val viewModel = buildViewModel(
            commentRepo = commentRepo,
            notificationRepo = notificationRepo,
        )

        viewModel.loadComments(postId = "p1", viewerUid = "u1")
        advanceUntilIdle()

        viewModel.onInputChanged("Nice shot!")
        viewModel.onSubmitComment()
        advanceUntilIdle()

        val ownerAlerts = notificationRepo.snapshotFor("post-owner")
        assertEquals(1, ownerAlerts.size)
        assertEquals(ActivityType.COMMENT, ownerAlerts.single().type)
        assertEquals("Nice shot!", ownerAlerts.single().commentText)
    }

    @Test
    fun deleteComment_checksOwnershipAndUpdatesListOrSurfacesError() = runTest {
        val ownComment = Comment(id = "c1", postId = "p1", authorId = "u1", text = "My comment")
        val otherComment = Comment(id = "c2", postId = "p1", authorId = "u2", text = "Maya comment")
        val repo = FakeCommentRepository().apply {
            seedPostAuthor("p1", "post-owner")
            seedComments(ownComment, otherComment)
        }
        val postRepo = FakePostRepository().apply {
            seedPosts(Post(id = "p1", authorId = "post-owner", caption = "Post", photoUrl = "img"))
        }

        val viewerViewModel = buildViewModel(repo, postRepo)
        viewerViewModel.loadComments(postId = "p1", viewerUid = "u1")
        advanceUntilIdle()

        assertTrue(viewerViewModel.uiState.value.canDeleteComment(ownComment))
        assertFalse(viewerViewModel.uiState.value.canDeleteComment(otherComment))

        repo.deleteError = "Permission denied"
        viewerViewModel.onDeleteComment("c1")
        advanceUntilIdle()
        assertEquals("Permission denied", viewerViewModel.uiState.value.deleteError)
        assertEquals(2, viewerViewModel.uiState.value.comments.size)

        repo.deleteError = null
        viewerViewModel.onDeleteComment("c1")
        advanceUntilIdle()
        assertNull(viewerViewModel.uiState.value.deleteError)
        assertEquals(listOf("c2"), viewerViewModel.uiState.value.comments.map { it.id })

        // Post owner can moderate any remaining comment
        val ownerViewModel = buildViewModel(repo, postRepo)
        ownerViewModel.loadComments(postId = "p1", viewerUid = "post-owner")
        advanceUntilIdle()
        assertTrue(ownerViewModel.uiState.value.canDeleteComment(otherComment))
        ownerViewModel.onDeleteComment("c2")
        advanceUntilIdle()
        assertTrue(ownerViewModel.uiState.value.comments.isEmpty())
    }

    @Test
    fun submitError_retainsInputAndSurfacesError() = runTest {
        val repo = FakeCommentRepository().apply {
            addError = "Network error"
        }
        val viewModel = buildViewModel(repo)

        viewModel.loadComments(postId = "p1", viewerUid = "u1")
        advanceUntilIdle()

        viewModel.onInputChanged("Hello")
        viewModel.onSubmitComment()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isSubmitting)
        assertEquals("Hello", viewModel.uiState.value.inputText)
        assertEquals("Network error", viewModel.uiState.value.submitError)
    }

    @Test
    fun loadError_recoversOnRetry() = runTest {
        val repo = FakeCommentRepository().apply {
            loadError = "Timeout"
            seedComments(Comment(id = "c1", postId = "p1", authorId = "u2", text = "Hi"))
        }
        val viewModel = buildViewModel(repo)

        viewModel.loadComments(postId = "p1", viewerUid = "u1")
        advanceUntilIdle()
        assertEquals("Timeout", viewModel.uiState.value.errorMessage)

        repo.loadError = null
        viewModel.retry()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals(listOf("Hi"), viewModel.uiState.value.comments.map { it.text })
    }

    @Test
    fun threadedRepliesCommentLikesAndMentions_workAndEmitMentionNotifications() = runTest {
        val commentRepo = FakeCommentRepository().apply {
            seedComments(
                Comment(
                    id = "c1",
                    postId = "p1",
                    authorId = "u2",
                    text = "Nice photo",
                    createdAtMillis = 100L,
                    authorUsername = "maya",
                ),
            )
        }
        val notificationRepo = FakeNotificationRepository()
        val viewModel = buildViewModel(commentRepo = commentRepo, notificationRepo = notificationRepo)

        viewModel.loadComments(postId = "p1", viewerUid = "u1")
        advanceUntilIdle()

        viewModel.onToggleCommentLike("c1")
        advanceUntilIdle()
        val likedComment = viewModel.uiState.value.comments.first { it.id == "c1" }
        assertTrue(likedComment.isLikedByViewer)
        assertEquals(1, likedComment.likeCount)

        viewModel.onStartReply(likedComment)
        assertEquals("c1", viewModel.uiState.value.replyingToComment?.id)
        assertEquals("@maya ", viewModel.uiState.value.inputText)

        viewModel.onInputChanged("@maya Thanks @al")
        advanceUntilIdle()
        assertEquals(listOf("alex"), viewModel.uiState.value.mentionSuggestions.map { it.username })

        viewModel.onSelectMentionSuggestion("alex")
        assertEquals("@maya Thanks @alex ", viewModel.uiState.value.inputText)

        viewModel.onSubmitComment()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.replyingToComment)
        assertEquals(2, viewModel.uiState.value.comments.size)
        assertTrue(viewModel.uiState.value.comments[1].isReply)
        assertEquals("c1", viewModel.uiState.value.comments[1].parentCommentId)
        assertTrue(notificationRepo.snapshotFor("u3").any { it.type == ActivityType.MENTION && it.postId == "p1" })
    }

    @Test
    fun reportAndBlockCommenter_submitReportAndHideBlockedComments() = runTest {
        val c2 = Comment(id = "c2", postId = "p1", authorId = "u2", text = "Harassment", createdAtMillis = 200L, authorUsername = "maya")
        val c3 = Comment(id = "c3", postId = "p1", authorId = "u3", text = "Great shot", createdAtMillis = 100L, authorUsername = "alex")
        val commentRepo = FakeCommentRepository().apply { seedComments(c2, c3) }
        val safetyRepo = FakeSafetyRepository()
        val viewModel = buildViewModel(commentRepo = commentRepo, safetyRepo = safetyRepo)

        viewModel.loadComments(postId = "p1", viewerUid = "u1")
        advanceUntilIdle()
        assertEquals(listOf("c3", "c2"), viewModel.uiState.value.comments.map { it.id })

        viewModel.onOpenReportComment(c2)
        viewModel.onSubmitCommentReport(ReportReason.HARASSMENT, "Abusive")
        advanceUntilIdle()
        assertEquals(1, safetyRepo.submittedReports.size)
        assertEquals(ReportTargetType.COMMENT, safetyRepo.submittedReports.first().targetType)

        viewModel.onOpenBlockCommentAuthor("u2", "maya")
        viewModel.onConfirmBlockCommentAuthor()
        advanceUntilIdle()
        assertEquals(listOf("c3"), viewModel.uiState.value.comments.map { it.id })
    }
}
