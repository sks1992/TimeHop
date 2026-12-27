package sk.sksv.timepassapp.feature.post.domain

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.Comment
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.post.FakeCommentRepository
import sk.sksv.timepassapp.feature.post.domain.usecase.AddCommentReplyUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.AddCommentUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.DeleteCommentUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ExtractMentionsUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.GetPostCommentsUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.SuggestMentionUsersUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ToggleCommentLikeUseCase
import sk.sksv.timepassapp.feature.search.FakeSearchRepository

class CommentUseCasesTest {

    @Test
    fun getPostComments_rejectsBlankPostId_andReturnsChronologicalOrder() = runTest {
        val repo = FakeCommentRepository().apply {
            seedComments(
                Comment(id = "c2", postId = "p1", authorId = "u2", text = "Second", createdAtMillis = 200L),
                Comment(id = "c1", postId = "p1", authorId = "u1", text = "First", createdAtMillis = 100L),
                Comment(id = "c3", postId = "p2", authorId = "u1", text = "Other post", createdAtMillis = 300L),
            )
        }
        val getComments = GetPostCommentsUseCase(repo)

        assertTrue(getComments("  ").first() is AppResult.Error)

        val result = getComments(" p1 ").first() as AppResult.Success
        assertEquals(listOf("c1", "c2"), result.data.map { it.id })
    }

    @Test
    fun addComment_validatesIdsAndText_thenAppendsTrimmedComment() = runTest {
        val repo = FakeCommentRepository()
        val addComment = AddCommentUseCase(repo)
        val getComments = GetPostCommentsUseCase(repo)

        assertTrue(addComment("", "u1", "Nice!") is AppResult.Error)
        assertTrue(addComment("p1", " ", "Nice!") is AppResult.Error)
        assertTrue(addComment("p1", "u1", "   ") is AppResult.Error)
        assertTrue(
            addComment("p1", "u1", "a".repeat(AddCommentUseCase.MAX_COMMENT_LENGTH + 1)) is AppResult.Error,
        )

        val added = addComment(" p1 ", " u1 ", "  Great shot!  ") as AppResult.Success
        assertEquals("Great shot!", added.data.text)
        assertEquals("p1", added.data.postId)

        val list = (getComments("p1").first() as AppResult.Success).data
        assertEquals(listOf("Great shot!"), list.map { it.text })
    }

    @Test
    fun deleteComment_validatesInputsAndOwnership_forAuthorAndPostOwner() = runTest {
        val repo = FakeCommentRepository().apply {
            seedPostAuthor(postId = "p1", authorId = "post-owner")
            seedComments(
                Comment(id = "c1", postId = "p1", authorId = "commenter-1", text = "Nice!"),
                Comment(id = "c2", postId = "p1", authorId = "commenter-2", text = "Cool!"),
            )
        }
        val deleteComment = DeleteCommentUseCase(repo)
        val getComments = GetPostCommentsUseCase(repo)

        assertTrue(deleteComment("", "c1", "commenter-1") is AppResult.Error)
        assertTrue(deleteComment("p1", " ", "commenter-1") is AppResult.Error)
        assertTrue(deleteComment("p1", "c1", "") is AppResult.Error)

        // Unrelated user cannot delete
        assertTrue(deleteComment("p1", "c1", "stranger") is AppResult.Error)

        // Comment author deletes their own comment
        assertTrue(deleteComment("p1", "c1", "commenter-1") is AppResult.Success)
        // Post owner can moderate/delete someone else's comment on their post
        assertTrue(deleteComment("p1", "c2", "post-owner") is AppResult.Success)

        val remaining = (getComments("p1").first() as AppResult.Success).data
        assertTrue(remaining.isEmpty())
    }

    @Test
    fun repliesAndLikes_nestUnderParentsChronologicallyAndToggleCounts() = runTest {
        val repo = FakeCommentRepository().apply {
            seedComments(
                Comment(id = "c1", postId = "p1", authorId = "u1", text = "First", createdAtMillis = 100L),
                Comment(id = "c2", postId = "p1", authorId = "u2", text = "Second", createdAtMillis = 200L),
            )
        }
        val addReply = AddCommentReplyUseCase(repo)
        val toggleLike = ToggleCommentLikeUseCase(repo)
        val getComments = GetPostCommentsUseCase(repo)

        assertTrue(addReply("p1", " ", "u3", "hi") is AppResult.Error)
        val reply = addReply(
            postId = "p1",
            parentCommentId = "c1",
            authorId = "u3",
            text = "  Agree!  ",
            replyToUsername = "@u1",
        ) as AppResult.Success
        assertEquals("c1", reply.data.parentCommentId)
        assertEquals("u1", reply.data.replyToUsername)

        val threaded = (getComments("p1", "u1").first() as AppResult.Success).data
        assertEquals(listOf("c1", reply.data.id, "c2"), threaded.map { it.id })

        val liked = toggleLike("p1", "c1", "u2") as AppResult.Success
        assertTrue(liked.data.isLiked)
        assertEquals(1, liked.data.likeCount)
        val unliked = toggleLike("p1", "c1", "u2") as AppResult.Success
        assertEquals(false, unliked.data.isLiked)
        assertEquals(0, unliked.data.likeCount)
    }

    @Test
    fun extractAndSuggestMentions_parsesDeduplicatesAndCompletesPrefix() = runTest {
        val extract = ExtractMentionsUseCase()
        assertEquals(listOf("alex", "maya_2"), extract("Hi @Alex and @maya_2 and @alex!"))
        assertEquals("ma", extract.activeMentionPrefix("Look at @Ma"))
        assertEquals("", extract.activeMentionPrefix("Tag @"))
        assertEquals(null, extract.activeMentionPrefix("Hello world"))
        assertEquals("Look at @maya ", extract.applyMentionSuggestion("Look at @ma", "maya"))

        val searchRepo = FakeSearchRepository(
            users = listOf(
                User(uid = "u1", email = "u1@x.com", username = "alex", displayName = "Alex"),
                User(uid = "u2", email = "u2@x.com", username = "maya", displayName = "Maya"),
                User(uid = "u3", email = "u3@x.com", username = "max", displayName = "Max"),
            ),
        )
        val suggest = SuggestMentionUsersUseCase(searchRepo)
        val matches = (suggest(mentionPrefix = "ma", excludeUid = "u1") as AppResult.Success).data
        assertEquals(listOf("max", "maya"), matches.map { it.username })
    }
}
