package sk.sksv.timepassapp.core.settings

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import sk.sksv.timepassapp.core.model.ThemePreference
import sk.sksv.timepassapp.core.settings.domain.repository.ThemePreferenceRepository

class FakeThemePreferenceRepository(
    initial: ThemePreference = ThemePreference.SYSTEM,
) : ThemePreferenceRepository {

    private val preferenceFlow = MutableStateFlow(initial)

    override fun observeThemePreference(): Flow<ThemePreference> = preferenceFlow

    override suspend fun setThemePreference(preference: ThemePreference) {
        preferenceFlow.value = preference
    }
}
