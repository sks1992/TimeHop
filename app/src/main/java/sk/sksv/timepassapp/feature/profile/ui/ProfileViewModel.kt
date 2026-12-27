package sk.sksv.timepassapp.feature.profile.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.ActivityType
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.chat.domain.usecase.GetOrCreateChatUseCase
import sk.sksv.timepassapp.feature.notifications.domain.usecase.CreateActivityNotificationUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.GetSavedPostsUseCase
import sk.sksv.timepassapp.feature.profile.domain.usecase.GetUserPostsUseCase
import sk.sksv.timepassapp.feature.profile.domain.usecase.GetUserProfileUseCase
import sk.sksv.timepassapp.feature.profile.domain.usecase.ObserveFollowStatusUseCase
import sk.sksv.timepassapp.feature.profile.domain.usecase.ToggleFollowUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ObserveBlockedUserIdsUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ToggleBlockUserUseCase
import sk.sksv.timepassapp.feature.search.domain.usecase.GetUserByUsernameUseCase
import javax.inject.Inject

/** Tabs available on the signed-in user's Profile screen. */
enum class ProfileTab {
    POSTS,
    SAVED,
}

/** UI state for viewing own or another user's profile, follow state, and Posts/Saved grids. */
data class ProfileUiState(
    val isLoading: Boolean = true,
    val user: User? = null,
    val posts: List<Post> = emptyList(),
    val savedPosts: List<Post> = emptyList(),
    val selectedTab: ProfileTab = ProfileTab.POSTS,
    val isOwnProfile: Boolean = true,
    val isFollowing: Boolean = false,
    val isFollowUpdating: Boolean = false,
    val isOpeningChat: Boolean = false,
    val isBlockedByViewer: Boolean = false,
    val isBlockUpdating: Boolean = false,
    val errorMessage: String? = null,
    val actionError: String? = null,
) {
    val displayedPosts: List<Post>
        get() = if (isOwnProfile && selectedTab == ProfileTab.SAVED) savedPosts else posts
}

private data class ProfileTarget(
    val targetUid: String,
    val viewerUid: String,
    val reloadNonce: Int = 0,
) {
    val isOwnProfile: Boolean get() = targetUid == viewerUid
}

private data class ProfileStreamBundle(
    val profileResult: AppResult<User>,
    val followResult: AppResult<Boolean>,
    val postsResult: AppResult<List<Post>>,
    val savedPostsResult: AppResult<List<Post>>,
    val blockedIds: Set<String> = emptySet(),
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val getUserProfileUseCase: GetUserProfileUseCase,
    private val observeFollowStatusUseCase: ObserveFollowStatusUseCase,
    private val toggleFollowUseCase: ToggleFollowUseCase,
    private val getUserPostsUseCase: GetUserPostsUseCase,
    private val getSavedPostsUseCase: GetSavedPostsUseCase,
    private val createActivityNotificationUseCase: CreateActivityNotificationUseCase,
    private val getOrCreateChatUseCase: GetOrCreateChatUseCase,
    private val getUserByUsernameUseCase: GetUserByUsernameUseCase,
    private val observeBlockedUserIdsUseCase: ObserveBlockedUserIdsUseCase,
    private val toggleBlockUserUseCase: ToggleBlockUserUseCase,
) : ViewModel() {

    private val targetFlow = MutableStateFlow<ProfileTarget?>(null)

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        observeTargetProfile()
    }

    fun loadProfile(targetUid: String, viewerUid: String) {
        val current = targetFlow.value
        if (current != null && current.targetUid == targetUid && current.viewerUid == viewerUid) {
            return
        }
        targetFlow.value = ProfileTarget(targetUid = targetUid, viewerUid = viewerUid)
    }

    fun loadProfileByUsername(username: String, viewerUid: String) {
        val normalized = username.trim().removePrefix("@")
        if (normalized.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = getUserByUsernameUseCase(normalized)) {
                is AppResult.Success -> {
                    val user = result.data
                    if (user != null) {
                        loadProfile(targetUid = user.uid, viewerUid = viewerUid)
                    } else {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                user = null,
                                errorMessage = "User @$normalized not found",
                            )
                        }
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            user = null,
                            errorMessage = result.message,
                        )
                    }
                }
            }
        }
    }

    fun onSelectTab(tab: ProfileTab) {
        if (tab == ProfileTab.SAVED && !_uiState.value.isOwnProfile) return
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun retry() {
        val current = targetFlow.value ?: return
        targetFlow.value = current.copy(reloadNonce = current.reloadNonce + 1)
    }

    fun onToggleFollow() {
        val target = targetFlow.value ?: return
        if (target.isOwnProfile || _uiState.value.isFollowUpdating) return

        viewModelScope.launch {
            _uiState.update { it.copy(isFollowUpdating = true, actionError = null) }
            when (val result = toggleFollowUseCase(target.viewerUid, target.targetUid)) {
                is AppResult.Success -> {
                    val nowFollowing = result.data
                    _uiState.update {
                        it.copy(
                            isFollowing = nowFollowing,
                            isFollowUpdating = false,
                            actionError = null,
                        )
                    }
                    if (nowFollowing) {
                        createActivityNotificationUseCase(
                            recipientId = target.targetUid,
                            actorId = target.viewerUid,
                            type = ActivityType.FOLLOW,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isFollowUpdating = false,
                            actionError = result.message,
                        )
                    }
                }
            }
        }
    }

    fun onMessageClick(onOpenChat: (chatId: String, otherUid: String) -> Unit) {
        val target = targetFlow.value ?: return
        if (target.isOwnProfile || _uiState.value.isOpeningChat) return

        viewModelScope.launch {
            _uiState.update { it.copy(isOpeningChat = true, actionError = null) }
            when (val result = getOrCreateChatUseCase(target.viewerUid, target.targetUid)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isOpeningChat = false, actionError = null) }
                    onOpenChat(result.data.id, target.targetUid)
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isOpeningChat = false,
                            actionError = result.message,
                        )
                    }
                }
            }
        }
    }

    fun onToggleBlock() {
        val target = targetFlow.value ?: return
        if (target.isOwnProfile || _uiState.value.isBlockUpdating) return
        val nextBlocked = !_uiState.value.isBlockedByViewer

        viewModelScope.launch {
            _uiState.update { it.copy(isBlockUpdating = true, actionError = null) }
            when (val result = toggleBlockUserUseCase(target.viewerUid, target.targetUid, nextBlocked)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isBlockedByViewer = result.data,
                            isBlockUpdating = false,
                            actionError = null,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isBlockUpdating = false,
                            actionError = result.message,
                        )
                    }
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeTargetProfile() {
        targetFlow
            .flatMapLatest { target ->
                if (target == null) {
                    flowOf(null)
                } else {
                    _uiState.update {
                        it.copy(
                            isLoading = true,
                            isOwnProfile = target.isOwnProfile,
                            selectedTab = if (target.isOwnProfile) it.selectedTab else ProfileTab.POSTS,
                            errorMessage = null,
                            actionError = null,
                        )
                    }
                    val followFlow = if (target.isOwnProfile) {
                        flowOf(AppResult.Success(false))
                    } else {
                        observeFollowStatusUseCase(target.viewerUid, target.targetUid)
                    }
                    val savedPostsFlow = if (target.isOwnProfile) {
                        getSavedPostsUseCase(target.viewerUid)
                    } else {
                        flowOf(AppResult.Success(emptyList()))
                    }
                    combine(
                        getUserProfileUseCase(target.targetUid),
                        followFlow,
                        getUserPostsUseCase(target.targetUid),
                        savedPostsFlow,
                        observeBlockedUserIdsUseCase(target.viewerUid),
                    ) { profileResult, followResult, postsResult, savedPostsResult, blockedIds ->
                        ProfileStreamBundle(
                            profileResult = profileResult,
                            followResult = followResult,
                            postsResult = postsResult,
                            savedPostsResult = savedPostsResult,
                            blockedIds = blockedIds,
                        )
                    }
                }
            }
            .onEach { bundle ->
                if (bundle == null) return@onEach
                val isFollowing = (bundle.followResult as? AppResult.Success)?.data
                val posts = (bundle.postsResult as? AppResult.Success)?.data
                val savedPosts = (bundle.savedPostsResult as? AppResult.Success)?.data
                val targetUid = targetFlow.value?.targetUid.orEmpty()
                val isBlocked = targetUid.isNotBlank() && targetUid in bundle.blockedIds

                when (val profileResult = bundle.profileResult) {
                    is AppResult.Success -> {
                        _uiState.update { current ->
                            current.copy(
                                isLoading = false,
                                user = profileResult.data,
                                posts = if (isBlocked) emptyList() else (posts ?: current.posts),
                                savedPosts = savedPosts ?: current.savedPosts,
                                isFollowing = isFollowing ?: current.isFollowing,
                                isBlockedByViewer = isBlocked,
                                errorMessage = null,
                            )
                        }
                    }
                    is AppResult.Error -> {
                        _uiState.update { current ->
                            current.copy(
                                isLoading = false,
                                posts = if (isBlocked) emptyList() else (posts ?: current.posts),
                                savedPosts = savedPosts ?: current.savedPosts,
                                isFollowing = isFollowing ?: current.isFollowing,
                                isBlockedByViewer = isBlocked,
                                errorMessage = profileResult.message,
                            )
                        }
                    }
                }
            }
            .launchIn(viewModelScope)
    }
}
