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
import sk.sksv.timepassapp.feature.auth.domain.usecase.CompleteProfileSetupUseCase
import sk.sksv.timepassapp.testing.MainDispatcherRule

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileSetupViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun seedDisplayName_prefillsOnceAndChecksUsernameAvailability() = runTest {
        val repo = FakeAuthRepository().apply { takenUsernames += "taken" }
        val viewModel = ProfileSetupViewModel(
            checkUsernameAvailabilityUseCase = CheckUsernameAvailabilityUseCase(repo),
            completeProfileSetupUseCase = CompleteProfileSetupUseCase(repo),
        )

        viewModel.seedDisplayNameIfEmpty("Google Display")
        assertEquals("Google Display", viewModel.uiState.value.displayName)

        viewModel.onDisplayNameChanged("Custom Name")
        viewModel.seedDisplayNameIfEmpty("Should Not Overwrite")
        assertEquals("Custom Name", viewModel.uiState.value.displayName)

        viewModel.onUsernameChanged("taken")
        advanceTimeBy(400)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isUsernameAvailable)
        assertNotNull(viewModel.uiState.value.usernameError)

        viewModel.onUsernameChanged("custom_name")
        advanceTimeBy(400)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isUsernameAvailable)
        assertNull(viewModel.uiState.value.usernameError)
    }

    @Test
    fun submitWithValidFields_completesProfileSetup() = runTest {
        val repo = FakeAuthRepository()
        val viewModel = ProfileSetupViewModel(
            checkUsernameAvailabilityUseCase = CheckUsernameAvailabilityUseCase(repo),
            completeProfileSetupUseCase = CompleteProfileSetupUseCase(repo),
        )

        viewModel.onDisplayNameChanged("Maya")
        viewModel.onUsernameChanged("maya_01")
        viewModel.onSubmit()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isSubmitting)
        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals("maya_01" to "Maya", repo.lastProfileSetupArgs)
    }
}
