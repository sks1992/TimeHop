package sk.sksv.timepassapp.ui

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import sk.sksv.timepassapp.core.model.AuthSessionState
import sk.sksv.timepassapp.core.model.DeepLinkTarget
import sk.sksv.timepassapp.core.model.ThemePreference
import sk.sksv.timepassapp.core.network.FakeNetworkConnectivityRepository
import sk.sksv.timepassapp.core.network.domain.usecase.ObserveNetworkConnectivityUseCase
import sk.sksv.timepassapp.core.settings.FakeThemePreferenceRepository
import sk.sksv.timepassapp.core.settings.domain.usecase.ObserveThemePreferenceUseCase
import sk.sksv.timepassapp.core.telemetry.FakeTelemetryTracker
import sk.sksv.timepassapp.feature.auth.FakeAuthRepository
import sk.sksv.timepassapp.feature.auth.domain.usecase.ObserveAuthStateUseCase
import sk.sksv.timepassapp.feature.auth.domain.usecase.SignOutUseCase
import sk.sksv.timepassapp.feature.notifications.FakePushRepository
import sk.sksv.timepassapp.feature.notifications.domain.usecase.SyncPushTokenUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ParseDeepLinkUseCase
import sk.sksv.timepassapp.testing.MainDispatcherRule

@OptIn(ExperimentalCoroutinesApi::class)
class TimeHopSessionViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun sessionState_reflectsAuthThemeAndConnectivityChanges() = runTest {
        val authRepo = FakeAuthRepository(AuthSessionState.Unauthenticated)
        val themeRepo = FakeThemePreferenceRepository(ThemePreference.SYSTEM)
        val networkRepo = FakeNetworkConnectivityRepository(initialOnline = true)
        val pushRepo = FakePushRepository()
        val telemetry = FakeTelemetryTracker()

        val viewModel = TimeHopSessionViewModel(
            observeAuthStateUseCase = ObserveAuthStateUseCase(authRepo),
            signOutUseCase = SignOutUseCase(authRepo),
            observeThemePreferenceUseCase = ObserveThemePreferenceUseCase(themeRepo),
            observeNetworkConnectivityUseCase = ObserveNetworkConnectivityUseCase(networkRepo),
            parseDeepLinkUseCase = ParseDeepLinkUseCase(),
            syncPushTokenUseCase = SyncPushTokenUseCase(pushRepo),
            telemetryTracker = telemetry,
        )

        val collectJob1 = launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.sessionState.collect() }
        val collectJob2 = launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.themePreference.collect() }
        val collectJob3 = launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.isOnline.collect() }

        assertEquals(AuthSessionState.Unauthenticated, viewModel.sessionState.value)
        assertEquals(ThemePreference.SYSTEM, viewModel.themePreference.value)
        assertTrue(viewModel.isOnline.value)

        val signedIn = AuthSessionState.Authenticated(uid = "u1", email = "u1@example.com")
        authRepo.setSession(signedIn)
        assertEquals(signedIn, viewModel.sessionState.value)
        assertEquals("u1", telemetry.activeUserId)
        assertEquals(listOf("u1"), pushRepo.syncedUids)

        themeRepo.setThemePreference(ThemePreference.DARK)
        assertEquals(ThemePreference.DARK, viewModel.themePreference.value)

        networkRepo.setOnline(false)
        assertFalse(viewModel.isOnline.value)

        viewModel.onScreenViewed("home")
        assertEquals(listOf("home"), telemetry.screenViews)

        viewModel.onDeepLinkReceived("https://timehop.app/post/p99")
        assertEquals(DeepLinkTarget.PostDetail("p99"), viewModel.pendingDeepLink.value)
        viewModel.consumePendingDeepLink()
        assertEquals(null, viewModel.pendingDeepLink.value)

        viewModel.onSignOut()
        assertEquals(AuthSessionState.Unauthenticated, viewModel.sessionState.value)
        assertEquals(listOf("u1"), pushRepo.removedUids)
        assertEquals(null, telemetry.activeUserId)

        collectJob1.cancel()
        collectJob2.cancel()
        collectJob3.cancel()
    }
}
