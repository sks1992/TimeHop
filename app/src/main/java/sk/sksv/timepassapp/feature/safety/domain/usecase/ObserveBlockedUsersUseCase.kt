package sk.sksv.timepassapp.feature.safety.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.BlockedUser
import sk.sksv.timepassapp.feature.safety.domain.repository.SafetyRepository
import javax.inject.Inject

/** Streams hydrated blocked account profiles for the Settings blocked users manager. */
class ObserveBlockedUsersUseCase @Inject constructor(
    private val safetyRepository: SafetyRepository,
) {
    operator fun invoke(viewerUid: String): Flow<AppResult<List<BlockedUser>>> {
        val cleanUid = viewerUid.trim()
        if (cleanUid.isEmpty()) return flowOf(AppResult.Success(emptyList()))
        return safetyRepository.observeBlockedUsers(cleanUid)
    }
}
