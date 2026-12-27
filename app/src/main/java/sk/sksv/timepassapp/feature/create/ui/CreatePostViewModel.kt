package sk.sksv.timepassapp.feature.create.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.create.domain.model.PendingUpload
import sk.sksv.timepassapp.feature.create.domain.model.VideoTrimProgress
import sk.sksv.timepassapp.feature.create.domain.model.VideoTrimResult
import sk.sksv.timepassapp.feature.create.domain.usecase.EnqueueMediaUploadUseCase
import sk.sksv.timepassapp.feature.create.domain.usecase.ManagePendingUploadUseCase
import sk.sksv.timepassapp.feature.create.domain.usecase.ObservePendingUploadsUseCase
import sk.sksv.timepassapp.feature.create.domain.usecase.TrimVideoClipUseCase
import sk.sksv.timepassapp.feature.create.domain.usecase.ValidateAndUploadMediaUseCase
import sk.sksv.timepassapp.feature.create.domain.validation.PostValidator
import sk.sksv.timepassapp.feature.post.domain.usecase.ExtractMentionsUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.SuggestMentionUsersUseCase
import javax.inject.Inject

/**
 * UI state for selecting/capturing photos (up to 5) or a video, trimming local clips (`1s..60s`)
 * via Media3 Transformer, and scheduling persistent WorkManager background uploads.
 */
data class CreatePostUiState(
    val selectedMediaUris: List<String> = emptyList(),
    val selectedMediaType: MediaType = MediaType.IMAGE,
    val selectedVideoDurationMs: Long = 0L,
    val sourceVideoDurationMs: Long = 0L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val needsVideoTrim: Boolean = false,
    val isTrimming: Boolean = false,
    val trimProgress: Float? = null,
    val trimError: String? = null,
    val caption: String = "",
    val captionError: String? = null,
    val mentionSuggestions: List<User> = emptyList(),
    val pendingUploads: List<PendingUpload> = emptyList(),
    val errorMessage: String? = null,
    val isValidatingMedia: Boolean = false,
    val isPublishing: Boolean = false,
    val uploadProgress: Float? = null,
    val uploadStatusText: String? = null,
    val isPublished: Boolean = false,
) {
    val selectedPhotoUri: String?
        get() = selectedMediaUris.firstOrNull()

    val hasCustomTrimRange: Boolean
        get() = selectedMediaType == MediaType.VIDEO &&
            sourceVideoDurationMs > 0L &&
            (needsVideoTrim || trimStartMs > 0L || trimEndMs < sourceVideoDurationMs)

    val canPublish: Boolean
        get() = selectedMediaUris.isNotEmpty() &&
            !isPublishing &&
            !isValidatingMedia &&
            !isTrimming &&
            trimError == null

    val canAddMorePhotos: Boolean
        get() = selectedMediaType == MediaType.IMAGE &&
            selectedMediaUris.size in 1 until PostValidator.MAX_CAROUSEL_PHOTOS &&
            !isPublishing &&
            !isValidatingMedia
}

@HiltViewModel
class CreatePostViewModel @Inject constructor(
    private val validateAndUploadMediaUseCase: ValidateAndUploadMediaUseCase,
    private val trimVideoClipUseCase: TrimVideoClipUseCase,
    private val enqueueMediaUploadUseCase: EnqueueMediaUploadUseCase,
    private val observePendingUploadsUseCase: ObservePendingUploadsUseCase,
    private val managePendingUploadUseCase: ManagePendingUploadUseCase,
    private val extractMentionsUseCase: ExtractMentionsUseCase,
    private val suggestMentionUsersUseCase: SuggestMentionUsersUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CreatePostUiState())
    val uiState: StateFlow<CreatePostUiState> = _uiState.asStateFlow()

    private var mentionSearchJob: Job? = null
    private var queueObserveJob: Job? = null
    private var observedAuthorId: String = ""

    fun observeQueue(authorId: String) {
        val cleanId = authorId.trim()
        if (cleanId.isEmpty() || (cleanId == observedAuthorId && queueObserveJob?.isActive == true)) {
            return
        }
        observedAuthorId = cleanId
        queueObserveJob?.cancel()
        queueObserveJob = viewModelScope.launch {
            observePendingUploadsUseCase(cleanId).collect { jobs ->
                _uiState.update { it.copy(pendingUploads = jobs) }
            }
        }
    }

    fun onRetryPendingUpload(uploadId: String) {
        viewModelScope.launch {
            managePendingUploadUseCase.retry(uploadId)
        }
    }

    fun onCancelOrDismissPendingUpload(uploadId: String) {
        viewModelScope.launch {
            managePendingUploadUseCase.cancelOrDismiss(uploadId)
        }
    }

    fun onPhotoSelected(uriString: String) {
        onMediaSelected(uriString = uriString, requestedType = MediaType.IMAGE)
    }

    fun onMediaSelected(uriString: String, requestedType: MediaType? = null) {
        if (uriString.isBlank()) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isValidatingMedia = true,
                    errorMessage = null,
                    trimError = null,
                )
            }
            when (
                val rawInspection = validateAndUploadMediaUseCase.inspectRawMedia(
                    localUri = uriString,
                    requestedType = requestedType,
                )
            ) {
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isValidatingMedia = false,
                            errorMessage = rawInspection.message,
                        )
                    }
                }
                is AppResult.Success -> {
                    val meta = rawInspection.data
                    if (meta.mediaType == MediaType.VIDEO) {
                        if (meta.durationMs <= 0L) {
                            _uiState.update {
                                it.copy(
                                    isValidatingMedia = false,
                                    errorMessage = "Unable to read video duration",
                                )
                            }
                            return@launch
                        }
                        val defaultEndMs = meta.durationMs.coerceAtMost(PostValidator.MAX_VIDEO_DURATION_MS)
                        val overLimit = meta.durationMs > PostValidator.MAX_VIDEO_DURATION_MS
                        _uiState.update {
                            it.copy(
                                selectedMediaUris = listOf(uriString),
                                selectedMediaType = MediaType.VIDEO,
                                selectedVideoDurationMs = defaultEndMs,
                                sourceVideoDurationMs = meta.durationMs,
                                trimStartMs = 0L,
                                trimEndMs = defaultEndMs,
                                needsVideoTrim = overLimit,
                                trimError = PostValidator.validateTrimRange(0L, defaultEndMs, meta.durationMs),
                                isValidatingMedia = false,
                                errorMessage = null,
                            )
                        }
                    } else {
                        val photoError = PostValidator.validateMediaMetadata(
                            mediaType = MediaType.IMAGE,
                            sizeBytes = meta.sizeBytes,
                        )
                        if (photoError != null) {
                            _uiState.update {
                                it.copy(
                                    isValidatingMedia = false,
                                    errorMessage = photoError,
                                )
                            }
                        } else {
                            _uiState.update {
                                it.copy(
                                    selectedMediaUris = listOf(uriString),
                                    selectedMediaType = MediaType.IMAGE,
                                    selectedVideoDurationMs = 0L,
                                    sourceVideoDurationMs = 0L,
                                    trimStartMs = 0L,
                                    trimEndMs = 0L,
                                    needsVideoTrim = false,
                                    trimError = null,
                                    isValidatingMedia = false,
                                    errorMessage = null,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    fun onMultipleMediaSelected(uriStrings: List<String>, append: Boolean = false) {
        val cleanIncoming = uriStrings.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanIncoming.isEmpty()) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isValidatingMedia = true,
                    errorMessage = null,
                )
            }

            if (!append && cleanIncoming.size == 1) {
                val singleUri = cleanIncoming.first()
                when (val metaResult = validateAndUploadMediaUseCase.inspectRawMedia(singleUri, null)) {
                    is AppResult.Error -> {
                        _uiState.update {
                            it.copy(
                                isValidatingMedia = false,
                                errorMessage = metaResult.message,
                            )
                        }
                        return@launch
                    }
                    is AppResult.Success -> {
                        if (metaResult.data.mediaType == MediaType.VIDEO) {
                            onMediaSelected(singleUri, MediaType.VIDEO)
                            return@launch
                        }
                    }
                }
            }

            val existing = if (append && _uiState.value.selectedMediaType == MediaType.IMAGE) {
                _uiState.value.selectedMediaUris
            } else {
                emptyList()
            }

            val validatedPhotos = mutableListOf<String>()
            for (uri in cleanIncoming) {
                when (
                    val inspection = validateAndUploadMediaUseCase.inspectAndValidate(
                        localUri = uri,
                        requestedType = MediaType.IMAGE,
                    )
                ) {
                    is AppResult.Success -> validatedPhotos += uri
                    is AppResult.Error -> {
                        _uiState.update {
                            it.copy(
                                isValidatingMedia = false,
                                errorMessage = inspection.message,
                            )
                        }
                        return@launch
                    }
                }
            }

            val combined = (existing + validatedPhotos).distinct()
            val trimmedMessage = if (combined.size > PostValidator.MAX_CAROUSEL_PHOTOS) {
                "Selected up to ${PostValidator.MAX_CAROUSEL_PHOTOS} photos"
            } else {
                null
            }
            _uiState.update {
                it.copy(
                    selectedMediaUris = combined.take(PostValidator.MAX_CAROUSEL_PHOTOS),
                    selectedMediaType = MediaType.IMAGE,
                    selectedVideoDurationMs = 0L,
                    sourceVideoDurationMs = 0L,
                    trimStartMs = 0L,
                    trimEndMs = 0L,
                    needsVideoTrim = false,
                    trimError = null,
                    isValidatingMedia = false,
                    errorMessage = trimmedMessage,
                )
            }
        }
    }

    fun onTrimRangeChanged(startMs: Long, endMs: Long) {
        val sourceDuration = _uiState.value.sourceVideoDurationMs
        if (sourceDuration <= 0L) return
        val safeStart = startMs.coerceIn(0L, sourceDuration)
        val safeEnd = endMs.coerceIn(safeStart, sourceDuration)
        val rangeError = PostValidator.validateTrimRange(
            startMs = safeStart,
            endMs = safeEnd,
            sourceDurationMs = sourceDuration,
        )
        _uiState.update {
            it.copy(
                trimStartMs = safeStart,
                trimEndMs = safeEnd,
                trimError = rangeError,
                errorMessage = null,
            )
        }
    }

    fun onApplyTrim() {
        val current = _uiState.value
        val sourceUri = current.selectedPhotoUri ?: return
        if (current.selectedMediaType != MediaType.VIDEO || current.isTrimming || current.isPublishing) return

        viewModelScope.launch {
            val trimmed = executeTrim(
                sourceUri = sourceUri,
                startMs = current.trimStartMs,
                endMs = current.trimEndMs,
                sourceDurationMs = current.sourceVideoDurationMs,
            ) ?: return@launch

            _uiState.update {
                it.copy(
                    selectedMediaUris = listOf(trimmed.outputUri),
                    selectedMediaType = MediaType.VIDEO,
                    selectedVideoDurationMs = trimmed.durationMs,
                    sourceVideoDurationMs = trimmed.durationMs,
                    trimStartMs = 0L,
                    trimEndMs = trimmed.durationMs,
                    needsVideoTrim = false,
                    trimError = null,
                    isTrimming = false,
                    trimProgress = null,
                    errorMessage = null,
                )
            }
        }
    }

    private suspend fun executeTrim(
        sourceUri: String,
        startMs: Long,
        endMs: Long,
        sourceDurationMs: Long,
    ): VideoTrimResult? {
        var result: VideoTrimResult? = null
        var trimError: String? = null
        _uiState.update {
            it.copy(
                isTrimming = true,
                trimProgress = 0f,
                trimError = null,
                errorMessage = null,
            )
        }

        trimVideoClipUseCase(
            localUri = sourceUri,
            startMs = startMs,
            endMs = endMs,
            sourceDurationMs = sourceDurationMs,
        ).collect { event ->
            when (event) {
                is VideoTrimProgress.Trimming -> {
                    _uiState.update { it.copy(trimProgress = event.progress) }
                }
                is VideoTrimProgress.Completed -> {
                    result = event.result
                }
                is VideoTrimProgress.Failed -> {
                    trimError = event.message
                }
            }
        }

        if (trimError != null || result == null) {
            _uiState.update {
                it.copy(
                    isTrimming = false,
                    trimProgress = null,
                    trimError = trimError ?: "Unable to trim video clip",
                )
            }
            return null
        }

        _uiState.update { it.copy(isTrimming = false, trimProgress = null) }
        return result
    }

    fun onRemovePhotoAt(index: Int) {
        if (_uiState.value.isPublishing || _uiState.value.isTrimming) return
        _uiState.update { state ->
            val updated = state.selectedMediaUris.filterIndexed { i, _ -> i != index }
            state.copy(
                selectedMediaUris = updated,
                selectedMediaType = if (updated.isEmpty()) MediaType.IMAGE else state.selectedMediaType,
                selectedVideoDurationMs = if (updated.isEmpty()) 0L else state.selectedVideoDurationMs,
                sourceVideoDurationMs = if (updated.isEmpty()) 0L else state.sourceVideoDurationMs,
                trimStartMs = if (updated.isEmpty()) 0L else state.trimStartMs,
                trimEndMs = if (updated.isEmpty()) 0L else state.trimEndMs,
                needsVideoTrim = if (updated.isEmpty()) false else state.needsVideoTrim,
                trimError = null,
                errorMessage = null,
            )
        }
    }

    fun onRemovePhoto() {
        if (_uiState.value.isPublishing || _uiState.value.isTrimming) return
        _uiState.update {
            it.copy(
                selectedMediaUris = emptyList(),
                selectedMediaType = MediaType.IMAGE,
                selectedVideoDurationMs = 0L,
                sourceVideoDurationMs = 0L,
                trimStartMs = 0L,
                trimEndMs = 0L,
                needsVideoTrim = false,
                trimProgress = null,
                trimError = null,
                errorMessage = null,
                uploadProgress = null,
                uploadStatusText = null,
            )
        }
    }

    fun onPhotoError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }

    fun onCaptionChanged(value: String, currentUserId: String = "") {
        _uiState.update {
            it.copy(
                caption = value,
                captionError = null,
                errorMessage = null,
            )
        }
        val prefix = extractMentionsUseCase.activeMentionPrefix(value)
        mentionSearchJob?.cancel()
        if (prefix == null) {
            _uiState.update { it.copy(mentionSuggestions = emptyList()) }
            return
        }
        mentionSearchJob = viewModelScope.launch {
            when (val result = suggestMentionUsersUseCase(prefix, excludeUid = currentUserId)) {
                is AppResult.Success -> _uiState.update { it.copy(mentionSuggestions = result.data) }
                is AppResult.Error -> _uiState.update { it.copy(mentionSuggestions = emptyList()) }
            }
        }
    }

    fun onSelectMentionSuggestion(username: String) {
        val updated = extractMentionsUseCase.applyMentionSuggestion(_uiState.value.caption, username)
        _uiState.update {
            it.copy(
                caption = updated,
                mentionSuggestions = emptyList(),
                captionError = null,
            )
        }
    }

    fun onPublish(authorId: String) {
        val current = _uiState.value
        if (current.isPublishing || current.isValidatingMedia || current.isTrimming) return

        val uris = current.selectedMediaUris
        if (uris.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Select or capture a photo or video first") }
            return
        }

        val captionError = PostValidator.validateCaption(current.caption)
        if (captionError != null) {
            _uiState.update { it.copy(captionError = captionError, errorMessage = null) }
            return
        }

        if (current.selectedMediaType == MediaType.VIDEO && current.trimError != null) {
            _uiState.update { it.copy(errorMessage = current.trimError) }
            return
        }

        viewModelScope.launch {
            var finalUris = uris
            var finalVideoDurationMs = current.selectedVideoDurationMs

            if (current.hasCustomTrimRange) {
                _uiState.update {
                    it.copy(
                        isPublishing = true,
                        uploadProgress = 0f,
                        uploadStatusText = "Trimming clip...",
                    )
                }
                val trimmed = executeTrim(
                    sourceUri = uris.first(),
                    startMs = current.trimStartMs,
                    endMs = current.trimEndMs,
                    sourceDurationMs = current.sourceVideoDurationMs,
                )
                if (trimmed == null) {
                    _uiState.update {
                        it.copy(
                            isPublishing = false,
                            uploadProgress = null,
                            uploadStatusText = null,
                        )
                    }
                    return@launch
                }
                finalUris = listOf(trimmed.outputUri)
                finalVideoDurationMs = trimmed.durationMs
            }

            _uiState.update {
                it.copy(
                    isPublishing = true,
                    uploadProgress = null,
                    uploadStatusText = "Queueing upload...",
                    errorMessage = null,
                )
            }

            when (
                val enqueued = enqueueMediaUploadUseCase(
                    authorId = authorId,
                    mediaUris = finalUris,
                    mediaType = current.selectedMediaType,
                    videoDurationMs = finalVideoDurationMs,
                    caption = current.caption,
                )
            ) {
                is AppResult.Success -> {
                    val preservedQueue = (_uiState.value.pendingUploads + enqueued.data)
                        .distinctBy { it.id }
                        .sortedByDescending { it.createdAtMillis }
                    _uiState.value = CreatePostUiState(
                        pendingUploads = preservedQueue,
                        isPublished = true,
                    )
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isPublishing = false,
                            uploadProgress = null,
                            uploadStatusText = null,
                            errorMessage = enqueued.message,
                        )
                    }
                }
            }
        }
    }

    fun onPublishedHandled() {
        _uiState.update { it.copy(isPublished = false) }
    }
}
