package sk.sksv.timepassapp.feature.post.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.Comment
import sk.sksv.timepassapp.feature.post.domain.repository.CommentRepository
import javax.inject.Inject

/** Observes post comments arranged as chronological top-level threads with nested replies. */
class GetPostCommentsUseCase @Inject constructor(
    private val commentRepository: CommentRepository,
) {
    operator fun invoke(postId: String, viewerUid: String = ""): Flow<AppResult<List<Comment>>> {
        if (postId.isBlank()) {
            return flowOf(AppResult.Error("Invalid post"))
        }
        return commentRepository.observePostComments(
            postId = postId.trim(),
            viewerUid = viewerUid.trim(),
        ).map { result ->
            when (result) {
                is AppResult.Error -> result
                is AppResult.Success -> AppResult.Success(orderCommentsAsThreads(result.data))
            }
        }
    }

    companion object {
        fun orderCommentsAsThreads(comments: List<Comment>): List<Comment> {
            if (comments.isEmpty()) return emptyList()
            val chronological = compareBy<Comment> { it.createdAtMillis }.thenBy { it.id }
            val topLevel = comments.filter { !it.isReply }.sortedWith(chronological)
            val topLevelIds = topLevel.map { it.id }.toSet()
            val repliesByParent = comments
                .filter { it.isReply }
                .groupBy { it.parentCommentId.orEmpty() }
                .mapValues { (_, list) -> list.sortedWith(chronological) }

            val ordered = mutableListOf<Comment>()
            for (parent in topLevel) {
                ordered += parent
                ordered += repliesByParent[parent.id].orEmpty()
            }
            val orphaned = comments
                .filter { it.isReply && it.parentCommentId !in topLevelIds }
                .sortedWith(chronological)
            ordered += orphaned
            return ordered
        }
    }
}
