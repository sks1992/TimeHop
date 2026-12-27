package sk.sksv.timepassapp.feature.search.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.search.domain.repository.SearchRepository
import java.util.Locale
import javax.inject.Inject

/** Normalizes a search query and finds matching users by lowercase username or display name. */
class SearchUsersUseCase @Inject constructor(
    private val searchRepository: SearchRepository,
) {
    suspend operator fun invoke(query: String): AppResult<List<User>> {
        val normalized = normalizeQuery(query)
        if (normalized.isEmpty()) {
            return AppResult.Success(emptyList())
        }
        return searchRepository.searchUsers(normalized)
    }

    companion object {
        fun normalizeQuery(raw: String): String =
            raw.trim().removePrefix("@").trim().lowercase(Locale.ROOT)
    }
}
