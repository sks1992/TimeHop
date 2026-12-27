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
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.chat.domain.usecase.SearchChatRecipientsUseCase
import sk.sksv.timepassapp.feature.chat.domain.usecase.SendChatMessageUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ObserveBlockedUserIdsUseCase
import javax.inject.Inject

/** Immutable UI state for the "Send to..." in-app post sharing sheet. */
data class SendPostSheetUiState(
    val query: String = "",
    val note: String = "",
    val isLoading: Boolean = false,
    val recipients: List<User> = emptyList(),
    val sendingToUids: Set<String> = emptySet(),
    val sentToUids: Set<String> = emptySet(),
    val errorMessage: String? = null,
)

@HiltViewModel
class SendPostSheetViewModel @Inject constructor(
    private val searchChatRecipientsUseCase: SearchChatRecipientsUseCase,
    private val sendChatMessageUseCase: SendChatMessageUseCase,
    private val observeBlockedUserIdsUseCase: ObserveBlockedUserIdsUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SendPostSheetUiState())
    val uiState: StateFlow<SendPostSheetUiState> = _uiState.asStateFlow()

    private var currentViewerUid: String = ""
    private var activePostId: String = ""
    private var searchJob: Job? = null
    private var blockedUsersJob: Job? = null
    private var blockedUserIds: Set<String> = emptySet()
    private var rawRecipients: List<User> = emptyList()

    fun onOpened(viewerUid: String, postId: String) {
        currentViewerUid = viewerUid
        activePostId = postId
        rawRecipients = emptyList()
        _uiState.value = SendPostSheetUiState(isLoading = true)
        observeBlockedUsers(viewerUid)
        loadRecipients("")
    }

    private fun observeBlockedUsers(viewerUid: String) {
        if (viewerUid.isBlank()) return
        blockedUsersJob?.cancel()
        blockedUsersJob = viewModelScope.launch {
            observeBlockedUserIdsUseCase(viewerUid).collect { ids ->
                blockedUserIds = ids
                _uiState.update { state ->
                    state.copy(recipients = rawRecipients.filter { it.uid !in ids })
                }
            }
        }
    }

    fun onQueryChanged(query: String) {
        _uiState.update { it.copy(query = query, errorMessage = null) }
        loadRecipients(query)
    }

    fun onNoteChanged(note: String) {
        _uiState.update { it.copy(note = note, errorMessage = null) }
    }

    private fun loadRecipients(query: String) {
        val uid = currentViewerUid
        if (uid.isBlank()) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = searchChatRecipientsUseCase(uid, query)) {
                is AppResult.Success -> {
                    rawRecipients = result.data
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            recipients = rawRecipients.filter { user -> user.uid !in blockedUserIds },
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

    fun onSendToUser(recipientUid: String) {
        val senderId = currentViewerUid
        val postId = activePostId
        if (senderId.isBlank() || postId.isBlank()) return
        val current = _uiState.value
        if (recipientUid in current.sendingToUids || recipientUid in current.sentToUids) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    sendingToUids = it.sendingToUids + recipientUid,
                    errorMessage = null,
                )
            }
            when (
                val result = sendChatMessageUseCase.sendPostToUser(
                    senderId = senderId,
                    recipientId = recipientUid,
                    postId = postId,
                    note = _uiState.value.note,
                )
            ) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            sendingToUids = it.sendingToUids - recipientUid,
                            sentToUids = it.sentToUids + recipientUid,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            sendingToUids = it.sendingToUids - recipientUid,
                            errorMessage = result.message,
                        )
                    }
                }
            }
        }
    }
}
