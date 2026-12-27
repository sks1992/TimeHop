package sk.sksv.timepassapp.feature.auth.domain.usecase

import kotlinx.coroutines.flow.Flow
import sk.sksv.timepassapp.core.model.AuthSessionState
import sk.sksv.timepassapp.feature.auth.domain.repository.AuthRepository
import javax.inject.Inject

/** Streams the current authentication session state across the app lifecycle. */
class ObserveAuthStateUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) {
    operator fun invoke(): Flow<AuthSessionState> = authRepository.observeAuthSession()
}
