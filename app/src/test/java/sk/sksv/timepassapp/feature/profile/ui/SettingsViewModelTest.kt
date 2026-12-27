package sk.sksv.timepassapp.feature.profile.ui

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import sk.sksv.timepassapp.core.model.AccountSecurityStatus
import sk.sksv.timepassapp.core.model.ThemePreference
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.core.settings.FakeThemePreferenceRepository
import sk.sksv.timepassapp.core.settings.domain.usecase.ObserveThemePreferenceUseCase
import sk.sksv.timepassapp.core.settings.domain.usecase.SetThemePreferenceUseCase
import sk.sksv.timepassapp.core.telemetry.FakeTelemetryTracker
import sk.sksv.timepassapp.feature.auth.FakeAuthRepository
import sk.sksv.timepassapp.feature.auth.domain.usecase.ChangePasswordUseCase
import sk.sksv.timepassapp.feature.auth.domain.usecase.DeleteAccountUseCase
import sk.sksv.timepassapp.feature.auth.domain.usecase.GetAccountSecurityStatusUseCase
import sk.sksv.timepassapp.feature.auth.domain.usecase.SendEmailVerificationUseCase
import sk.sksv.timepassapp.feature.notifications.FakePushRepository
import sk.sksv.timepassapp.feature.notifications.domain.usecase.SyncPushTokenUseCase
import sk.sksv.timepassapp.feature.profile.FakeProfileRepository
import sk.sksv.timepassapp.feature.profile.domain.usecase.GetUserProfileUseCase
import sk.sksv.timepassapp.feature.safety.FakeSafetyRepository
import sk.sksv.timepassapp.feature.safety.domain.usecase.ObserveBlockedUsersUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ToggleBlockUserUseCase
import sk.sksv.timepassapp.testing.MainDispatcherRule

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun load_observesSignedInUserAndPersistsThemePreference() = runTest {
        val user = User(
            uid = "u1",
            email = "sandeep@example.com",
            username = "sandeep_kumar",
            displayName = "Sandeep kumar",
        )
        val profileRepo = FakeProfileRepository(user)
        val themeRepo = FakeThemePreferenceRepository(ThemePreference.SYSTEM)
        val safetyRepo = FakeSafetyRepository().apply { seedBlocked("u1", "u9") }
        val authRepo = FakeAuthRepository().apply {
            securityStatus = AccountSecurityStatus(
                email = "sandeep@example.com",
                isEmailVerified = false,
                hasPasswordProvider = true,
            )
            refreshedSecurityStatus = securityStatus.copy(isEmailVerified = true)
        }
        val pushRepo = FakePushRepository()
        val telemetry = FakeTelemetryTracker()
        val viewModel = buildViewModel(
            profileRepo = profileRepo,
            themeRepo = themeRepo,
            safetyRepo = safetyRepo,
            authRepo = authRepo,
            pushRepo = pushRepo,
            telemetry = telemetry,
        )

        viewModel.load("u1")
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals("sandeep_kumar", viewModel.uiState.value.user?.username)
        assertEquals("sandeep@example.com", viewModel.uiState.value.user?.email)
        assertEquals(ThemePreference.SYSTEM, viewModel.uiState.value.themePreference)
        assertEquals(listOf("u9"), viewModel.uiState.value.blockedUsers.map { it.uid })
        assertFalse(viewModel.uiState.value.securityStatus.isEmailVerified)

        viewModel.onSendVerificationEmail()
        advanceUntilIdle()
        assertEquals(1, authRepo.sendVerificationCalls)

        viewModel.onRefreshVerificationStatus()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.securityStatus.isEmailVerified)

        viewModel.onSubmitChangePassword("oldPass1", "newPass2", "newPass2")
        advanceUntilIdle()
        assertEquals("oldPass1" to "newPass2", authRepo.lastChangedPasswordArgs)
        assertEquals("Password updated successfully.", viewModel.uiState.value.feedbackMessage)

        viewModel.onSyncPushNotifications()
        advanceUntilIdle()
        assertEquals(listOf("u1"), pushRepo.syncedUids)

        viewModel.onUnblockUser("u9")
        advanceUntilIdle()
        assertEquals(emptyList<String>(), viewModel.uiState.value.blockedUsers.map { it.uid })

        viewModel.onSelectThemePreference(ThemePreference.DARK)
        advanceUntilIdle()
        assertEquals(ThemePreference.DARK, viewModel.uiState.value.themePreference)

        profileRepo.putUser(user.copy(displayName = "Sandeep K"))
        advanceUntilIdle()
        assertEquals("Sandeep K", viewModel.uiState.value.user?.displayName)

        viewModel.onOpenDeleteAccount()
        viewModel.onConfirmDeleteAccount("newPass2", "")
        advanceUntilIdle()
        assertEquals(1, authRepo.deleteAccountCalls)
        assertFalse(viewModel.uiState.value.isDeleteAccountOpen)
    }

    @Test
    fun load_errorUpdatesErrorMessage() = runTest {
        val repo = FakeProfileRepository(
            User(uid = "u1", email = "a@b.com", username = "u1", displayName = "U1"),
        ).apply {
            observeError = "Profile unavailable"
        }
        val viewModel = buildViewModel(profileRepo = repo)

        viewModel.load("u1")
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals("Profile unavailable", viewModel.uiState.value.errorMessage)
    }

    private fun buildViewModel(
        profileRepo: FakeProfileRepository,
        themeRepo: FakeThemePreferenceRepository = FakeThemePreferenceRepository(ThemePreference.SYSTEM),
        safetyRepo: FakeSafetyRepository = FakeSafetyRepository(),
        authRepo: FakeAuthRepository = FakeAuthRepository(),
        pushRepo: FakePushRepository = FakePushRepository(),
        telemetry: FakeTelemetryTracker = FakeTelemetryTracker(),
    ) = SettingsViewModel(
        getUserProfileUseCase = GetUserProfileUseCase(profileRepo),
        observeThemePreferenceUseCase = ObserveThemePreferenceUseCase(themeRepo),
        setThemePreferenceUseCase = SetThemePreferenceUseCase(themeRepo),
        observeBlockedUsersUseCase = ObserveBlockedUsersUseCase(safetyRepo),
        toggleBlockUserUseCase = ToggleBlockUserUseCase(safetyRepo),
        getAccountSecurityStatusUseCase = GetAccountSecurityStatusUseCase(authRepo),
        sendEmailVerificationUseCase = SendEmailVerificationUseCase(authRepo),
        changePasswordUseCase = ChangePasswordUseCase(authRepo),
        deleteAccountUseCase = DeleteAccountUseCase(authRepo),
        syncPushTokenUseCase = SyncPushTokenUseCase(pushRepo),
        telemetryTracker = telemetry,
    )
}
