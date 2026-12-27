package sk.sksv.timepassapp.feature.auth.domain

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.AuthSessionState
import sk.sksv.timepassapp.feature.auth.FakeAuthRepository
import sk.sksv.timepassapp.feature.auth.domain.usecase.CheckUsernameAvailabilityUseCase
import sk.sksv.timepassapp.feature.auth.domain.usecase.CompleteProfileSetupUseCase
import sk.sksv.timepassapp.feature.auth.domain.usecase.ObserveAuthStateUseCase
import sk.sksv.timepassapp.feature.auth.domain.usecase.SignInWithEmailUseCase
import sk.sksv.timepassapp.feature.auth.domain.usecase.SignInWithGoogleUseCase
import sk.sksv.timepassapp.feature.auth.domain.usecase.SignOutUseCase
import sk.sksv.timepassapp.feature.auth.domain.usecase.SignUpWithEmailUseCase

class AuthUseCasesTest {

    @Test
    fun checkUsernameAvailability_returnsErrorForInvalidUsername() = runTest {
        val repo = FakeAuthRepository()
        val useCase = CheckUsernameAvailabilityUseCase(repo)

        val result = useCase("a")

        assertTrue(result is AppResult.Error)
    }

    @Test
    fun checkUsernameAvailability_returnsTrueWhenFreeAndFalseWhenTaken() = runTest {
        val repo = FakeAuthRepository().apply { takenUsernames += "alice" }
        val useCase = CheckUsernameAvailabilityUseCase(repo)

        assertEquals(AppResult.Success(false), useCase(" Alice "))
        assertEquals(AppResult.Success(true), useCase("Bob_99"))
    }

    @Test
    fun signUpWithEmail_stopsIfUsernameAlreadyTaken() = runTest {
        val repo = FakeAuthRepository().apply { takenUsernames += "alice" }
        val useCase = SignUpWithEmailUseCase(repo)

        val result = useCase(
            email = "alice@example.com",
            password = "password123",
            username = "Alice",
            displayName = "Alice",
        )

        assertTrue(result is AppResult.Error)
        assertNull(repo.lastSignUpArgs)
    }

    @Test
    fun signUpWithEmail_normalizesInputsAndSignsUserIn() = runTest {
        val repo = FakeAuthRepository()
        val useCase = SignUpWithEmailUseCase(repo)

        val result = useCase(
            email = "  Alice@Example.COM ",
            password = "password123",
            username = " Alice_01 ",
            displayName = " Alice Smith ",
        )

        assertTrue(result is AppResult.Success)
        val user = (result as AppResult.Success).data
        assertEquals("alice@example.com", user.email)
        assertEquals("alice_01", user.username)
        assertEquals("Alice Smith", user.displayName)
        assertEquals(
            AuthSessionState.Authenticated(uid = user.uid, email = user.email),
            ObserveAuthStateUseCase(repo)().first(),
        )
    }

    @Test
    fun signInAndSignOut_updateSessionState() = runTest {
        val repo = FakeAuthRepository()
        val signIn = SignInWithEmailUseCase(repo)
        val signOut = SignOutUseCase(repo)
        val observe = ObserveAuthStateUseCase(repo)

        assertTrue(signIn("invalid", "123456") is AppResult.Error)
        assertEquals(0, repo.signInCalls)

        assertTrue(signIn("  user@example.com ", "123456") is AppResult.Success)
        assertEquals(1, repo.signInCalls)
        assertTrue(observe().first() is AuthSessionState.Authenticated)

        assertTrue(signOut() is AppResult.Success)
        assertEquals(AuthSessionState.Unauthenticated, observe().first())
    }

    @Test
    fun signInWithGoogle_rejectsBlankTokenAndDetectsNewVsExistingUser() = runTest {
        val repo = FakeAuthRepository()
        val signInWithGoogle = SignInWithGoogleUseCase(repo)

        assertTrue(signInWithGoogle("   ") is AppResult.Error)

        repo.googleNeedsProfileSetup = false
        val existingResult = signInWithGoogle("id-token-1")
        assertTrue(existingResult is AppResult.Success)
        assertFalse((existingResult as AppResult.Success).data.needsProfileSetup)

        repo.googleNeedsProfileSetup = true
        val newUserResult = signInWithGoogle("id-token-2")
        assertTrue(newUserResult is AppResult.Success)
        assertTrue((newUserResult as AppResult.Success).data.needsProfileSetup)
        assertTrue(ObserveAuthStateUseCase(repo)().first() is AuthSessionState.NeedsProfileSetup)
    }

    @Test
    fun completeProfileSetup_rejectsTakenUsernameAndSavesValidProfile() = runTest {
        val repo = FakeAuthRepository().apply { takenUsernames += "taken_name" }
        val completeProfileSetup = CompleteProfileSetupUseCase(repo)

        val takenResult = completeProfileSetup(username = "Taken_Name", displayName = "Test")
        assertTrue(takenResult is AppResult.Error)
        assertNull(repo.lastProfileSetupArgs)

        val successResult = completeProfileSetup(username = " Fresh_User ", displayName = " Fresh User ")
        assertTrue(successResult is AppResult.Success)
        val user = (successResult as AppResult.Success).data
        assertEquals("fresh_user", user.username)
        assertEquals("Fresh User", user.displayName)
        assertTrue(ObserveAuthStateUseCase(repo)().first() is AuthSessionState.Authenticated)
    }
}
