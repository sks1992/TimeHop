package sk.sksv.timepassapp.feature.auth.ui

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import sk.sksv.timepassapp.feature.auth.FakeAuthRepository
import sk.sksv.timepassapp.feature.auth.domain.usecase.CheckUsernameAvailabilityUseCase
import sk.sksv.timepassapp.feature.auth.domain.usecase.SignUpWithEmailUseCase
import sk.sksv.timepassapp.testing.MainDispatcherRule

@OptIn(ExperimentalCoroutinesApi::class)
class SignUpViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun typingUsername_debouncesAndReportsAvailability() = runTest {
        val repo = FakeAuthRepository().apply { takenUsernames += "taken_user" }
        val viewModel = SignUpViewModel(
            checkUsernameAvailabilityUseCase = CheckUsernameAvailabilityUseCase(repo),
            signUpWithEmailUseCase = SignUpWithEmailUseCase(repo),
        )

        viewModel.onUsernameChanged("taken_user")
        advanceTimeBy(400)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isUsernameAvailable)
        assertNotNull(viewModel.uiState.value.usernameError)

        viewModel.onUsernameChanged("fresh_user")
        advanceTimeBy(400)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isUsernameAvailable)
        assertNull(viewModel.uiState.value.usernameError)
        assertEquals("@fresh_user is available", viewModel.uiState.value.usernameHint)
    }

    @Test
    fun submitWithValidFields_callsSignUpAndClearsSubmitting() = runTest {
        val repo = FakeAuthRepository()
        val viewModel = SignUpViewModel(
            checkUsernameAvailabilityUseCase = CheckUsernameAvailabilityUseCase(repo),
            signUpWithEmailUseCase = SignUpWithEmailUseCase(repo),
        )

        viewModel.onDisplayNameChanged("Alex")
        viewModel.onUsernameChanged("alex_01")
        viewModel.onEmailChanged("alex@example.com")
        viewModel.onPasswordChanged("secret123")
        viewModel.onSubmit()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isSubmitting)
        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals("alex_01", repo.lastSignUpArgs?.username)
    }
}
