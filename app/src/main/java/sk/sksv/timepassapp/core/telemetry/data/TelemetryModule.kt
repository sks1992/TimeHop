package sk.sksv.timepassapp.core.telemetry.data

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import sk.sksv.timepassapp.core.telemetry.domain.TelemetryTracker
import javax.inject.Singleton

/** Binds [FirebaseTelemetryTracker] into the Hilt singleton graph. */
@Module
@InstallIn(SingletonComponent::class)
abstract class TelemetryModule {

    @Binds
    @Singleton
    abstract fun bindTelemetryTracker(
        impl: FirebaseTelemetryTracker,
    ): TelemetryTracker
}
