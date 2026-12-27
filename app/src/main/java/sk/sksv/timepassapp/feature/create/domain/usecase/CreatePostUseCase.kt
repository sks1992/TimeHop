package sk.sksv.timepassapp.feature.create.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.feature.create.domain.model.UploadedMedia
import sk.sksv.timepassapp.feature.create.domain.repository.PostRepository
import sk.sksv.timepassapp.feature.create.domain.validation.PostValidator
import javax.inject.Inject

/** Validates photo/video media and caption, then creates a new post and increments post count. */
class CreatePostUseCase @Inject constructor(
    private val postRepository: PostRepository,
) {
    suspend operator fun invoke(
        authorId: String,
        localPhotoUri: String?,
        caption: String,
    ): AppResult<Post> {
        val normalizedAuthorId = authorId.trim()
        if (normalizedAuthorId.isEmpty()) {
            return AppResult.Error("Sign in required to share a post")
        }
        val normalizedUri = localPhotoUri?.trim().orEmpty()
        if (normalizedUri.isEmpty()) {
            return AppResult.Error("Select or take a photo first")
        }

        val normalizedCaption = PostValidator.normalizeCaption(caption)
        val captionError = PostValidator.validateCaption(normalizedCaption)
        if (captionError != null) {
            return AppResult.Error(captionError)
        }

        return postRepository.createPost(
            authorId = normalizedAuthorId,
            localPhotoUri = normalizedUri,
            caption = normalizedCaption,
        )
    }

    suspend operator fun invoke(
        authorId: String,
        uploadedMedia: UploadedMedia,
        caption: String,
    ): AppResult<Post> {
        val normalizedAuthorId = authorId.trim()
        if (normalizedAuthorId.isEmpty()) {
            return AppResult.Error("Sign in required to share a post")
        }
        if (uploadedMedia.secureUrl.isBlank()) {
            return AppResult.Error("Uploaded media URL is missing")
        }
        if (uploadedMedia.mediaType == MediaType.VIDEO && uploadedMedia.durationMs > PostValidator.MAX_VIDEO_DURATION_MS) {
            return AppResult.Error("Videos must be 60 seconds or shorter")
        }

        val normalizedCaption = PostValidator.normalizeCaption(caption)
        val captionError = PostValidator.validateCaption(normalizedCaption)
        if (captionError != null) {
            return AppResult.Error(captionError)
        }

        return postRepository.createMediaPost(
            authorId = normalizedAuthorId,
            uploadedMedia = uploadedMedia,
            caption = normalizedCaption,
        )
    }

    suspend operator fun invoke(
        authorId: String,
        uploadedMediaList: List<UploadedMedia>,
        caption: String,
    ): AppResult<Post> {
        val normalizedAuthorId = authorId.trim()
        if (normalizedAuthorId.isEmpty()) {
            return AppResult.Error("Sign in required to share a post")
        }
        if (uploadedMediaList.isEmpty()) {
            return AppResult.Error("Select at least one photo")
        }
        if (uploadedMediaList.size > PostValidator.MAX_CAROUSEL_PHOTOS) {
            return AppResult.Error("You can share up to ${PostValidator.MAX_CAROUSEL_PHOTOS} photos per post")
        }
        if (uploadedMediaList.any { it.mediaType != MediaType.IMAGE || it.secureUrl.isBlank() }) {
            return AppResult.Error("Carousel posts support valid uploaded photos only")
        }

        val normalizedCaption = PostValidator.normalizeCaption(caption)
        val captionError = PostValidator.validateCaption(normalizedCaption)
        if (captionError != null) {
            return AppResult.Error(captionError)
        }

        return postRepository.createCarouselPost(
            authorId = normalizedAuthorId,
            uploadedMedia = uploadedMediaList,
            caption = normalizedCaption,
        )
    }
}
