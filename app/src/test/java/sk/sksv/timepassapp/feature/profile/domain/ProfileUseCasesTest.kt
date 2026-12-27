package sk.sksv.timepassapp.feature.profile.domain

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.profile.FakeProfileRepository
import sk.sksv.timepassapp.feature.profile.domain.usecase.GetUserProfileUseCase
import sk.sksv.timepassapp.feature.profile.domain.usecase.UpdateProfileUseCase
import sk.sksv.timepassapp.feature.profile.domain.usecase.UploadProfilePhotoUseCase

class ProfileUseCasesTest {

    private val sampleUser = User(
        uid = "u1",
        email = "alex@example.com",
        username = "alex",
        displayName = "Alex",
        bio = "Initial bio",
        postsCount = 2,
        followersCount = 5,
        followingCount = 3,
    )

    @Test
    fun getUserProfile_rejectsBlankUidAndEmitsUserWhenFound() = runTest {
        val repo = FakeProfileRepository(sampleUser)
        val useCase = GetUserProfileUseCase(repo)

        assertTrue(useCase("   ").first() is AppResult.Error)
        assertEquals(AppResult.Success(sampleUser), useCase(" u1 ").first())
    }

    @Test
    fun updateProfile_validatesFieldsAndSkipsUploadWhenNoPhotoSelected() = runTest {
        val repo = FakeProfileRepository(sampleUser)
        val uploadUseCase = UploadProfilePhotoUseCase(repo)
        val updateUseCase = UpdateProfileUseCase(repo, uploadUseCase)

        assertTrue(
            updateUseCase(uid = "u1", displayName = "   ", bio = "hi") is AppResult.Error,
        )
        assertTrue(
            updateUseCase(uid = "u1", displayName = "Alex", bio = "a".repeat(161)) is AppResult.Error,
        )
        assertEquals(0, repo.updateCalls)

        val result = updateUseCase(uid = "u1", displayName = " Alex Rivera ", bio = " Photographer ")
        assertTrue(result is AppResult.Success)
        val updated = (result as AppResult.Success).data
        assertEquals("Alex Rivera", updated.displayName)
        assertEquals("Photographer", updated.bio)
        assertEquals(0, repo.uploadCalls)
        assertNull(repo.lastUpdatedPhotoUrl)
    }

    @Test
    fun updateProfile_uploadsPhotoFirstAndRollsBackOnUploadFailure() = runTest {
        val repo = FakeProfileRepository(sampleUser).apply {
            uploadPhotoError = "Storage upload failed"
        }
        val uploadUseCase = UploadProfilePhotoUseCase(repo)
        val updateUseCase = UpdateProfileUseCase(repo, uploadUseCase)

        val failedResult = updateUseCase(
            uid = "u1",
            displayName = "Alex Rivera",
            bio = "Bio",
            newPhotoUri = "content://media/123",
        )
        assertTrue(failedResult is AppResult.Error)
        assertEquals("Storage upload failed", (failedResult as AppResult.Error).message)
        assertEquals(0, repo.updateCalls)

        repo.uploadPhotoError = null
        repo.uploadedUrlToReturn = "https://cdn.example.com/u1/avatar.jpg"
        val successResult = updateUseCase(
            uid = "u1",
            displayName = "Alex Rivera",
            bio = "Bio",
            newPhotoUri = "content://media/123",
        )
        assertTrue(successResult is AppResult.Success)
        assertEquals("https://cdn.example.com/u1/avatar.jpg", (successResult as AppResult.Success).data.photoUrl)
    }
}
