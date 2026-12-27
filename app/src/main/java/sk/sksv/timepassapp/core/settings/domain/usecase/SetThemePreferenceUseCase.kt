package sk.sksv.timepassapp.core.settings.domain.usecase

import sk.sksv.timepassapp.core.model.ThemePreference
import sk.sksv.timepassapp.core.settings.domain.repository.ThemePreferenceRepository
import javax.inject.Inject

/** Persists a new [ThemePreference] selection cleanly. */
class SetThemePreferenceUseCase @Inject constructor(
    private val themePreferenceRepository: ThemePreferenceRepository,
) {
    suspend operator fun invoke(preference: ThemePreference) {
        themePreferenceRepository.setThemePreference(preference)
    }
}
