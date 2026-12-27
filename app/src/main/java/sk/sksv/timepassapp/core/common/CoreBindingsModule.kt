package sk.sksv.timepassapp.core.common

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import sk.sksv.timepassapp.core.network.data.ConnectivityManagerNetworkObserver
import sk.sksv.timepassapp.core.network.domain.repository.NetworkConnectivityRepository
import sk.sksv.timepassapp.core.settings.data.DataStoreThemePreferenceRepository
import sk.sksv.timepassapp.core.settings.domain.repository.ThemePreferenceRepository
import javax.inject.Singleton

/** Binds app-wide theme preference and network connectivity implementations. */
@Module
@InstallIn(SingletonComponent::class)
abstract class CoreBindingsModule {

    @Binds
    @Singleton
    abstract fun bindThemePreferenceRepository(
        impl: DataStoreThemePreferenceRepository,
    ): ThemePreferenceRepository

    @Binds
    @Singleton
    abstract fun bindNetworkConnectivityRepository(
        impl: ConnectivityManagerNetworkObserver,
    ): NetworkConnectivityRepository
}
