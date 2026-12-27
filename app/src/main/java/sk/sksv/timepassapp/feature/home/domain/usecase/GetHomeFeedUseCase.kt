package sk.sksv.timepassapp.feature.home.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.home.domain.model.FeedSectionType
import sk.sksv.timepassapp.feature.home.domain.model.HomeFeedPage
import sk.sksv.timepassapp.feature.home.domain.repository.HomeFeedRepository
import javax.inject.Inject

/** Loads initial or next paginated Home feed page (followed posts prioritized, then discovery). */
class GetHomeFeedUseCase @Inject constructor(
    private val homeFeedRepository: HomeFeedRepository,
) {
    suspend operator fun invoke(
        viewerUid: String,
        cursorSection: FeedSectionType? = null,
        cursorMillis: Long? = null,
        cursorPostId: String? = null,
        pageSize: Int = HomeFeedRepository.DEFAULT_PAGE_SIZE,
    ): AppResult<HomeFeedPage> {
        if (viewerUid.isBlank()) {
            return AppResult.Error("User session not found")
        }
        if (pageSize <= 0) {
            return AppResult.Error("Page size must be positive")
        }
        return homeFeedRepository.getHomeFeed(
            viewerUid = viewerUid.trim(),
            cursorSection = cursorSection,
            cursorMillis = cursorMillis,
            cursorPostId = cursorPostId,
            pageSize = pageSize,
        )
    }
}
