package sk.sksv.timepassapp.feature.create.data.repository

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import org.json.JSONObject
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.common.DispatcherProvider
import sk.sksv.timepassapp.core.firebase.ImageCompressor
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.feature.create.data.remote.CloudinaryConfig
import sk.sksv.timepassapp.feature.create.data.remote.CloudinaryUrlHelper
import sk.sksv.timepassapp.feature.create.domain.model.MediaUploadProgress
import sk.sksv.timepassapp.feature.create.domain.model.MediaValidationMetadata
import sk.sksv.timepassapp.feature.create.domain.model.UploadedMedia
import sk.sksv.timepassapp.feature.create.domain.repository.MediaStorageRepository
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToLong

/**
 * Cloudinary unsigned upload implementation of [MediaStorageRepository].
 * Handles compressed photo uploads and streaming short-video uploads with progress updates,
 * keeping Cloudinary API secrets completely off the client.
 */
@Singleton
class CloudinaryMediaStorageRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val cloudinaryConfig: CloudinaryConfig,
    private val imageCompressor: ImageCompressor,
    private val dispatchers: DispatcherProvider,
) : MediaStorageRepository {

    override suspend fun inspectLocalMedia(
        localUri: String,
        requestedType: MediaType?,
    ): AppResult<MediaValidationMetadata> = withContext(dispatchers.io) {
        try {
            val uri = Uri.parse(localUri)
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri)
            val mediaType = when {
                requestedType != null -> requestedType
                mimeType?.startsWith("video/") == true -> MediaType.VIDEO
                else -> MediaType.IMAGE
            }

            val sizeBytes = resolveUriSizeBytes(uri)
            val durationMs = if (mediaType == MediaType.VIDEO) {
                resolveVideoDurationMs(uri)
            } else {
                0L
            }

            AppResult.Success(
                MediaValidationMetadata(
                    mediaType = mediaType,
                    sizeBytes = sizeBytes,
                    durationMs = durationMs,
                    mimeType = mimeType,
                ),
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            AppResult.Error(
                throwable.localizedMessage ?: "Unable to inspect selected media",
                throwable,
            )
        }
    }

    override fun uploadMedia(
        localUri: String,
        mediaType: MediaType,
        durationMs: Long,
    ): Flow<MediaUploadProgress> = channelFlow {
        if (!cloudinaryConfig.isConfigured) {
            send(MediaUploadProgress.Failed("Cloudinary upload configuration is missing"))
            return@channelFlow
        }

        try {
            send(MediaUploadProgress.Uploading(0f))
            val uri = Uri.parse(localUri)
            val uploadUrl = CloudinaryUrlHelper.buildUploadUrl(
                cloudName = cloudinaryConfig.cloudName,
                mediaType = mediaType,
            )

            val filePartBody = when (mediaType) {
                MediaType.IMAGE -> {
                    val compressedBytes = imageCompressor.compressToJpeg(
                        uri = uri,
                        maxDimensionPx = IMAGE_MAX_DIMENSION_PX,
                        quality = IMAGE_JPEG_QUALITY,
                        maxBytes = IMAGE_MAX_BYTES,
                    )
                    ProgressByteArrayRequestBody(
                        bytes = compressedBytes,
                        contentType = "image/jpeg".toMediaTypeOrNull(),
                        onProgress = { progress -> trySend(MediaUploadProgress.Uploading(progress)) },
                    )
                }
                MediaType.VIDEO -> {
                    val sizeBytes = resolveUriSizeBytes(uri)
                    val mimeType = context.contentResolver.getType(uri) ?: "video/mp4"
                    ProgressStreamRequestBody(
                        contentLength = sizeBytes,
                        contentType = mimeType.toMediaTypeOrNull(),
                        openStream = {
                            context.contentResolver.openInputStream(uri)
                                ?: throw IOException("Unable to open selected video")
                        },
                        onProgress = { progress -> trySend(MediaUploadProgress.Uploading(progress)) },
                    )
                }
            }

            val fileName = when (mediaType) {
                MediaType.IMAGE -> "timehop_${System.currentTimeMillis()}.jpg"
                MediaType.VIDEO -> "timehop_${System.currentTimeMillis()}.mp4"
            }
            val folder = when (mediaType) {
                MediaType.IMAGE -> FOLDER_IMAGES
                MediaType.VIDEO -> FOLDER_VIDEOS
            }

            val requestBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("upload_preset", cloudinaryConfig.uploadPreset)
                .addFormDataPart("folder", folder)
                .addFormDataPart("file", fileName, filePartBody)
                .build()

            val request = Request.Builder()
                .url(uploadUrl)
                .post(requestBody)
                .build()

            val responseBodyText = okHttpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val apiMessage = parseCloudinaryError(rawBody)
                        ?: "Media upload failed (HTTP ${response.code})"
                    throw IOException(apiMessage)
                }
                rawBody
            }

            val json = JSONObject(responseBodyText)
            val secureUrl = json.optString("secure_url").trim()
            if (secureUrl.isEmpty()) {
                throw IOException("Cloudinary response missing secure URL")
            }
            val publicId = json.optString("public_id").trim()
            val remoteDurationMs = json.optDouble("duration", Double.NaN)
                .takeIf { !it.isNaN() && it > 0.0 }
                ?.let { (it * 1000.0).roundToLong() }
                ?: durationMs

            val thumbnailUrl = when (mediaType) {
                MediaType.IMAGE -> secureUrl
                MediaType.VIDEO -> CloudinaryUrlHelper.deriveVideoThumbnailUrl(secureUrl)
            }

            send(MediaUploadProgress.Uploading(1f))
            send(
                MediaUploadProgress.Completed(
                    UploadedMedia(
                        mediaType = mediaType,
                        secureUrl = secureUrl,
                        thumbnailUrl = thumbnailUrl,
                        publicId = publicId,
                        durationMs = if (mediaType == MediaType.VIDEO) remoteDurationMs else 0L,
                    ),
                ),
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            send(
                MediaUploadProgress.Failed(
                    message = throwable.localizedMessage ?: "Failed to upload media",
                    cause = throwable,
                ),
            )
        }
    }.flowOn(dispatchers.io)

    override suspend fun deleteRemoteMedia(post: Post): AppResult<Unit> {
        // Unsigned client uploads do not hold Cloudinary's API Secret; deleting the post
        // removes it from TimeHop feeds immediately, while signed remote destruction can be
        // wired here once a backend/Cloud Function endpoint is added.
        return AppResult.Success(Unit)
    }

    private fun resolveUriSizeBytes(uri: Uri): Long {
        val resolver = context.contentResolver
        resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
            if (afd.length >= 0L) return afd.length
        }
        resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (index >= 0 && cursor.moveToFirst()) {
                val reported = cursor.getLong(index)
                if (reported > 0L) return reported
            }
        }
        return resolver.openInputStream(uri)?.use { input ->
            var total = 0L
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                total += read
            }
            total
        } ?: -1L
    }

    private fun resolveVideoDurationMs(uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?: 0L
        } catch (_: Throwable) {
            0L
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun parseCloudinaryError(rawJson: String): String? = runCatching {
        if (rawJson.isBlank()) return null
        val root = JSONObject(rawJson)
        root.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
    }.getOrNull()

    private class ProgressByteArrayRequestBody(
        private val bytes: ByteArray,
        private val contentType: okhttp3.MediaType?,
        private val onProgress: (Float) -> Unit,
    ) : RequestBody() {
        override fun contentType(): okhttp3.MediaType? = contentType
        override fun contentLength(): Long = bytes.size.toLong()

        override fun writeTo(sink: BufferedSink) {
            val total = bytes.size.toLong().coerceAtLeast(1L)
            var offset = 0
            while (offset < bytes.size) {
                val chunk = minOf(UPLOAD_CHUNK_BYTES, bytes.size - offset)
                sink.write(bytes, offset, chunk)
                offset += chunk
                onProgress((offset.toFloat() / total.toFloat()).coerceIn(0f, 1f))
            }
        }
    }

    private class ProgressStreamRequestBody(
        private val contentLength: Long,
        private val contentType: okhttp3.MediaType?,
        private val openStream: () -> java.io.InputStream,
        private val onProgress: (Float) -> Unit,
    ) : RequestBody() {
        override fun contentType(): okhttp3.MediaType? = contentType
        override fun contentLength(): Long = contentLength

        override fun writeTo(sink: BufferedSink) {
            val buffer = ByteArray(UPLOAD_CHUNK_BYTES)
            val total = contentLength.coerceAtLeast(1L)
            var uploaded = 0L
            var lastReportedPct = -1
            openStream().use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    sink.write(buffer, 0, read)
                    uploaded += read
                    val pct = ((uploaded * 100L) / total).toInt().coerceIn(0, 100)
                    if (pct != lastReportedPct && (pct - lastReportedPct >= 2 || pct == 100)) {
                        lastReportedPct = pct
                        onProgress((uploaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
        }
    }

    private companion object {
        const val IMAGE_MAX_DIMENSION_PX = 1440
        const val IMAGE_JPEG_QUALITY = 85
        const val IMAGE_MAX_BYTES = 2_000_000
        const val UPLOAD_CHUNK_BYTES = 16 * 1024
        const val FOLDER_IMAGES = "timehop/images"
        const val FOLDER_VIDEOS = "timehop/videos"
    }
}
