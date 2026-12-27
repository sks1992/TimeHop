package sk.sksv.timepassapp.feature.profile.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import sk.sksv.timepassapp.feature.profile.data.repository.FirebaseFollowRepository
import sk.sksv.timepassapp.feature.profile.data.repository.FirebaseProfileRepository
import sk.sksv.timepassapp.feature.profile.domain.repository.FollowRepository
import sk.sksv.timepassapp.feature.profile.domain.repository.ProfileRepository
import javax.inject.Singleton

/** Binds Profile and Follow repository implementations into the Hilt singleton graph. */
@Module
@InstallIn(SingletonComponent::class)
abstract class ProfileDataModule {

    @Binds
    @Singleton
    abstract fun bindProfileRepository(impl: FirebaseProfileRepository): ProfileRepository

    @Binds
    @Singleton
    abstract fun bindFollowRepository(impl: FirebaseFollowRepository): FollowRepository
}
