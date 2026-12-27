package sk.sksv.timepassapp.feature.profile.ui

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
import sk.sksv.timepassapp.core.model.AccountSecurityStatus
import sk.sksv.timepassapp.core.model.BlockedUser
import sk.sksv.timepassapp.core.model.ThemePreference
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.core.settings.domain.usecase.ObserveThemePreferenceUseCase
import sk.sksv.timepassapp.core.settings.domain.usecase.SetThemePreferenceUseCase
import sk.sksv.timepassapp.core.telemetry.domain.TelemetryTracker
import sk.sksv.timepassapp.feature.auth.domain.usecase.ChangePasswordUseCase
import sk.sksv.timepassapp.feature.auth.domain.usecase.DeleteAccountUseCase
import sk.sksv.timepassapp.feature.auth.domain.usecase.GetAccountSecurityStatusUseCase
import sk.sksv.timepassapp.feature.auth.domain.usecase.SendEmailVerificationUseCase
import sk.sksv.timepassapp.feature.notifications.domain.usecase.SyncPushTokenUseCase
import sk.sksv.timepassapp.feature.profile.domain.usecase.GetUserProfileUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ObserveBlockedUsersUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ToggleBlockUserUseCase
import javax.inject.Inject

/** Immutable UI state for the dedicated TimeHop Settings, Account Security, and Push Preferences screen. */
data class SettingsUiState(
    val isLoading: Boolean = true,
    val user: User? = null,
    val blockedUsers: List<BlockedUser> = emptyList(),
    val unblockingUids: Set<String> = emptySet(),
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val securityStatus: AccountSecurityStatus = AccountSecurityStatus(),
    val isSendingVerification: Boolean = false,
    val isRefreshingVerification: Boolean = false,
    val isChangePasswordOpen: Boolean = false,
    val isChangingPassword: Boolean = false,
    val changePasswordError: String? = null,
    val isDeleteAccountOpen: Boolean = false,
    val isDeletingAccount: Boolean = false,
    val deleteAccountError: String? = null,
    val isSyncingPushToken: Boolean = false,
    val feedbackMessage: String? = null,
    val isFeedbackError: Boolean = false,
    val errorMessage: String? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val getUserProfileUseCase: GetUserProfileUseCase,
    private val observeThemePreferenceUseCase: ObserveThemePreferenceUseCase,
    private val setThemePreferenceUseCase: SetThemePreferenceUseCase,
    private val observeBlockedUsersUseCase: ObserveBlockedUsersUseCase,
    private val toggleBlockUserUseCase: ToggleBlockUserUseCase,
    private val getAccountSecurityStatusUseCase: GetAccountSecurityStatusUseCase,
    private val sendEmailVerificationUseCase: SendEmailVerificationUseCase,
    private val changePasswordUseCase: ChangePasswordUseCase,
    private val deleteAccountUseCase: DeleteAccountUseCase,
    private val syncPushTokenUseCase: SyncPushTokenUseCase,
    private val telemetryTracker: TelemetryTracker,
) : ViewModel() {

    private val uidFlow = MutableStateFlow("")

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        observeUser()
        observeTheme()
        observeBlockedAccounts()
    }

    fun load(uid: String) {
        if (uid.isBlank()) return
        if (uidFlow.value != uid) {
            uidFlow.value = uid
        }
        loadAccountSecurity(refreshFromServer = false)
    }

    private fun loadAccountSecurity(refreshFromServer: Boolean) {
        viewModelScope.launch {
            when (val result = getAccountSecurityStatusUseCase(refreshFromServer)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(securityStatus = result.data) }
                }
                is AppResult.Error -> Unit
            }
        }
    }

    fun onSendVerificationEmail() {
        if (_uiState.value.isSendingVerification) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isSendingVerification = true, feedbackMessage = null, isFeedbackError = false)
            }
            when (val result = sendEmailVerificationUseCase()) {
                is AppResult.Success -> {
                    telemetryTracker.logEvent("verification_email_sent")
                    _uiState.update {
                        it.copy(
                            isSendingVerification = false,
                            feedbackMessage = "Verification email sent. Check your inbox and tap Refresh.",
                            isFeedbackError = false,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSendingVerification = false,
                            feedbackMessage = result.message,
                            isFeedbackError = true,
                        )
                    }
                }
            }
        }
    }

    fun onRefreshVerificationStatus() {
        if (_uiState.value.isRefreshingVerification) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isRefreshingVerification = true, feedbackMessage = null, isFeedbackError = false)
            }
            when (val result = getAccountSecurityStatusUseCase(refreshFromServer = true)) {
                is AppResult.Success -> {
                    if (result.data.isEmailVerified) {
                        telemetryTracker.logEvent("email_verified")
                    }
                    _uiState.update {
                        it.copy(
                            isRefreshingVerification = false,
                            securityStatus = result.data,
                            feedbackMessage = if (result.data.isEmailVerified) {
                                "Your email address is verified."
                            } else {
                                "Email is not verified yet."
                            },
                            isFeedbackError = !result.data.isEmailVerified,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isRefreshingVerification = false,
                            feedbackMessage = result.message,
                            isFeedbackError = true,
                        )
                    }
                }
            }
        }
    }

    fun onOpenChangePassword() {
        _uiState.update {
            it.copy(isChangePasswordOpen = true, changePasswordError = null, feedbackMessage = null)
        }
    }

    fun onDismissChangePassword() {
        if (_uiState.value.isChangingPassword) return
        _uiState.update { it.copy(isChangePasswordOpen = false, changePasswordError = null) }
    }

    fun onSubmitChangePassword(currentPassword: String, newPassword: String, confirmPassword: String) {
        if (_uiState.value.isChangingPassword) return
        viewModelScope.launch {
            _uiState.update { it.copy(isChangingPassword = true, changePasswordError = null) }
            when (
                val result = changePasswordUseCase(
                    currentPassword = currentPassword,
                    newPassword = newPassword,
                    confirmPassword = confirmPassword,
                )
            ) {
                is AppResult.Success -> {
                    telemetryTracker.logEvent("password_changed")
                    _uiState.update {
                        it.copy(
                            isChangingPassword = false,
                            isChangePasswordOpen = false,
                            changePasswordError = null,
                            feedbackMessage = "Password updated successfully.",
                            isFeedbackError = false,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isChangingPassword = false,
                            changePasswordError = result.message,
                        )
                    }
                }
            }
        }
    }

    fun onOpenDeleteAccount() {
        _uiState.update {
            it.copy(isDeleteAccountOpen = true, deleteAccountError = null, feedbackMessage = null)
        }
    }

    fun onDismissDeleteAccount() {
        if (_uiState.value.isDeletingAccount) return
        _uiState.update { it.copy(isDeleteAccountOpen = false, deleteAccountError = null) }
    }

    fun onConfirmDeleteAccount(currentPassword: String, confirmationText: String) {
        if (_uiState.value.isDeletingAccount) return
        val requiresPassword = _uiState.value.securityStatus.hasPasswordProvider
        viewModelScope.launch {
            _uiState.update { it.copy(isDeletingAccount = true, deleteAccountError = null) }
            when (
                val result = deleteAccountUseCase(
                    currentPassword = currentPassword,
                    requiresPassword = requiresPassword,
                    confirmationText = confirmationText,
                )
            ) {
                is AppResult.Success -> {
                    telemetryTracker.logEvent("account_deleted")
                    _uiState.update {
                        it.copy(
                            isDeletingAccount = false,
                            isDeleteAccountOpen = false,
                            deleteAccountError = null,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isDeletingAccount = false,
                            deleteAccountError = result.message,
                        )
                    }
                }
            }
        }
    }

    fun onSyncPushNotifications() {
        val uid = uidFlow.value
        if (uid.isBlank() || _uiState.value.isSyncingPushToken) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isSyncingPushToken = true, feedbackMessage = null, isFeedbackError = false)
            }
            when (val result = syncPushTokenUseCase.syncCurrentToken(uid)) {
                is AppResult.Success -> {
                    telemetryTracker.logEvent("push_token_synced")
                    _uiState.update {
                        it.copy(
                            isSyncingPushToken = false,
                            feedbackMessage = "Push notifications active on this device.",
                            isFeedbackError = false,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSyncingPushToken = false,
                            feedbackMessage = result.message,
                            isFeedbackError = true,
                        )
                    }
                }
            }
        }
    }

    fun onDismissFeedback() {
        _uiState.update { it.copy(feedbackMessage = null, isFeedbackError = false) }
    }

    fun onUnblockUser(targetUid: String) {
        val viewerUid = uidFlow.value
        if (viewerUid.isBlank() || targetUid in _uiState.value.unblockingUids) return
        viewModelScope.launch {
            _uiState.update { it.copy(unblockingUids = it.unblockingUids + targetUid) }
            toggleBlockUserUseCase(viewerUid = viewerUid, targetUid = targetUid, block = false)
            _uiState.update { it.copy(unblockingUids = it.unblockingUids - targetUid) }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeBlockedAccounts() {
        uidFlow
            .flatMapLatest { uid ->
                if (uid.isBlank()) {
                    flowOf(AppResult.Success(emptyList()))
                } else {
                    observeBlockedUsersUseCase(uid)
                }
            }
            .onEach { result ->
                if (result is AppResult.Success) {
                    _uiState.update { it.copy(blockedUsers = result.data) }
                }
            }
            .launchIn(viewModelScope)
    }

    fun onSelectThemePreference(preference: ThemePreference) {
        if (_uiState.value.themePreference == preference) return
        _uiState.update { it.copy(themePreference = preference) }
        viewModelScope.launch {
            setThemePreferenceUseCase(preference)
        }
    }

    private fun observeTheme() {
        observeThemePreferenceUseCase()
            .onEach { preference ->
                _uiState.update { it.copy(themePreference = preference) }
            }
            .launchIn(viewModelScope)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeUser() {
        uidFlow
            .flatMapLatest { uid ->
                if (uid.isBlank()) {
                    flowOf(null)
                } else {
                    _uiState.update { it.copy(isLoading = true, errorMessage = null) }
                    getUserProfileUseCase(uid)
                }
            }
            .onEach { result ->
                when (result) {
                    null -> Unit
                    is AppResult.Success -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                user = result.data,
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
            .launchIn(viewModelScope)
    }
}
