package sk.sksv.timepassapp.feature.reels.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.reels.domain.model.ShortVideosPage
import sk.sksv.timepassapp.feature.reels.domain.repository.ReelsRepository
import javax.inject.Inject

/** Loads or refreshes paginated short video posts for the full-screen Reels feed. */
class GetShortVideosFeedUseCase @Inject constructor(
    private val reelsRepository: ReelsRepository,
) {
    suspend operator fun invoke(
        viewerUid: String,
        cursorMillis: Long? = null,
        cursorPostId: String? = null,
        pageSize: Int = ReelsRepository.DEFAULT_PAGE_SIZE,
        forceRefresh: Boolean = false,
    ): AppResult<ShortVideosPage> {
        val normalizedUid = viewerUid.trim()
        if (normalizedUid.isEmpty()) {
            return AppResult.Error("Sign in required to watch Reels")
        }
        val safePageSize = pageSize.coerceIn(1, MAX_PAGE_SIZE)
        return if (forceRefresh) {
            reelsRepository.refreshShortVideosFeed(
                viewerUid = normalizedUid,
                pageSize = safePageSize,
            )
        } else {
            reelsRepository.getShortVideosFeed(
                viewerUid = normalizedUid,
                cursorMillis = cursorMillis,
                cursorPostId = cursorPostId,
                pageSize = safePageSize,
            )
        }
    }

    companion object {
        private const val MAX_PAGE_SIZE = 30
    }
}
