package sk.sksv.timepassapp.feature.auth.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.auth.domain.usecase.CheckUsernameAvailabilityUseCase
import sk.sksv.timepassapp.feature.auth.domain.validation.AuthInputValidator

/** Shared UI state slice for a username input with live debounced availability checking. */
data class UsernameCheckState(
    val username: String = "",
    val usernameError: String? = null,
    val usernameHint: String? = null,
    val isUsernameAvailable: Boolean = false,
    val isCheckingUsername: Boolean = false,
)

/** Debounces username format validation and server availability checks across auth ViewModels. */
class UsernameAvailabilityChecker(
    private val scope: CoroutineScope,
    private val checkUsernameAvailabilityUseCase: CheckUsernameAvailabilityUseCase,
    private val onStateChanged: (UsernameCheckState) -> Unit,
) {
    private var checkJob: Job? = null
    private var latestRawUsername: String = ""

    fun onUsernameChanged(rawUsername: String) {
        latestRawUsername = rawUsername
        val normalized = AuthInputValidator.normalizeUsername(rawUsername)
        checkJob?.cancel()

        if (normalized.isEmpty()) {
            onStateChanged(UsernameCheckState(username = rawUsername))
            return
        }

        val validationError = AuthInputValidator.validateUsername(normalized)
        if (validationError != null) {
            onStateChanged(
                UsernameCheckState(
                    username = rawUsername,
                    usernameError = validationError,
                ),
            )
            return
        }

        onStateChanged(
            UsernameCheckState(
                username = rawUsername,
                usernameHint = "Checking @$normalized…",
                isCheckingUsername = true,
            ),
        )

        checkJob = scope.launch {
            delay(DEBOUNCE_MS)
            when (val result = checkUsernameAvailabilityUseCase(normalized)) {
                is AppResult.Success -> {
                    if (AuthInputValidator.normalizeUsername(latestRawUsername) != normalized) return@launch
                    if (result.data) {
                        onStateChanged(
                            UsernameCheckState(
                                username = latestRawUsername,
                                usernameHint = "@$normalized is available",
                                isUsernameAvailable = true,
                            ),
                        )
                    } else {
                        onStateChanged(
                            UsernameCheckState(
                                username = latestRawUsername,
                                usernameError = "Username @$normalized is already taken",
                            ),
                        )
                    }
                }
                is AppResult.Error -> {
                    if (AuthInputValidator.normalizeUsername(latestRawUsername) != normalized) return@launch
                    onStateChanged(
                        UsernameCheckState(username = latestRawUsername),
                    )
                }
            }
        }
    }

    fun cancelPendingCheck() {
        checkJob?.cancel()
    }

    private companion object {
        const val DEBOUNCE_MS = 350L
    }
}
