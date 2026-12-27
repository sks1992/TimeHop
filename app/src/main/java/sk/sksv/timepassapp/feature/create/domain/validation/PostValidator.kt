package sk.sksv.timepassapp.feature.create.domain.validation

import sk.sksv.timepassapp.core.model.MediaType

/** Pure Kotlin validation and normalization rules for post creation and media uploads. */
object PostValidator {
    const val MAX_CAPTION_LENGTH = 500
    const val MAX_CAROUSEL_PHOTOS = 5
    const val MAX_HASHTAGS = 20
    const val MAX_VIDEO_DURATION_MS = 60_000L
    const val MIN_TRIM_DURATION_MS = 1_000L
    const val MAX_VIDEO_SIZE_BYTES = 50L * 1024L * 1024L
    const val MAX_IMAGE_SIZE_BYTES = 10L * 1024L * 1024L

    private val HASHTAG_REGEX = Regex("#([A-Za-z0-9_]{1,40})")

    fun normalizeCaption(raw: String): String = raw.trim()

    fun validateCaption(caption: String): String? {
        val normalized = normalizeCaption(caption)
        return if (normalized.length > MAX_CAPTION_LENGTH) {
            "Caption must be $MAX_CAPTION_LENGTH characters or less"
        } else {
            null
        }
    }

    fun validateMediaMetadata(
        mediaType: MediaType,
        sizeBytes: Long,
        durationMs: Long = 0L,
    ): String? {
        if (sizeBytes <= 0L) {
            return "Unable to read selected media file"
        }
        return when (mediaType) {
            MediaType.IMAGE -> {
                if (sizeBytes > MAX_IMAGE_SIZE_BYTES) {
                    "Image must be 10 MB or smaller"
                } else {
                    null
                }
            }
            MediaType.VIDEO -> {
                when {
                    durationMs <= 0L -> "Unable to read video duration"
                    durationMs > MAX_VIDEO_DURATION_MS -> "Videos must be 60 seconds or shorter"
                    sizeBytes > MAX_VIDEO_SIZE_BYTES -> "Video must be 50 MB or smaller"
                    else -> null
                }
            }
        }
    }

    fun validateTrimRange(
        startMs: Long,
        endMs: Long,
        sourceDurationMs: Long,
    ): String? {
        if (sourceDurationMs <= 0L) {
            return "Unable to read video duration"
        }
        if (startMs < 0L || endMs > sourceDurationMs || endMs <= startMs) {
            return "Select a valid trim start and end time"
        }
        val clippedDurationMs = endMs - startMs
        return when {
            clippedDurationMs < MIN_TRIM_DURATION_MS -> "Clip must be at least 1 second long"
            clippedDurationMs > MAX_VIDEO_DURATION_MS -> "Trimmed clip must be 60 seconds or shorter"
            else -> null
        }
    }

    fun formatDuration(durationMs: Long): String {
        val totalSeconds = (durationMs.coerceAtLeast(0L) / 1000L).toInt()
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return "%d:%02d".format(minutes, seconds)
    }

    fun calculatePlaybackProgress(currentPositionMs: Long, totalDurationMs: Long): Float {
        if (totalDurationMs <= 0L) return 0f
        return (currentPositionMs.coerceAtLeast(0L).toFloat() / totalDurationMs.toFloat())
            .coerceIn(0f, 1f)
    }

    fun formatPlaybackTimestamp(currentPositionMs: Long, totalDurationMs: Long): String {
        val currentText = formatDuration(currentPositionMs)
        return if (totalDurationMs > 0L) {
            "$currentText / ${formatDuration(totalDurationMs)}"
        } else {
            currentText
        }
    }

    fun calculateSeekPositionFromFraction(fraction: Float, totalDurationMs: Long): Long {
        if (totalDurationMs <= 0L) return 0L
        return (fraction.coerceIn(0f, 1f) * totalDurationMs.toFloat()).toLong()
            .coerceIn(0L, totalDurationMs)
    }

    fun calculateClampedSeekMs(
        currentPositionMs: Long,
        deltaMs: Long,
        totalDurationMs: Long,
    ): Long {
        val target = (currentPositionMs.coerceAtLeast(0L) + deltaMs).coerceAtLeast(0L)
        return if (totalDurationMs > 0L) {
            target.coerceAtMost(totalDurationMs)
        } else {
            target
        }
    }

    fun extractHashtags(caption: String): List<String> = HASHTAG_REGEX
        .findAll(caption)
        .map { match -> match.groupValues[1].lowercase() }
        .distinct()
        .take(MAX_HASHTAGS)
        .toList()

    fun normalizeHashtag(raw: String): String = raw
        .trim()
        .removePrefix("#")
        .trim()
        .lowercase()
        .takeWhile { it.isLetterOrDigit() || it == '_' }
}
