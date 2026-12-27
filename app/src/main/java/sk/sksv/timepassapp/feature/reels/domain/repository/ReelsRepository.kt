package sk.sksv.timepassapp.feature.reels.domain.repository

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.reels.domain.model.ShortVideosPage

/** Contract for loading paginated short video posts (`mediaType == VIDEO`) for Reels. */
interface ReelsRepository {
    suspend fun getShortVideosFeed(
        viewerUid: String,
        cursorMillis: Long? = null,
        cursorPostId: String? = null,
        pageSize: Int = DEFAULT_PAGE_SIZE,
    ): AppResult<ShortVideosPage>

    suspend fun refreshShortVideosFeed(
        viewerUid: String,
        pageSize: Int = DEFAULT_PAGE_SIZE,
    ): AppResult<ShortVideosPage>

    companion object {
        const val DEFAULT_PAGE_SIZE = 8
    }
}
