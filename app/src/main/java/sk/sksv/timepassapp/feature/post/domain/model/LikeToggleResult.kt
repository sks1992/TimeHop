package sk.sksv.timepassapp.feature.post.domain.model

/** Synchronized result of toggling a post like transaction. */
data class LikeToggleResult(
    val isLiked: Boolean,
    val likeCount: Int,
) {
    companion object {
        /** Computes the immediate optimistic transition before the Firestore transaction settles. */
        fun optimisticNext(wasLiked: Boolean, currentCount: Int): LikeToggleResult {
            val nextLiked = !wasLiked
            val nextCount = if (wasLiked) (currentCount - 1).coerceAtLeast(0) else currentCount + 1
            return LikeToggleResult(isLiked = nextLiked, likeCount = nextCount)
        }
    }
}
