package sk.sksv.timepassapp.feature.home.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.home.domain.model.HomeFeedPage
import sk.sksv.timepassapp.feature.home.domain.repository.HomeFeedRepository
import javax.inject.Inject

/** Forces a server refresh of the first page of followed users' posts. */
class RefreshHomeFeedUseCase @Inject constructor(
    private val homeFeedRepository: HomeFeedRepository,
) {
    suspend operator fun invoke(
        viewerUid: String,
        pageSize: Int = HomeFeedRepository.DEFAULT_PAGE_SIZE,
    ): AppResult<HomeFeedPage> {
        if (viewerUid.isBlank()) {
            return AppResult.Error("User session not found")
        }
        if (pageSize <= 0) {
            return AppResult.Error("Page size must be positive")
        }
        return homeFeedRepository.refreshHomeFeed(
            viewerUid = viewerUid.trim(),
            pageSize = pageSize,
        )
    }
}
