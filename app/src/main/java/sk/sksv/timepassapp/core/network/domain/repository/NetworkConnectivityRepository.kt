package sk.sksv.timepassapp.core.network.domain.repository

import kotlinx.coroutines.flow.Flow

/** Contract for observing live device network reachability. */
interface NetworkConnectivityRepository {
    fun observeIsOnline(): Flow<Boolean>
}
