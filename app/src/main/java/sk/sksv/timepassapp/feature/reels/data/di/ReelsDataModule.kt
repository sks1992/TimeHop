package sk.sksv.timepassapp.feature.reels.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import sk.sksv.timepassapp.feature.reels.data.repository.FirebaseReelsRepository
import sk.sksv.timepassapp.feature.reels.domain.repository.ReelsRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ReelsDataModule {

    @Binds
    @Singleton
    abstract fun bindReelsRepository(impl: FirebaseReelsRepository): ReelsRepository
}
