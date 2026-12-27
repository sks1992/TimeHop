package sk.sksv.timepassapp.feature.safety.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import sk.sksv.timepassapp.feature.safety.data.repository.FirebaseSafetyRepository
import sk.sksv.timepassapp.feature.safety.domain.repository.SafetyRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SafetyDataModule {

    @Binds
    @Singleton
    abstract fun bindSafetyRepository(impl: FirebaseSafetyRepository): SafetyRepository
}
