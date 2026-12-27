package sk.sksv.timepassapp.feature.post.domain

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.feature.post.FakeBookmarkRepository
import sk.sksv.timepassapp.feature.post.domain.usecase.GetSavedPostIdsUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.GetSavedPostsUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ObservePostSavedStatusUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ToggleSavePostUseCase

class BookmarkUseCasesTest {

    @Test
    fun toggleSavePost_validatesInputsAndUpdatesSavedStatusAndList() = runTest {
        val postsById = mapOf(
            "p1" to Post(id = "p1", authorId = "u2", caption = "First", photoUrl = "img1"),
            "p2" to Post(id = "p2", authorId = "u3", caption = "Second", photoUrl = "img2"),
        )
        val repo = FakeBookmarkRepository(postLookup = { postsById[it] })
        val toggleSave = ToggleSavePostUseCase(repo)
        val observeStatus = ObservePostSavedStatusUseCase(repo)
        val getSavedIds = GetSavedPostIdsUseCase(repo)
        val getSavedPosts = GetSavedPostsUseCase(repo)

        assertTrue(toggleSave("", "u1", true) is AppResult.Error)
        assertTrue(toggleSave("p1", " ", true) is AppResult.Error)
        assertTrue(getSavedPosts(" ").first() is AppResult.Error)

        assertFalse((observeStatus("p1", "u1").first() as AppResult.Success).data)

        assertEquals(AppResult.Success(true), toggleSave(" p1 ", " u1 ", true))
        assertEquals(AppResult.Success(true), toggleSave(" p2 ", " u1 ", true))

        assertTrue((observeStatus("p1", "u1").first() as AppResult.Success).data)
        val savedIdsResult = getSavedIds("u1", listOf("p1", "p2", "p3")) as AppResult.Success
        assertEquals(setOf("p1", "p2"), savedIdsResult.data)

        val savedList = (getSavedPosts("u1").first() as AppResult.Success).data
        assertEquals(listOf("p2", "p1"), savedList.map { it.id })

        assertEquals(AppResult.Success(false), toggleSave("p1", "u1", false))
        val remaining = (getSavedPosts("u1").first() as AppResult.Success).data
        assertEquals(listOf("p2"), remaining.map { it.id })
    }
}
