package sk.sksv.timepassapp.feature.create

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.feature.create.domain.model.MediaUploadProgress
import sk.sksv.timepassapp.feature.create.domain.model.MediaValidationMetadata
import sk.sksv.timepassapp.feature.create.domain.model.UploadedMedia
import sk.sksv.timepassapp.feature.create.domain.repository.MediaStorageRepository

class FakeMediaStorageRepository : MediaStorageRepository {

    var inspectResult: AppResult<MediaValidationMetadata>? = null
    var uploadEvents: List<MediaUploadProgress>? = null
    var uploadError: String? = null
    val deletedRemotePosts = mutableListOf<Post>()

    override suspend fun inspectLocalMedia(
        localUri: String,
        requestedType: MediaType?,
    ): AppResult<MediaValidationMetadata> {
        inspectResult?.let { return it }
        val inferredType = requestedType ?: if (localUri.contains("video")) MediaType.VIDEO else MediaType.IMAGE
        return AppResult.Success(
            MediaValidationMetadata(
                mediaType = inferredType,
                sizeBytes = if (inferredType == MediaType.VIDEO) 4_000_000L else 500_000L,
                durationMs = if (inferredType == MediaType.VIDEO) 12_000L else 0L,
            ),
        )
    }

    override fun uploadMedia(
        localUri: String,
        mediaType: MediaType,
        durationMs: Long,
    ): Flow<MediaUploadProgress> = flow {
        uploadEvents?.let { custom ->
            custom.forEach { emit(it) }
            return@flow
        }
        emit(MediaUploadProgress.Uploading(0.25f))
        uploadError?.let { error ->
            emit(MediaUploadProgress.Failed(error))
            return@flow
        }
        emit(MediaUploadProgress.Uploading(1f))
        val media = when (mediaType) {
            MediaType.IMAGE -> UploadedMedia(
                mediaType = MediaType.IMAGE,
                secureUrl = "https://res.cloudinary.com/demo/image/upload/v1/timehop/photo.jpg",
                thumbnailUrl = "https://res.cloudinary.com/demo/image/upload/v1/timehop/photo.jpg",
                publicId = "timehop/photo",
            )
            MediaType.VIDEO -> UploadedMedia(
                mediaType = MediaType.VIDEO,
                secureUrl = "https://res.cloudinary.com/demo/video/upload/v1/timehop/clip.mp4",
                thumbnailUrl = "https://res.cloudinary.com/demo/video/upload/so_0,f_jpg,q_auto/v1/timehop/clip.jpg",
                publicId = "timehop/clip",
                durationMs = durationMs,
            )
        }
        emit(MediaUploadProgress.Completed(media))
    }

    override suspend fun deleteRemoteMedia(post: Post): AppResult<Unit> {
        deletedRemotePosts += post
        return AppResult.Success(Unit)
    }
}
