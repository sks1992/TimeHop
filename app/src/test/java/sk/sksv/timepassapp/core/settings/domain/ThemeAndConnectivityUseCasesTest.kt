package sk.sksv.timepassapp.core.settings.domain

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.sksv.timepassapp.core.model.ThemePreference
import sk.sksv.timepassapp.core.network.FakeNetworkConnectivityRepository
import sk.sksv.timepassapp.core.network.domain.usecase.ObserveNetworkConnectivityUseCase
import sk.sksv.timepassapp.core.settings.FakeThemePreferenceRepository
import sk.sksv.timepassapp.core.settings.domain.usecase.ObserveThemePreferenceUseCase
import sk.sksv.timepassapp.core.settings.domain.usecase.SetThemePreferenceUseCase

class ThemeAndConnectivityUseCasesTest {

    @Test
    fun themePreference_parsesStoredValuesSafely_andPersistsUpdates() = runTest {
        assertEquals(ThemePreference.SYSTEM, ThemePreference.fromStoredValue(null))
        assertEquals(ThemePreference.SYSTEM, ThemePreference.fromStoredValue("invalid"))
        assertEquals(ThemePreference.DARK, ThemePreference.fromStoredValue("dark"))
        assertEquals(ThemePreference.LIGHT, ThemePreference.fromStoredValue("LIGHT"))

        val repo = FakeThemePreferenceRepository()
        val observe = ObserveThemePreferenceUseCase(repo)
        val set = SetThemePreferenceUseCase(repo)

        assertEquals(ThemePreference.SYSTEM, observe().first())
        set(ThemePreference.DARK)
        assertEquals(ThemePreference.DARK, observe().first())
        set(ThemePreference.LIGHT)
        assertEquals(ThemePreference.LIGHT, observe().first())
    }

    @Test
    fun observeNetworkConnectivity_tracksOnlineAndOfflineTransitions() = runTest {
        val repo = FakeNetworkConnectivityRepository(initialOnline = true)
        val observeOnline = ObserveNetworkConnectivityUseCase(repo)

        assertTrue(observeOnline().first())
        repo.setOnline(false)
        assertFalse(observeOnline().first())
        repo.setOnline(true)
        assertTrue(observeOnline().first())
    }
}
