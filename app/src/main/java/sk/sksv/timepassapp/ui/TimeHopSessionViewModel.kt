package sk.sksv.timepassapp.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import sk.sksv.timepassapp.core.model.AuthSessionState
import sk.sksv.timepassapp.core.model.DeepLinkTarget
import sk.sksv.timepassapp.core.model.ThemePreference
import sk.sksv.timepassapp.core.network.domain.usecase.ObserveNetworkConnectivityUseCase
import sk.sksv.timepassapp.core.settings.domain.usecase.ObserveThemePreferenceUseCase
import sk.sksv.timepassapp.core.telemetry.domain.TelemetryTracker
import sk.sksv.timepassapp.feature.auth.domain.usecase.ObserveAuthStateUseCase
import sk.sksv.timepassapp.feature.auth.domain.usecase.SignOutUseCase
import sk.sksv.timepassapp.feature.notifications.domain.usecase.SyncPushTokenUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ParseDeepLinkUseCase
import javax.inject.Inject

/** Holds the root authentication state, app-wide theme preference, connectivity, push token sync, and deep links. */
@HiltViewModel
class TimeHopSessionViewModel @Inject constructor(
    observeAuthStateUseCase: ObserveAuthStateUseCase,
    private val signOutUseCase: SignOutUseCase,
    observeThemePreferenceUseCase: ObserveThemePreferenceUseCase,
    observeNetworkConnectivityUseCase: ObserveNetworkConnectivityUseCase,
    private val parseDeepLinkUseCase: ParseDeepLinkUseCase,
    private val syncPushTokenUseCase: SyncPushTokenUseCase,
    private val telemetryTracker: TelemetryTracker,
) : ViewModel() {

    private val _pendingDeepLink = MutableStateFlow<DeepLinkTarget?>(null)
    val pendingDeepLink: StateFlow<DeepLinkTarget?> = _pendingDeepLink.asStateFlow()

    private var lastSyncedPushUid: String? = null

    val sessionState: StateFlow<AuthSessionState> = observeAuthStateUseCase()
        .onEach { state ->
            when (state) {
                is AuthSessionState.Authenticated -> {
                    telemetryTracker.setUserId(state.uid)
                    if (lastSyncedPushUid != state.uid) {
                        lastSyncedPushUid = state.uid
                        viewModelScope.launch {
                            syncPushTokenUseCase.syncCurrentToken(state.uid)
                        }
                    }
                }
                AuthSessionState.Unauthenticated -> {
                    lastSyncedPushUid = null
                    telemetryTracker.setUserId(null)
                }
                AuthSessionState.Loading -> Unit
                is AuthSessionState.NeedsProfileSetup -> {
                    telemetryTracker.setUserId(state.uid)
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AuthSessionState.Loading,
        )

    val themePreference: StateFlow<ThemePreference> = observeThemePreferenceUseCase()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ThemePreference.SYSTEM,
        )

    val isOnline: StateFlow<Boolean> = observeNetworkConnectivityUseCase()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = true,
        )

    fun onDeepLinkReceived(rawUri: String?) {
        val target = parseDeepLinkUseCase(rawUri) ?: return
        _pendingDeepLink.value = target
    }

    fun consumePendingDeepLink() {
        _pendingDeepLink.value = null
    }

    fun onScreenViewed(route: String) {
        telemetryTracker.logScreenView(route)
    }

    fun onPushPermissionChanged(granted: Boolean) {
        telemetryTracker.logEvent(
            name = "push_permission_prompt",
            params = mapOf("granted" to granted.toString()),
        )
        val uid = (sessionState.value as? AuthSessionState.Authenticated)?.uid
        if (granted && !uid.isNullOrBlank()) {
            viewModelScope.launch {
                syncPushTokenUseCase.syncCurrentToken(uid)
            }
        }
    }

    fun onSignOut() {
        val currentUid = (sessionState.value as? AuthSessionState.Authenticated)?.uid
        lastSyncedPushUid = null
        viewModelScope.launch {
            if (!currentUid.isNullOrBlank()) {
                syncPushTokenUseCase.removeCurrentToken(currentUid)
            }
            signOutUseCase()
        }
    }
}
