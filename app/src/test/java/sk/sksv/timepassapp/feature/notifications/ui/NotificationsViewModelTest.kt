package sk.sksv.timepassapp.feature.notifications.ui

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import sk.sksv.timepassapp.core.model.ActivityNotification
import sk.sksv.timepassapp.core.model.ActivityType
import sk.sksv.timepassapp.feature.notifications.FakeNotificationRepository
import sk.sksv.timepassapp.feature.notifications.domain.usecase.MarkNotificationsReadUseCase
import sk.sksv.timepassapp.feature.notifications.domain.usecase.ObserveNotificationsUseCase
import sk.sksv.timepassapp.testing.MainDispatcherRule

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun loadNotifications_marksUnreadAsRead_andRecoversOnRetry() = runTest {
        val repo = FakeNotificationRepository().apply {
            loadError = "Network error"
            seedNotifications(
                ActivityNotification(
                    id = "n1",
                    recipientId = "u1",
                    actorId = "u2",
                    type = ActivityType.LIKE,
                    postId = "p1",
                    isRead = false,
                    createdAtMillis = 100L,
                    actorUsername = "maya",
                ),
            )
        }
        val viewModel = NotificationsViewModel(
            observeNotificationsUseCase = ObserveNotificationsUseCase(repo),
            markNotificationsReadUseCase = MarkNotificationsReadUseCase(repo),
        )

        viewModel.loadNotifications("u1")
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals("Network error", viewModel.uiState.value.errorMessage)
        assertEquals(0, repo.markReadCalls)

        repo.loadError = null
        viewModel.retry()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals(1, viewModel.uiState.value.notifications.size)
        assertEquals(1, repo.markReadCalls)
        assertTrue(viewModel.uiState.value.notifications.single().isRead)
    }
}
