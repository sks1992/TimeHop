package sk.sksv.timepassapp.feature.create.data.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import sk.sksv.timepassapp.BuildConfig
import sk.sksv.timepassapp.feature.create.data.queue.DataStoreUploadQueueRepository
import sk.sksv.timepassapp.feature.create.data.remote.CloudinaryConfig
import sk.sksv.timepassapp.feature.create.data.repository.CloudinaryMediaStorageRepository
import sk.sksv.timepassapp.feature.create.data.repository.FirebasePostRepository
import sk.sksv.timepassapp.feature.create.data.repository.Media3VideoTrimmerRepository
import sk.sksv.timepassapp.feature.create.domain.repository.MediaStorageRepository
import sk.sksv.timepassapp.feature.create.domain.repository.PostRepository
import sk.sksv.timepassapp.feature.create.domain.repository.UploadQueueRepository
import sk.sksv.timepassapp.feature.create.domain.repository.VideoTrimmerRepository
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

/** Binds [FirebasePostRepository] and [CloudinaryMediaStorageRepository] into the Hilt singleton graph. */
@Module
@InstallIn(SingletonComponent::class)
abstract class CreateDataModule {

    @Binds
    @Singleton
    abstract fun bindPostRepository(impl: FirebasePostRepository): PostRepository

    @Binds
    @Singleton
    abstract fun bindMediaStorageRepository(impl: CloudinaryMediaStorageRepository): MediaStorageRepository

    @Binds
    @Singleton
    abstract fun bindVideoTrimmerRepository(impl: Media3VideoTrimmerRepository): VideoTrimmerRepository

    @Binds
    @Singleton
    abstract fun bindUploadQueueRepository(impl: DataStoreUploadQueueRepository): UploadQueueRepository

    companion object {
        @Provides
        @Singleton
        fun provideCloudinaryConfig(): CloudinaryConfig = CloudinaryConfig(
            cloudName = BuildConfig.CLOUDINARY_CLOUD_NAME,
            uploadPreset = BuildConfig.CLOUDINARY_UPLOAD_PRESET,
        )

        @Provides
        @Singleton
        fun provideMediaUploadOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }
}
