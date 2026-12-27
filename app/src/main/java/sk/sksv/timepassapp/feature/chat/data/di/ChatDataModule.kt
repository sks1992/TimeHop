package sk.sksv.timepassapp.feature.chat.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import sk.sksv.timepassapp.feature.chat.data.repository.FirebaseChatRepository
import sk.sksv.timepassapp.feature.chat.domain.repository.ChatRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ChatDataModule {

    @Binds
    @Singleton
    abstract fun bindChatRepository(impl: FirebaseChatRepository): ChatRepository
}
