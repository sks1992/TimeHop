package sk.sksv.timepassapp.core.settings.domain.usecase

import kotlinx.coroutines.flow.Flow
import sk.sksv.timepassapp.core.model.ThemePreference
import sk.sksv.timepassapp.core.settings.domain.repository.ThemePreferenceRepository
import javax.inject.Inject

/** Streams the persisted [ThemePreference] for app-wide theme switching. */
class ObserveThemePreferenceUseCase @Inject constructor(
    private val themePreferenceRepository: ThemePreferenceRepository,
) {
    operator fun invoke(): Flow<ThemePreference> =
        themePreferenceRepository.observeThemePreference()
}
