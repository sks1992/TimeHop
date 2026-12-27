package sk.sksv.timepassapp.feature.search.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.search.domain.repository.SearchRepository
import java.util.Locale
import javax.inject.Inject

/** Looks up a single user by `@username` handle (case-insensitive). */
class GetUserByUsernameUseCase @Inject constructor(
    private val searchRepository: SearchRepository,
) {
    suspend operator fun invoke(username: String): AppResult<User?> {
        val normalized = username.trim().removePrefix("@").lowercase(Locale.ROOT)
        if (normalized.isEmpty()) {
            return AppResult.Success(null)
        }
        return searchRepository.getUserByUsername(normalized)
    }
}
