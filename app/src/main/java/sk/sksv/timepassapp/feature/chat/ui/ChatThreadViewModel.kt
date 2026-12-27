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
import sk.sksv.timepassapp.core.model.ChatMessage
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.chat.domain.usecase.MarkChatReadUseCase
import sk.sksv.timepassapp.feature.chat.domain.usecase.ObserveChatMessagesUseCase
import sk.sksv.timepassapp.feature.chat.domain.usecase.SendChatMessageUseCase
import sk.sksv.timepassapp.feature.profile.domain.usecase.GetUserProfileUseCase
import javax.inject.Inject

/** Immutable UI state for a 1-to-1 chat conversation thread. */
data class ChatThreadUiState(
    val isLoading: Boolean = true,
    val otherUser: User? = null,
    val messages: List<ChatMessage> = emptyList(),
    val draftMessage: String = "",
    val isSending: Boolean = false,
    val errorMessage: String? = null,
    val sendError: String? = null,
)

@HiltViewModel
class ChatThreadViewModel @Inject constructor(
    private val observeChatMessagesUseCase: ObserveChatMessagesUseCase,
    private val sendChatMessageUseCase: SendChatMessageUseCase,
    private val markChatReadUseCase: MarkChatReadUseCase,
    private val getUserProfileUseCase: GetUserProfileUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatThreadUiState())
    val uiState: StateFlow<ChatThreadUiState> = _uiState.asStateFlow()

    private var currentChatId: String = ""
    private var currentViewerUid: String = ""
    private var currentOtherUid: String = ""
    private var messagesJob: Job? = null
    private var profileJob: Job? = null

    fun onScreenEntered(chatId: String, viewerUid: String, otherUid: String) {
        if (chatId.isBlank() || viewerUid.isBlank() || otherUid.isBlank()) return
        if (chatId == currentChatId && viewerUid == currentViewerUid && messagesJob?.isActive == true) {
            markReadInternal()
            return
        }
        currentChatId = chatId
        currentViewerUid = viewerUid
        currentOtherUid = otherUid

        observeOtherProfile(otherUid)
        observeMessages(chatId)
        markReadInternal()
    }

    fun retry() {
        if (currentChatId.isBlank()) return
        observeMessages(currentChatId)
    }

    private fun observeOtherProfile(otherUid: String) {
        profileJob?.cancel()
        profileJob = viewModelScope.launch {
            getUserProfileUseCase(otherUid).collect { result ->
                if (result is AppResult.Success) {
                    _uiState.update { it.copy(otherUser = result.data) }
                }
            }
        }
    }

    private fun observeMessages(chatId: String) {
        messagesJob?.cancel()
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        messagesJob = viewModelScope.launch {
            observeChatMessagesUseCase(chatId).collect { result ->
                when (result) {
                    is AppResult.Success -> {
                        val incomingFromOther = result.data.any { it.senderId != currentViewerUid }
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                messages = result.data,
                                errorMessage = null,
                            )
                        }
                        if (incomingFromOther) {
                            markReadInternal()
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

    private fun markReadInternal() {
        val chatId = currentChatId
        val uid = currentViewerUid
        if (chatId.isBlank() || uid.isBlank()) return
        viewModelScope.launch {
            markChatReadUseCase(chatId = chatId, uid = uid)
        }
    }

    fun onDraftChanged(text: String) {
        _uiState.update { it.copy(draftMessage = text, sendError = null) }
    }

    fun onSendClick() {
        val chatId = currentChatId
        val viewerUid = currentViewerUid
        val otherUid = currentOtherUid
        val text = _uiState.value.draftMessage
        if (chatId.isBlank() || viewerUid.isBlank() || otherUid.isBlank() || _uiState.value.isSending) return
        if (text.isBlank()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSending = true, sendError = null) }
            when (
                val result = sendChatMessageUseCase(
                    chatId = chatId,
                    senderId = viewerUid,
                    recipientId = otherUid,
                    text = text,
                )
            ) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSending = false,
                            draftMessage = "",
                            sendError = null,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSending = false,
                            sendError = result.message,
                        )
                    }
                }
            }
        }
    }
}
