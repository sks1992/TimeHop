package sk.sksv.timepassapp.core.settings.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import sk.sksv.timepassapp.core.model.ThemePreference
import sk.sksv.timepassapp.core.settings.domain.repository.ThemePreferenceRepository
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.timeHopSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "timehop_settings",
)

/** DataStore Preferences implementation of [ThemePreferenceRepository]. */
@Singleton
class DataStoreThemePreferenceRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : ThemePreferenceRepository {

    override fun observeThemePreference(): Flow<ThemePreference> =
        context.timeHopSettingsDataStore.data
            .catch { throwable ->
                if (throwable is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw throwable
                }
            }
            .map { prefs ->
                ThemePreference.fromStoredValue(prefs[KEY_THEME_PREFERENCE])
            }

    override suspend fun setThemePreference(preference: ThemePreference) {
        context.timeHopSettingsDataStore.edit { prefs ->
            prefs[KEY_THEME_PREFERENCE] = preference.name
        }
    }

    private companion object {
        val KEY_THEME_PREFERENCE = stringPreferencesKey("theme_preference")
    }
}
