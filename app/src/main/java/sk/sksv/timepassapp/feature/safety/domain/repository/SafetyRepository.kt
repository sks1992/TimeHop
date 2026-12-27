package sk.sksv.timepassapp.feature.safety.domain.repository

import kotlinx.coroutines.flow.Flow
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.BlockedUser
import sk.sksv.timepassapp.core.model.ContentReport
import sk.sksv.timepassapp.core.model.ReportReason
import sk.sksv.timepassapp.core.model.ReportTargetType

/** Contract for blocking/unblocking accounts and submitting moderation reports. */
interface SafetyRepository {
    fun observeBlockedUserIds(viewerUid: String): Flow<Set<String>>

    fun observeBlockedUsers(viewerUid: String): Flow<AppResult<List<BlockedUser>>>

    suspend fun setUserBlocked(
        viewerUid: String,
        targetUid: String,
        blocked: Boolean,
    ): AppResult<Boolean>

    suspend fun submitReport(
        reporterId: String,
        targetType: ReportTargetType,
        targetId: String,
        targetAuthorId: String,
        reason: ReportReason,
        details: String,
    ): AppResult<ContentReport>
}
