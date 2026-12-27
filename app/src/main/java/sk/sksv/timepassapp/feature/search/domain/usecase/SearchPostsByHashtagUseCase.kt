package sk.sksv.timepassapp.feature.search.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.feature.create.domain.validation.PostValidator
import sk.sksv.timepassapp.feature.search.domain.repository.SearchRepository
import javax.inject.Inject

/** Normalizes a `#hashtag` query and finds matching TimeHop posts. */
class SearchPostsByHashtagUseCase @Inject constructor(
    private val searchRepository: SearchRepository,
) {
    suspend operator fun invoke(rawHashtag: String): AppResult<List<Post>> {
        val normalized = PostValidator.normalizeHashtag(rawHashtag)
        if (normalized.isEmpty()) {
            return AppResult.Success(emptyList())
        }
        return searchRepository.searchPostsByHashtag(normalized)
    }
}
