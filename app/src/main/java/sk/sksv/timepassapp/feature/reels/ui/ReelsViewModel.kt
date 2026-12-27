package sk.sksv.timepassapp.feature.reels.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.ActivityType
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.ReportReason
import sk.sksv.timepassapp.core.model.ReportTargetType
import sk.sksv.timepassapp.feature.notifications.domain.usecase.CreateActivityNotificationUseCase
import sk.sksv.timepassapp.feature.post.domain.model.LikeToggleResult
import sk.sksv.timepassapp.feature.post.domain.usecase.GetLikedPostIdsUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.GetSavedPostIdsUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ToggleLikeUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ToggleSavePostUseCase
import sk.sksv.timepassapp.feature.profile.domain.usecase.ToggleFollowUseCase
import sk.sksv.timepassapp.feature.reels.domain.model.ShortVideosPage
import sk.sksv.timepassapp.feature.reels.domain.usecase.GetShortVideosFeedUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ObserveBlockedUserIdsUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ReportContentUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ToggleBlockUserUseCase
import javax.inject.Inject

/** Immutable UI state for the full-screen short videos (Reels) VerticalPager feed. */
data class ReelsUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasLoadedOnce: Boolean = false,
    val items: List<Post> = emptyList(),
    val likedPostIds: Set<String> = emptySet(),
    val savedPostIds: Set<String> = emptySet(),
    val followedAuthorIds: Set<String> = emptySet(),
    val followingLoadingAuthorIds: Set<String> = emptySet(),
    val hasMore: Boolean = false,
    val nextCursorMillis: Long? = null,
    val nextCursorPostId: String? = null,
    val reportTargetPost: Post? = null,
    val isSubmittingReport: Boolean = false,
    val reportError: String? = null,
    val blockTargetAuthorId: String? = null,
    val blockTargetUsername: String = "",
    val isTogglingBlock: Boolean = false,
    val actionFeedback: String? = null,
    val errorMessage: String? = null,
    val loadMoreError: String? = null,
)

@HiltViewModel
class ReelsViewModel @Inject constructor(
    private val getShortVideosFeedUseCase: GetShortVideosFeedUseCase,
    private val getLikedPostIdsUseCase: GetLikedPostIdsUseCase,
    private val toggleLikeUseCase: ToggleLikeUseCase,
    private val getSavedPostIdsUseCase: GetSavedPostIdsUseCase,
    private val toggleSavePostUseCase: ToggleSavePostUseCase,
    private val toggleFollowUseCase: ToggleFollowUseCase,
    private val createActivityNotificationUseCase: CreateActivityNotificationUseCase,
    private val observeBlockedUserIdsUseCase: ObserveBlockedUserIdsUseCase,
    private val toggleBlockUserUseCase: ToggleBlockUserUseCase,
    private val reportContentUseCase: ReportContentUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReelsUiState())
    val uiState: StateFlow<ReelsUiState> = _uiState.asStateFlow()

    private var currentViewerUid: String = ""
    private val pendingDesiredLikes = mutableMapOf<String, Boolean>()
    private val likeSyncJobs = mutableMapOf<String, Job>()
    private val pendingDesiredSaves = mutableMapOf<String, Boolean>()
    private val saveSyncJobs = mutableMapOf<String, Job>()
    private var blockedUsersJob: Job? = null
    private var blockedUserIds: Set<String> = emptySet()
    private var rawItems: List<Post> = emptyList()

    fun onScreenEntered(viewerUid: String) {
        if (viewerUid.isBlank()) return
        if (viewerUid != currentViewerUid || !_uiState.value.hasLoadedOnce) {
            currentViewerUid = viewerUid
            pendingDesiredLikes.clear()
            likeSyncJobs.values.forEach { it.cancel() }
            likeSyncJobs.clear()
            pendingDesiredSaves.clear()
            saveSyncJobs.values.forEach { it.cancel() }
            saveSyncJobs.clear()
            observeBlockedUsers(viewerUid)
            loadInitial()
        } else {
            observeBlockedUsers(viewerUid)
            refreshInternal(showRefreshingIndicator = false)
        }
    }

    private fun observeBlockedUsers(viewerUid: String) {
        blockedUsersJob?.cancel()
        blockedUsersJob = viewModelScope.launch {
            observeBlockedUserIdsUseCase(viewerUid).collect { ids ->
                blockedUserIds = ids
                _uiState.update { state ->
                    state.copy(items = rawItems.filter { it.authorId !in ids })
                }
            }
        }
    }

    fun retry() {
        if (currentViewerUid.isBlank()) return
        loadInitial()
    }

    fun refresh() {
        if (currentViewerUid.isBlank() || _uiState.value.isRefreshing) return
        refreshInternal(showRefreshingIndicator = true)
    }

    fun onDismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun onToggleFollowAuthor(authorId: String) {
        val uid = currentViewerUid
        if (uid.isBlank() || authorId.isBlank() || authorId == uid) return
        if (authorId in _uiState.value.followingLoadingAuthorIds) return

        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    followingLoadingAuthorIds = state.followingLoadingAuthorIds + authorId,
                    errorMessage = null,
                )
            }
            when (val result = toggleFollowUseCase(followerUid = uid, targetUid = authorId)) {
                is AppResult.Success -> {
                    val nowFollowing = result.data
                    _uiState.update { state ->
                        val updatedFollowed = if (nowFollowing) {
                            state.followedAuthorIds + authorId
                        } else {
                            state.followedAuthorIds - authorId
                        }
                        state.copy(
                            followedAuthorIds = updatedFollowed,
                            followingLoadingAuthorIds = state.followingLoadingAuthorIds - authorId,
                        )
                    }
                    if (nowFollowing) {
                        createActivityNotificationUseCase(
                            recipientId = authorId,
                            actorId = uid,
                            type = ActivityType.FOLLOW,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { state ->
                        state.copy(
                            followingLoadingAuthorIds = state.followingLoadingAuthorIds - authorId,
                            errorMessage = result.message,
                        )
                    }
                }
            }
        }
    }

    fun onToggleLike(postId: String) {
        val uid = currentViewerUid
        if (uid.isBlank()) return
        val currentState = _uiState.value
        val targetPost = currentState.items.firstOrNull { it.id == postId } ?: return

        val optimistic = LikeToggleResult.optimisticNext(
            wasLiked = postId in currentState.likedPostIds,
            currentCount = targetPost.likeCount,
        )
        pendingDesiredLikes[postId] = optimistic.isLiked

        _uiState.update { state ->
            state.withUpdatedPostLike(
                postId = postId,
                isLiked = optimistic.isLiked,
                likeCount = optimistic.likeCount,
            ).copy(errorMessage = null)
        }

        if (likeSyncJobs[postId]?.isActive != true) {
            likeSyncJobs[postId] = viewModelScope.launch {
                syncPendingPostLike(
                    postId = postId,
                    postAuthorId = targetPost.authorId,
                    viewerUid = uid,
                )
            }
        }
    }

    fun onDoubleTapLike(postId: String) {
        onToggleLike(postId)
    }

    fun onToggleSave(postId: String) {
        val uid = currentViewerUid
        if (uid.isBlank()) return
        val currentState = _uiState.value
        if (currentState.items.none { it.id == postId }) return

        val desiredSaved = postId !in currentState.savedPostIds
        pendingDesiredSaves[postId] = desiredSaved

        _uiState.update { state ->
            val updatedSaved = if (desiredSaved) {
                state.savedPostIds + postId
            } else {
                state.savedPostIds - postId
            }
            state.copy(savedPostIds = updatedSaved, errorMessage = null)
        }

        if (saveSyncJobs[postId]?.isActive != true) {
            saveSyncJobs[postId] = viewModelScope.launch {
                syncPendingPostSave(postId = postId, viewerUid = uid)
            }
        }
    }

    private suspend fun syncPendingPostSave(postId: String, viewerUid: String) {
        try {
            while (true) {
                val desired = pendingDesiredSaves[postId] ?: break
                val result = toggleSavePostUseCase(postId, viewerUid, desired)
                if (pendingDesiredSaves[postId] != desired) {
                    continue
                }
                pendingDesiredSaves.remove(postId)
                when (result) {
                    is AppResult.Success -> {
                        val syncedSaved = result.data
                        _uiState.update { state ->
                            val updatedSaved = if (syncedSaved) {
                                state.savedPostIds + postId
                            } else {
                                state.savedPostIds - postId
                            }
                            state.copy(savedPostIds = updatedSaved)
                        }
                    }
                    is AppResult.Error -> {
                        _uiState.update { state ->
                            val revertedSaved = if (desired) {
                                state.savedPostIds - postId
                            } else {
                                state.savedPostIds + postId
                            }
                            state.copy(
                                savedPostIds = revertedSaved,
                                errorMessage = result.message,
                            )
                        }
                    }
                }
                break
            }
        } finally {
            saveSyncJobs.remove(postId)
        }
    }

    private suspend fun syncPendingPostLike(
        postId: String,
        postAuthorId: String,
        viewerUid: String,
    ) {
        try {
            while (true) {
                val desired = pendingDesiredLikes[postId] ?: break
                val result = toggleLikeUseCase(postId, viewerUid, desired)
                if (pendingDesiredLikes[postId] != desired) {
                    continue
                }
                pendingDesiredLikes.remove(postId)
                when (result) {
                    is AppResult.Success -> {
                        val synced = result.data
                        _uiState.update { state ->
                            state.withUpdatedPostLike(
                                postId = postId,
                                isLiked = synced.isLiked,
                                likeCount = synced.likeCount,
                            )
                        }
                        if (synced.isLiked) {
                            createActivityNotificationUseCase(
                                recipientId = postAuthorId,
                                actorId = viewerUid,
                                type = ActivityType.LIKE,
                                postId = postId,
                            )
                        }
                    }
                    is AppResult.Error -> {
                        _uiState.update { state ->
                            val currentCount = state.items
                                .firstOrNull { it.id == postId }
                                ?.likeCount ?: 0
                            val revertedLiked = !desired
                            val revertedCount = if (desired) {
                                (currentCount - 1).coerceAtLeast(0)
                            } else {
                                currentCount + 1
                            }
                            state.withUpdatedPostLike(
                                postId = postId,
                                isLiked = revertedLiked,
                                likeCount = revertedCount,
                            ).copy(errorMessage = result.message)
                        }
                    }
                }
                break
            }
        } finally {
            likeSyncJobs.remove(postId)
        }
    }

    fun loadMore() {
        val snapshot = _uiState.value
        val uid = currentViewerUid
        val cursorMillis = snapshot.nextCursorMillis
        val cursorPostId = snapshot.nextCursorPostId
        if (
            uid.isBlank() ||
            !snapshot.hasMore ||
            snapshot.isLoading ||
            snapshot.isRefreshing ||
            snapshot.isLoadingMore ||
            cursorMillis == null ||
            cursorPostId == null
        ) {
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true, loadMoreError = null) }
            when (
                val result = getShortVideosFeedUseCase(
                    viewerUid = uid,
                    cursorMillis = cursorMillis,
                    cursorPostId = cursorPostId,
                )
            ) {
                is AppResult.Success -> {
                    val page = result.data
                    val likedInPage = fetchLikedSet(uid, page.items)
                    val savedInPage = fetchSavedSet(uid, page.items)
                    rawItems = (rawItems + page.items).distinctBy { it.id }
                    _uiState.update { state ->
                        state.copy(
                            isLoadingMore = false,
                            items = rawItems.filter { it.authorId !in blockedUserIds },
                            likedPostIds = state.likedPostIds + likedInPage,
                            savedPostIds = state.savedPostIds + savedInPage,
                            followedAuthorIds = state.followedAuthorIds + page.followedAuthorIds,
                            hasMore = page.hasMore,
                            nextCursorMillis = page.nextCursorMillis,
                            nextCursorPostId = page.nextCursorPostId,
                            loadMoreError = null,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoadingMore = false,
                            loadMoreError = result.message,
                        )
                    }
                }
            }
        }
    }

    private fun loadInitial() {
        val uid = currentViewerUid
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    isRefreshing = false,
                    isLoadingMore = false,
                    errorMessage = null,
                    loadMoreError = null,
                )
            }
            when (val result = getShortVideosFeedUseCase(viewerUid = uid)) {
                is AppResult.Success -> {
                    val page = result.data
                    val likedIds = fetchLikedSet(uid, page.items)
                    val savedIds = fetchSavedSet(uid, page.items)
                    applyFirstPage(page, likedIds, savedIds)
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = result.message,
                        )
                    }
                }
            }
        }
    }

    private fun refreshInternal(showRefreshingIndicator: Boolean) {
        val uid = currentViewerUid
        viewModelScope.launch {
            if (showRefreshingIndicator) {
                _uiState.update {
                    it.copy(
                        isRefreshing = true,
                        errorMessage = null,
                        loadMoreError = null,
                    )
                }
            }
            when (val result = getShortVideosFeedUseCase(viewerUid = uid, forceRefresh = true)) {
                is AppResult.Success -> {
                    val page = result.data
                    val likedIds = fetchLikedSet(uid, page.items)
                    val savedIds = fetchSavedSet(uid, page.items)
                    applyFirstPage(page, likedIds, savedIds)
                }
                is AppResult.Error -> {
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = if (showRefreshingIndicator || state.items.isEmpty()) {
                                result.message
                            } else {
                                state.errorMessage
                            },
                        )
                    }
                }
            }
        }
    }

    private suspend fun fetchLikedSet(uid: String, posts: List<Post>): Set<String> {
        if (posts.isEmpty()) return emptySet()
        return when (val likedResult = getLikedPostIdsUseCase(uid, posts.map { it.id })) {
            is AppResult.Success -> likedResult.data
            is AppResult.Error -> emptySet()
        }
    }

    private suspend fun fetchSavedSet(uid: String, posts: List<Post>): Set<String> {
        if (posts.isEmpty()) return emptySet()
        return when (val savedResult = getSavedPostIdsUseCase(uid, posts.map { it.id })) {
            is AppResult.Success -> savedResult.data
            is AppResult.Error -> emptySet()
        }
    }

    private fun applyFirstPage(page: ShortVideosPage, likedIds: Set<String>, savedIds: Set<String>) {
        rawItems = page.items
        _uiState.update { state ->
            state.copy(
                isLoading = false,
                isRefreshing = false,
                isLoadingMore = false,
                hasLoadedOnce = true,
                items = page.items.filter { it.authorId !in blockedUserIds },
                likedPostIds = likedIds,
                savedPostIds = savedIds,
                followedAuthorIds = page.followedAuthorIds,
                followingLoadingAuthorIds = emptySet(),
                hasMore = page.hasMore,
                nextCursorMillis = page.nextCursorMillis,
                nextCursorPostId = page.nextCursorPostId,
                errorMessage = null,
                loadMoreError = null,
            )
        }
    }

    private fun ReelsUiState.withUpdatedPostLike(
        postId: String,
        isLiked: Boolean,
        likeCount: Int,
    ): ReelsUiState {
        val updatedLiked = if (isLiked) likedPostIds + postId else likedPostIds - postId
        rawItems = rawItems.map { post ->
            if (post.id == postId) post.copy(likeCount = likeCount) else post
        }
        val updatedItems = items.map { post ->
            if (post.id == postId) post.copy(likeCount = likeCount) else post
        }
        return copy(items = updatedItems, likedPostIds = updatedLiked)
    }

    fun onOpenReportReel(post: Post) {
        if (currentViewerUid.isBlank() || post.authorId == currentViewerUid) return
        _uiState.update {
            it.copy(reportTargetPost = post, reportError = null, actionFeedback = null)
        }
    }

    fun onDismissReportReel() {
        if (_uiState.value.isSubmittingReport) return
        _uiState.update { it.copy(reportTargetPost = null, reportError = null) }
    }

    fun onSubmitReelReport(reason: ReportReason, details: String) {
        val uid = currentViewerUid
        val post = _uiState.value.reportTargetPost ?: return
        if (uid.isBlank() || _uiState.value.isSubmittingReport) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingReport = true, reportError = null) }
            when (
                val result = reportContentUseCase(
                    reporterId = uid,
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
                            reportTargetPost = null,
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

    fun onOpenBlockAuthor(authorId: String, username: String) {
        if (currentViewerUid.isBlank() || authorId.isBlank() || authorId == currentViewerUid) return
        _uiState.update {
            it.copy(
                blockTargetAuthorId = authorId,
                blockTargetUsername = username,
                actionFeedback = null,
            )
        }
    }

    fun onDismissBlockAuthor() {
        if (_uiState.value.isTogglingBlock) return
        _uiState.update { it.copy(blockTargetAuthorId = null, blockTargetUsername = "") }
    }

    fun onConfirmBlockAuthor() {
        val uid = currentViewerUid
        val targetAuthorId = _uiState.value.blockTargetAuthorId ?: return
        val label = _uiState.value.blockTargetUsername.ifBlank { "user" }
        if (uid.isBlank() || targetAuthorId == uid || _uiState.value.isTogglingBlock) return

        viewModelScope.launch {
            _uiState.update { it.copy(isTogglingBlock = true) }
            when (val result = toggleBlockUserUseCase(uid, targetAuthorId, block = true)) {
                is AppResult.Success -> {
                    blockedUserIds = blockedUserIds + targetAuthorId
                    _uiState.update {
                        it.copy(
                            isTogglingBlock = false,
                            blockTargetAuthorId = null,
                            blockTargetUsername = "",
                            items = rawItems.filter { post -> post.authorId !in blockedUserIds },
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
