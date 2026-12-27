package sk.sksv.timepassapp.feature.search.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.create.domain.validation.PostValidator
import sk.sksv.timepassapp.feature.safety.domain.usecase.ObserveBlockedUserIdsUseCase
import sk.sksv.timepassapp.feature.search.domain.usecase.GetExplorePostsUseCase
import sk.sksv.timepassapp.feature.search.domain.usecase.SearchPostsByHashtagUseCase
import sk.sksv.timepassapp.feature.search.domain.usecase.SearchUsersUseCase
import javax.inject.Inject

/** Immutable UI state for user search, `#hashtag` search, and the 3-column Explore Grid. */
data class SearchUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val results: List<User> = emptyList(),
    val hashtagResults: List<Post> = emptyList(),
    val explorePosts: List<Post> = emptyList(),
    val isLoadingExplore: Boolean = true,
    val exploreError: String? = null,
    val errorMessage: String? = null,
) {
    val isHashtagQuery: Boolean
        get() = query.trim().startsWith("#")
}

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val searchUsersUseCase: SearchUsersUseCase,
    private val searchPostsByHashtagUseCase: SearchPostsByHashtagUseCase,
    private val getExplorePostsUseCase: GetExplorePostsUseCase,
    private val observeBlockedUserIdsUseCase: ObserveBlockedUserIdsUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var blockedUsersJob: Job? = null
    private var currentViewerUid: String = ""
    private var blockedUserIds: Set<String> = emptySet()
    private var rawResults: List<User> = emptyList()
    private var rawHashtagResults: List<Post> = emptyList()
    private var rawExplorePosts: List<Post> = emptyList()

    init {
        loadExplore()
    }

    fun onViewerChanged(viewerUid: String) {
        if (viewerUid.isBlank() || viewerUid == currentViewerUid) return
        currentViewerUid = viewerUid
        blockedUsersJob?.cancel()
        blockedUsersJob = viewModelScope.launch {
            observeBlockedUserIdsUseCase(viewerUid).collect { ids ->
                blockedUserIds = ids
                _uiState.update { state ->
                    state.copy(
                        results = rawResults.filter { it.uid !in ids },
                        hashtagResults = rawHashtagResults.filter { it.authorId !in ids },
                        explorePosts = rawExplorePosts.filter { it.authorId !in ids },
                    )
                }
            }
        }
    }

    fun loadExplore() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingExplore = true, exploreError = null) }
            when (val result = getExplorePostsUseCase()) {
                is AppResult.Success -> {
                    rawExplorePosts = result.data
                    _uiState.update {
                        it.copy(
                            isLoadingExplore = false,
                            explorePosts = rawExplorePosts.filter { post -> post.authorId !in blockedUserIds },
                            exploreError = null,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoadingExplore = false,
                            exploreError = result.message,
                        )
                    }
                }
            }
        }
    }

    fun onQueryChanged(value: String) {
        val trimmed = value.trim()
        val isHashtag = trimmed.startsWith("#")
        val normalizedEmpty = if (isHashtag) {
            PostValidator.normalizeHashtag(trimmed).isEmpty()
        } else {
            SearchUsersUseCase.normalizeQuery(value).isEmpty()
        }

        _uiState.update { state ->
            if (normalizedEmpty) {
                rawResults = emptyList()
                rawHashtagResults = emptyList()
                state.copy(
                    query = value,
                    isSearching = false,
                    hasSearched = false,
                    results = emptyList(),
                    hashtagResults = emptyList(),
                    errorMessage = null,
                )
            } else {
                state.copy(query = value, errorMessage = null)
            }
        }
        searchJob?.cancel()
        if (normalizedEmpty) return
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            executeSearch(value)
        }
    }

    fun onSearchSubmit() {
        val currentQuery = _uiState.value.query
        searchJob?.cancel()
        val trimmed = currentQuery.trim()
        val hasQuery = if (trimmed.startsWith("#")) {
            PostValidator.normalizeHashtag(trimmed).isNotEmpty()
        } else {
            SearchUsersUseCase.normalizeQuery(trimmed).isNotEmpty()
        }
        if (!hasQuery) {
            loadExplore()
            return
        }
        searchJob = viewModelScope.launch {
            executeSearch(currentQuery)
        }
    }

    fun onClearQuery() {
        onQueryChanged("")
    }

    private suspend fun executeSearch(rawQuery: String) {
        val trimmed = rawQuery.trim()
        val isHashtag = trimmed.startsWith("#")
        _uiState.update { it.copy(isSearching = true, errorMessage = null) }

        if (isHashtag) {
            when (val result = searchPostsByHashtagUseCase(trimmed)) {
                is AppResult.Success -> {
                    rawResults = emptyList()
                    rawHashtagResults = result.data
                    _uiState.update { state ->
                        state.copy(
                            isSearching = false,
                            hasSearched = true,
                            results = emptyList(),
                            hashtagResults = rawHashtagResults.filter { it.authorId !in blockedUserIds },
                            errorMessage = null,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { state ->
                        state.copy(
                            isSearching = false,
                            hasSearched = true,
                            errorMessage = result.message,
                        )
                    }
                }
            }
        } else {
            when (val result = searchUsersUseCase(rawQuery)) {
                is AppResult.Success -> {
                    rawResults = result.data
                    rawHashtagResults = emptyList()
                    _uiState.update { state ->
                        state.copy(
                            isSearching = false,
                            hasSearched = true,
                            results = rawResults.filter { it.uid !in blockedUserIds },
                            hashtagResults = emptyList(),
                            errorMessage = null,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { state ->
                        state.copy(
                            isSearching = false,
                            hasSearched = true,
                            errorMessage = result.message,
                        )
                    }
                }
            }
        }
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 250L
    }
}
