package sk.sksv.timepassapp.feature.create.data.repository

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import sk.sksv.timepassapp.feature.create.domain.model.VideoTrimProgress
import sk.sksv.timepassapp.feature.create.domain.model.VideoTrimResult
import sk.sksv.timepassapp.feature.create.domain.repository.VideoTrimmerRepository
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * AndroidX Media3 [Transformer] implementation of [VideoTrimmerRepository] that clips local
 * gallery videos into app cache MP4 files prior to upload.
 */
@Singleton
@OptIn(UnstableApi::class)
class Media3VideoTrimmerRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : VideoTrimmerRepository {

    override fun trimVideo(
        localUri: String,
        startMs: Long,
        endMs: Long,
    ): Flow<VideoTrimProgress> = callbackFlow {
        val mainHandler = Handler(Looper.getMainLooper())
        val outputDir = File(context.cacheDir, TRIM_CACHE_DIR).apply { mkdirs() }
        val outputFile = File(outputDir, "trimmed_${System.currentTimeMillis()}.mp4")
        if (outputFile.exists()) {
            outputFile.delete()
        }

        var transformer: Transformer? = null
        var isFinished = false

        trySend(VideoTrimProgress.Trimming(0f))

        mainHandler.post {
            try {
                val clipping = MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(startMs.coerceAtLeast(0L))
                    .setEndPositionMs(endMs.coerceAtLeast(startMs + 1_000L))
                    .build()
                val mediaItem = MediaItem.Builder()
                    .setUri(Uri.parse(localUri))
                    .setClippingConfiguration(clipping)
                    .build()
                val editedItem = EditedMediaItem.Builder(mediaItem).build()

                val listener = object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        isFinished = true
                        val resolvedDuration = readOutputDurationMs(outputFile, fallbackMs = endMs - startMs)
                        val sizeBytes = outputFile.length().coerceAtLeast(1L)
                        trySend(
                            VideoTrimProgress.Completed(
                                VideoTrimResult(
                                    outputUri = Uri.fromFile(outputFile).toString(),
                                    durationMs = resolvedDuration,
                                    sizeBytes = sizeBytes,
                                ),
                            ),
                        )
                        close()
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException,
                    ) {
                        isFinished = true
                        outputFile.delete()
                        trySend(
                            VideoTrimProgress.Failed(
                                message = exportException.localizedMessage ?: "Unable to trim video clip",
                                cause = exportException,
                            ),
                        )
                        close()
                    }
                }

                val built = Transformer.Builder(context.applicationContext)
                    .addListener(listener)
                    .build()
                transformer = built
                built.start(editedItem, outputFile.absolutePath)
            } catch (throwable: Throwable) {
                isFinished = true
                outputFile.delete()
                trySend(
                    VideoTrimProgress.Failed(
                        message = throwable.localizedMessage ?: "Unable to start video trimmer",
                        cause = throwable,
                    ),
                )
                close()
            }
        }

        val progressJob = launch {
            val holder = ProgressHolder()
            while (!isFinished) {
                delay(PROGRESS_POLL_MS)
                mainHandler.post {
                    val active = transformer
                    if (!isFinished && active != null) {
                        val state = active.getProgress(holder)
                        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                            val fraction = (holder.progress.toFloat() / 100f).coerceIn(0f, 0.99f)
                            trySend(VideoTrimProgress.Trimming(fraction))
                        }
                    }
                }
            }
        }

        awaitClose {
            progressJob.cancel()
            mainHandler.post {
                if (!isFinished) {
                    try {
                        transformer?.cancel()
                    } catch (_: Throwable) {
                    }
                    outputFile.delete()
                }
            }
        }
    }

    private fun readOutputDurationMs(file: File, fallbackMs: Long): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val raw = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            raw?.toLongOrNull()?.takeIf { it > 0L } ?: fallbackMs
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Throwable) {
            fallbackMs
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }
    }

    private companion object {
        const val TRIM_CACHE_DIR = "trimmed_videos"
        const val PROGRESS_POLL_MS = 150L
    }
}
