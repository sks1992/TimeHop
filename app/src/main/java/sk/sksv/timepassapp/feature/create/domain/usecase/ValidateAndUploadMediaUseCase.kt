package sk.sksv.timepassapp.feature.create.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.feature.create.domain.model.MediaUploadProgress
import sk.sksv.timepassapp.feature.create.domain.model.MediaValidationMetadata
import sk.sksv.timepassapp.feature.create.domain.repository.MediaStorageRepository
import sk.sksv.timepassapp.feature.create.domain.validation.PostValidator
import javax.inject.Inject

/** Validates selected local photo or video metadata and streams storage upload progress. */
class ValidateAndUploadMediaUseCase @Inject constructor(
    private val mediaStorageRepository: MediaStorageRepository,
) {
    suspend fun inspectRawMedia(
        localUri: String?,
        requestedType: MediaType? = null,
    ): AppResult<MediaValidationMetadata> {
        val normalizedUri = localUri?.trim().orEmpty()
        if (normalizedUri.isEmpty()) {
            return AppResult.Error("Select or record media first")
        }
        return mediaStorageRepository.inspectLocalMedia(normalizedUri, requestedType)
    }

    suspend fun inspectAndValidate(
        localUri: String?,
        requestedType: MediaType? = null,
    ): AppResult<MediaValidationMetadata> {
        val normalizedUri = localUri?.trim().orEmpty()
        if (normalizedUri.isEmpty()) {
            return AppResult.Error("Select or record media first")
        }

        val inspected = when (val result = mediaStorageRepository.inspectLocalMedia(normalizedUri, requestedType)) {
            is AppResult.Error -> return result
            is AppResult.Success -> result.data
        }

        val validationError = PostValidator.validateMediaMetadata(
            mediaType = inspected.mediaType,
            sizeBytes = inspected.sizeBytes,
            durationMs = inspected.durationMs,
        )
        return if (validationError != null) {
            AppResult.Error(validationError)
        } else {
            AppResult.Success(inspected)
        }
    }

    operator fun invoke(
        localUri: String?,
        requestedType: MediaType? = null,
    ): Flow<MediaUploadProgress> = flow {
        val normalizedUri = localUri?.trim().orEmpty()
        when (val validated = inspectAndValidate(normalizedUri, requestedType)) {
            is AppResult.Error -> {
                emit(MediaUploadProgress.Failed(validated.message, validated.cause))
            }
            is AppResult.Success -> {
                val metadata = validated.data
                emitAll(
                    mediaStorageRepository.uploadMedia(
                        localUri = normalizedUri,
                        mediaType = metadata.mediaType,
                        durationMs = metadata.durationMs,
                    ),
                )
            }
        }
    }
}
