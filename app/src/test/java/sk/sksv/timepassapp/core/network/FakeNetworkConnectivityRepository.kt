package sk.sksv.timepassapp.core.network

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import sk.sksv.timepassapp.core.network.domain.repository.NetworkConnectivityRepository

class FakeNetworkConnectivityRepository(
    initialOnline: Boolean = true,
) : NetworkConnectivityRepository {

    private val onlineFlow = MutableStateFlow(initialOnline)

    fun setOnline(online: Boolean) {
        onlineFlow.value = online
    }

    override fun observeIsOnline(): Flow<Boolean> = onlineFlow
}
