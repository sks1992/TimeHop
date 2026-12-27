package sk.sksv.timepassapp.feature.auth.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import sk.sksv.timepassapp.feature.auth.data.repository.FirebaseAuthRepository
import sk.sksv.timepassapp.feature.auth.domain.repository.AuthRepository
import javax.inject.Singleton

/** Binds the Firebase implementation of [AuthRepository] into the Hilt singleton graph. */
@Module
@InstallIn(SingletonComponent::class)
abstract class AuthDataModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: FirebaseAuthRepository): AuthRepository
}
