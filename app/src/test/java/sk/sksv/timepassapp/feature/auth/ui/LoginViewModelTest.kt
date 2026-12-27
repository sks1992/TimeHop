package sk.sksv.timepassapp.feature.auth.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import sk.sksv.timepassapp.feature.auth.FakeAuthRepository
import sk.sksv.timepassapp.feature.auth.domain.usecase.SignInWithEmailUseCase
import sk.sksv.timepassapp.feature.auth.domain.usecase.SignInWithGoogleUseCase
import sk.sksv.timepassapp.testing.MainDispatcherRule

class LoginViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun createViewModel(repo: FakeAuthRepository = FakeAuthRepository()) = LoginViewModel(
        signInWithEmailUseCase = SignInWithEmailUseCase(repo),
        signInWithGoogleUseCase = SignInWithGoogleUseCase(repo),
    )

    @Test
    fun submitWithInvalidInputs_setsFieldErrorsWithoutCallingRepository() {
        val repo = FakeAuthRepository()
        val viewModel = createViewModel(repo)

        viewModel.onEmailChanged("bad-email")
        viewModel.onSubmit()

        assertNotNull(viewModel.uiState.value.emailError)
        assertNotNull(viewModel.uiState.value.passwordError)
        assertEquals(0, repo.signInCalls)
    }

    @Test
    fun submitWithBackendError_exposesErrorMessage() {
        val repo = FakeAuthRepository().apply {
            signInError = "Incorrect email or password"
        }
        val viewModel = createViewModel(repo)

        viewModel.onEmailChanged("user@example.com")
        viewModel.onPasswordChanged("wrongpass")
        viewModel.onSubmit()

        assertFalse(viewModel.uiState.value.isSubmitting)
        assertEquals("Incorrect email or password", viewModel.uiState.value.errorMessage)

        viewModel.onPasswordChanged("newpass")
        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun googleSignIn_handlesSuccessCancellationAndError() {
        val repo = FakeAuthRepository()
        val viewModel = createViewModel(repo)

        viewModel.onGoogleSignInStarted()
        assertTrue(viewModel.uiState.value.isGoogleSubmitting)
        viewModel.onGoogleSignInCancelled()
        assertFalse(viewModel.uiState.value.isGoogleSubmitting)
        assertNull(viewModel.uiState.value.errorMessage)

        viewModel.onGoogleSignInFailed("No Google account available")
        assertEquals("No Google account available", viewModel.uiState.value.errorMessage)

        viewModel.onGoogleIdTokenReceived("valid-google-token")
        assertFalse(viewModel.uiState.value.isGoogleSubmitting)
        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals("valid-google-token", repo.lastGoogleIdToken)
    }
}
