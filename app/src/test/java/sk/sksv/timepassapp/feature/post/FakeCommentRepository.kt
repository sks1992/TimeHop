package sk.sksv.timepassapp.feature.post

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.Comment
import sk.sksv.timepassapp.feature.post.domain.model.LikeToggleResult
import sk.sksv.timepassapp.feature.post.domain.repository.CommentRepository

class FakeCommentRepository : CommentRepository {

    var loadError: String? = null
    var addError: String? = null
    var likeError: String? = null
    var deleteError: String? = null

    private val postAuthorsById = mutableMapOf<String, String>()
    private val commentsFlow = MutableStateFlow<List<Comment>>(emptyList())
    private val likesByCommentId = mutableMapOf<String, MutableSet<String>>()

    fun seedPostAuthor(postId: String, authorId: String) {
        postAuthorsById[postId] = authorId
    }

    fun seedComments(vararg comments: Comment) {
        commentsFlow.value = comments.toList()
    }

    override fun observePostComments(postId: String, viewerUid: String): Flow<AppResult<List<Comment>>> =
        commentsFlow.map { all ->
            loadError?.let { return@map AppResult.Error(it) }
            val filtered = all
                .filter { it.postId == postId }
                .map { comment ->
                    val likedUsers = likesByCommentId[comment.id].orEmpty()
                    comment.copy(
                        isLikedByViewer = viewerUid.isNotBlank() && viewerUid in likedUsers,
                        likeCount = maxOf(comment.likeCount, likedUsers.size),
                    )
                }
                .sortedWith(compareBy<Comment> { it.createdAtMillis }.thenBy { it.id })
            AppResult.Success(filtered)
        }

    override suspend fun addComment(
        postId: String,
        authorId: String,
        text: String,
        parentCommentId: String?,
        replyToUsername: String,
    ): AppResult<Comment> {
        addError?.let { return AppResult.Error(it) }
        val next = Comment(
            id = "c-${commentsFlow.value.size + 1}",
            postId = postId,
            authorId = authorId,
            text = text,
            parentCommentId = parentCommentId?.takeIf { it.isNotBlank() },
            replyToUsername = replyToUsername,
            createdAtMillis = 1_700_000_000_000L + commentsFlow.value.size,
            authorUsername = authorId,
        )
        commentsFlow.value = commentsFlow.value + next
        return AppResult.Success(next)
    }

    override suspend fun toggleCommentLike(
        postId: String,
        commentId: String,
        userId: String,
    ): AppResult<LikeToggleResult> {
        likeError?.let { return AppResult.Error(it) }
        val target = commentsFlow.value.firstOrNull { it.postId == postId && it.id == commentId }
            ?: return AppResult.Error("Comment not found")
        val likers = likesByCommentId.getOrPut(commentId) { mutableSetOf() }
        val nextLiked = if (userId in likers) {
            likers.remove(userId)
            false
        } else {
            likers.add(userId)
            true
        }
        val nextCount = if (nextLiked) {
            target.likeCount + 1
        } else {
            (target.likeCount - 1).coerceAtLeast(0)
        }
        commentsFlow.value = commentsFlow.value.map { comment ->
            if (comment.id == commentId) {
                comment.copy(likeCount = nextCount, isLikedByViewer = nextLiked)
            } else {
                comment
            }
        }
        return AppResult.Success(LikeToggleResult(isLiked = nextLiked, likeCount = nextCount))
    }

    override suspend fun deleteComment(
        postId: String,
        commentId: String,
        requesterId: String,
    ): AppResult<Unit> {
        deleteError?.let { return AppResult.Error(it) }
        val target = commentsFlow.value.firstOrNull { it.postId == postId && it.id == commentId }
            ?: return AppResult.Error("Comment not found")
        val postAuthorId = postAuthorsById[postId]
        if (target.authorId != requesterId && postAuthorId != requesterId) {
            return AppResult.Error("You can only delete your own comments")
        }
        commentsFlow.value = commentsFlow.value.filterNot {
            it.postId == postId && (it.id == commentId || it.parentCommentId == commentId)
        }
        return AppResult.Success(Unit)
    }
}
