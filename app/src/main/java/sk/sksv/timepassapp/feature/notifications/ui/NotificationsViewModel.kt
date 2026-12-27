package sk.sksv.timepassapp.feature.notifications.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.ActivityNotification
import sk.sksv.timepassapp.feature.notifications.domain.usecase.MarkNotificationsReadUseCase
import sk.sksv.timepassapp.feature.notifications.domain.usecase.ObserveNotificationsUseCase
import javax.inject.Inject

/** Immutable UI state for the in-app Activity / Notifications screen. */
data class NotificationsUiState(
    val isLoading: Boolean = true,
    val notifications: List<ActivityNotification> = emptyList(),
    val errorMessage: String? = null,
)

private data class NotificationsTarget(
    val viewerUid: String,
    val reloadNonce: Int = 0,
)

@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val observeNotificationsUseCase: ObserveNotificationsUseCase,
    private val markNotificationsReadUseCase: MarkNotificationsReadUseCase,
) : ViewModel() {

    private val targetFlow = MutableStateFlow<NotificationsTarget?>(null)

    private val _uiState = MutableStateFlow(NotificationsUiState())
    val uiState: StateFlow<NotificationsUiState> = _uiState.asStateFlow()

    private var hasMarkedReadForCurrentSession = false

    init {
        observeActivityFeed()
    }

    fun loadNotifications(viewerUid: String) {
        if (viewerUid.isBlank()) return
        val current = targetFlow.value
        if (current != null && current.viewerUid == viewerUid) {
            return
        }
        hasMarkedReadForCurrentSession = false
        targetFlow.value = NotificationsTarget(viewerUid = viewerUid)
    }

    fun retry() {
        val current = targetFlow.value ?: return
        targetFlow.value = current.copy(reloadNonce = current.reloadNonce + 1)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeActivityFeed() {
        targetFlow
            .flatMapLatest { target ->
                if (target == null) {
                    flowOf(null)
                } else {
                    _uiState.update { it.copy(isLoading = true, errorMessage = null) }
                    observeNotificationsUseCase(target.viewerUid)
                }
            }
            .onEach { result ->
                when (result) {
                    null -> Unit
                    is AppResult.Success -> {
                        val items = result.data
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                notifications = items,
                                errorMessage = null,
                            )
                        }
                        val viewerUid = targetFlow.value?.viewerUid.orEmpty()
                        if (viewerUid.isNotBlank() && (!hasMarkedReadForCurrentSession || items.any { !it.isRead })) {
                            hasMarkedReadForCurrentSession = true
                            viewModelScope.launch {
                                markNotificationsReadUseCase(viewerUid)
                            }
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
            .launchIn(viewModelScope)
    }
}
