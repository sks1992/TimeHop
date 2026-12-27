package sk.sksv.timepassapp.feature.create.domain.model

import sk.sksv.timepassapp.core.model.MediaType

/** Local trimmed clip metadata produced by the video trimmer. */
data class VideoTrimResult(
    val outputUri: String,
    val durationMs: Long,
    val sizeBytes: Long,
)

/** Incremental state emitted while trimming a video clip locally. */
sealed interface VideoTrimProgress {
    data class Trimming(val progress: Float) : VideoTrimProgress

    data class Completed(val result: VideoTrimResult) : VideoTrimProgress

    data class Failed(val message: String, val cause: Throwable? = null) : VideoTrimProgress
}

/** Persistent status lifecycle for a background post upload job. */
enum class UploadJobStatus {
    QUEUED,
    UPLOADING,
    PUBLISHING,
    COMPLETED,
    FAILED,
}

/** Persistent background post upload queue item backed by DataStore + WorkManager. */
data class PendingUpload(
    val id: String,
    val authorId: String,
    val mediaUris: List<String>,
    val mediaType: MediaType,
    val videoDurationMs: Long = 0L,
    val caption: String = "",
    val status: UploadJobStatus = UploadJobStatus.QUEUED,
    val progress: Float = 0f,
    val statusMessage: String = "Waiting for network...",
    val errorMessage: String? = null,
    val createdAtMillis: Long = 0L,
)
