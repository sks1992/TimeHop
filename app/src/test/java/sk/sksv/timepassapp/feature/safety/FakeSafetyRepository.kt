package sk.sksv.timepassapp.feature.safety

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.BlockedUser
import sk.sksv.timepassapp.core.model.ContentReport
import sk.sksv.timepassapp.core.model.ReportReason
import sk.sksv.timepassapp.core.model.ReportTargetType
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.safety.domain.repository.SafetyRepository

class FakeSafetyRepository(
    private val knownUsers: Map<String, User> = emptyMap(),
) : SafetyRepository {

    private val blockedByViewer = MutableStateFlow<Map<String, List<BlockedUser>>>(emptyMap())
    val submittedReports = mutableListOf<ContentReport>()

    var blockError: String? = null
    var reportError: String? = null
    var observeError: String? = null

    fun seedBlocked(viewerUid: String, vararg targetUids: String) {
        val entries = targetUids.map { targetUid ->
            val user = knownUsers[targetUid]
            BlockedUser(
                uid = targetUid,
                username = user?.username ?: targetUid,
                displayName = user?.displayName ?: targetUid,
                photoUrl = user?.photoUrl.orEmpty(),
                blockedAtMillis = 1_000L,
            )
        }
        blockedByViewer.value = blockedByViewer.value + (viewerUid to entries)
    }

    override fun observeBlockedUserIds(viewerUid: String): Flow<Set<String>> =
        blockedByViewer.map { map ->
            map[viewerUid].orEmpty().mapTo(mutableSetOf()) { it.uid }
        }

    override fun observeBlockedUsers(viewerUid: String): Flow<AppResult<List<BlockedUser>>> =
        blockedByViewer.map { map ->
            val error = observeError
            if (error != null) {
                AppResult.Error(error)
            } else {
                AppResult.Success(map[viewerUid].orEmpty())
            }
        }

    override suspend fun setUserBlocked(
        viewerUid: String,
        targetUid: String,
        blocked: Boolean,
    ): AppResult<Boolean> {
        blockError?.let { return AppResult.Error(it) }
        val current = blockedByViewer.value[viewerUid].orEmpty()
        val updated = if (blocked) {
            if (current.any { it.uid == targetUid }) {
                current
            } else {
                val user = knownUsers[targetUid]
                current + BlockedUser(
                    uid = targetUid,
                    username = user?.username ?: targetUid,
                    displayName = user?.displayName ?: targetUid,
                    photoUrl = user?.photoUrl.orEmpty(),
                    blockedAtMillis = 2_000L,
                )
            }
        } else {
            current.filterNot { it.uid == targetUid }
        }
        blockedByViewer.value = blockedByViewer.value + (viewerUid to updated)
        return AppResult.Success(blocked)
    }

    override suspend fun submitReport(
        reporterId: String,
        targetType: ReportTargetType,
        targetId: String,
        targetAuthorId: String,
        reason: ReportReason,
        details: String,
    ): AppResult<ContentReport> {
        reportError?.let { return AppResult.Error(it) }
        val report = ContentReport(
            id = "report-${submittedReports.size + 1}",
            reporterId = reporterId,
            targetType = targetType,
            targetId = targetId,
            targetAuthorId = targetAuthorId,
            reason = reason,
            details = details,
            createdAtMillis = 3_000L,
        )
        submittedReports += report
        return AppResult.Success(report)
    }
}
