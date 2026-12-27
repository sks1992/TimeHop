package sk.sksv.timepassapp.feature.create.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import sk.sksv.timepassapp.feature.create.domain.model.VideoTrimProgress
import sk.sksv.timepassapp.feature.create.domain.repository.VideoTrimmerRepository
import sk.sksv.timepassapp.feature.create.domain.validation.PostValidator
import javax.inject.Inject

/** Validates `1s..60s` clip bounds and delegates local trimming to [VideoTrimmerRepository]. */
class TrimVideoClipUseCase @Inject constructor(
    private val videoTrimmerRepository: VideoTrimmerRepository,
) {
    operator fun invoke(
        localUri: String,
        startMs: Long,
        endMs: Long,
        sourceDurationMs: Long,
    ): Flow<VideoTrimProgress> = flow {
        val normalizedUri = localUri.trim()
        if (normalizedUri.isEmpty()) {
            emit(VideoTrimProgress.Failed("Select a video to trim first"))
            return@flow
        }
        val rangeError = PostValidator.validateTrimRange(
            startMs = startMs,
            endMs = endMs,
            sourceDurationMs = sourceDurationMs,
        )
        if (rangeError != null) {
            emit(VideoTrimProgress.Failed(rangeError))
            return@flow
        }
        emitAll(videoTrimmerRepository.trimVideo(normalizedUri, startMs, endMs))
    }
}
