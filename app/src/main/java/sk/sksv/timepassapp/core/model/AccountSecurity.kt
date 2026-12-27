package sk.sksv.timepassapp.core.model

/** Security & verification status for the currently signed-in account. */
data class AccountSecurityStatus(
    val email: String = "",
    val isEmailVerified: Boolean = false,
    val hasPasswordProvider: Boolean = false,
    val providerIds: List<String> = emptyList(),
)
