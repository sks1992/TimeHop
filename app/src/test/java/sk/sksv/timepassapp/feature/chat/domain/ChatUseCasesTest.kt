package sk.sksv.timepassapp.feature.chat.domain

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.ChatIdHelper
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.chat.FakeChatRepository
import sk.sksv.timepassapp.feature.chat.domain.usecase.GetOrCreateChatUseCase
import sk.sksv.timepassapp.feature.chat.domain.usecase.MarkChatReadUseCase
import sk.sksv.timepassapp.feature.chat.domain.usecase.ObserveChatUnreadCountUseCase
import sk.sksv.timepassapp.feature.chat.domain.usecase.SendChatMessageUseCase

class ChatUseCasesTest {

    @Test
    fun deterministicChatId_ordersParticipantsIdenticallyInBothDirections() {
        assertEquals("u1_u2", ChatIdHelper.forUsers("u2", "u1"))
        assertEquals("u1_u2", ChatIdHelper.forUsers("u1", "u2"))
    }

    @Test
    fun sendMessage_validatesTextLengthSelfChatAndPostSharing_andUpdatesUnreadCount() = runTest {
        val repo = FakeChatRepository(
            initialUsers = mapOf(
                "u1" to User(uid = "u1", email = "u1@x.com", username = "alex", displayName = "Alex"),
                "u2" to User(uid = "u2", email = "u2@x.com", username = "maya", displayName = "Maya"),
            ),
            initialPosts = mapOf(
                "p1" to Post(id = "p1", authorId = "u1", caption = "Sunset", photoUrl = "img"),
            ),
        )
        val getOrCreate = GetOrCreateChatUseCase(repo)
        val send = SendChatMessageUseCase(repo)
        val unreadForU2 = ObserveChatUnreadCountUseCase(repo)
        val markRead = MarkChatReadUseCase(repo)

        assertTrue(getOrCreate("u1", "u1") is AppResult.Error)
        val chat = (getOrCreate("u1", "u2") as AppResult.Success).data
        assertEquals("u1_u2", chat.id)

        assertTrue(send(chat.id, "u1", "u2", "   ") is AppResult.Error)
        assertTrue(send(chat.id, "u1", "u2", "a".repeat(SendChatMessageUseCase.MAX_MESSAGE_LENGTH + 1)) is AppResult.Error)

        val sharedResult = send.sendPostToUser(
            senderId = "u1",
            recipientId = "u2",
            postId = "p1",
            note = "Check this!",
        )
        assertTrue(sharedResult is AppResult.Success)
        assertEquals("p1", (sharedResult as AppResult.Success).data.sharedPost?.id)

        assertEquals(1, (unreadForU2("u2").first() as AppResult.Success).data)
        markRead(chat.id, "u2")
        assertEquals(0, (unreadForU2("u2").first() as AppResult.Success).data)
    }
}
