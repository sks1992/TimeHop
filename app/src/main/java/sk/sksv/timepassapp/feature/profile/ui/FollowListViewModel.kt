package sk.sksv.timepassapp.feature.profile.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.profile.domain.usecase.GetFollowersUseCase
import sk.sksv.timepassapp.feature.profile.domain.usecase.GetFollowingUseCase
import javax.inject.Inject

/** Distinguishes between a user's Followers and Following list screen. */
enum class FollowListType(
    val title: String,
    val emptyTitle: String,
    val emptySubtitle: String,
) {
    FOLLOWERS(
        title = "Followers",
        emptyTitle = "No followers yet",
        emptySubtitle = "People who follow this account will appear here.",
    ),
    FOLLOWING(
        title = "Following",
        emptyTitle = "Not following anyone",
        emptySubtitle = "Accounts followed by this user will appear here.",
    ),
}

/** UI state for displaying a list of followers or followed users. */
data class FollowListUiState(
    val isLoading: Boolean = true,
    val users: List<User> = emptyList(),
    val errorMessage: String? = null,
)

@HiltViewModel
class FollowListViewModel @Inject constructor(
    private val getFollowersUseCase: GetFollowersUseCase,
    private val getFollowingUseCase: GetFollowingUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FollowListUiState())
    val uiState: StateFlow<FollowListUiState> = _uiState.asStateFlow()

    private var activeUid: String = ""
    private var activeType: FollowListType = FollowListType.FOLLOWERS
    private var loadedOnce = false

    fun load(uid: String, type: FollowListType) {
        if (loadedOnce && activeUid == uid && activeType == type) return
        activeUid = uid
        activeType = type
        loadedOnce = true
        fetch()
    }

    fun retry() {
        if (activeUid.isBlank()) return
        fetch()
    }

    private fun fetch() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = when (activeType) {
                FollowListType.FOLLOWERS -> getFollowersUseCase(activeUid)
                FollowListType.FOLLOWING -> getFollowingUseCase(activeUid)
            }
            when (result) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            users = result.data,
                            errorMessage = null,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = result.message,
                        )
                    }
                }
            }
        }
    }
}
