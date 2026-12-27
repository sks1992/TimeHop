package sk.sksv.timepassapp.core.network.domain.usecase

import kotlinx.coroutines.flow.Flow
import sk.sksv.timepassapp.core.network.domain.repository.NetworkConnectivityRepository
import javax.inject.Inject

/** Streams whether the device currently has an active internet-capable network connection. */
class ObserveNetworkConnectivityUseCase @Inject constructor(
    private val networkConnectivityRepository: NetworkConnectivityRepository,
) {
    operator fun invoke(): Flow<Boolean> =
        networkConnectivityRepository.observeIsOnline()
}
