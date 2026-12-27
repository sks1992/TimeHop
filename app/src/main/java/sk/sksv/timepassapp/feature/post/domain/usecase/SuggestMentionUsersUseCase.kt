package sk.sksv.timepassapp.feature.post.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.search.domain.repository.SearchRepository
import java.util.Locale
import javax.inject.Inject

/** Suggests users for `@mention` autocomplete in post captions and comments. */
class SuggestMentionUsersUseCase @Inject constructor(
    private val searchRepository: SearchRepository,
) {
    suspend operator fun invoke(
        mentionPrefix: String?,
        excludeUid: String = "",
        limit: Int = DEFAULT_LIMIT,
    ): AppResult<List<User>> {
        if (mentionPrefix == null) {
            return AppResult.Success(emptyList())
        }
        val normalized = mentionPrefix.trim().removePrefix("@").lowercase(Locale.ROOT)
        return when (val result = searchRepository.searchUsers(normalized)) {
            is AppResult.Error -> result
            is AppResult.Success -> AppResult.Success(
                result.data
                    .filter { it.uid != excludeUid && it.username.isNotBlank() }
                    .take(limit.coerceIn(1, MAX_LIMIT)),
            )
        }
    }

    companion object {
        const val DEFAULT_LIMIT = 8
        private const val MAX_LIMIT = 20
    }
}
