package sk.sksv.timepassapp.feature.notifications.domain

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.ActivityType
import sk.sksv.timepassapp.feature.notifications.FakeNotificationRepository
import sk.sksv.timepassapp.feature.notifications.domain.usecase.CreateActivityNotificationUseCase
import sk.sksv.timepassapp.feature.notifications.domain.usecase.MarkNotificationsReadUseCase
import sk.sksv.timepassapp.feature.notifications.domain.usecase.ObserveNotificationsUseCase
import sk.sksv.timepassapp.feature.notifications.domain.usecase.ObserveUnreadNotificationsCountUseCase

class NotificationUseCasesTest {

    @Test
    fun createNotification_skipsSelfAndBlank_andRecordsAlertsAndMarksRead() = runTest {
        val repo = FakeNotificationRepository()
        val create = CreateActivityNotificationUseCase(repo)
        val observeAll = ObserveNotificationsUseCase(repo)
        val observeUnread = ObserveUnreadNotificationsCountUseCase(repo)
        val markRead = MarkNotificationsReadUseCase(repo)

        // Self-notification skipped
        assertTrue(create("u1", "u1", ActivityType.LIKE, postId = "p1") is AppResult.Success)
        assertTrue(repo.snapshotFor("u1").isEmpty())

        // Missing postId for LIKE rejected
        assertTrue(create("u1", "u2", ActivityType.LIKE, postId = "") is AppResult.Error)

        // Valid LIKE, COMMENT, and FOLLOW alerts
        assertTrue(create("u1", "u2", ActivityType.LIKE, postId = "p1") is AppResult.Success)
        assertTrue(
            create(
                recipientId = "u1",
                actorId = "u3",
                type = ActivityType.COMMENT,
                postId = "p1",
                commentText = "  " + "x".repeat(120) + "  ",
            ) is AppResult.Success,
        )
        assertTrue(create("u1", "u4", ActivityType.FOLLOW) is AppResult.Success)

        assertEquals(AppResult.Success(3), observeUnread("u1").first())

        val list = (observeAll("u1").first() as AppResult.Success).data
        assertEquals(3, list.size)
        val commentNotification = list.first { it.type == ActivityType.COMMENT }
        assertTrue(commentNotification.commentText.endsWith("..."))
        assertEquals(
            CreateActivityNotificationUseCase.MAX_COMMENT_SNIPPET_LENGTH + 3,
            commentNotification.commentText.length,
        )

        assertTrue(markRead("u1") is AppResult.Success)
        assertEquals(AppResult.Success(0), observeUnread("u1").first())
    }
}
