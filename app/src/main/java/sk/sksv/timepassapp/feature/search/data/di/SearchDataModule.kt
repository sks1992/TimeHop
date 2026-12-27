package sk.sksv.timepassapp.feature.search.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import sk.sksv.timepassapp.feature.search.data.repository.FirebaseSearchRepository
import sk.sksv.timepassapp.feature.search.domain.repository.SearchRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SearchDataModule {
    @Binds
    @Singleton
    abstract fun bindSearchRepository(
        impl: FirebaseSearchRepository,
    ): SearchRepository
}
