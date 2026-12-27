package sk.sksv.timepassapp.feature.safety.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.ContentReport
import sk.sksv.timepassapp.core.model.ReportReason
import sk.sksv.timepassapp.core.model.ReportTargetType
import sk.sksv.timepassapp.feature.safety.domain.repository.SafetyRepository
import javax.inject.Inject

/** Validates and submits a post or comment moderation report into Firestore `reports/{reportId}`. */
class ReportContentUseCase @Inject constructor(
    private val safetyRepository: SafetyRepository,
) {
    suspend operator fun invoke(
        reporterId: String,
        targetType: ReportTargetType,
        targetId: String,
        targetAuthorId: String = "",
        reason: ReportReason,
        details: String = "",
    ): AppResult<ContentReport> {
        val cleanReporter = reporterId.trim()
        val cleanTargetId = targetId.trim()
        val cleanDetails = details.trim()

        if (cleanReporter.isEmpty()) {
            return AppResult.Error("Sign in required to report content")
        }
        if (cleanTargetId.isEmpty()) {
            return AppResult.Error("Content ID is required")
        }
        if (cleanDetails.length > MAX_DETAILS_LENGTH) {
            return AppResult.Error("Report notes must be $MAX_DETAILS_LENGTH characters or less")
        }

        return safetyRepository.submitReport(
            reporterId = cleanReporter,
            targetType = targetType,
            targetId = cleanTargetId,
            targetAuthorId = targetAuthorId.trim(),
            reason = reason,
            details = cleanDetails,
        )
    }

    companion object {
        const val MAX_DETAILS_LENGTH = 300
    }
}
