package sk.sksv.timepassapp.feature.create.data.queue

import android.content.Context
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.common.DispatcherProvider
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.feature.create.domain.model.PendingUpload
import sk.sksv.timepassapp.feature.create.domain.model.UploadJobStatus
import sk.sksv.timepassapp.feature.create.domain.repository.UploadQueueRepository
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

private val Context.uploadQueueDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "upload_queue_prefs",
)

/**
 * Pure JSON serializer for [PendingUpload] records stored inside Preferences DataStore.
 */
internal object UploadQueueSerializer {
    fun encode(items: List<PendingUpload>): String {
        val array = JSONArray()
        items.forEach { item ->
            val urisArray = JSONArray()
            item.mediaUris.forEach { urisArray.put(it) }
            val obj = JSONObject().apply {
                put("id", item.id)
                put("authorId", item.authorId)
                put("mediaUris", urisArray)
                put("mediaType", item.mediaType.name)
                put("videoDurationMs", item.videoDurationMs)
                put("caption", item.caption)
                put("status", item.status.name)
                put("progress", item.progress.toDouble())
                put("statusMessage", item.statusMessage)
                put("errorMessage", item.errorMessage ?: "")
                put("createdAtMillis", item.createdAtMillis)
            }
            array.put(obj)
        }
        return array.toString()
    }

    fun decode(rawJson: String?): List<PendingUpload> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(rawJson)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val urisJson = obj.optJSONArray("mediaUris")
                    val uris = buildList {
                        if (urisJson != null) {
                            for (u in 0 until urisJson.length()) {
                                val value = urisJson.optString(u)
                                if (value.isNotBlank()) add(value)
                            }
                        }
                    }
                    val statusRaw = obj.optString("status")
                    val status = UploadJobStatus.entries.firstOrNull { it.name == statusRaw }
                        ?: UploadJobStatus.QUEUED
                    val errorRaw = obj.optString("errorMessage").takeIf { it.isNotBlank() }
                    add(
                        PendingUpload(
                            id = obj.optString("id"),
                            authorId = obj.optString("authorId"),
                            mediaUris = uris,
                            mediaType = MediaType.fromFirestoreValue(obj.optString("mediaType")),
                            videoDurationMs = obj.optLong("videoDurationMs", 0L),
                            caption = obj.optString("caption"),
                            status = status,
                            progress = obj.optDouble("progress", 0.0).toFloat().coerceIn(0f, 1f),
                            statusMessage = obj.optString("statusMessage"),
                            errorMessage = errorRaw,
                            createdAtMillis = obj.optLong("createdAtMillis", 0L),
                        ),
                    )
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }
}

/**
 * Preferences DataStore + WorkManager implementation of [UploadQueueRepository].
 * Stages local media into app-private files so background uploads remain readable even
 * after navigating away or waiting for network recovery.
 */
@Singleton
class DataStoreUploadQueueRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dispatchers: DispatcherProvider,
) : UploadQueueRepository {

    private val queueMutex = Mutex()

    override fun observePendingUploads(authorId: String): Flow<List<PendingUpload>> {
        return context.uploadQueueDataStore.data.map { prefs ->
            UploadQueueSerializer.decode(prefs[KEY_QUEUE_JSON])
                .filter { it.authorId == authorId }
                .sortedByDescending { it.createdAtMillis }
        }
    }

    override suspend fun enqueueUpload(
        authorId: String,
        mediaUris: List<String>,
        mediaType: MediaType,
        videoDurationMs: Long,
        caption: String,
    ): AppResult<PendingUpload> = withContext(dispatchers.io) {
        try {
            val uploadId = UUID.randomUUID().toString()
            val stagedUris = stageMediaFiles(
                uploadId = uploadId,
                rawUris = mediaUris,
                mediaType = mediaType,
            )
            if (stagedUris.isEmpty()) {
                return@withContext AppResult.Error("Unable to prepare selected media for upload")
            }

            val pending = PendingUpload(
                id = uploadId,
                authorId = authorId,
                mediaUris = stagedUris,
                mediaType = mediaType,
                videoDurationMs = videoDurationMs,
                caption = caption,
                status = UploadJobStatus.QUEUED,
                progress = 0f,
                statusMessage = "Queued for upload...",
                errorMessage = null,
                createdAtMillis = System.currentTimeMillis(),
            )

            mutateQueue { current ->
                val activeRetained = current.filterNot {
                    it.status == UploadJobStatus.COMPLETED &&
                        (System.currentTimeMillis() - it.createdAtMillis) > COMPLETED_TTL_MS
                }
                activeRetained + pending
            }

            scheduleWorker(uploadId = uploadId, replaceExisting = false)
            AppResult.Success(pending)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(
                throwable.localizedMessage ?: "Unable to schedule background upload",
                throwable,
            )
        }
    }

    override suspend fun getPendingUpload(uploadId: String): PendingUpload? =
        withContext(dispatchers.io) {
            val prefs = context.uploadQueueDataStore.data.first()
            UploadQueueSerializer.decode(prefs[KEY_QUEUE_JSON])
                .firstOrNull { it.id == uploadId }
        }

    override suspend fun updateUploadProgress(
        uploadId: String,
        status: UploadJobStatus,
        progress: Float,
        statusMessage: String,
        errorMessage: String?,
    ) {
        withContext(dispatchers.io) {
            mutateQueue { current ->
                current.map { item ->
                    if (item.id == uploadId) {
                        item.copy(
                            status = status,
                            progress = progress.coerceIn(0f, 1f),
                            statusMessage = statusMessage,
                            errorMessage = errorMessage,
                        )
                    } else {
                        item
                    }
                }
            }
            if (status == UploadJobStatus.COMPLETED) {
                deleteStagedFiles(uploadId)
            }
        }
    }

    override suspend fun retryUpload(uploadId: String): AppResult<Unit> =
        withContext(dispatchers.io) {
            try {
                val target = getPendingUpload(uploadId)
                    ?: return@withContext AppResult.Error("Upload job no longer exists")
                mutateQueue { current ->
                    current.map { item ->
                        if (item.id == target.id) {
                            item.copy(
                                status = UploadJobStatus.QUEUED,
                                progress = 0f,
                                statusMessage = "Retrying upload...",
                                errorMessage = null,
                            )
                        } else {
                            item
                        }
                    }
                }
                scheduleWorker(uploadId = target.id, replaceExisting = true)
                AppResult.Success(Unit)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                AppResult.Error(throwable.localizedMessage ?: "Unable to retry upload", throwable)
            }
        }

    override suspend fun cancelOrDismissUpload(uploadId: String): AppResult<Unit> =
        withContext(dispatchers.io) {
            try {
                WorkManager.getInstance(context.applicationContext)
                    .cancelUniqueWork(uniqueWorkName(uploadId))
                mutateQueue { current -> current.filterNot { it.id == uploadId } }
                deleteStagedFiles(uploadId)
                AppResult.Success(Unit)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                AppResult.Error(throwable.localizedMessage ?: "Unable to dismiss upload", throwable)
            }
        }

    private suspend fun mutateQueue(transform: (List<PendingUpload>) -> List<PendingUpload>) {
        queueMutex.withLock {
            context.uploadQueueDataStore.edit { prefs ->
                val current = UploadQueueSerializer.decode(prefs[KEY_QUEUE_JSON])
                val updated = transform(current)
                prefs[KEY_QUEUE_JSON] = UploadQueueSerializer.encode(updated)
            }
        }
    }

    private fun stageMediaFiles(
        uploadId: String,
        rawUris: List<String>,
        mediaType: MediaType,
    ): List<String> {
        val jobDir = File(context.filesDir, "$STAGING_ROOT/$uploadId").apply { mkdirs() }
        val ext = if (mediaType == MediaType.VIDEO) "mp4" else "jpg"
        return rawUris.mapIndexedNotNull { index, raw ->
            val uri = Uri.parse(raw)
            val destFile = File(jobDir, "media_${index}.$ext")
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    destFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                } ?: return@mapIndexedNotNull null
                if (destFile.length() > 0L) {
                    Uri.fromFile(destFile).toString()
                } else {
                    null
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                raw.takeIf { it.startsWith("file://") }
            }
        }
    }

    private fun deleteStagedFiles(uploadId: String) {
        try {
            val dir = File(context.filesDir, "$STAGING_ROOT/$uploadId")
            if (dir.exists()) {
                dir.deleteRecursively()
            }
        } catch (_: Throwable) {
        }
    }

    private fun scheduleWorker(uploadId: String, replaceExisting: Boolean) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val inputData = Data.Builder()
            .putString(PostUploadWorker.KEY_UPLOAD_ID, uploadId)
            .build()
        val request = OneTimeWorkRequestBuilder<PostUploadWorker>()
            .setConstraints(constraints)
            .setInputData(inputData)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15L, TimeUnit.SECONDS)
            .build()
        val policy = if (replaceExisting) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(uniqueWorkName(uploadId), policy, request)
    }

    private fun uniqueWorkName(uploadId: String): String = "post_upload_$uploadId"

    private companion object {
        val KEY_QUEUE_JSON = stringPreferencesKey("pending_uploads_json")
        const val STAGING_ROOT = "pending_uploads"
        const val COMPLETED_TTL_MS = 10L * 60L * 1000L
    }
}
