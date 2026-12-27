package sk.sksv.timepassapp.feature.stories.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.core.model.Story
import sk.sksv.timepassapp.feature.create.domain.model.UploadedMedia
import sk.sksv.timepassapp.feature.stories.domain.repository.StoryRepository
import javax.inject.Inject

/** Validates story media (<= 30s for video) and publishes a 24-hour story item. */
class PublishStoryUseCase @Inject constructor(
    private val storyRepository: StoryRepository,
) {
    suspend operator fun invoke(
        authorId: String,
        uploadedMedia: UploadedMedia,
        nowMillis: Long = System.currentTimeMillis(),
    ): AppResult<Story> {
        val normalizedAuthorId = authorId.trim()
        if (normalizedAuthorId.isEmpty()) {
            return AppResult.Error("Sign in required to share a story")
        }
        if (uploadedMedia.secureUrl.isBlank()) {
            return AppResult.Error("Story media upload failed")
        }
        if (uploadedMedia.mediaType == MediaType.VIDEO && uploadedMedia.durationMs > MAX_STORY_VIDEO_DURATION_MS) {
            return AppResult.Error("Story videos must be 30 seconds or shorter")
        }
        val expiresAtMillis = nowMillis + STORY_TTL_MILLIS
        return storyRepository.publishStory(
            authorId = normalizedAuthorId,
            uploadedMedia = uploadedMedia,
            nowMillis = nowMillis,
            expiresAtMillis = expiresAtMillis,
        )
    }

    companion object {
        const val STORY_TTL_MILLIS = 24L * 60L * 60L * 1000L
        const val MAX_STORY_VIDEO_DURATION_MS = 30_000L
    }
}
