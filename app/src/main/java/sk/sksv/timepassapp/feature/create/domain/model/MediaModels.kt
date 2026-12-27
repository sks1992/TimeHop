package sk.sksv.timepassapp.feature.create.domain.model

import sk.sksv.timepassapp.core.model.MediaType

/** Local metadata extracted before uploading an image or short video. */
data class MediaValidationMetadata(
    val mediaType: MediaType,
    val sizeBytes: Long,
    val durationMs: Long = 0L,
    val mimeType: String? = null,
)

/** Remote media metadata returned after uploading to media storage. */
data class UploadedMedia(
    val mediaType: MediaType,
    val secureUrl: String,
    val thumbnailUrl: String = "",
    val publicId: String = "",
    val durationMs: Long = 0L,
)

/** Incremental upload progress emitted while uploading media to storage. */
sealed interface MediaUploadProgress {
    data class Uploading(val progress: Float) : MediaUploadProgress

    data class Completed(val media: UploadedMedia) : MediaUploadProgress

    data class Failed(val message: String, val cause: Throwable? = null) : MediaUploadProgress
}
