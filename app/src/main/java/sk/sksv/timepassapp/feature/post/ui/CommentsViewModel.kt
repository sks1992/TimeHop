package sk.sksv.timepassapp.feature.post.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.ActivityType
import sk.sksv.timepassapp.core.model.Comment
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.ReportReason
import sk.sksv.timepassapp.core.model.ReportTargetType
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.notifications.domain.usecase.CreateActivityNotificationUseCase
import sk.sksv.timepassapp.feature.post.domain.model.LikeToggleResult
import sk.sksv.timepassapp.feature.post.domain.usecase.AddCommentReplyUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.AddCommentUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.DeleteCommentUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ExtractMentionsUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.GetPostByIdUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.GetPostCommentsUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.SuggestMentionUsersUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ToggleCommentLikeUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ObserveBlockedUserIdsUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ReportContentUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ToggleBlockUserUseCase
import sk.sksv.timepassapp.feature.search.domain.usecase.GetUserByUsernameUseCase
import javax.inject.Inject

/** Immutable UI state for threaded comments, replies, `@mention` suggestions, safety actions, and likes. */
data class CommentsUiState(
    val viewerUid: String = "",
    val postAuthorId: String = "",
    val isLoading: Boolean = true,
    val comments: List<Comment> = emptyList(),
    val inputText: String = "",
    val replyingToComment: Comment? = null,
    val mentionSuggestions: List<User> = emptyList(),
    val likingCommentIds: Set<String> = emptySet(),
    val isSubmitting: Boolean = false,
    val deletingCommentId: String? = null,
    val reportTargetComment: Comment? = null,
    val isSubmittingReport: Boolean = false,
    val reportError: String? = null,
    val blockTargetAuthorId: String? = null,
    val blockTargetUsername: String = "",
    val isTogglingBlock: Boolean = false,
    val actionFeedback: String? = null,
    val errorMessage: String? = null,
    val submitError: String? = null,
    val deleteError: String? = null,
) {
    fun canDeleteComment(comment: Comment): Boolean {
        if (viewerUid.isBlank()) return false
        return comment.authorId == viewerUid || (postAuthorId.isNotBlank() && postAuthorId == viewerUid)
    }
}

private data class CommentsTarget(
    val postId: String,
    val viewerUid: String,
    val reloadNonce: Int = 0,
)

private sealed interface CommentsStreamEvent {
    data class CommentsLoaded(val result: AppResult<List<Comment>>) : CommentsStreamEvent
    data class PostLoaded(val result: AppResult<Post>) : CommentsStreamEvent
    data class BlockedUsersLoaded(val blockedIds: Set<String>) : CommentsStreamEvent
}

@HiltViewModel
class CommentsViewModel @Inject constructor(
    private val getPostCommentsUseCase: GetPostCommentsUseCase,
    private val getPostByIdUseCase: GetPostByIdUseCase,
    private val addCommentUseCase: AddCommentUseCase,
    private val addCommentReplyUseCase: AddCommentReplyUseCase,
    private val toggleCommentLikeUseCase: ToggleCommentLikeUseCase,
    private val deleteCommentUseCase: DeleteCommentUseCase,
    private val extractMentionsUseCase: ExtractMentionsUseCase,
    private val suggestMentionUsersUseCase: SuggestMentionUsersUseCase,
    private val getUserByUsernameUseCase: GetUserByUsernameUseCase,
    private val createActivityNotificationUseCase: CreateActivityNotificationUseCase,
    private val observeBlockedUserIdsUseCase: ObserveBlockedUserIdsUseCase,
    private val toggleBlockUserUseCase: ToggleBlockUserUseCase,
    private val reportContentUseCase: ReportContentUseCase,
) : ViewModel() {

    private val targetFlow = MutableStateFlow<CommentsTarget?>(null)

    private val _uiState = MutableStateFlow(CommentsUiState())
    val uiState: StateFlow<CommentsUiState> = _uiState.asStateFlow()

    private var mentionSearchJob: Job? = null
    private var blockedUserIds: Set<String> = emptySet()
    private var rawComments: List<Comment> = emptyList()

    init {
        observeComments()
    }

    fun loadComments(postId: String, viewerUid: String) {
        val current = targetFlow.value
        if (current != null && current.postId == postId && current.viewerUid == viewerUid) {
            return
        }
        _uiState.update { it.copy(viewerUid = viewerUid, deleteError = null) }
        targetFlow.value = CommentsTarget(postId = postId, viewerUid = viewerUid)
    }

    fun retry() {
        val current = targetFlow.value ?: return
        targetFlow.value = current.copy(reloadNonce = current.reloadNonce + 1)
    }

    fun onStartReply(comment: Comment) {
        val mentionTarget = comment.authorUsername.trim()
        val prefilledInput = if (mentionTarget.isNotBlank()) "@$mentionTarget " else ""
        _uiState.update {
            it.copy(
                replyingToComment = comment,
                inputText = prefilledInput,
                mentionSuggestions = emptyList(),
                submitError = null,
            )
        }
    }

    fun onCancelReply() {
        _uiState.update { it.copy(replyingToComment = null, submitError = null) }
    }

    fun onInputChanged(value: String) {
        val bounded = if (value.length > AddCommentUseCase.MAX_COMMENT_LENGTH) {
            value.take(AddCommentUseCase.MAX_COMMENT_LENGTH)
        } else {
            value
        }
        _uiState.update { it.copy(inputText = bounded, submitError = null) }
        refreshMentionSuggestions(bounded)
    }

    fun onSelectMentionSuggestion(username: String) {
        val updated = extractMentionsUseCase.applyMentionSuggestion(_uiState.value.inputText, username)
        val bounded = updated.take(AddCommentUseCase.MAX_COMMENT_LENGTH)
        _uiState.update {
            it.copy(
                inputText = bounded,
                mentionSuggestions = emptyList(),
                submitError = null,
            )
        }
    }

    private fun refreshMentionSuggestions(text: String) {
        val prefix = extractMentionsUseCase.activeMentionPrefix(text)
        mentionSearchJob?.cancel()
        if (prefix == null) {
            _uiState.update { it.copy(mentionSuggestions = emptyList()) }
            return
        }
        val viewerUid = _uiState.value.viewerUid
        mentionSearchJob = viewModelScope.launch {
            when (val result = suggestMentionUsersUseCase(prefix, excludeUid = viewerUid)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(mentionSuggestions = result.data) }
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(mentionSuggestions = emptyList()) }
                }
            }
        }
    }

    fun onToggleCommentLike(commentId: String) {
        val target = targetFlow.value ?: return
        val currentState = _uiState.value
        if (commentId in currentState.likingCommentIds) return
        val comment = currentState.comments.firstOrNull { it.id == commentId } ?: return

        val optimistic = LikeToggleResult.optimisticNext(
            wasLiked = comment.isLikedByViewer,
            currentCount = comment.likeCount,
        )
        _uiState.update { state ->
            state.copy(
                likingCommentIds = state.likingCommentIds + commentId,
                submitError = null,
                comments = state.comments.map { item ->
                    if (item.id == commentId) {
                        item.copy(
                            isLikedByViewer = optimistic.isLiked,
                            likeCount = optimistic.likeCount,
                        )
                    } else {
                        item
                    }
                },
            )
        }

        viewModelScope.launch {
            when (val result = toggleCommentLikeUseCase(target.postId, commentId, target.viewerUid)) {
                is AppResult.Success -> {
                    val synced = result.data
                    _uiState.update { state ->
                        state.copy(
                            likingCommentIds = state.likingCommentIds - commentId,
                            comments = state.comments.map { item ->
                                if (item.id == commentId) {
                                    item.copy(
                                        isLikedByViewer = synced.isLiked,
                                        likeCount = synced.likeCount,
                                    )
                                } else {
                                    item
                                }
                            },
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { state ->
                        state.copy(
                            likingCommentIds = state.likingCommentIds - commentId,
                            submitError = result.message,
                            comments = state.comments.map { item ->
                                if (item.id == commentId) {
                                    item.copy(
                                        isLikedByViewer = comment.isLikedByViewer,
                                        likeCount = comment.likeCount,
                                    )
                                } else {
                                    item
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    fun onSubmitComment() {
        val target = targetFlow.value ?: return
        val currentState = _uiState.value
        if (currentState.isSubmitting) return

        val textSnapshot = currentState.inputText
        val replyTarget = currentState.replyingToComment
        val rootParentId = replyTarget?.let {
            it.parentCommentId?.takeIf { p -> p.isNotBlank() } ?: it.id
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSubmitting = true,
                    submitError = null,
                    deleteError = null,
                    mentionSuggestions = emptyList(),
                )
            }
            val submitResult = if (rootParentId != null) {
                addCommentReplyUseCase(
                    postId = target.postId,
                    parentCommentId = rootParentId,
                    authorId = target.viewerUid,
                    text = textSnapshot,
                    replyToUsername = replyTarget.authorUsername,
                )
            } else {
                addCommentUseCase(target.postId, target.viewerUid, textSnapshot)
            }

            when (submitResult) {
                is AppResult.Success -> {
                    val created = submitResult.data
                    _uiState.update { state ->
                        val withNew = if (state.comments.any { it.id == created.id }) {
                            state.comments
                        } else {
                            GetPostCommentsUseCase.orderCommentsAsThreads(state.comments + created)
                        }
                        state.copy(
                            comments = withNew,
                            inputText = "",
                            replyingToComment = null,
                            isSubmitting = false,
                            submitError = null,
                        )
                    }
                    emitCommentAndMentionNotifications(
                        postId = target.postId,
                        viewerUid = target.viewerUid,
                        postAuthorId = _uiState.value.postAuthorId,
                        commentText = created.text,
                    )
                }
                is AppResult.Error -> {
                    _uiState.update { state ->
                        state.copy(
                            isSubmitting = false,
                            submitError = submitResult.message,
                        )
                    }
                }
            }
        }
    }

    private suspend fun emitCommentAndMentionNotifications(
        postId: String,
        viewerUid: String,
        postAuthorId: String,
        commentText: String,
    ) {
        if (postAuthorId.isNotBlank()) {
            createActivityNotificationUseCase(
                recipientId = postAuthorId,
                actorId = viewerUid,
                type = ActivityType.COMMENT,
                postId = postId,
                commentText = commentText,
            )
        }
        val mentionedHandles = extractMentionsUseCase(commentText)
        for (username in mentionedHandles) {
            val user = (getUserByUsernameUseCase(username) as? AppResult.Success)?.data ?: continue
            if (user.uid.isNotBlank() && user.uid != viewerUid && user.uid != postAuthorId) {
                createActivityNotificationUseCase(
                    recipientId = user.uid,
                    actorId = viewerUid,
                    type = ActivityType.MENTION,
                    postId = postId,
                    commentText = commentText,
                )
            }
        }
    }

    fun onDeleteComment(commentId: String) {
        val target = targetFlow.value ?: return
        if (_uiState.value.deletingCommentId != null) return

        viewModelScope.launch {
            _uiState.update { it.copy(deletingCommentId = commentId, deleteError = null) }
            when (val result = deleteCommentUseCase(target.postId, commentId, target.viewerUid)) {
                is AppResult.Success -> {
                    rawComments = rawComments.filterNot {
                        it.id == commentId || it.parentCommentId == commentId
                    }
                    _uiState.update { state ->
                        state.copy(
                            deletingCommentId = null,
                            deleteError = null,
                            comments = rawComments.filter { it.authorId !in blockedUserIds },
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { state ->
                        state.copy(
                            deletingCommentId = null,
                            deleteError = result.message,
                        )
                    }
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeComments() {
        targetFlow
            .flatMapLatest { target ->
                if (target == null) {
                    flowOf(null)
                } else {
                    _uiState.update {
                        it.copy(
                            viewerUid = target.viewerUid,
                            isLoading = true,
                            errorMessage = null,
                        )
                    }
                    merge(
                        getPostCommentsUseCase(target.postId, target.viewerUid)
                            .map { CommentsStreamEvent.CommentsLoaded(it) },
                        getPostByIdUseCase(target.postId)
                            .map { CommentsStreamEvent.PostLoaded(it) },
                        observeBlockedUserIdsUseCase(target.viewerUid)
                            .map { CommentsStreamEvent.BlockedUsersLoaded(it) },
                    )
                }
            }
            .onEach { event ->
                when (event) {
                    null -> Unit
                    is CommentsStreamEvent.CommentsLoaded -> {
                        when (val result = event.result) {
                            is AppResult.Success -> {
                                rawComments = result.data
                                _uiState.update { state ->
                                    state.copy(
                                        isLoading = false,
                                        comments = rawComments.filter { it.authorId !in blockedUserIds },
                                        errorMessage = null,
                                    )
                                }
                            }
                            is AppResult.Error -> {
                                _uiState.update { state ->
                                    state.copy(
                                        isLoading = false,
                                        errorMessage = result.message,
                                    )
                                }
                            }
                        }
                    }
                    is CommentsStreamEvent.PostLoaded -> {
                        if (event.result is AppResult.Success) {
                            _uiState.update { state ->
                                state.copy(postAuthorId = event.result.data.authorId)
                            }
                        }
                    }
                    is CommentsStreamEvent.BlockedUsersLoaded -> {
                        blockedUserIds = event.blockedIds
                        _uiState.update { state ->
                            state.copy(
                                comments = rawComments.filter { it.authorId !in blockedUserIds },
                            )
                        }
                    }
                }
            }
            .launchIn(viewModelScope)
    }

    fun onOpenReportComment(comment: Comment) {
        val viewer = targetFlow.value?.viewerUid.orEmpty()
        if (viewer.isBlank() || comment.authorId == viewer) return
        _uiState.update {
            it.copy(reportTargetComment = comment, reportError = null, actionFeedback = null)
        }
    }

    fun onDismissReportComment() {
        if (_uiState.value.isSubmittingReport) return
        _uiState.update { it.copy(reportTargetComment = null, reportError = null) }
    }

    fun onSubmitCommentReport(reason: ReportReason, details: String) {
        val target = targetFlow.value ?: return
        val comment = _uiState.value.reportTargetComment ?: return
        if (_uiState.value.isSubmittingReport) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingReport = true, reportError = null) }
            when (
                val result = reportContentUseCase(
                    reporterId = target.viewerUid,
                    targetType = ReportTargetType.COMMENT,
                    targetId = "${target.postId}/${comment.id}",
                    targetAuthorId = comment.authorId,
                    reason = reason,
                    details = details,
                )
            ) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmittingReport = false,
                            reportTargetComment = null,
                            reportError = null,
                            actionFeedback = "Comment reported. Thanks for helping keep TimeHop safe.",
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSubmittingReport = false,
                            reportError = result.message,
                        )
                    }
                }
            }
        }
    }

    fun onOpenBlockCommentAuthor(authorId: String, username: String) {
        val viewer = targetFlow.value?.viewerUid.orEmpty()
        if (viewer.isBlank() || authorId.isBlank() || authorId == viewer) return
        _uiState.update {
            it.copy(
                blockTargetAuthorId = authorId,
                blockTargetUsername = username,
                actionFeedback = null,
            )
        }
    }

    fun onDismissBlockCommentAuthor() {
        if (_uiState.value.isTogglingBlock) return
        _uiState.update { it.copy(blockTargetAuthorId = null, blockTargetUsername = "") }
    }

    fun onConfirmBlockCommentAuthor() {
        val target = targetFlow.value ?: return
        val targetAuthorId = _uiState.value.blockTargetAuthorId ?: return
        val label = _uiState.value.blockTargetUsername.ifBlank { "user" }
        if (targetAuthorId == target.viewerUid || _uiState.value.isTogglingBlock) return

        viewModelScope.launch {
            _uiState.update { it.copy(isTogglingBlock = true) }
            when (val result = toggleBlockUserUseCase(target.viewerUid, targetAuthorId, block = true)) {
                is AppResult.Success -> {
                    blockedUserIds = blockedUserIds + targetAuthorId
                    _uiState.update {
                        it.copy(
                            isTogglingBlock = false,
                            blockTargetAuthorId = null,
                            blockTargetUsername = "",
                            comments = rawComments.filter { c -> c.authorId !in blockedUserIds },
                            actionFeedback = "Blocked @$label",
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isTogglingBlock = false,
                            blockTargetAuthorId = null,
                            blockTargetUsername = "",
                            actionFeedback = result.message,
                        )
                    }
                }
            }
        }
    }

    fun onDismissActionFeedback() {
        _uiState.update { it.copy(actionFeedback = null) }
    }
}
