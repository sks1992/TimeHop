package sk.sksv.timepassapp.feature.post.domain

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.post.FakeLikeRepository
import sk.sksv.timepassapp.feature.post.domain.usecase.GetLikedPostIdsUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ObservePostLikeStatusUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ToggleLikeUseCase

class LikeUseCasesTest {

    @Test
    fun likeUseCases_validateBlankInputs() = runTest {
        val repo = FakeLikeRepository()
        val observe = ObservePostLikeStatusUseCase(repo)
        val toggle = ToggleLikeUseCase(repo)
        val getLikedIds = GetLikedPostIdsUseCase(repo)

        assertTrue(observe("", "u1").first() is AppResult.Error)
        assertTrue(observe("p1", " ").first() is AppResult.Error)
        assertTrue(toggle(" ", "u1") is AppResult.Error)
        assertTrue(toggle("p1", "") is AppResult.Error)
        assertTrue(toggle(" ", "u1", liked = true) is AppResult.Error)
        assertTrue(toggle("p1", "", liked = false) is AppResult.Error)
        assertTrue(getLikedIds(" ", listOf("p1")) is AppResult.Error)
        val emptyIds = getLikedIds("u1", emptyList()) as AppResult.Success
        assertTrue(emptyIds.data.isEmpty())
    }

    @Test
    fun toggleAndObserveLike_synchronizeCountAndStatus() = runTest {
        val repo = FakeLikeRepository().apply {
            seed(postId = "p1", likeCount = 2)
            seed(postId = "p2", likeCount = 5, likedByUsers = setOf("u1"))
        }
        val observe = ObservePostLikeStatusUseCase(repo)
        val toggle = ToggleLikeUseCase(repo)
        val getLikedIds = GetLikedPostIdsUseCase(repo)

        assertFalse((observe("p1", "u1").first() as AppResult.Success).data)

        val liked = toggle(" p1 ", " u1 ") as AppResult.Success
        assertTrue(liked.data.isLiked)
        assertEquals(3, liked.data.likeCount)
        assertTrue((observe("p1", "u1").first() as AppResult.Success).data)

        val likedSet = getLikedIds("u1", listOf("p1", "p2", "p3")) as AppResult.Success
        assertEquals(setOf("p1", "p2"), likedSet.data)

        val unliked = toggle("p1", "u1") as AppResult.Success
        assertFalse(unliked.data.isLiked)
        assertEquals(2, unliked.data.likeCount)
        assertFalse((observe("p1", "u1").first() as AppResult.Success).data)

        // Idempotent setLike overload
        val ensured = toggle("p1", "u1", liked = true) as AppResult.Success
        assertTrue(ensured.data.isLiked)
        assertEquals(3, ensured.data.likeCount)
        val ensuredAgain = toggle("p1", "u1", liked = true) as AppResult.Success
        assertEquals(3, ensuredAgain.data.likeCount)
    }
}
