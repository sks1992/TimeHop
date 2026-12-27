package sk.sksv.timepassapp.feature.safety.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import sk.sksv.timepassapp.feature.safety.domain.repository.SafetyRepository
import javax.inject.Inject

/** Streams the live set of user IDs blocked by the signed-in viewer for feed/search/chat filtering. */
class ObserveBlockedUserIdsUseCase @Inject constructor(
    private val safetyRepository: SafetyRepository,
) {
    operator fun invoke(viewerUid: String): Flow<Set<String>> {
        val cleanUid = viewerUid.trim()
        if (cleanUid.isEmpty()) return flowOf(emptySet())
        return safetyRepository.observeBlockedUserIds(cleanUid)
    }
}
