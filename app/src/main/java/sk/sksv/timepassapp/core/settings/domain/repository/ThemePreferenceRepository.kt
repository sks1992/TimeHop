package sk.sksv.timepassapp.core.settings.domain.repository

import kotlinx.coroutines.flow.Flow
import sk.sksv.timepassapp.core.model.ThemePreference

/** Contract for observing and persisting the user's selected app appearance mode. */
interface ThemePreferenceRepository {
    fun observeThemePreference(): Flow<ThemePreference>

    suspend fun setThemePreference(preference: ThemePreference)
}
