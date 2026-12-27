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
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.ReportReason
import sk.sksv.timepassapp.core.model.ReportTargetType
import sk.sksv.timepassapp.feature.create.domain.validation.PostValidator
import sk.sksv.timepassapp.feature.notifications.domain.usecase.CreateActivityNotificationUseCase
import sk.sksv.timepassapp.feature.post.domain.model.LikeToggleResult
import sk.sksv.timepassapp.feature.post.domain.usecase.DeletePostUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.GetPostByIdUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ObservePostLikeStatusUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ObservePostSavedStatusUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ToggleLikeUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ToggleSavePostUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.UpdatePostCaptionUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ObserveBlockedUserIdsUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ReportContentUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ToggleBlockUserUseCase
import javax.inject.Inject

/** UI state for viewing a single post, liking/saving, editing caption, reporting/blocking, and deleting. */
data class PostDetailUiState(
    val isLoading: Boolean = true,
    val post: Post? = null,
    val isOwnPost: Boolean = false,
    val isAuthorBlocked: Boolean = false,
    val isLiked: Boolean = false,
    val isTogglingLike: Boolean = false,
    val isSaved: Boolean = false,
    val isEditingCaption: Boolean = false,
    val editCaptionInput: String = "",
    val editCaptionError: String? = null,
    val isSavingCaption: Boolean = false,
    val isDeleting: Boolean = false,
    val isDeleted: Boolean = false,
    val isReportDialogOpen: Boolean = false,
    val isSubmittingReport: Boolean = false,
    val reportError: String? = null,
    val isBlockDialogOpen: Boolean = false,
    val isTogglingBlock: Boolean = false,
    val actionFeedback: String? = null,
    val errorMessage: String? = null,
    val deleteError: String? = null,
    val likeError: String? = null,
    val saveError: String? = null,
)

private data class PostDetailTarget(
    val postId: String,
    val viewerUid: String,
    val reloadNonce: Int = 0,
)

private sealed interface DetailStreamEvent {
    data class PostUpdate(val result: AppResult<Post>) : DetailStreamEvent
    data class LikeUpdate(val result: AppResult<Boolean>) : DetailStreamEvent
    data class SavedUpdate(val result: AppResult<Boolean>) : DetailStreamEvent
    data class BlockedUsersUpdate(val blockedUserIds: Set<String>) : DetailStreamEvent
}

@HiltViewModel
class PostDetailViewModel @Inject constructor(
    private val getPostByIdUseCase: GetPostByIdUseCase,
    private val updatePostCaptionUseCase: UpdatePostCaptionUseCase,
    private val deletePostUseCase: DeletePostUseCase,
    private val observePostLikeStatusUseCase: ObservePostLikeStatusUseCase,
    private val toggleLikeUseCase: ToggleLikeUseCase,
    private val observePostSavedStatusUseCase: ObservePostSavedStatusUseCase,
    private val toggleSavePostUseCase: ToggleSavePostUseCase,
    private val createActivityNotificationUseCase: CreateActivityNotificationUseCase,
    private val observeBlockedUserIdsUseCase: ObserveBlockedUserIdsUseCase,
    private val toggleBlockUserUseCase: ToggleBlockUserUseCase,
    private val reportContentUseCase: ReportContentUseCase,
) : ViewModel() {

    private val targetFlow = MutableStateFlow<PostDetailTarget?>(null)
    private var latestBlockedUserIds: Set<String> = emptySet()

    private val _uiState = MutableStateFlow(PostDetailUiState())
    val uiState: StateFlow<PostDetailUiState> = _uiState.asStateFlow()

    private var pendingDesiredLike: Boolean? = null
    private var likeSyncJob: Job? = null
    private var pendingDesiredSave: Boolean? = null
    private var saveSyncJob: Job? = null

    init {
        observePost()
    }

    fun loadPost(postId: String, viewerUid: String) {
        val current = targetFlow.value
        if (current != null && current.postId == postId && current.viewerUid == viewerUid) {
            return
        }
        pendingDesiredLike = null
        likeSyncJob?.cancel()
        pendingDesiredSave = null
        saveSyncJob?.cancel()
        targetFlow.value = PostDetailTarget(postId = postId, viewerUid = viewerUid)
    }

    fun retry() {
        val current = targetFlow.value ?: return
        targetFlow.value = current.copy(reloadNonce = current.reloadNonce + 1)
    }

    fun onToggleLike() {
        val target = targetFlow.value ?: return
        val currentState = _uiState.value
        val currentPost = currentState.post ?: return
        if (currentState.isDeleting || currentState.isDeleted) return

        val optimistic = LikeToggleResult.optimisticNext(
            wasLiked = currentState.isLiked,
            currentCount = currentPost.likeCount,
        )
        pendingDesiredLike = optimistic.isLiked

        // Apply UI change synchronously so rapid heart taps and double-taps feel instant.
        _uiState.update { state ->
            state.copy(
                isTogglingLike = true,
                isLiked = optimistic.isLiked,
                post = state.post?.copy(likeCount = optimistic.likeCount),
                likeError = null,
            )
        }

        if (likeSyncJob?.isActive != true) {
            likeSyncJob = viewModelScope.launch {
                syncPendingLike(target)
            }
        }
    }

    fun onDoubleTapLike() {
        onToggleLike()
    }

    fun onToggleSave() {
        val target = targetFlow.value ?: return
        val currentState = _uiState.value
        if (currentState.post == null || currentState.isDeleting || currentState.isDeleted) return

        val desiredSaved = !currentState.isSaved
        pendingDesiredSave = desiredSaved
        _uiState.update { it.copy(isSaved = desiredSaved, saveError = null) }

        if (saveSyncJob?.isActive != true) {
            saveSyncJob = viewModelScope.launch {
                syncPendingSave(target)
            }
        }
    }

    fun onStartEditCaption() {
        val currentState = _uiState.value
        val currentPost = currentState.post ?: return
        if (!currentState.isOwnPost || currentState.isDeleting || currentState.isDeleted) return
        _uiState.update {
            it.copy(
                isEditingCaption = true,
                editCaptionInput = currentPost.caption,
                editCaptionError = null,
            )
        }
    }

    fun onEditCaptionChanged(value: String) {
        _uiState.update {
            it.copy(
                editCaptionInput = value,
                editCaptionError = null,
            )
        }
    }

    fun onDismissEditCaption() {
        if (_uiState.value.isSavingCaption) return
        _uiState.update {
            it.copy(
                isEditingCaption = false,
                editCaptionError = null,
            )
        }
    }

    fun onSaveCaption() {
        val target = targetFlow.value ?: return
        val currentState = _uiState.value
        if (!currentState.isEditingCaption || currentState.isSavingCaption || currentState.isDeleting) return

        val normalizedCaption = PostValidator.normalizeCaption(currentState.editCaptionInput)
        val captionError = PostValidator.validateCaption(normalizedCaption)
        if (captionError != null) {
            _uiState.update { it.copy(editCaptionError = captionError) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSavingCaption = true, editCaptionError = null) }
            when (
                val result = updatePostCaptionUseCase(
                    postId = target.postId,
                    requesterId = target.viewerUid,
                    caption = normalizedCaption,
                )
            ) {
                is AppResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            isSavingCaption = false,
                            isEditingCaption = false,
                            editCaptionError = null,
                            post = state.post?.copy(caption = normalizedCaption),
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { state ->
                        state.copy(
                            isSavingCaption = false,
                            editCaptionError = result.message,
                        )
                    }
                }
            }
        }
    }

    fun onDeleteConfirmed() {
        val target = targetFlow.value ?: return
        val currentState = _uiState.value
        if (currentState.isDeleting || currentState.isDeleted) return

        viewModelScope.launch {
            _uiState.update { it.copy(isDeleting = true, deleteError = null) }
            when (val result = deletePostUseCase(target.postId, target.viewerUid)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(isDeleting = false, isDeleted = true, deleteError = null)
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(isDeleting = false, deleteError = result.message)
                    }
                }
            }
        }
    }

    private suspend fun syncPendingLike(target: PostDetailTarget) {
        while (true) {
            val desired = pendingDesiredLike ?: break
            val result = toggleLikeUseCase(target.postId, target.viewerUid, desired)
            if (pendingDesiredLike != desired) {
                continue
            }
            pendingDesiredLike = null
            when (result) {
                is AppResult.Success -> {
                    val synced = result.data
                    _uiState.update { state ->
                        state.copy(
                            isTogglingLike = false,
                            isLiked = synced.isLiked,
                            post = state.post?.copy(likeCount = synced.likeCount),
                            likeError = null,
                        )
                    }
                    val postAuthorId = _uiState.value.post?.authorId.orEmpty()
                    if (synced.isLiked && postAuthorId.isNotBlank()) {
                        createActivityNotificationUseCase(
                            recipientId = postAuthorId,
                            actorId = target.viewerUid,
                            type = ActivityType.LIKE,
                            postId = target.postId,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { state ->
                        val revertedLiked = !desired
                        val currentCount = state.post?.likeCount ?: 0
                        val revertedCount = if (desired) {
                            (currentCount - 1).coerceAtLeast(0)
                        } else {
                            currentCount + 1
                        }
                        state.copy(
                            isTogglingLike = false,
                            isLiked = revertedLiked,
                            post = state.post?.copy(likeCount = revertedCount),
                            likeError = result.message,
                        )
                    }
                }
            }
            break
        }
    }

    private suspend fun syncPendingSave(target: PostDetailTarget) {
        while (true) {
            val desired = pendingDesiredSave ?: break
            val result = toggleSavePostUseCase(target.postId, target.viewerUid, desired)
            if (pendingDesiredSave != desired) {
                continue
            }
            pendingDesiredSave = null
            when (result) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isSaved = result.data, saveError = null) }
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isSaved = !desired, saveError = result.message) }
                }
            }
            break
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observePost() {
        targetFlow
            .flatMapLatest { target ->
                if (target == null) {
                    flowOf(null)
                } else {
                    _uiState.update {
                        it.copy(
                            isLoading = true,
                            errorMessage = null,
                            deleteError = null,
                            likeError = null,
                            saveError = null,
                        )
                    }
                    merge(
                        getPostByIdUseCase(target.postId).map { DetailStreamEvent.PostUpdate(it) },
                        observePostLikeStatusUseCase(target.postId, target.viewerUid)
                            .map { DetailStreamEvent.LikeUpdate(it) },
                        observePostSavedStatusUseCase(target.postId, target.viewerUid)
                            .map { DetailStreamEvent.SavedUpdate(it) },
                        observeBlockedUserIdsUseCase(target.viewerUid)
                            .map { DetailStreamEvent.BlockedUsersUpdate(it) },
                    )
                }
            }
            .onEach { event ->
                val target = targetFlow.value ?: return@onEach
                when (event) {
                    null -> Unit
                    is DetailStreamEvent.PostUpdate -> handlePostUpdate(event.result, target.viewerUid)
                    is DetailStreamEvent.LikeUpdate -> handleLikeUpdate(event.result)
                    is DetailStreamEvent.SavedUpdate -> handleSavedUpdate(event.result)
                    is DetailStreamEvent.BlockedUsersUpdate -> handleBlockedUsersUpdate(event.blockedUserIds)
                }
            }
            .launchIn(viewModelScope)
    }

    private fun handlePostUpdate(result: AppResult<Post>, viewerUid: String) {
        when (result) {
            is AppResult.Success -> {
                val serverPost = result.data
                _uiState.update { current ->
                    // Keep optimistic likeCount while a toggle transaction is in flight.
                    val postToShow = if (pendingDesiredLike != null && current.post != null) {
                        serverPost.copy(likeCount = current.post.likeCount)
                    } else {
                        serverPost
                    }
                    current.copy(
                        isLoading = false,
                        post = postToShow,
                        isOwnPost = serverPost.authorId == viewerUid,
                        isAuthorBlocked = serverPost.authorId in latestBlockedUserIds,
                        errorMessage = null,
                    )
                }
            }
            is AppResult.Error -> {
                _uiState.update { current ->
                    if (current.isDeleted) {
                        current
                    } else {
                        current.copy(
                            isLoading = false,
                            errorMessage = result.message,
                        )
                    }
                }
            }
        }
    }

    private fun handleLikeUpdate(result: AppResult<Boolean>) {
        if (result is AppResult.Success) {
            _uiState.update { current ->
                if (pendingDesiredLike != null) {
                    current
                } else {
                    current.copy(isLiked = result.data)
                }
            }
        }
    }

    private fun handleSavedUpdate(result: AppResult<Boolean>) {
        if (result is AppResult.Success) {
            _uiState.update { current ->
                if (pendingDesiredSave != null) {
                    current
                } else {
                    current.copy(isSaved = result.data)
                }
            }
        }
    }

    private fun handleBlockedUsersUpdate(blockedUserIds: Set<String>) {
        latestBlockedUserIds = blockedUserIds
        _uiState.update { current ->
            val authorId = current.post?.authorId.orEmpty()
            current.copy(isAuthorBlocked = authorId.isNotBlank() && authorId in blockedUserIds)
        }
    }

    fun onOpenReportDialog() {
        val state = _uiState.value
        if (state.post == null || state.isOwnPost) return
        _uiState.update { it.copy(isReportDialogOpen = true, reportError = null, actionFeedback = null) }
    }

    fun onDismissReportDialog() {
        if (_uiState.value.isSubmittingReport) return
        _uiState.update { it.copy(isReportDialogOpen = false, reportError = null) }
    }

    fun onSubmitReport(reason: ReportReason, details: String) {
        val target = targetFlow.value ?: return
        val post = _uiState.value.post ?: return
        if (_uiState.value.isSubmittingReport) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingReport = true, reportError = null) }
            when (
                val result = reportContentUseCase(
                    reporterId = target.viewerUid,
                    targetType = ReportTargetType.POST,
                    targetId = post.id,
                    targetAuthorId = post.authorId,
                    reason = reason,
                    details = details,
                )
            ) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmittingReport = false,
                            isReportDialogOpen = false,
                            reportError = null,
                            actionFeedback = "Report submitted. Thanks for helping keep TimeHop safe.",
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

    fun onOpenBlockDialog() {
        val state = _uiState.value
        if (state.post == null || state.isOwnPost) return
        _uiState.update { it.copy(isBlockDialogOpen = true, actionFeedback = null) }
    }

    fun onDismissBlockDialog() {
        if (_uiState.value.isTogglingBlock) return
        _uiState.update { it.copy(isBlockDialogOpen = false) }
    }

    fun onConfirmToggleBlock() {
        val target = targetFlow.value ?: return
        val post = _uiState.value.post ?: return
        if (post.authorId == target.viewerUid || _uiState.value.isTogglingBlock) return
        val shouldBlock = !_uiState.value.isAuthorBlocked

        viewModelScope.launch {
            _uiState.update { it.copy(isTogglingBlock = true, errorMessage = null) }
            when (val result = toggleBlockUserUseCase(target.viewerUid, post.authorId, shouldBlock)) {
                is AppResult.Success -> {
                    val label = post.authorUsername.ifBlank { post.authorDisplayName.ifBlank { "user" } }
                    _uiState.update {
                        it.copy(
                            isTogglingBlock = false,
                            isBlockDialogOpen = false,
                            isAuthorBlocked = result.data,
                            actionFeedback = if (result.data) "Blocked @$label" else "Unblocked @$label",
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isTogglingBlock = false,
                            isBlockDialogOpen = false,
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
