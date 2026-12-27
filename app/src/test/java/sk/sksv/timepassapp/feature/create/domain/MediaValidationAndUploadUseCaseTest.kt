package sk.sksv.timepassapp.feature.create.domain

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.firebase.dto.PostDto
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.feature.create.FakeMediaStorageRepository
import sk.sksv.timepassapp.feature.create.data.remote.CloudinaryUrlHelper
import sk.sksv.timepassapp.feature.create.domain.model.MediaUploadProgress
import sk.sksv.timepassapp.feature.create.domain.model.MediaValidationMetadata
import sk.sksv.timepassapp.feature.create.domain.usecase.ValidateAndUploadMediaUseCase
import sk.sksv.timepassapp.feature.create.domain.validation.PostValidator

class MediaValidationAndUploadUseCaseTest {

    @Test
    fun validator_enforcesImageAndVideoSizeAndDurationLimits() {
        assertNull(PostValidator.validateMediaMetadata(MediaType.IMAGE, 2_000_000L))
        assertEquals(
            "Image must be 10 MB or smaller",
            PostValidator.validateMediaMetadata(MediaType.IMAGE, PostValidator.MAX_IMAGE_SIZE_BYTES + 1L),
        )
        assertEquals(
            "Unable to read selected media file",
            PostValidator.validateMediaMetadata(MediaType.IMAGE, 0L),
        )

        assertNull(PostValidator.validateMediaMetadata(MediaType.VIDEO, 10_000_000L, 30_000L))
        assertEquals(
            "Unable to read video duration",
            PostValidator.validateMediaMetadata(MediaType.VIDEO, 5_000_000L, 0L),
        )
        assertEquals(
            "Videos must be 60 seconds or shorter",
            PostValidator.validateMediaMetadata(MediaType.VIDEO, 5_000_000L, 61_000L),
        )
        assertEquals(
            "Video must be 50 MB or smaller",
            PostValidator.validateMediaMetadata(
                MediaType.VIDEO,
                PostValidator.MAX_VIDEO_SIZE_BYTES + 1L,
                10_000L,
            ),
        )
    }

    @Test
    fun formatDuration_andPlaybackProgress_workAcrossEdgeCases() {
        assertEquals("0:09", PostValidator.formatDuration(9_000L))
        assertEquals("1:00", PostValidator.formatDuration(60_000L))

        assertEquals(0f, PostValidator.calculatePlaybackProgress(1_000L, 0L), 0.001f)
        assertEquals(0.5f, PostValidator.calculatePlaybackProgress(5_500L, 11_000L), 0.001f)
        assertEquals(1f, PostValidator.calculatePlaybackProgress(15_000L, 11_000L), 0.001f)

        assertEquals("0:02 / 0:11", PostValidator.formatPlaybackTimestamp(2_300L, 11_000L))
        assertEquals("0:04", PostValidator.formatPlaybackTimestamp(4_000L, 0L))

        assertEquals(5_500L, PostValidator.calculateSeekPositionFromFraction(0.5f, 11_000L))
        assertEquals(0L, PostValidator.calculateSeekPositionFromFraction(-0.2f, 11_000L))
        assertEquals(11_000L, PostValidator.calculateSeekPositionFromFraction(1.4f, 11_000L))

        assertEquals(9_000L, PostValidator.calculateClampedSeekMs(4_000L, 5_000L, 11_000L))
        assertEquals(11_000L, PostValidator.calculateClampedSeekMs(8_000L, 5_000L, 11_000L))
        assertEquals(0L, PostValidator.calculateClampedSeekMs(2_000L, -5_000L, 11_000L))
    }

    @Test
    fun cloudinaryUrlHelper_buildsUploadUrlsAndVideoThumbnails() {
        assertEquals(
            "https://api.cloudinary.com/v1_1/dpvbflmsq/image/upload",
            CloudinaryUrlHelper.buildUploadUrl(" dpvbflmsq ", MediaType.IMAGE),
        )
        assertEquals(
            "https://api.cloudinary.com/v1_1/dpvbflmsq/video/upload",
            CloudinaryUrlHelper.buildUploadUrl("dpvbflmsq", MediaType.VIDEO),
        )
        assertEquals(
            "https://res.cloudinary.com/dpvbflmsq/video/upload/so_0,f_jpg,q_auto/v123/timehop/clip.jpg",
            CloudinaryUrlHelper.deriveVideoThumbnailUrl(
                "https://res.cloudinary.com/dpvbflmsq/video/upload/v123/timehop/clip.mp4",
            ),
        )
    }

    @Test
    fun postDto_mapsLegacyImageAndVideoFieldsToDomain() {
        val legacyImage = PostDto(
            id = "p1",
            authorId = "u1",
            caption = "Legacy photo",
            photoUrl = "data:image/jpeg;base64,abc",
        ).toDomain()
        assertFalse(legacyImage.isVideo)
        assertEquals(MediaType.IMAGE, legacyImage.mediaType)
        assertEquals("data:image/jpeg;base64,abc", legacyImage.displayImageUrl)

        val videoPost = PostDto(
            id = "p2",
            authorId = "u1",
            caption = "Short clip",
            photoUrl = "https://res.cloudinary.com/demo/video/upload/so_0,f_jpg,q_auto/v1/clip.jpg",
            mediaType = "VIDEO",
            videoUrl = "https://res.cloudinary.com/demo/video/upload/v1/clip.mp4",
            thumbnailUrl = "https://res.cloudinary.com/demo/video/upload/so_0,f_jpg,q_auto/v1/clip.jpg",
            durationMs = 14_500L,
        ).toDomain()
        assertTrue(videoPost.isVideo)
        assertEquals(MediaType.VIDEO, videoPost.mediaType)
        assertEquals("https://res.cloudinary.com/demo/video/upload/v1/clip.mp4", videoPost.videoUrl)
        assertEquals(14_500L, videoPost.durationMs)
    }

    @Test
    fun validateAndUpload_emitsFailureOnTooLongVideo_andStreamsCompletedOnValidVideo() = runTest {
        val repo = FakeMediaStorageRepository().apply {
            inspectResult = AppResult.Success(
                MediaValidationMetadata(
                    mediaType = MediaType.VIDEO,
                    sizeBytes = 4_000_000L,
                    durationMs = 95_000L,
                ),
            )
        }
        val useCase = ValidateAndUploadMediaUseCase(repo)

        val failureEvents = useCase("content://media/video/1", MediaType.VIDEO).toList()
        assertEquals(1, failureEvents.size)
        assertTrue(failureEvents.first() is MediaUploadProgress.Failed)

        repo.inspectResult = AppResult.Success(
            MediaValidationMetadata(
                mediaType = MediaType.VIDEO,
                sizeBytes = 4_000_000L,
                durationMs = 18_000L,
            ),
        )
        val successEvents = useCase("content://media/video/1", MediaType.VIDEO).toList()
        assertTrue(successEvents.any { it is MediaUploadProgress.Uploading })
        val completed = successEvents.last() as MediaUploadProgress.Completed
        assertEquals(MediaType.VIDEO, completed.media.mediaType)
        assertEquals(18_000L, completed.media.durationMs)
    }
}
