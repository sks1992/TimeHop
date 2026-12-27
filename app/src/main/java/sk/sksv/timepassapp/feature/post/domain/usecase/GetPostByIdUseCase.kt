package sk.sksv.timepassapp.feature.post.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.feature.create.domain.repository.PostRepository
import javax.inject.Inject

/** Streams a single post with its author details by ID. */
class GetPostByIdUseCase @Inject constructor(
    private val postRepository: PostRepository,
) {
    operator fun invoke(postId: String): Flow<AppResult<Post>> {
        val normalizedId = postId.trim()
        if (normalizedId.isEmpty()) {
            return flowOf(AppResult.Error("Post ID is required"))
        }
        return postRepository.observePostById(normalizedId)
    }
}
