package sk.sksv.timepassapp.feature.search.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.feature.search.domain.repository.SearchRepository
import javax.inject.Inject

/** Loads recent public posts for the Search tab's 3-column Explore grid. */
class GetExplorePostsUseCase @Inject constructor(
    private val searchRepository: SearchRepository,
) {
    suspend operator fun invoke(
        limit: Int = SearchRepository.DEFAULT_EXPLORE_LIMIT,
    ): AppResult<List<Post>> = searchRepository.getExplorePosts(limit)
}
