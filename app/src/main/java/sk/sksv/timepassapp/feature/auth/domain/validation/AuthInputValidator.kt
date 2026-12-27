package sk.sksv.timepassapp.feature.auth.domain.validation

/** Pure Kotlin validation and normalization rules for authentication inputs. */
object AuthInputValidator {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val USERNAME_REGEX = Regex("^[a-z0-9._]{3,20}$")

    fun normalizeEmail(raw: String): String = raw.trim().lowercase()

    fun normalizeUsername(raw: String): String = raw.trim().lowercase()

    fun normalizeDisplayName(raw: String): String = raw.trim()

    fun validateEmail(email: String): String? {
        val normalized = normalizeEmail(email)
        return when {
            normalized.isEmpty() -> "Email is required"
            !EMAIL_REGEX.matches(normalized) -> "Enter a valid email address"
            else -> null
        }
    }

    fun validatePassword(password: String): String? {
        return when {
            password.isEmpty() -> "Password is required"
            password.length < 6 -> "Password must be at least 6 characters"
            else -> null
        }
    }

    fun validateDisplayName(displayName: String): String? {
        val normalized = normalizeDisplayName(displayName)
        return when {
            normalized.isEmpty() -> "Display name is required"
            normalized.length > 50 -> "Display name must be 50 characters or less"
            else -> null
        }
    }

    fun validateUsername(username: String): String? {
        val normalized = normalizeUsername(username)
        return when {
            normalized.isEmpty() -> "Username is required"
            !USERNAME_REGEX.matches(normalized) ->
                "Use 3–20 lowercase letters, numbers, dots, or underscores"
            normalized.startsWith('.') || normalized.endsWith('.') ->
                "Username cannot start or end with a dot"
            normalized.contains("..") ->
                "Username cannot contain consecutive dots"
            else -> null
        }
    }
}
