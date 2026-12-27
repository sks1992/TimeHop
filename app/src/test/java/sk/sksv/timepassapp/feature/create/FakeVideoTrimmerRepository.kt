package sk.sksv.timepassapp.feature.create

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import sk.sksv.timepassapp.feature.create.domain.model.VideoTrimProgress
import sk.sksv.timepassapp.feature.create.domain.model.VideoTrimResult
import sk.sksv.timepassapp.feature.create.domain.repository.VideoTrimmerRepository

class FakeVideoTrimmerRepository : VideoTrimmerRepository {

    var trimError: String? = null
    var lastRequestedRange: Pair<Long, Long>? = null

    override fun trimVideo(
        localUri: String,
        startMs: Long,
        endMs: Long,
    ): Flow<VideoTrimProgress> = flow {
        lastRequestedRange = startMs to endMs
        emit(VideoTrimProgress.Trimming(0.4f))
        trimError?.let { error ->
            emit(VideoTrimProgress.Failed(error))
            return@flow
        }
        val durationMs = (endMs - startMs).coerceAtLeast(1_000L)
        emit(
            VideoTrimProgress.Completed(
                VideoTrimResult(
                    outputUri = "file:///cache/trimmed_${startMs}_$endMs.mp4",
                    durationMs = durationMs,
                    sizeBytes = 2_000_000L,
                ),
            ),
        )
    }
}
