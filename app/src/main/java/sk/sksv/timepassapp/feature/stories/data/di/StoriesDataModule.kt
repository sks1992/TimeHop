package sk.sksv.timepassapp.feature.stories.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import sk.sksv.timepassapp.feature.stories.data.repository.FirebaseStoryRepository
import sk.sksv.timepassapp.feature.stories.domain.repository.StoryRepository
import javax.inject.Singleton

/** Binds [FirebaseStoryRepository] into the Hilt singleton graph. */
@Module
@InstallIn(SingletonComponent::class)
abstract class StoriesDataModule {

    @Binds
    @Singleton
    abstract fun bindStoryRepository(impl: FirebaseStoryRepository): StoryRepository
}
