package sk.sksv.timepassapp.feature.home.domain.repository

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.home.domain.model.FeedSectionType
import sk.sksv.timepassapp.feature.home.domain.model.HomeFeedPage

/** Contract for fetching and refreshing prioritized + discovery Home feed pages. */
interface HomeFeedRepository {
    suspend fun getHomeFeed(
        viewerUid: String,
        cursorSection: FeedSectionType? = null,
        cursorMillis: Long? = null,
        cursorPostId: String? = null,
        pageSize: Int = DEFAULT_PAGE_SIZE,
    ): AppResult<HomeFeedPage>

    suspend fun refreshHomeFeed(
        viewerUid: String,
        pageSize: Int = DEFAULT_PAGE_SIZE,
    ): AppResult<HomeFeedPage>

    companion object {
        const val DEFAULT_PAGE_SIZE = 10
    }
}
