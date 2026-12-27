package sk.sksv.timepassapp.feature.post.domain

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.feature.create.FakePostRepository
import sk.sksv.timepassapp.feature.create.domain.validation.PostValidator
import sk.sksv.timepassapp.feature.post.domain.usecase.DeletePostUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.GetPostByIdUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.UpdatePostCaptionUseCase
import sk.sksv.timepassapp.feature.profile.domain.usecase.GetUserPostsUseCase

class PostGridAndDeleteUseCasesTest {

    @Test
    fun getUserPosts_rejectsBlankAuthorId_andReturnsNewestFirst() = runTest {
        val repo = FakePostRepository().apply {
            seedPosts(
                Post(id = "p1", authorId = "u1", caption = "First", photoUrl = "data:image/jpeg;base64,p1", createdAtMillis = 100L),
                Post(id = "p2", authorId = "u2", caption = "Other", photoUrl = "data:image/jpeg;base64,p2", createdAtMillis = 500L),
                Post(id = "p3", authorId = "u1", caption = "Second", photoUrl = "data:image/jpeg;base64,p3", createdAtMillis = 300L),
            )
        }
        val useCase = GetUserPostsUseCase(repo)

        val blankResult = useCase("  ").first()
        assertTrue(blankResult is AppResult.Error)

        val validResult = useCase("u1").first()
        assertTrue(validResult is AppResult.Success)
        val posts = (validResult as AppResult.Success).data
        assertEquals(listOf("p3", "p1"), posts.map { it.id })
    }

    @Test
    fun getPostById_rejectsBlankId_andReturnsFoundOrError() = runTest {
        val repo = FakePostRepository().apply {
            seedPosts(Post(id = "p1", authorId = "u1", caption = "Morning walk", photoUrl = "data:image/jpeg;base64,p1"))
        }
        val useCase = GetPostByIdUseCase(repo)

        assertTrue(useCase("").first() is AppResult.Error)

        val found = useCase("p1").first()
        assertTrue(found is AppResult.Success)
        assertEquals("Morning walk", (found as AppResult.Success).data.caption)

        val missing = useCase("does-not-exist").first()
        assertTrue(missing is AppResult.Error)
    }

    @Test
    fun deletePost_validatesInputsAndOwnership() = runTest {
        val repo = FakePostRepository().apply {
            seedPosts(Post(id = "p1", authorId = "u1", caption = "Mine", photoUrl = "data:image/jpeg;base64,p1"))
        }
        val useCase = DeletePostUseCase(repo)

        assertTrue(useCase("", "u1") is AppResult.Error)
        assertTrue(useCase("p1", " ") is AppResult.Error)

        val nonOwner = useCase("p1", "u2")
        assertTrue(nonOwner is AppResult.Error)

        val ownerDelete = useCase("p1", "u1")
        assertTrue(ownerDelete is AppResult.Success)

        val remaining = GetUserPostsUseCase(repo)("u1").first() as AppResult.Success
        assertTrue(remaining.data.isEmpty())
    }

    @Test
    fun updatePostCaption_validatesLengthOwnershipAndTrimsCaption() = runTest {
        val repo = FakePostRepository().apply {
            seedPosts(Post(id = "p1", authorId = "u1", caption = "Old caption", photoUrl = "img"))
        }
        val updateCaption = UpdatePostCaptionUseCase(repo)
        val getPost = GetPostByIdUseCase(repo)

        assertTrue(updateCaption("", "u1", "New") is AppResult.Error)
        assertTrue(updateCaption("p1", " ", "New") is AppResult.Error)
        assertTrue(updateCaption("p1", "u1", "a".repeat(PostValidator.MAX_CAPTION_LENGTH + 1)) is AppResult.Error)
        assertTrue(updateCaption("p1", "u2", "Hacked") is AppResult.Error)

        val updated = updateCaption("p1", " u1 ", "  Updated caption  ")
        assertTrue(updated is AppResult.Success)
        val stored = (getPost("p1").first() as AppResult.Success).data
        assertEquals("Updated caption", stored.caption)
    }
}
