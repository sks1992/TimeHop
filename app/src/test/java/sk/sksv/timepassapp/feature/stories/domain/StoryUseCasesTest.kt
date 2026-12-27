package sk.sksv.timepassapp.feature.stories.domain

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.core.model.Story
import sk.sksv.timepassapp.core.model.StoryViewer
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.create.domain.model.UploadedMedia
import sk.sksv.timepassapp.feature.stories.FakeStoryRepository
import sk.sksv.timepassapp.feature.stories.domain.usecase.DeleteStoryUseCase
import sk.sksv.timepassapp.feature.stories.domain.usecase.GetActiveStoriesUseCase
import sk.sksv.timepassapp.feature.stories.domain.usecase.GetStoryViewersUseCase
import sk.sksv.timepassapp.feature.stories.domain.usecase.MarkStoryViewedUseCase
import sk.sksv.timepassapp.feature.stories.domain.usecase.PublishStoryUseCase

class StoryUseCasesTest {

    @Test
    fun getActiveStories_filtersExpiredAndSortsOwnThenUnviewedThenViewed() = runTest {
        val now = 100_000L
        val repo = FakeStoryRepository(
            mapOf(
                "me" to User(uid = "me", email = "me@x.com", username = "me", displayName = "Me"),
                "u2" to User(uid = "u2", email = "u2@x.com", username = "viewed_creator", displayName = "Viewed"),
                "u3" to User(uid = "u3", email = "u3@x.com", username = "fresh_creator", displayName = "Fresh"),
            ),
        ).apply {
            seedFollowing("me", setOf("u2", "u3"))
            seedStories(
                listOf(
                    Story(
                        id = "expired",
                        authorId = "u3",
                        mediaUrl = "https://img/old",
                        createdAtMillis = 10_000L,
                        expiresAtMillis = now - 1L,
                    ),
                    Story(
                        id = "u2-s1",
                        authorId = "u2",
                        mediaUrl = "https://img/u2",
                        createdAtMillis = 50_000L,
                        expiresAtMillis = now + 50_000L,
                    ),
                    Story(
                        id = "u3-s2",
                        authorId = "u3",
                        mediaUrl = "https://img/u3-2",
                        createdAtMillis = 60_000L,
                        expiresAtMillis = now + 50_000L,
                    ),
                    Story(
                        id = "u3-s1",
                        authorId = "u3",
                        mediaUrl = "https://img/u3-1",
                        createdAtMillis = 40_000L,
                        expiresAtMillis = now + 50_000L,
                    ),
                    Story(
                        id = "me-s1",
                        authorId = "me",
                        mediaUrl = "https://img/me",
                        createdAtMillis = 20_000L,
                        expiresAtMillis = now + 50_000L,
                    ),
                ),
            )
            seedViewers("u2-s1", listOf(StoryViewer(uid = "me", username = "me")))
        }

        val useCase = GetActiveStoriesUseCase(repo)
        val result = useCase(viewerUid = "me", nowMillis = now).first() as AppResult.Success
        val groups = result.data

        assertEquals(listOf("me", "u3", "u2"), groups.map { it.authorId })
        assertTrue(groups[0].isOwnStory)
        assertTrue(groups[1].hasUnviewed)
        assertEquals(listOf("u3-s1", "u3-s2"), groups[1].stories.map { it.id })
        assertEquals(false, groups[2].hasUnviewed)
    }

    @Test
    fun publishStory_validatesAuthUrlAnd30SecondVideoCap_andSets24HourExpiry() = runTest {
        val repo = FakeStoryRepository()
        val publish = PublishStoryUseCase(repo)

        val missingAuth = publish(
            authorId = " ",
            uploadedMedia = UploadedMedia(MediaType.IMAGE, "https://img"),
        )
        assertTrue(missingAuth is AppResult.Error)

        val overLimit = publish(
            authorId = "me",
            uploadedMedia = UploadedMedia(MediaType.VIDEO, "https://vid", durationMs = 31_000L),
        )
        assertEquals("Story videos must be 30 seconds or shorter", (overLimit as AppResult.Error).message)

        val now = 5_000L
        val valid = publish(
            authorId = "me",
            uploadedMedia = UploadedMedia(MediaType.VIDEO, "https://vid", durationMs = 30_000L),
            nowMillis = now,
        ) as AppResult.Success
        assertEquals(now + PublishStoryUseCase.STORY_TTL_MILLIS, valid.data.expiresAtMillis)
    }

    @Test
    fun markViewed_skipsOwnStory_andRecordsOtherUsersStory() = runTest {
        val repo = FakeStoryRepository()
        val markViewed = MarkStoryViewedUseCase(repo)

        val ownResult = markViewed(storyId = "s1", storyAuthorId = "me", viewerUid = "me")
        assertTrue(ownResult is AppResult.Success)
        assertTrue(repo.markedViewCalls.isEmpty())

        val otherResult = markViewed(storyId = "s1", storyAuthorId = "u2", viewerUid = "me")
        assertTrue(otherResult is AppResult.Success)
        assertEquals(listOf("s1" to "me"), repo.markedViewCalls)
    }

    @Test
    fun getViewersAndDelete_enforceBlankChecksAndOwnership() = runTest {
        val repo = FakeStoryRepository().apply {
            seedStories(
                listOf(
                    Story(id = "s1", authorId = "me", mediaUrl = "https://img/1", expiresAtMillis = 99_000L),
                    Story(id = "s2", authorId = "u2", mediaUrl = "https://img/2", expiresAtMillis = 99_000L),
                ),
            )
            seedViewers("s1", listOf(StoryViewer(uid = "u2", username = "alex", viewedAtMillis = 500L)))
        }
        val getViewers = GetStoryViewersUseCase(repo)
        val deleteStory = DeleteStoryUseCase(repo)

        assertTrue(getViewers("", "me") is AppResult.Error)
        assertTrue(getViewers("s2", "me") is AppResult.Error)
        val viewers = (getViewers("s1", "me") as AppResult.Success).data
        assertEquals(listOf("u2"), viewers.map { it.uid })

        assertTrue(deleteStory("s2", "") is AppResult.Error)
        assertTrue(deleteStory("s2", "me") is AppResult.Error)
        assertTrue(deleteStory("s1", "me") is AppResult.Success)
    }
}
