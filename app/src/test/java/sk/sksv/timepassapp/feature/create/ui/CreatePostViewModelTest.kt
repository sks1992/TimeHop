package sk.sksv.timepassapp.feature.create.ui

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.create.FakeMediaStorageRepository
import sk.sksv.timepassapp.feature.create.FakeUploadQueueRepository
import sk.sksv.timepassapp.feature.create.FakeVideoTrimmerRepository
import sk.sksv.timepassapp.feature.create.domain.model.MediaValidationMetadata
import sk.sksv.timepassapp.feature.create.domain.model.UploadJobStatus
import sk.sksv.timepassapp.feature.create.domain.usecase.EnqueueMediaUploadUseCase
import sk.sksv.timepassapp.feature.create.domain.usecase.ManagePendingUploadUseCase
import sk.sksv.timepassapp.feature.create.domain.usecase.ObservePendingUploadsUseCase
import sk.sksv.timepassapp.feature.create.domain.usecase.TrimVideoClipUseCase
import sk.sksv.timepassapp.feature.create.domain.usecase.ValidateAndUploadMediaUseCase
import sk.sksv.timepassapp.feature.create.domain.validation.PostValidator
import sk.sksv.timepassapp.feature.post.domain.usecase.ExtractMentionsUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.SuggestMentionUsersUseCase
import sk.sksv.timepassapp.feature.search.FakeSearchRepository
import sk.sksv.timepassapp.testing.MainDispatcherRule

@OptIn(ExperimentalCoroutinesApi::class)
class CreatePostViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun buildViewModel(
        mediaRepo: FakeMediaStorageRepository = FakeMediaStorageRepository(),
        trimmerRepo: FakeVideoTrimmerRepository = FakeVideoTrimmerRepository(),
        queueRepo: FakeUploadQueueRepository = FakeUploadQueueRepository(),
        searchRepo: FakeSearchRepository = FakeSearchRepository(
            users = listOf(User(uid = "u2", email = "u2@x.com", username = "maya", displayName = "Maya")),
        ),
    ) = CreatePostViewModel(
        validateAndUploadMediaUseCase = ValidateAndUploadMediaUseCase(mediaRepo),
        trimVideoClipUseCase = TrimVideoClipUseCase(trimmerRepo),
        enqueueMediaUploadUseCase = EnqueueMediaUploadUseCase(queueRepo),
        observePendingUploadsUseCase = ObservePendingUploadsUseCase(queueRepo),
        managePendingUploadUseCase = ManagePendingUploadUseCase(queueRepo),
        extractMentionsUseCase = ExtractMentionsUseCase(),
        suggestMentionUsersUseCase = SuggestMentionUsersUseCase(searchRepo),
    )

    @Test
    fun publish_requiresMediaAndValidCaptionAndEnqueuesBackgroundUpload() = runTest {
        val queueRepo = FakeUploadQueueRepository()
        val viewModel = buildViewModel(queueRepo = queueRepo)

        viewModel.observeQueue("u1")
        assertFalse(viewModel.uiState.value.canPublish)
        viewModel.onPublish("u1")
        assertEquals("Select or capture a photo or video first", viewModel.uiState.value.errorMessage)

        viewModel.onPhotoSelected("content://media/42")
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.canPublish)
        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals(MediaType.IMAGE, viewModel.uiState.value.selectedMediaType)

        viewModel.onCaptionChanged("x".repeat(PostValidator.MAX_CAPTION_LENGTH + 1), currentUserId = "u1")
        viewModel.onPublish("u1")
        assertNotNull(viewModel.uiState.value.captionError)
        assertFalse(viewModel.uiState.value.isPublished)

        viewModel.onCaptionChanged("Golden hour @ma", currentUserId = "u1")
        advanceUntilIdle()
        assertEquals(listOf("maya"), viewModel.uiState.value.mentionSuggestions.map { it.username })
        viewModel.onSelectMentionSuggestion("maya")
        viewModel.onPublish("u1")
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isPublished)
        assertNull(viewModel.uiState.value.selectedPhotoUri)
        assertEquals("", viewModel.uiState.value.caption)
        assertEquals(1, queueRepo.snapshot.size)
        assertEquals(UploadJobStatus.QUEUED, queueRepo.snapshot.single().status)

        viewModel.onPublishedHandled()
        assertFalse(viewModel.uiState.value.isPublished)
    }

    @Test
    fun longVideoSelection_opensTrimmer_validatesRange_andTrimsBeforeEnqueue() = runTest {
        val mediaRepo = FakeMediaStorageRepository().apply {
            inspectResult = AppResult.Success(
                MediaValidationMetadata(
                    mediaType = MediaType.VIDEO,
                    sizeBytes = 60_000_000L,
                    durationMs = 95_000L,
                ),
            )
        }
        val trimmerRepo = FakeVideoTrimmerRepository()
        val queueRepo = FakeUploadQueueRepository()
        val viewModel = buildViewModel(
            mediaRepo = mediaRepo,
            trimmerRepo = trimmerRepo,
            queueRepo = queueRepo,
        )

        viewModel.onMediaSelected("content://media/video/long", MediaType.VIDEO)
        advanceUntilIdle()

        val afterPick = viewModel.uiState.value
        assertEquals(MediaType.VIDEO, afterPick.selectedMediaType)
        assertTrue(afterPick.needsVideoTrim)
        assertEquals(95_000L, afterPick.sourceVideoDurationMs)
        assertEquals(0L, afterPick.trimStartMs)
        assertEquals(60_000L, afterPick.trimEndMs)

        // Invalid range (> 60s) surfaces trimError and disables publishing
        viewModel.onTrimRangeChanged(0L, 70_000L)
        assertEquals("Trimmed clip must be 60 seconds or shorter", viewModel.uiState.value.trimError)
        assertFalse(viewModel.uiState.value.canPublish)

        // Valid custom range applies trim via Media3 VideoTrimmer and clears needsVideoTrim
        viewModel.onTrimRangeChanged(10_000L, 35_000L)
        assertNull(viewModel.uiState.value.trimError)
        viewModel.onApplyTrim()
        advanceUntilIdle()

        val afterTrim = viewModel.uiState.value
        assertFalse(afterTrim.needsVideoTrim)
        assertEquals(25_000L, afterTrim.selectedVideoDurationMs)
        assertTrue(afterTrim.selectedPhotoUri?.startsWith("file:///cache/trimmed_") == true)

        viewModel.onCaptionChanged("Trimmed highlight")
        viewModel.onPublish("u1")
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isPublished)
        val queued = queueRepo.snapshot.single()
        assertEquals(MediaType.VIDEO, queued.mediaType)
        assertEquals(25_000L, queued.videoDurationMs)
    }

    @Test
    fun enqueueFailure_preservesSelectedMediaAndSupportsRetryAndDismissOnQueue() = runTest {
        val queueRepo = FakeUploadQueueRepository().apply {
            enqueueError = "Disk full"
        }
        val viewModel = buildViewModel(queueRepo = queueRepo)
        viewModel.observeQueue("u1")

        viewModel.onPhotoSelected("content://media/42")
        advanceUntilIdle()
        viewModel.onCaptionChanged("Test")
        viewModel.onPublish("u1")
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isPublishing)
        assertFalse(viewModel.uiState.value.isPublished)
        assertEquals("Disk full", viewModel.uiState.value.errorMessage)
        assertEquals("content://media/42", viewModel.uiState.value.selectedPhotoUri)

        // Simulate failed queued job -> retry -> dismiss
        queueRepo.enqueueError = null
        viewModel.onPublish("u1")
        advanceUntilIdle()
        val jobId = queueRepo.snapshot.single().id
        queueRepo.updateUploadProgress(jobId, UploadJobStatus.FAILED, 0.3f, "Failed", "Offline")
        advanceUntilIdle()
        assertEquals(UploadJobStatus.FAILED, viewModel.uiState.value.pendingUploads.single().status)

        viewModel.onRetryPendingUpload(jobId)
        advanceUntilIdle()
        assertEquals(UploadJobStatus.QUEUED, viewModel.uiState.value.pendingUploads.single().status)

        viewModel.onCancelOrDismissPendingUpload(jobId)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.pendingUploads.isEmpty())
    }

    @Test
    fun multiPhotoSelection_capsAtFive_supportsRemoval_andQueuesCarousel() = runTest {
        val queueRepo = FakeUploadQueueRepository()
        val viewModel = buildViewModel(queueRepo = queueRepo)

        val sixUris = (1..6).map { "content://media/photo_$it" }
        viewModel.onMultipleMediaSelected(sixUris)
        advanceUntilIdle()

        assertEquals(5, viewModel.uiState.value.selectedMediaUris.size)
        assertEquals("Selected up to 5 photos", viewModel.uiState.value.errorMessage)

        viewModel.onRemovePhotoAt(4)
        assertEquals(4, viewModel.uiState.value.selectedMediaUris.size)
        assertTrue(viewModel.uiState.value.canAddMorePhotos)

        viewModel.onCaptionChanged("Roadtrip #Vacation")
        viewModel.onPublish("u1")
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isPublished)
        val queued = queueRepo.snapshot.single()
        assertEquals(4, queued.mediaUris.size)
        assertEquals(MediaType.IMAGE, queued.mediaType)
    }
}
