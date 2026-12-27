package sk.sksv.timepassapp.feature.post.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.post.domain.model.LikeToggleResult
import sk.sksv.timepassapp.feature.post.domain.repository.LikeRepository
import javax.inject.Inject

/** Atomically likes or unlikes [postId] for [userId] and returns updated count & status. */
class ToggleLikeUseCase @Inject constructor(
    private val likeRepository: LikeRepository,
) {
    suspend operator fun invoke(postId: String, userId: String): AppResult<LikeToggleResult> {
        if (postId.isBlank() || userId.isBlank()) {
            return AppResult.Error("Invalid post or user")
        }
        return likeRepository.toggleLike(postId = postId.trim(), userId = userId.trim())
    }

    /** Idempotently enforces [liked] on [postId] for [userId] so rapid taps converge cleanly. */
    suspend operator fun invoke(
        postId: String,
        userId: String,
        liked: Boolean,
    ): AppResult<LikeToggleResult> {
        if (postId.isBlank() || userId.isBlank()) {
            return AppResult.Error("Invalid post or user")
        }
        return likeRepository.setLike(
            postId = postId.trim(),
            userId = userId.trim(),
            liked = liked,
        )
    }
}
