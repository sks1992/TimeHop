package sk.sksv.timepassapp.feature.profile.domain.validation

/** Pure Kotlin validation and normalization rules for profile editing. */
object ProfileValidator {
    const val MAX_DISPLAY_NAME_LENGTH = 50
    const val MAX_BIO_LENGTH = 160

    fun normalizeDisplayName(raw: String): String = raw.trim()

    fun normalizeBio(raw: String): String = raw.trim()

    fun validateDisplayName(displayName: String): String? {
        val normalized = normalizeDisplayName(displayName)
        return when {
            normalized.isEmpty() -> "Display name is required"
            normalized.length > MAX_DISPLAY_NAME_LENGTH ->
                "Display name must be $MAX_DISPLAY_NAME_LENGTH characters or less"
            else -> null
        }
    }

    fun validateBio(bio: String): String? {
        val normalized = normalizeBio(bio)
        return if (normalized.length > MAX_BIO_LENGTH) {
            "Bio must be $MAX_BIO_LENGTH characters or less"
        } else {
            null
        }
    }
}
