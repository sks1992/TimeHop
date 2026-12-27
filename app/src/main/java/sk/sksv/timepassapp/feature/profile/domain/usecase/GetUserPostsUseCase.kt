package sk.sksv.timepassapp.feature.profile.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.feature.create.domain.repository.PostRepository
import javax.inject.Inject

/** Streams a user's posts sorted newest-first for the profile photo grid. */
class GetUserPostsUseCase @Inject constructor(
    private val postRepository: PostRepository,
) {
    operator fun invoke(authorId: String): Flow<AppResult<List<Post>>> {
        val normalizedId = authorId.trim()
        if (normalizedId.isEmpty()) {
            return flowOf(AppResult.Error("User ID is required"))
        }
        return postRepository.observeUserPosts(normalizedId)
    }
}
