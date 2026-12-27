package sk.sksv.timepassapp.feature.chat.ui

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
import sk.sksv.timepassapp.core.model.ChatThread
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.chat.domain.usecase.GetOrCreateChatUseCase
import sk.sksv.timepassapp.feature.chat.domain.usecase.ObserveInboxChatsUseCase
import sk.sksv.timepassapp.feature.chat.domain.usecase.SearchChatRecipientsUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ObserveBlockedUserIdsUseCase
import javax.inject.Inject

/** Immutable UI state for the 1-to-1 Messages Inbox screen. */
data class InboxUiState(
    val isLoading: Boolean = true,
    val threads: List<ChatThread> = emptyList(),
    val errorMessage: String? = null,
    val isNewChatSheetOpen: Boolean = false,
    val recipientQuery: String = "",
    val isSearchingRecipients: Boolean = false,
    val recipients: List<User> = emptyList(),
    val isCreatingChat: Boolean = false,
    val newChatError: String? = null,
)

@HiltViewModel
class InboxViewModel @Inject constructor(
    private val observeInboxChatsUseCase: ObserveInboxChatsUseCase,
    private val searchChatRecipientsUseCase: SearchChatRecipientsUseCase,
    private val getOrCreateChatUseCase: GetOrCreateChatUseCase,
    private val observeBlockedUserIdsUseCase: ObserveBlockedUserIdsUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(InboxUiState())
    val uiState: StateFlow<InboxUiState> = _uiState.asStateFlow()

    private var currentViewerUid: String = ""
    private var observeJob: Job? = null
    private var blockedUsersJob: Job? = null
    private var searchJob: Job? = null
    private var blockedUserIds: Set<String> = emptySet()
    private var rawThreads: List<ChatThread> = emptyList()
    private var rawRecipients: List<User> = emptyList()

    fun onScreenEntered(viewerUid: String) {
        if (viewerUid.isBlank()) return
        if (viewerUid == currentViewerUid && observeJob?.isActive == true) return
        currentViewerUid = viewerUid
        observeBlockedUsers(viewerUid)
        startObserving(viewerUid)
    }

    fun retry() {
        if (currentViewerUid.isBlank()) return
        observeBlockedUsers(currentViewerUid)
        startObserving(currentViewerUid)
    }

    private fun observeBlockedUsers(viewerUid: String) {
        blockedUsersJob?.cancel()
        blockedUsersJob = viewModelScope.launch {
            observeBlockedUserIdsUseCase(viewerUid).collect { ids ->
                blockedUserIds = ids
                _uiState.update { state ->
                    state.copy(
                        threads = rawThreads.filterNot { isThreadWithBlockedUser(it, ids) },
                        recipients = rawRecipients.filter { it.uid !in ids },
                    )
                }
            }
        }
    }

    private fun startObserving(viewerUid: String) {
        observeJob?.cancel()
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        observeJob = viewModelScope.launch {
            observeInboxChatsUseCase(viewerUid).collect { result ->
                when (result) {
                    is AppResult.Success -> {
                        rawThreads = result.data
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                threads = rawThreads.filterNot { thread ->
                                    isThreadWithBlockedUser(thread, blockedUserIds)
                                },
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

    fun onOpenNewChatSheet() {
        _uiState.update {
            it.copy(
                isNewChatSheetOpen = true,
                recipientQuery = "",
                newChatError = null,
            )
        }
        loadRecipients("")
    }

    fun onDismissNewChatSheet() {
        _uiState.update { it.copy(isNewChatSheetOpen = false, newChatError = null) }
    }

    fun onRecipientQueryChanged(query: String) {
        _uiState.update { it.copy(recipientQuery = query, newChatError = null) }
        loadRecipients(query)
    }

    private fun loadRecipients(query: String) {
        val uid = currentViewerUid
        if (uid.isBlank()) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(isSearchingRecipients = true, newChatError = null) }
            when (val result = searchChatRecipientsUseCase(uid, query)) {
                is AppResult.Success -> {
                    rawRecipients = result.data
                    _uiState.update {
                        it.copy(
                            isSearchingRecipients = false,
                            recipients = rawRecipients.filter { user -> user.uid !in blockedUserIds },
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSearchingRecipients = false,
                            newChatError = result.message,
                        )
                    }
                }
            }
        }
    }

    fun onStartChatWithUser(otherUid: String, onChatReady: (chatId: String, otherUid: String) -> Unit) {
        val uid = currentViewerUid
        if (uid.isBlank() || _uiState.value.isCreatingChat) return
        viewModelScope.launch {
            _uiState.update { it.copy(isCreatingChat = true, newChatError = null) }
            when (val result = getOrCreateChatUseCase(uid, otherUid)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isCreatingChat = false,
                            isNewChatSheetOpen = false,
                            newChatError = null,
                        )
                    }
                    onChatReady(result.data.id, otherUid)
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isCreatingChat = false,
                            newChatError = result.message,
                        )
                    }
                }
            }
        }
    }

    private fun isThreadWithBlockedUser(thread: ChatThread, blockedIds: Set<String>): Boolean {
        if (blockedIds.isEmpty()) return false
        val otherUid = thread.otherParticipant?.uid
        if (!otherUid.isNullOrBlank() && otherUid in blockedIds) return true
        return thread.participantIds.any { it in blockedIds }
    }
}
