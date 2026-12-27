package sk.sksv.timepassapp.feature.post.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import sk.sksv.timepassapp.feature.post.data.repository.FirebaseBookmarkRepository
import sk.sksv.timepassapp.feature.post.data.repository.FirebaseCommentRepository
import sk.sksv.timepassapp.feature.post.data.repository.FirebaseLikeRepository
import sk.sksv.timepassapp.feature.post.domain.repository.BookmarkRepository
import sk.sksv.timepassapp.feature.post.domain.repository.CommentRepository
import sk.sksv.timepassapp.feature.post.domain.repository.LikeRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PostDataModule {
    @Binds
    @Singleton
    abstract fun bindLikeRepository(
        impl: FirebaseLikeRepository,
    ): LikeRepository

    @Binds
    @Singleton
    abstract fun bindCommentRepository(
        impl: FirebaseCommentRepository,
    ): CommentRepository

    @Binds
    @Singleton
    abstract fun bindBookmarkRepository(
        impl: FirebaseBookmarkRepository,
    ): BookmarkRepository
}
