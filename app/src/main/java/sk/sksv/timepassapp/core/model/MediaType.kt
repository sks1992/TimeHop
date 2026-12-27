package sk.sksv.timepassapp.core.model

/** Supported media types for a TimeHop post. */
enum class MediaType {
    IMAGE,
    VIDEO,
    ;

    companion object {
        fun fromFirestoreValue(raw: String?): MediaType = when (raw?.trim()?.uppercase()) {
            "VIDEO" -> VIDEO
            else -> IMAGE
        }
    }
}
