package sk.sksv.timepassapp.feature.safety.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.safety.domain.repository.SafetyRepository
import javax.inject.Inject

/** Validates and blocks or unblocks [targetUid] for [viewerUid]. */
class ToggleBlockUserUseCase @Inject constructor(
    private val safetyRepository: SafetyRepository,
) {
    suspend operator fun invoke(
        viewerUid: String,
        targetUid: String,
        block: Boolean,
    ): AppResult<Boolean> {
        val cleanViewer = viewerUid.trim()
        val cleanTarget = targetUid.trim()
        if (cleanViewer.isEmpty()) {
            return AppResult.Error("Sign in required to manage blocked accounts")
        }
        if (cleanTarget.isEmpty()) {
            return AppResult.Error("Invalid user")
        }
        if (cleanViewer == cleanTarget) {
            return AppResult.Error("You cannot block yourself")
        }
        return safetyRepository.setUserBlocked(cleanViewer, cleanTarget, block)
    }
}
