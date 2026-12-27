package sk.sksv.timepassapp.feature.profile.domain

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.profile.FakeFollowRepository
import sk.sksv.timepassapp.feature.profile.domain.usecase.GetFollowersUseCase
import sk.sksv.timepassapp.feature.profile.domain.usecase.GetFollowingUseCase
import sk.sksv.timepassapp.feature.profile.domain.usecase.ObserveFollowStatusUseCase
import sk.sksv.timepassapp.feature.profile.domain.usecase.ToggleFollowUseCase

class FollowUseCasesTest {

    private val userA = User(uid = "u1", email = "a@x.com", username = "alice", displayName = "Alice")
    private val userB = User(uid = "u2", email = "b@x.com", username = "bob", displayName = "Bob")

    @Test
    fun toggleFollow_rejectsBlankAndSelfFollowAndTogglesState() = runTest {
        val repo = FakeFollowRepository(mapOf(userA.uid to userA, userB.uid to userB))
        val toggleFollow = ToggleFollowUseCase(repo)
        val observeFollow = ObserveFollowStatusUseCase(repo)

        assertTrue(toggleFollow("", "u2") is AppResult.Error)
        assertTrue(toggleFollow("u1", "") is AppResult.Error)
        assertTrue(toggleFollow("u1", "u1") is AppResult.Error)
        assertEquals(0, repo.toggleCalls)

        assertEquals(AppResult.Success(false), observeFollow("u1", "u2").first())
        assertEquals(AppResult.Success(true), toggleFollow("u1", "u2"))
        assertEquals(AppResult.Success(true), observeFollow("u1", "u2").first())

        assertEquals(AppResult.Success(false), toggleFollow("u1", "u2"))
        assertEquals(AppResult.Success(false), observeFollow("u1", "u2").first())
    }

    @Test
    fun observeFollowStatus_returnsFalseForSelf() = runTest {
        val repo = FakeFollowRepository().apply { seedFollow("u1", "u1") }
        val observeFollow = ObserveFollowStatusUseCase(repo)

        val result = observeFollow("u1", "u1").first()
        assertFalse((result as AppResult.Success).data)
    }

    @Test
    fun getFollowersAndFollowing_validateUidAndReturnExpectedUsers() = runTest {
        val repo = FakeFollowRepository(mapOf(userA.uid to userA, userB.uid to userB)).apply {
            seedFollow("u1", "u2")
        }
        val getFollowers = GetFollowersUseCase(repo)
        val getFollowing = GetFollowingUseCase(repo)

        assertTrue(getFollowers("  ") is AppResult.Error)
        assertTrue(getFollowing("  ") is AppResult.Error)

        assertEquals(AppResult.Success(listOf(userA)), getFollowers("u2"))
        assertEquals(AppResult.Success(emptyList<User>()), getFollowers("u1"))
        assertEquals(AppResult.Success(listOf(userB)), getFollowing("u1"))
        assertEquals(AppResult.Success(emptyList<User>()), getFollowing("u2"))
    }
}
