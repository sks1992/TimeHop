package sk.sksv.timepassapp.feature.create.domain.repository

import kotlinx.coroutines.flow.Flow
import sk.sksv.timepassapp.feature.create.domain.model.VideoTrimProgress

/** Domain abstraction over AndroidX Media3 Transformer for local MP4 clipping. */
interface VideoTrimmerRepository {
    fun trimVideo(
        localUri: String,
        startMs: Long,
        endMs: Long,
    ): Flow<VideoTrimProgress>
}
