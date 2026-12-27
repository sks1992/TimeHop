package sk.sksv.timepassapp.feature.create.domain

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.feature.create.FakeUploadQueueRepository
import sk.sksv.timepassapp.feature.create.FakeVideoTrimmerRepository
import sk.sksv.timepassapp.feature.create.domain.model.UploadJobStatus
import sk.sksv.timepassapp.feature.create.domain.model.VideoTrimProgress
import sk.sksv.timepassapp.feature.create.domain.usecase.EnqueueMediaUploadUseCase
import sk.sksv.timepassapp.feature.create.domain.usecase.ManagePendingUploadUseCase
import sk.sksv.timepassapp.feature.create.domain.usecase.ObservePendingUploadsUseCase
import sk.sksv.timepassapp.feature.create.domain.usecase.TrimVideoClipUseCase
import sk.sksv.timepassapp.feature.create.domain.validation.PostValidator

class TrimAndQueueUseCasesTest {

    @Test
    fun trimRangeValidationAndUseCase_enforceOneToSixtySeconds() = runTest {
        assertNotNull(PostValidator.validateTrimRange(0L, 500L, 10_000L))
        assertNotNull(PostValidator.validateTrimRange(0L, 65_000L, 90_000L))
        assertNotNull(PostValidator.validateTrimRange(5_000L, 12_000L, 10_000L))
        assertNull(PostValidator.validateTrimRange(5_000L, 65_000L, 90_000L))

        val repo = FakeVideoTrimmerRepository()
        val trimUseCase = TrimVideoClipUseCase(repo)

        val tooShort = trimUseCase("content://vid/1", 1_000L, 1_500L, 20_000L).toList()
        assertTrue(tooShort.single() is VideoTrimProgress.Failed)

        val valid = trimUseCase("content://vid/1", 2_000L, 22_000L, 30_000L).toList()
        assertTrue(valid.first() is VideoTrimProgress.Trimming)
        val completed = valid.last() as VideoTrimProgress.Completed
        assertEquals(20_000L, completed.result.durationMs)
        assertEquals(2_000L to 22_000L, repo.lastRequestedRange)
    }

    @Test
    fun uploadQueueUseCases_validateInputsAndHandleTransitionsRetryAndCancel() = runTest {
        val repo = FakeUploadQueueRepository()
        val enqueue = EnqueueMediaUploadUseCase(repo)
        val observe = ObservePendingUploadsUseCase(repo)
        val manage = ManagePendingUploadUseCase(repo)

        assertTrue(enqueue("", listOf("uri1"), MediaType.IMAGE, caption = "Hi") is AppResult.Error)
        assertTrue(enqueue("u1", emptyList(), MediaType.IMAGE, caption = "Hi") is AppResult.Error)
        assertTrue(enqueue("u1", listOf("v1"), MediaType.VIDEO, videoDurationMs = 61_000L, caption = "Hi") is AppResult.Error)

        val queued = enqueue(
            authorId = "u1",
            mediaUris = listOf("uri1", "uri2"),
            mediaType = MediaType.IMAGE,
            caption = "Weekend trip",
        ) as AppResult.Success
        assertEquals(UploadJobStatus.QUEUED, queued.data.status)

        repo.updateUploadProgress(
            uploadId = queued.data.id,
            status = UploadJobStatus.FAILED,
            progress = 0.4f,
            statusMessage = "Upload failed",
            errorMessage = "Network dropped",
        )
        assertEquals(UploadJobStatus.FAILED, observe("u1").first().single().status)

        assertTrue(manage.retry(queued.data.id) is AppResult.Success)
        assertEquals(UploadJobStatus.QUEUED, observe("u1").first().single().status)

        assertTrue(manage.cancelOrDismiss(queued.data.id) is AppResult.Success)
        assertTrue(observe("u1").first().isEmpty())
    }
}
