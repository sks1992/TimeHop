package sk.sksv.timepassapp.feature.stories.ui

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
import sk.sksv.timepassapp.core.model.Story
import sk.sksv.timepassapp.core.model.StoryGroup
import sk.sksv.timepassapp.core.model.StoryViewer
import sk.sksv.timepassapp.feature.stories.domain.usecase.DeleteStoryUseCase
import sk.sksv.timepassapp.feature.stories.domain.usecase.GetActiveStoriesUseCase
import sk.sksv.timepassapp.feature.stories.domain.usecase.GetStoryViewersUseCase
import sk.sksv.timepassapp.feature.stories.domain.usecase.MarkStoryViewedUseCase
import javax.inject.Inject

/** Immutable UI state for the full-screen Story viewer pager and owner insights sheet. */
data class StoryViewerUiState(
    val isLoading: Boolean = true,
    val storyGroups: List<StoryGroup> = emptyList(),
    val currentGroupIndex: Int = 0,
    val currentStoryIndices: Map<String, Int> = emptyMap(),
    val isClosed: Boolean = false,
    val errorMessage: String? = null,
    val isViewersSheetOpen: Boolean = false,
    val isLoadingViewers: Boolean = false,
    val viewers: List<StoryViewer> = emptyList(),
    val viewersError: String? = null,
    val pendingDeleteStoryId: String? = null,
    val isDeleting: Boolean = false,
) {
    val currentGroup: StoryGroup?
        get() = storyGroups.getOrNull(currentGroupIndex)

    fun storyIndexForGroup(groupIndex: Int): Int {
        val group = storyGroups.getOrNull(groupIndex) ?: return 0
        if (group.stories.isEmpty()) return 0
        return (currentStoryIndices[group.authorId] ?: 0).coerceIn(0, group.stories.lastIndex)
    }

    val currentStory: Story?
        get() = currentGroup?.stories?.getOrNull(storyIndexForGroup(currentGroupIndex))
}

@HiltViewModel
class StoryViewerViewModel @Inject constructor(
    private val getActiveStoriesUseCase: GetActiveStoriesUseCase,
    private val markStoryViewedUseCase: MarkStoryViewedUseCase,
    private val getStoryViewersUseCase: GetStoryViewersUseCase,
    private val deleteStoryUseCase: DeleteStoryUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StoryViewerUiState())
    val uiState: StateFlow<StoryViewerUiState> = _uiState.asStateFlow()

    private var currentViewerUid: String = ""
    private var initializedKey: String = ""
    private var observeJob: Job? = null
    private val markedViewedStoryIds = mutableSetOf<String>()

    fun onScreenEntered(viewerUid: String, initialAuthorId: String) {
        if (viewerUid.isBlank()) return
        val key = "$viewerUid|$initialAuthorId"
        if (key == initializedKey && !_uiState.value.isClosed) return

        initializedKey = key
        currentViewerUid = viewerUid
        markedViewedStoryIds.clear()
        observeJob?.cancel()
        _uiState.value = StoryViewerUiState(isLoading = true)

        observeJob = viewModelScope.launch {
            getActiveStoriesUseCase(viewerUid).collect { result ->
                when (result) {
                    is AppResult.Error -> {
                        _uiState.update { state ->
                            state.copy(
                                isLoading = false,
                                errorMessage = result.message,
                            )
                        }
                    }
                    is AppResult.Success -> {
                        applyLoadedGroups(
                            incomingGroups = result.data,
                            initialAuthorId = initialAuthorId,
                        )
                    }
                }
            }
        }
    }

    private fun applyLoadedGroups(
        incomingGroups: List<StoryGroup>,
        initialAuthorId: String,
    ) {
        val currentState = _uiState.value
        if (incomingGroups.isEmpty()) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    storyGroups = emptyList(),
                    isClosed = true,
                    errorMessage = null,
                )
            }
            return
        }

        if (currentState.isLoading || currentState.storyGroups.isEmpty()) {
            val initialGroupIdx = incomingGroups
                .indexOfFirst { it.authorId == initialAuthorId }
                .takeIf { it >= 0 } ?: 0
            val initialSegmentIndices = incomingGroups.associate { group ->
                val firstUnviewed = group.stories.indexOfFirst { !it.isViewedByViewer }
                group.authorId to (if (firstUnviewed >= 0) firstUnviewed else 0)
            }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    storyGroups = incomingGroups,
                    currentGroupIndex = initialGroupIdx,
                    currentStoryIndices = initialSegmentIndices,
                    errorMessage = null,
                )
            }
            markCurrentStoryViewedIfNeeded()
        } else {
            val activeAuthorId = currentState.currentGroup?.authorId
            val incomingByAuthor = incomingGroups.associateBy { it.authorId }
            val preservedOrder = currentState.storyGroups.mapNotNull { existing ->
                incomingByAuthor[existing.authorId]?.let { updated ->
                    mergeLocalViewedFlags(updated)
                }
            }
            val existingAuthors = preservedOrder.map { it.authorId }.toSet()
            val newlyAdded = incomingGroups
                .filter { it.authorId !in existingAuthors }
                .map(::mergeLocalViewedFlags)
            val merged = preservedOrder + newlyAdded
            if (merged.isEmpty()) {
                _uiState.update { it.copy(storyGroups = emptyList(), isClosed = true) }
                return
            }

            val nextGroupIdx = activeAuthorId?.let { id ->
                merged.indexOfFirst { it.authorId == id }.takeIf { it >= 0 }
            } ?: currentState.currentGroupIndex.coerceIn(0, merged.lastIndex)

            val updatedIndices = currentState.currentStoryIndices.toMutableMap()
            merged.forEach { group ->
                val existingIdx = updatedIndices[group.authorId]
                val clampedIdx = if (existingIdx != null) {
                    existingIdx.coerceIn(0, (group.stories.lastIndex).coerceAtLeast(0))
                } else {
                    val firstUnviewed = group.stories.indexOfFirst { !it.isViewedByViewer }
                    if (firstUnviewed >= 0) firstUnviewed else 0
                }
                updatedIndices[group.authorId] = clampedIdx
            }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    storyGroups = merged,
                    currentGroupIndex = nextGroupIdx,
                    currentStoryIndices = updatedIndices,
                    errorMessage = null,
                )
            }
            markCurrentStoryViewedIfNeeded()
        }
    }

    private fun mergeLocalViewedFlags(group: StoryGroup): StoryGroup {
        val mergedStories = group.stories.map { story ->
            if (story.id in markedViewedStoryIds && !story.isViewedByViewer) {
                story.copy(isViewedByViewer = true)
            } else {
                story
            }
        }
        return group.copy(
            stories = mergedStories,
            hasUnviewed = mergedStories.any { !it.isViewedByViewer },
        )
    }

    fun onGroupPageChanged(newGroupIndex: Int) {
        val groups = _uiState.value.storyGroups
        if (groups.isEmpty()) return
        val clamped = newGroupIndex.coerceIn(0, groups.lastIndex)
        if (clamped == _uiState.value.currentGroupIndex) return
        _uiState.update {
            it.copy(
                currentGroupIndex = clamped,
                isViewersSheetOpen = false,
                pendingDeleteStoryId = null,
            )
        }
        markCurrentStoryViewedIfNeeded()
    }

    fun onNextStory() {
        val state = _uiState.value
        val group = state.currentGroup ?: run {
            _uiState.update { it.copy(isClosed = true) }
            return
        }
        val currentIdx = state.storyIndexForGroup(state.currentGroupIndex)
        if (currentIdx + 1 < group.stories.size) {
            _uiState.update {
                it.copy(
                    currentStoryIndices = it.currentStoryIndices + (group.authorId to (currentIdx + 1)),
                )
            }
            markCurrentStoryViewedIfNeeded()
        } else if (state.currentGroupIndex + 1 < state.storyGroups.size) {
            _uiState.update {
                it.copy(currentGroupIndex = state.currentGroupIndex + 1)
            }
            markCurrentStoryViewedIfNeeded()
        } else {
            _uiState.update { it.copy(isClosed = true) }
        }
    }

    fun onPreviousStory() {
        val state = _uiState.value
        val group = state.currentGroup ?: return
        val currentIdx = state.storyIndexForGroup(state.currentGroupIndex)
        if (currentIdx > 0) {
            _uiState.update {
                it.copy(
                    currentStoryIndices = it.currentStoryIndices + (group.authorId to (currentIdx - 1)),
                )
            }
            markCurrentStoryViewedIfNeeded()
        } else if (state.currentGroupIndex > 0) {
            _uiState.update {
                it.copy(currentGroupIndex = state.currentGroupIndex - 1)
            }
            markCurrentStoryViewedIfNeeded()
        }
    }

    private fun markCurrentStoryViewedIfNeeded() {
        val story = _uiState.value.currentStory ?: return
        val uid = currentViewerUid
        if (uid.isBlank() || story.authorId == uid || story.isViewedByViewer) return
        if (!markedViewedStoryIds.add(story.id)) return

        _uiState.update { state ->
            val updatedGroups = state.storyGroups.map { group ->
                if (group.authorId != story.authorId) {
                    group
                } else {
                    val updatedStories = group.stories.map { segment ->
                        if (segment.id == story.id) {
                            segment.copy(isViewedByViewer = true)
                        } else {
                            segment
                        }
                    }
                    group.copy(
                        stories = updatedStories,
                        hasUnviewed = updatedStories.any { !it.isViewedByViewer },
                    )
                }
            }
            state.copy(storyGroups = updatedGroups)
        }

        viewModelScope.launch {
            markStoryViewedUseCase(
                storyId = story.id,
                storyAuthorId = story.authorId,
                viewerUid = uid,
            )
        }
    }

    fun onOpenViewersSheet() {
        val story = _uiState.value.currentStory ?: return
        val uid = currentViewerUid
        if (uid.isBlank() || story.authorId != uid) return

        _uiState.update {
            it.copy(
                isViewersSheetOpen = true,
                isLoadingViewers = true,
                viewers = emptyList(),
                viewersError = null,
            )
        }
        viewModelScope.launch {
            when (val result = getStoryViewersUseCase(storyId = story.id, requesterId = uid)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoadingViewers = false,
                            viewers = result.data,
                            viewersError = null,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoadingViewers = false,
                            viewersError = result.message,
                        )
                    }
                }
            }
        }
    }

    fun onDismissViewersSheet() {
        _uiState.update { it.copy(isViewersSheetOpen = false) }
    }

    fun onRequestDeleteCurrentStory() {
        val story = _uiState.value.currentStory ?: return
        if (story.authorId != currentViewerUid) return
        _uiState.update { it.copy(pendingDeleteStoryId = story.id) }
    }

    fun onDismissDeleteDialog() {
        _uiState.update { it.copy(pendingDeleteStoryId = null) }
    }

    fun onConfirmDeleteStory() {
        val storyId = _uiState.value.pendingDeleteStoryId ?: return
        val uid = currentViewerUid
        if (uid.isBlank() || _uiState.value.isDeleting) return

        _uiState.update { it.copy(isDeleting = true) }
        viewModelScope.launch {
            when (val result = deleteStoryUseCase(storyId = storyId, requesterId = uid)) {
                is AppResult.Success -> {
                    _uiState.update { state ->
                        val updatedGroups = state.storyGroups.mapNotNull { group ->
                            val remaining = group.stories.filterNot { it.id == storyId }
                            if (remaining.isEmpty()) {
                                null
                            } else {
                                group.copy(
                                    stories = remaining,
                                    hasUnviewed = remaining.any { !it.isViewedByViewer },
                                )
                            }
                        }
                        if (updatedGroups.isEmpty()) {
                            state.copy(
                                isDeleting = false,
                                pendingDeleteStoryId = null,
                                storyGroups = emptyList(),
                                isClosed = true,
                            )
                        } else {
                            val clampedGroupIdx = state.currentGroupIndex.coerceIn(0, updatedGroups.lastIndex)
                            val updatedIndices = state.currentStoryIndices.toMutableMap()
                            updatedGroups.forEach { group ->
                                val idx = updatedIndices[group.authorId] ?: 0
                                updatedIndices[group.authorId] = idx.coerceIn(0, group.stories.lastIndex)
                            }
                            state.copy(
                                isDeleting = false,
                                pendingDeleteStoryId = null,
                                isViewersSheetOpen = false,
                                storyGroups = updatedGroups,
                                currentGroupIndex = clampedGroupIdx,
                                currentStoryIndices = updatedIndices,
                            )
                        }
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isDeleting = false,
                            pendingDeleteStoryId = null,
                            errorMessage = result.message,
                        )
                    }
                }
            }
        }
    }
}
