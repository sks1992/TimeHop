package sk.sksv.timepassapp.feature.chat.ui

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.chat.FakeChatRepository
import sk.sksv.timepassapp.feature.chat.domain.usecase.GetOrCreateChatUseCase
import sk.sksv.timepassapp.feature.chat.domain.usecase.MarkChatReadUseCase
import sk.sksv.timepassapp.feature.chat.domain.usecase.ObserveChatMessagesUseCase
import sk.sksv.timepassapp.feature.chat.domain.usecase.ObserveInboxChatsUseCase
import sk.sksv.timepassapp.feature.chat.domain.usecase.SearchChatRecipientsUseCase
import sk.sksv.timepassapp.feature.chat.domain.usecase.SendChatMessageUseCase
import sk.sksv.timepassapp.feature.profile.FakeProfileRepository
import sk.sksv.timepassapp.feature.profile.domain.usecase.GetUserProfileUseCase
import sk.sksv.timepassapp.feature.safety.FakeSafetyRepository
import sk.sksv.timepassapp.feature.safety.domain.usecase.ObserveBlockedUserIdsUseCase
import sk.sksv.timepassapp.testing.MainDispatcherRule

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelsTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun inboxThreadAndSendPostSheet_coordinateChatsMessagesAndMarkRead() = runTest {
        val u1 = User(uid = "u1", email = "u1@x.com", username = "alex", displayName = "Alex")
        val u2 = User(uid = "u2", email = "u2@x.com", username = "maya", displayName = "Maya")
        val p1 = Post(id = "p1", authorId = "u1", caption = "Morning sky", photoUrl = "img")

        val chatRepo = FakeChatRepository(
            initialUsers = mapOf("u1" to u1, "u2" to u2),
            initialPosts = mapOf("p1" to p1),
        )
        val profileRepo = FakeProfileRepository(u2).apply { putUser(u1) }
        val safetyRepo = FakeSafetyRepository()

        val inboxVm = InboxViewModel(
            observeInboxChatsUseCase = ObserveInboxChatsUseCase(chatRepo),
            searchChatRecipientsUseCase = SearchChatRecipientsUseCase(chatRepo),
            getOrCreateChatUseCase = GetOrCreateChatUseCase(chatRepo),
            observeBlockedUserIdsUseCase = ObserveBlockedUserIdsUseCase(safetyRepo),
        )
        inboxVm.onScreenEntered("u1")
        advanceUntilIdle()
        assertFalse(inboxVm.uiState.value.isLoading)
        assertTrue(inboxVm.uiState.value.threads.isEmpty())

        // Share post from SendPostModalSheet creates chat and adds message
        val sendSheetVm = SendPostSheetViewModel(
            searchChatRecipientsUseCase = SearchChatRecipientsUseCase(chatRepo),
            sendChatMessageUseCase = SendChatMessageUseCase(chatRepo),
            observeBlockedUserIdsUseCase = ObserveBlockedUserIdsUseCase(safetyRepo),
        )
        sendSheetVm.onOpened(viewerUid = "u1", postId = "p1")
        advanceUntilIdle()
        assertEquals(listOf("u2"), sendSheetVm.uiState.value.recipients.map { it.uid })

        sendSheetVm.onNoteChanged("Look!")
        sendSheetVm.onSendToUser("u2")
        advanceUntilIdle()
        assertTrue("u2" in sendSheetVm.uiState.value.sentToUids)
        assertEquals(1, inboxVm.uiState.value.threads.size)

        // u2 opens ChatThreadViewModel -> observes message, marks read, and replies
        val threadVm = ChatThreadViewModel(
            observeChatMessagesUseCase = ObserveChatMessagesUseCase(chatRepo),
            sendChatMessageUseCase = SendChatMessageUseCase(chatRepo),
            markChatReadUseCase = MarkChatReadUseCase(chatRepo),
            getUserProfileUseCase = GetUserProfileUseCase(profileRepo),
        )
        threadVm.onScreenEntered(chatId = "u1_u2", viewerUid = "u2", otherUid = "u1")
        advanceUntilIdle()

        assertEquals("u1", threadVm.uiState.value.otherUser?.uid)
        assertEquals(1, threadVm.uiState.value.messages.size)
        assertTrue(chatRepo.markReadCalls.contains("u1_u2" to "u2"))

        threadVm.onDraftChanged("Awesome photo!")
        threadVm.onSendClick()
        advanceUntilIdle()
        assertEquals("", threadVm.uiState.value.draftMessage)
        assertEquals(2, threadVm.uiState.value.messages.size)
        assertEquals("Awesome photo!", inboxVm.uiState.value.threads.first().lastMessage)

        // Blocking u2 removes u2 from Inbox threads and SendPost recipients live
        safetyRepo.setUserBlocked("u1", "u2", blocked = true)
        advanceUntilIdle()
        assertTrue(inboxVm.uiState.value.threads.isEmpty())
        assertTrue(sendSheetVm.uiState.value.recipients.isEmpty())
    }
}
