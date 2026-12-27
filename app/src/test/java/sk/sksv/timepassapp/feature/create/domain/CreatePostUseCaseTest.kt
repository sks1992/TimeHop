package sk.sksv.timepassapp.feature.create.domain

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.feature.create.FakePostRepository
import sk.sksv.timepassapp.feature.create.domain.model.UploadedMedia
import sk.sksv.timepassapp.feature.create.domain.usecase.CreatePostUseCase
import sk.sksv.timepassapp.feature.create.domain.validation.PostValidator

class CreatePostUseCaseTest {

    @Test
    fun createPost_rejectsMissingAuthorMissingPhotoAndOverlongCaption() = runTest {
        val repo = FakePostRepository()
        val useCase = CreatePostUseCase(repo)

        assertTrue(useCase("", "content://p/1", "hi") is AppResult.Error)
        assertTrue(useCase("u1", null, "hi") is AppResult.Error)
        assertTrue(useCase("u1", "   ", "hi") is AppResult.Error)
        assertTrue(
            useCase("u1", "content://p/1", "a".repeat(PostValidator.MAX_CAPTION_LENGTH + 1))
                is AppResult.Error,
        )
        assertNull(repo.lastArgs)
    }

    @Test
    fun createPost_trimsCaptionAndCreatesPost() = runTest {
        val repo = FakePostRepository()
        val useCase = CreatePostUseCase(repo)

        val result = useCase(
            authorId = " u1 ",
            localPhotoUri = " content://media/photo1 ",
            caption = "  Sunset walk  ",
        )

        assertTrue(result is AppResult.Success)
        val post = (result as AppResult.Success).data
        assertEquals("u1", post.authorId)
        assertEquals("Sunset walk", post.caption)
        assertEquals(Triple("u1", "content://media/photo1", "Sunset walk"), repo.lastArgs)
    }

    @Test
    fun createMediaPost_validatesUploadedMediaAndCreatesVideoPost() = runTest {
        val repo = FakePostRepository()
        val useCase = CreatePostUseCase(repo)

        val missingUrl = useCase(
            authorId = "u1",
            uploadedMedia = UploadedMedia(
                mediaType = MediaType.VIDEO,
                secureUrl = "   ",
            ),
            caption = "Hi",
        )
        assertTrue(missingUrl is AppResult.Error)

        val tooLong = useCase(
            authorId = "u1",
            uploadedMedia = UploadedMedia(
                mediaType = MediaType.VIDEO,
                secureUrl = "https://res.cloudinary.com/demo/video/upload/v1/clip.mp4",
                durationMs = PostValidator.MAX_VIDEO_DURATION_MS + 1_000L,
            ),
            caption = "Too long",
        )
        assertTrue(tooLong is AppResult.Error)
        assertNull(repo.lastMediaPostArgs)

        val valid = useCase(
            authorId = " u1 ",
            uploadedMedia = UploadedMedia(
                mediaType = MediaType.VIDEO,
                secureUrl = "https://res.cloudinary.com/demo/video/upload/v1/clip.mp4",
                thumbnailUrl = "https://res.cloudinary.com/demo/video/upload/so_0,f_jpg,q_auto/v1/clip.jpg",
                durationMs = 15_000L,
            ),
            caption = "  Weekend clip  ",
        )
        assertTrue(valid is AppResult.Success)
        val post = (valid as AppResult.Success).data
        assertTrue(post.isVideo)
        assertEquals(MediaType.VIDEO, post.mediaType)
        assertEquals("https://res.cloudinary.com/demo/video/upload/v1/clip.mp4", post.videoUrl)
        assertEquals(
            "https://res.cloudinary.com/demo/video/upload/so_0,f_jpg,q_auto/v1/clip.jpg",
            post.displayImageUrl,
        )
        assertEquals(15_000L, post.durationMs)
    }
}
