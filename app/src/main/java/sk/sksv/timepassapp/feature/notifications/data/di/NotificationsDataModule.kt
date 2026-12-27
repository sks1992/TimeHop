package sk.sksv.timepassapp.feature.notifications.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import sk.sksv.timepassapp.feature.notifications.data.repository.FirebaseNotificationRepository
import sk.sksv.timepassapp.feature.notifications.data.repository.FirebasePushRepository
import sk.sksv.timepassapp.feature.notifications.domain.repository.NotificationRepository
import sk.sksv.timepassapp.feature.notifications.domain.repository.PushRepository
import javax.inject.Singleton

/** Binds Notification and Push repositories into the Hilt singleton graph. */
@Module
@InstallIn(SingletonComponent::class)
abstract class NotificationsDataModule {

    @Binds
    @Singleton
    abstract fun bindNotificationRepository(
        impl: FirebaseNotificationRepository,
    ): NotificationRepository

    @Binds
    @Singleton
    abstract fun bindPushRepository(
        impl: FirebasePushRepository,
    ): PushRepository
}
