package sk.sksv.timepassapp.feature.home.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import sk.sksv.timepassapp.feature.home.data.repository.FirebaseHomeFeedRepository
import sk.sksv.timepassapp.feature.home.domain.repository.HomeFeedRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class HomeDataModule {
    @Binds
    @Singleton
    abstract fun bindHomeFeedRepository(
        impl: FirebaseHomeFeedRepository,
    ): HomeFeedRepository
}
