package sk.sksv.timepassapp.feature.create.data.remote

import sk.sksv.timepassapp.core.model.MediaType

/** Configuration holder for Cloudinary unsigned uploads. */
data class CloudinaryConfig(
    val cloudName: String,
    val uploadPreset: String,
) {
    val isConfigured: Boolean
        get() = cloudName.isNotBlank() && uploadPreset.isNotBlank()
}

/** Pure helpers for building Cloudinary upload URLs and video frame thumbnail URLs. */
object CloudinaryUrlHelper {

    fun buildUploadUrl(cloudName: String, mediaType: MediaType): String {
        val resourceSegment = when (mediaType) {
            MediaType.IMAGE -> "image"
            MediaType.VIDEO -> "video"
        }
        return "https://api.cloudinary.com/v1_1/${cloudName.trim()}/$resourceSegment/upload"
    }

    /**
     * Converts a Cloudinary `video/upload` asset URL into a JPEG thumbnail URL of its first frame
     * (e.g., `.../video/upload/v1/id.mp4` -> `.../video/upload/so_0,f_jpg,q_auto/v1/id.jpg`).
     */
    fun deriveVideoThumbnailUrl(videoUrl: String): String {
        val trimmed = videoUrl.trim()
        if (trimmed.isEmpty()) return ""

        val transformed = if (trimmed.contains("/video/upload/")) {
            trimmed.replaceFirst(
                "/video/upload/",
                "/video/upload/so_0,f_jpg,q_auto/",
            )
        } else {
            trimmed
        }

        val querySplit = transformed.split("?", limit = 2)
        val path = querySplit[0]
        val querySuffix = if (querySplit.size > 1) "?${querySplit[1]}" else ""

        val lastSlash = path.lastIndexOf('/')
        val lastDot = path.lastIndexOf('.')
        val jpgPath = if (lastDot > lastSlash) {
            "${path.substring(0, lastDot)}.jpg"
        } else {
            "$path.jpg"
        }
        return jpgPath + querySuffix
    }
}
