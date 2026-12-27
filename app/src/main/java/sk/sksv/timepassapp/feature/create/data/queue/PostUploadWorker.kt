package sk.sksv.timepassapp.feature.create.data.queue

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.ActivityType
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.feature.create.domain.model.MediaUploadProgress
import sk.sksv.timepassapp.feature.create.domain.model.PendingUpload
import sk.sksv.timepassapp.feature.create.domain.model.UploadJobStatus
import sk.sksv.timepassapp.feature.create.domain.model.UploadedMedia
import sk.sksv.timepassapp.feature.create.domain.repository.UploadQueueRepository
import sk.sksv.timepassapp.feature.create.domain.usecase.CreatePostUseCase
import sk.sksv.timepassapp.feature.create.domain.usecase.ValidateAndUploadMediaUseCase
import sk.sksv.timepassapp.feature.notifications.domain.usecase.CreateActivityNotificationUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ExtractMentionsUseCase
import sk.sksv.timepassapp.feature.search.domain.usecase.GetUserByUsernameUseCase
import kotlin.math.roundToInt

/**
 * WorkManager worker executing queued media uploads to Cloudinary, creating the Firestore post,
 * emitting `@mention` notifications, and keeping persisted queue progress updated.
 */
class PostUploadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WorkerEntryPoint {
        fun uploadQueueRepository(): UploadQueueRepository
        fun validateAndUploadMediaUseCase(): ValidateAndUploadMediaUseCase
        fun createPostUseCase(): CreatePostUseCase
        fun extractMentionsUseCase(): ExtractMentionsUseCase
        fun getUserByUsernameUseCase(): GetUserByUsernameUseCase
        fun createActivityNotificationUseCase(): CreateActivityNotificationUseCase
    }

    override suspend fun doWork(): Result {
        val uploadId = inputData.getString(KEY_UPLOAD_ID)?.trim().orEmpty()
        if (uploadId.isEmpty()) return Result.failure()

        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            WorkerEntryPoint::class.java,
        )
        val queueRepo = entryPoint.uploadQueueRepository()
        val job = queueRepo.getPendingUpload(uploadId) ?: return Result.success()

        return try {
            if (job.mediaType == MediaType.IMAGE && job.mediaUris.size > 1) {
                executeCarouselUpload(entryPoint, queueRepo, job)
            } else {
                executeSingleMediaUpload(entryPoint, queueRepo, job)
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            queueRepo.updateUploadProgress(
                uploadId = job.id,
                status = UploadJobStatus.FAILED,
                progress = job.progress,
                statusMessage = "Upload failed",
                errorMessage = throwable.localizedMessage ?: "Unable to upload post",
            )
            Result.failure()
        }
    }

    private suspend fun executeSingleMediaUpload(
        entryPoint: WorkerEntryPoint,
        queueRepo: UploadQueueRepository,
        job: PendingUpload,
    ): Result {
        val mediaLabel = if (job.mediaType == MediaType.VIDEO) "video" else "photo"
        queueRepo.updateUploadProgress(
            uploadId = job.id,
            status = UploadJobStatus.UPLOADING,
            progress = 0f,
            statusMessage = "Uploading $mediaLabel...",
        )

        var uploaded: UploadedMedia? = null
        var failureMessage: String? = null
        entryPoint.validateAndUploadMediaUseCase()(
            localUri = job.mediaUris.firstOrNull(),
            requestedType = job.mediaType,
        ).collect { event ->
            when (event) {
                is MediaUploadProgress.Uploading -> {
                    val pct = (event.progress * 100f).roundToInt().coerceIn(0, 100)
                    queueRepo.updateUploadProgress(
                        uploadId = job.id,
                        status = UploadJobStatus.UPLOADING,
                        progress = event.progress,
                        statusMessage = "Uploading $mediaLabel... $pct%",
                    )
                }
                is MediaUploadProgress.Completed -> {
                    uploaded = event.media
                }
                is MediaUploadProgress.Failed -> {
                    failureMessage = event.message
                }
            }
        }

        val completedMedia = uploaded
        if (failureMessage != null || completedMedia == null) {
            queueRepo.updateUploadProgress(
                uploadId = job.id,
                status = UploadJobStatus.FAILED,
                progress = 0f,
                statusMessage = "Upload failed",
                errorMessage = failureMessage ?: "Failed to upload $mediaLabel",
            )
            return Result.failure()
        }

        queueRepo.updateUploadProgress(
            uploadId = job.id,
            status = UploadJobStatus.PUBLISHING,
            progress = 1f,
            statusMessage = "Publishing post...",
        )

        return when (
            val postResult = entryPoint.createPostUseCase()(
                authorId = job.authorId,
                uploadedMedia = completedMedia,
                caption = job.caption,
            )
        ) {
            is AppResult.Success -> {
                emitMentionNotifications(entryPoint, postResult.data, job.authorId)
                queueRepo.updateUploadProgress(
                    uploadId = job.id,
                    status = UploadJobStatus.COMPLETED,
                    progress = 1f,
                    statusMessage = "Posted!",
                )
                Result.success()
            }
            is AppResult.Error -> {
                queueRepo.updateUploadProgress(
                    uploadId = job.id,
                    status = UploadJobStatus.FAILED,
                    progress = 0f,
                    statusMessage = "Publish failed",
                    errorMessage = postResult.message,
                )
                Result.failure()
            }
        }
    }

    private suspend fun executeCarouselUpload(
        entryPoint: WorkerEntryPoint,
        queueRepo: UploadQueueRepository,
        job: PendingUpload,
    ): Result {
        val total = job.mediaUris.size
        val uploadedList = mutableListOf<UploadedMedia>()
        queueRepo.updateUploadProgress(
            uploadId = job.id,
            status = UploadJobStatus.UPLOADING,
            progress = 0f,
            statusMessage = "Uploading photo 1/$total...",
        )

        for ((index, uri) in job.mediaUris.withIndex()) {
            var itemMedia: UploadedMedia? = null
            var itemError: String? = null
            entryPoint.validateAndUploadMediaUseCase()(
                localUri = uri,
                requestedType = MediaType.IMAGE,
            ).collect { event ->
                when (event) {
                    is MediaUploadProgress.Uploading -> {
                        val overall = ((index + event.progress) / total.toFloat()).coerceIn(0f, 1f)
                        val pct = (overall * 100f).roundToInt().coerceIn(0, 100)
                        queueRepo.updateUploadProgress(
                            uploadId = job.id,
                            status = UploadJobStatus.UPLOADING,
                            progress = overall,
                            statusMessage = "Uploading photo ${index + 1}/$total... $pct%",
                        )
                    }
                    is MediaUploadProgress.Completed -> {
                        itemMedia = event.media
                    }
                    is MediaUploadProgress.Failed -> {
                        itemError = event.message
                    }
                }
            }

            if (itemError != null || itemMedia == null) {
                queueRepo.updateUploadProgress(
                    uploadId = job.id,
                    status = UploadJobStatus.FAILED,
                    progress = 0f,
                    statusMessage = "Upload failed",
                    errorMessage = itemError ?: "Failed to upload photo ${index + 1}",
                )
                return Result.failure()
            }
            uploadedList += itemMedia
        }

        queueRepo.updateUploadProgress(
            uploadId = job.id,
            status = UploadJobStatus.PUBLISHING,
            progress = 1f,
            statusMessage = "Publishing post...",
        )

        return when (
            val postResult = entryPoint.createPostUseCase()(
                authorId = job.authorId,
                uploadedMediaList = uploadedList,
                caption = job.caption,
            )
        ) {
            is AppResult.Success -> {
                emitMentionNotifications(entryPoint, postResult.data, job.authorId)
                queueRepo.updateUploadProgress(
                    uploadId = job.id,
                    status = UploadJobStatus.COMPLETED,
                    progress = 1f,
                    statusMessage = "Posted!",
                )
                Result.success()
            }
            is AppResult.Error -> {
                queueRepo.updateUploadProgress(
                    uploadId = job.id,
                    status = UploadJobStatus.FAILED,
                    progress = 0f,
                    statusMessage = "Publish failed",
                    errorMessage = postResult.message,
                )
                Result.failure()
            }
        }
    }

    private suspend fun emitMentionNotifications(
        entryPoint: WorkerEntryPoint,
        post: Post,
        authorId: String,
    ) {
        val handles = entryPoint.extractMentionsUseCase()(post.caption)
        for (username in handles) {
            val user = (entryPoint.getUserByUsernameUseCase()(username) as? AppResult.Success)?.data ?: continue
            if (user.uid.isNotBlank() && user.uid != authorId) {
                entryPoint.createActivityNotificationUseCase()(
                    recipientId = user.uid,
                    actorId = authorId,
                    type = ActivityType.MENTION,
                    postId = post.id,
                    commentText = post.caption,
                )
            }
        }
    }

    companion object {
        const val KEY_UPLOAD_ID = "upload_id"
    }
}
