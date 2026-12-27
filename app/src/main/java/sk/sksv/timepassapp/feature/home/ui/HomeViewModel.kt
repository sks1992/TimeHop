package sk.sksv.timepassapp.feature.home.ui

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
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.ReportReason
import sk.sksv.timepassapp.core.model.ReportTargetType
import sk.sksv.timepassapp.core.model.StoryGroup
import sk.sksv.timepassapp.feature.chat.domain.usecase.ObserveChatUnreadCountUseCase
import sk.sksv.timepassapp.feature.create.domain.model.MediaUploadProgress
import sk.sksv.timepassapp.feature.create.domain.model.PendingUpload
import sk.sksv.timepassapp.feature.create.domain.model.UploadJobStatus
import sk.sksv.timepassapp.feature.create.domain.usecase.ManagePendingUploadUseCase
import sk.sksv.timepassapp.feature.create.domain.usecase.ObservePendingUploadsUseCase
import sk.sksv.timepassapp.feature.create.domain.usecase.ValidateAndUploadMediaUseCase
import sk.sksv.timepassapp.feature.home.domain.model.FeedSectionType
import sk.sksv.timepassapp.feature.home.domain.model.HomeFeedItem
import sk.sksv.timepassapp.feature.home.domain.model.HomeFeedPage
import sk.sksv.timepassapp.feature.home.domain.usecase.GetHomeFeedUseCase
import sk.sksv.timepassapp.feature.home.domain.usecase.RefreshHomeFeedUseCase
import sk.sksv.timepassapp.feature.notifications.domain.usecase.CreateActivityNotificationUseCase
import sk.sksv.timepassapp.feature.notifications.domain.usecase.ObserveUnreadNotificationsCountUseCase
import sk.sksv.timepassapp.feature.post.domain.model.LikeToggleResult
import sk.sksv.timepassapp.feature.post.domain.usecase.GetLikedPostIdsUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.GetSavedPostIdsUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ToggleLikeUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ToggleSavePostUseCase
import sk.sksv.timepassapp.feature.profile.domain.usecase.GetUserProfileUseCase
import sk.sksv.timepassapp.feature.profile.domain.usecase.ToggleFollowUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ObserveBlockedUserIdsUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ReportContentUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ToggleBlockUserUseCase
import sk.sksv.timepassapp.feature.stories.domain.usecase.GetActiveStoriesUseCase
import sk.sksv.timepassapp.feature.stories.domain.usecase.PublishStoryUseCase
import javax.inject.Inject

/** Immutable UI state for the prioritized + discovery TimeHop Home feed screen. */
data class HomeUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasLoadedOnce: Boolean = false,
    val isFollowingAnyUsers: Boolean = false,
    val items: List<HomeFeedItem> = emptyList(),
    val likedPostIds: Set<String> = emptySet(),
    val savedPostIds: Set<String> = emptySet(),
    val unreadNotificationsCount: Int = 0,
    val unreadMessagesCount: Int = 0,
    val viewerDisplayName: String = "",
    val viewerPhotoUrl: String? = null,
    val storyGroups: List<StoryGroup> = emptyList(),
    val storyUploadProgress: Int? = null,
    val storyUploadError: String? = null,
    val pendingUploads: List<PendingUpload> = emptyList(),
    val followedDiscoveryAuthorIds: Set<String> = emptySet(),
    val followingLoadingAuthorIds: Set<String> = emptySet(),
    val hasMore: Boolean = false,
    val nextCursorSection: FeedSectionType? = null,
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
class HomeViewModel @Inject constructor(
    private val getHomeFeedUseCase: GetHomeFeedUseCase,
    private val refreshHomeFeedUseCase: RefreshHomeFeedUseCase,
    private val getLikedPostIdsUseCase: GetLikedPostIdsUseCase,
    private val toggleLikeUseCase: ToggleLikeUseCase,
    private val getSavedPostIdsUseCase: GetSavedPostIdsUseCase,
    private val toggleSavePostUseCase: ToggleSavePostUseCase,
    private val toggleFollowUseCase: ToggleFollowUseCase,
    private val observeUnreadNotificationsCountUseCase: ObserveUnreadNotificationsCountUseCase,
    private val createActivityNotificationUseCase: CreateActivityNotificationUseCase,
    private val getActiveStoriesUseCase: GetActiveStoriesUseCase,
    private val validateAndUploadMediaUseCase: ValidateAndUploadMediaUseCase,
    private val publishStoryUseCase: PublishStoryUseCase,
    private val getUserProfileUseCase: GetUserProfileUseCase,
    private val observeChatUnreadCountUseCase: ObserveChatUnreadCountUseCase,
    private val observePendingUploadsUseCase: ObservePendingUploadsUseCase,
    private val managePendingUploadUseCase: ManagePendingUploadUseCase,
    private val observeBlockedUserIdsUseCase: ObserveBlockedUserIdsUseCase,
    private val toggleBlockUserUseCase: ToggleBlockUserUseCase,
    private val reportContentUseCase: ReportContentUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var currentViewerUid: String = ""
    private val pendingDesiredLikes = mutableMapOf<String, Boolean>()
    private val likeSyncJobs = mutableMapOf<String, Job>()
    private val pendingDesiredSaves = mutableMapOf<String, Boolean>()
    private val saveSyncJobs = mutableMapOf<String, Job>()
    private var unreadCountJob: Job? = null
    private var unreadMessagesJob: Job? = null
    private var pendingUploadsJob: Job? = null
    private var completedUploadIds: Set<String> = emptySet()
    private var viewerProfileJob: Job? = null
    private var storiesJob: Job? = null
    private var storyUploadJob: Job? = null
    private var blockedUsersJob: Job? = null
    private var blockedUserIds: Set<String> = emptySet()
    private var rawItems: List<HomeFeedItem> = emptyList()
    private var rawStoryGroups: List<StoryGroup> = emptyList()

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
            observeUnreadNotifications(viewerUid)
            observeUnreadMessages(viewerUid)
            observePendingUploads(viewerUid)
            observeViewerProfile(viewerUid)
            observeStories(viewerUid)
            loadInitial()
        } else {
            observeBlockedUsers(viewerUid)
            observeStories(viewerUid)
            refreshInternal(showRefreshingIndicator = false)
        }
    }

    private fun observeBlockedUsers(viewerUid: String) {
        blockedUsersJob?.cancel()
        blockedUsersJob = viewModelScope.launch {
            observeBlockedUserIdsUseCase(viewerUid).collect { ids ->
                blockedUserIds = ids
                _uiState.update { state ->
                    state.copy(
                        items = rawItems.filter { it.post.authorId !in ids },
                        storyGroups = rawStoryGroups.filter { it.authorId !in ids },
                    )
                }
            }
        }
    }

    private fun observeViewerProfile(viewerUid: String) {
        viewerProfileJob?.cancel()
        viewerProfileJob = viewModelScope.launch {
            getUserProfileUseCase(viewerUid).collect { result ->
                if (result is AppResult.Success) {
                    val user = result.data
                    _uiState.update {
                        it.copy(
                            viewerDisplayName = user.username.ifBlank { user.displayName },
                            viewerPhotoUrl = user.photoUrl,
                        )
                    }
                }
            }
        }
    }

    private fun observeStories(viewerUid: String) {
        storiesJob?.cancel()
        storiesJob = viewModelScope.launch {
            getActiveStoriesUseCase(viewerUid).collect { result ->
                if (result is AppResult.Success) {
                    rawStoryGroups = result.data
                    _uiState.update {
                        it.copy(storyGroups = rawStoryGroups.filter { group -> group.authorId !in blockedUserIds })
                    }
                }
            }
        }
    }

    fun onUploadStory(localUri: String, requestedType: MediaType? = null) {
        val uid = currentViewerUid
        if (uid.isBlank() || storyUploadJob?.isActive == true) return
        storyUploadJob = viewModelScope.launch {
            _uiState.update { it.copy(storyUploadProgress = 0, storyUploadError = null) }
            when (val validated = validateAndUploadMediaUseCase.inspectAndValidate(localUri, requestedType)) {
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(storyUploadProgress = null, storyUploadError = validated.message)
                    }
                    return@launch
                }
                is AppResult.Success -> {
                    val meta = validated.data
                    if (meta.mediaType == MediaType.VIDEO &&
                        meta.durationMs > PublishStoryUseCase.MAX_STORY_VIDEO_DURATION_MS
                    ) {
                        _uiState.update {
                            it.copy(
                                storyUploadProgress = null,
                                storyUploadError = "Story videos must be 30 seconds or less",
                            )
                        }
                        return@launch
                    }
                }
            }

            validateAndUploadMediaUseCase(localUri, requestedType).collect { progress ->
                when (progress) {
                    is MediaUploadProgress.Uploading -> {
                        val pct = (progress.progress * 100f).toInt().coerceIn(0, 100)
                        _uiState.update { it.copy(storyUploadProgress = pct, storyUploadError = null) }
                    }
                    is MediaUploadProgress.Completed -> {
                        when (val published = publishStoryUseCase(uid, progress.media)) {
                            is AppResult.Success -> {
                                _uiState.update {
                                    it.copy(storyUploadProgress = null, storyUploadError = null)
                                }
                                observeStories(uid)
                            }
                            is AppResult.Error -> {
                                _uiState.update {
                                    it.copy(
                                        storyUploadProgress = null,
                                        storyUploadError = published.message,
                                    )
                                }
                            }
                        }
                    }
                    is MediaUploadProgress.Failed -> {
                        _uiState.update {
                            it.copy(
                                storyUploadProgress = null,
                                storyUploadError = progress.message,
                            )
                        }
                    }
                }
            }
        }
    }

    fun onStoryPickerError(message: String) {
        _uiState.update { it.copy(storyUploadProgress = null, storyUploadError = message) }
    }

    fun onDismissStoryError() {
        _uiState.update { it.copy(storyUploadError = null) }
    }

    private fun observeUnreadNotifications(viewerUid: String) {
        unreadCountJob?.cancel()
        unreadCountJob = viewModelScope.launch {
            observeUnreadNotificationsCountUseCase(viewerUid).collect { result ->
                if (result is AppResult.Success) {
                    _uiState.update { it.copy(unreadNotificationsCount = result.data) }
                }
            }
        }
    }

    private fun observeUnreadMessages(viewerUid: String) {
        unreadMessagesJob?.cancel()
        unreadMessagesJob = viewModelScope.launch {
            observeChatUnreadCountUseCase(viewerUid).collect { result ->
                if (result is AppResult.Success) {
                    _uiState.update { it.copy(unreadMessagesCount = result.data) }
                }
            }
        }
    }

    private fun observePendingUploads(viewerUid: String) {
        pendingUploadsJob?.cancel()
        pendingUploadsJob = viewModelScope.launch {
            observePendingUploadsUseCase(viewerUid).collect { uploads ->
                val nowCompleted = uploads
                    .filter { it.status == UploadJobStatus.COMPLETED }
                    .map { it.id }
                    .toSet()
                val newlyCompleted = nowCompleted - completedUploadIds
                completedUploadIds = nowCompleted
                _uiState.update { it.copy(pendingUploads = uploads) }
                if (newlyCompleted.isNotEmpty() && _uiState.value.hasLoadedOnce) {
                    refreshInternal(showRefreshingIndicator = false)
                }
            }
        }
    }

    fun onRetryPendingUpload(uploadId: String) {
        viewModelScope.launch {
            managePendingUploadUseCase.retry(uploadId)
        }
    }

    fun onCancelOrDismissPendingUpload(uploadId: String) {
        viewModelScope.launch {
            managePendingUploadUseCase.cancelOrDismiss(uploadId)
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
                            state.followedDiscoveryAuthorIds + authorId
                        } else {
                            state.followedDiscoveryAuthorIds - authorId
                        }
                        state.copy(
                            isFollowingAnyUsers = state.isFollowingAnyUsers || nowFollowing,
                            followedDiscoveryAuthorIds = updatedFollowed,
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
        val targetPost = currentState.items.firstOrNull { it.post.id == postId }?.post ?: return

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
        if (currentState.items.none { it.post.id == postId }) return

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
                        if (synced.isLiked && postAuthorId.isNotBlank()) {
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
                                .firstOrNull { it.post.id == postId }
                                ?.post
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
        val cursorSection = snapshot.nextCursorSection
        val cursorMillis = snapshot.nextCursorMillis
        val cursorPostId = snapshot.nextCursorPostId
        if (
            uid.isBlank() ||
            !snapshot.hasMore ||
            snapshot.isLoading ||
            snapshot.isRefreshing ||
            snapshot.isLoadingMore ||
            cursorSection == null ||
            cursorMillis == null ||
            cursorPostId == null
        ) {
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true, loadMoreError = null) }
            when (
                val result = getHomeFeedUseCase(
                    viewerUid = uid,
                    cursorSection = cursorSection,
                    cursorMillis = cursorMillis,
                    cursorPostId = cursorPostId,
                )
            ) {
                is AppResult.Success -> {
                    val page = result.data
                    val pagePosts = page.items.map { it.post }
                    val likedInPage = fetchLikedSet(uid, pagePosts)
                    val savedInPage = fetchSavedSet(uid, pagePosts)
                    rawItems = (rawItems + page.items).distinctBy { it.post.id }
                    _uiState.update { state ->
                        state.copy(
                            isLoadingMore = false,
                            items = rawItems.filter { it.post.authorId !in blockedUserIds },
                            likedPostIds = state.likedPostIds + likedInPage,
                            savedPostIds = state.savedPostIds + savedInPage,
                            hasMore = page.hasMore,
                            nextCursorSection = page.nextCursorSection,
                            nextCursorMillis = page.nextCursorMillis,
                            nextCursorPostId = page.nextCursorPostId,
                            loadMoreError = null,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { state ->
                        state.copy(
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
            when (val result = getHomeFeedUseCase(viewerUid = uid)) {
                is AppResult.Success -> {
                    val posts = result.data.items.map { it.post }
                    val likedIds = fetchLikedSet(uid, posts)
                    val savedIds = fetchSavedSet(uid, posts)
                    applyFirstPage(result.data, likedIds, savedIds)
                }
                is AppResult.Error -> {
                    _uiState.update { state ->
                        state.copy(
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
        if (showRefreshingIndicator && uid.isNotBlank()) {
            observeStories(uid)
        }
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
            when (val result = refreshHomeFeedUseCase(viewerUid = uid)) {
                is AppResult.Success -> {
                    val posts = result.data.items.map { it.post }
                    val likedIds = fetchLikedSet(uid, posts)
                    val savedIds = fetchSavedSet(uid, posts)
                    applyFirstPage(result.data, likedIds, savedIds)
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

    private fun applyFirstPage(page: HomeFeedPage, likedIds: Set<String>, savedIds: Set<String>) {
        rawItems = page.items
        _uiState.update { state ->
            state.copy(
                isLoading = false,
                isRefreshing = false,
                isLoadingMore = false,
                hasLoadedOnce = true,
                isFollowingAnyUsers = page.isFollowingAnyUsers,
                items = page.items.filter { it.post.authorId !in blockedUserIds },
                likedPostIds = likedIds,
                savedPostIds = savedIds,
                followedDiscoveryAuthorIds = emptySet(),
                followingLoadingAuthorIds = emptySet(),
                hasMore = page.hasMore,
                nextCursorSection = page.nextCursorSection,
                nextCursorMillis = page.nextCursorMillis,
                nextCursorPostId = page.nextCursorPostId,
                errorMessage = null,
                loadMoreError = null,
            )
        }
    }

    private fun HomeUiState.withUpdatedPostLike(
        postId: String,
        isLiked: Boolean,
        likeCount: Int,
    ): HomeUiState {
        val updatedLiked = if (isLiked) likedPostIds + postId else likedPostIds - postId
        rawItems = rawItems.map { item ->
            if (item.post.id == postId) {
                item.copy(post = item.post.copy(likeCount = likeCount))
            } else {
                item
            }
        }
        val updatedItems = items.map { item ->
            if (item.post.id == postId) {
                item.copy(post = item.post.copy(likeCount = likeCount))
            } else {
                item
            }
        }
        return copy(
            items = updatedItems,
            likedPostIds = updatedLiked,
        )
    }

    fun onOpenReportPost(post: Post) {
        if (currentViewerUid.isBlank() || post.authorId == currentViewerUid) return
        _uiState.update {
            it.copy(reportTargetPost = post, reportError = null, actionFeedback = null)
        }
    }

    fun onDismissReportPost() {
        if (_uiState.value.isSubmittingReport) return
        _uiState.update { it.copy(reportTargetPost = null, reportError = null) }
    }

    fun onSubmitPostReport(reason: ReportReason, details: String) {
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
                            items = rawItems.filter { item -> item.post.authorId !in blockedUserIds },
                            storyGroups = rawStoryGroups.filter { group -> group.authorId !in blockedUserIds },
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
