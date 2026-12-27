package sk.sksv.timepassapp.feature.stories.ui

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import sk.sksv.timepassapp.core.model.Story
import sk.sksv.timepassapp.core.model.StoryViewer
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.stories.FakeStoryRepository
import sk.sksv.timepassapp.feature.stories.domain.usecase.DeleteStoryUseCase
import sk.sksv.timepassapp.feature.stories.domain.usecase.GetActiveStoriesUseCase
import sk.sksv.timepassapp.feature.stories.domain.usecase.GetStoryViewersUseCase
import sk.sksv.timepassapp.feature.stories.domain.usecase.MarkStoryViewedUseCase
import sk.sksv.timepassapp.testing.MainDispatcherRule

@OptIn(ExperimentalCoroutinesApi::class)
class StoryViewerViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun buildViewModel(repo: FakeStoryRepository): StoryViewerViewModel {
        return StoryViewerViewModel(
            getActiveStoriesUseCase = GetActiveStoriesUseCase(repo),
            markStoryViewedUseCase = MarkStoryViewedUseCase(repo),
            getStoryViewersUseCase = GetStoryViewersUseCase(repo),
            deleteStoryUseCase = DeleteStoryUseCase(repo),
        )
    }

    @Test
    fun openingAuthorStory_marksUnviewedAndNavigatesAcrossSegmentsAndGroups() = runTest {
        val future = System.currentTimeMillis() + 60_000L
        val repo = FakeStoryRepository(
            mapOf(
                "me" to User(uid = "me", email = "me@x.com", username = "me", displayName = "Me"),
                "u2" to User(uid = "u2", email = "u2@x.com", username = "alex", displayName = "Alex"),
                "u3" to User(uid = "u3", email = "u3@x.com", username = "sam", displayName = "Sam"),
            ),
        ).apply {
            seedFollowing("me", setOf("u2", "u3"))
            seedStories(
                listOf(
                    Story(id = "u2-1", authorId = "u2", mediaUrl = "img1", createdAtMillis = 100L, expiresAtMillis = future),
                    Story(id = "u2-2", authorId = "u2", mediaUrl = "img2", createdAtMillis = 400L, expiresAtMillis = future),
                    Story(id = "u3-1", authorId = "u3", mediaUrl = "img3", createdAtMillis = 300L, expiresAtMillis = future),
                ),
            )
            seedViewers("u2-1", listOf(StoryViewer(uid = "me", username = "me")))
        }

        val viewModel = buildViewModel(repo)
        viewModel.onScreenEntered(viewerUid = "me", initialAuthorId = "u2")
        advanceUntilIdle()

        // First unviewed segment in u2 is u2-2
        assertEquals("u2-2", viewModel.uiState.value.currentStory?.id)
        assertTrue(repo.markedViewCalls.contains("u2-2" to "me"))

        // Back moves to u2-1; Next moves back to u2-2 then crosses into u3-1
        viewModel.onPreviousStory()
        assertEquals("u2-1", viewModel.uiState.value.currentStory?.id)

        viewModel.onNextStory()
        assertEquals("u2-2", viewModel.uiState.value.currentStory?.id)

        viewModel.onNextStory()
        advanceUntilIdle()
        assertEquals("u3-1", viewModel.uiState.value.currentStory?.id)
        assertTrue(repo.markedViewCalls.contains("u3-1" to "me"))

        // Next past last group closes viewer
        viewModel.onNextStory()
        assertTrue(viewModel.uiState.value.isClosed)
    }

    @Test
    fun ownStory_loadsSeenByViewersAndDeletesStoryGracefully() = runTest {
        val future = System.currentTimeMillis() + 60_000L
        val repo = FakeStoryRepository(
            mapOf(
                "me" to User(uid = "me", email = "me@x.com", username = "me", displayName = "Me"),
                "u2" to User(uid = "u2", email = "u2@x.com", username = "alex", displayName = "Alex"),
            ),
        ).apply {
            seedStories(
                listOf(
                    Story(id = "me-1", authorId = "me", mediaUrl = "img1", createdAtMillis = 100L, expiresAtMillis = future),
                ),
            )
            seedViewers("me-1", listOf(StoryViewer(uid = "u2", username = "alex", displayName = "Alex", viewedAtMillis = 500L)))
        }

        val viewModel = buildViewModel(repo)
        viewModel.onScreenEntered(viewerUid = "me", initialAuthorId = "me")
        advanceUntilIdle()

        viewModel.onOpenViewersSheet()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isViewersSheetOpen)
        assertFalse(viewModel.uiState.value.isLoadingViewers)
        assertEquals(listOf("u2"), viewModel.uiState.value.viewers.map { it.uid })

        viewModel.onDismissViewersSheet()
        assertFalse(viewModel.uiState.value.isViewersSheetOpen)

        viewModel.onRequestDeleteCurrentStory()
        assertEquals("me-1", viewModel.uiState.value.pendingDeleteStoryId)
        viewModel.onConfirmDeleteStory()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.storyGroups.isEmpty())
        assertTrue(viewModel.uiState.value.isClosed)
    }
}
