package sk.sksv.timepassapp.feature.auth.domain.usecase

import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.AccountSecurityStatus
import sk.sksv.timepassapp.feature.auth.domain.repository.AuthRepository
import javax.inject.Inject

/** Reads email verification and sign-in provider metadata for the current user. */
class GetAccountSecurityStatusUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(refreshFromServer: Boolean = false): AppResult<AccountSecurityStatus> =
        authRepository.getAccountSecurityStatus(refreshFromServer)
}
