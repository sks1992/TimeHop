package sk.sksv.timepassapp.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.UninstallModules
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.Rule
import org.junit.Test
import sk.sksv.timepassapp.MainActivity
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.AccountSecurityStatus
import sk.sksv.timepassapp.core.model.AuthSessionState
import sk.sksv.timepassapp.core.model.GoogleSignInResult
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.auth.data.di.AuthDataModule
import sk.sksv.timepassapp.feature.auth.domain.repository.AuthRepository
import javax.inject.Singleton

@HiltAndroidTest
@UninstallModules(AuthDataModule::class)
class TimeHopAppUiTest {

    @Module
    @InstallIn(SingletonComponent::class)
    object FakeAuthModule {
        @Provides
        @Singleton
        fun provideAuthRepository(): AuthRepository = FakeUiTestAuthRepository()
    }

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun authFlow_displaysSplashLogoThenLoginWithGoogleAndNavigatesToSignUp() {
        composeRule.onNodeWithText("Share moments • Connect anytime").assertIsDisplayed()

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("Log in").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithContentDescription("TimeHop logo").assertIsDisplayed()
        composeRule.onNodeWithText("TimeHop").assertIsDisplayed()
        composeRule.onNodeWithText("Log in").assertIsDisplayed()
        composeRule.onNodeWithText("Continue with Google").assertIsDisplayed()

        composeRule.onNodeWithText("Log in").performClick()
        composeRule.onNodeWithText("Email is required").assertIsDisplayed()
        composeRule.onNodeWithText("Password is required").assertIsDisplayed()

        composeRule.onNodeWithText("Sign up").performClick()
        composeRule.onNodeWithText("Create your account").assertIsDisplayed()

        composeRule.onNodeWithText("Log in").performClick()
        composeRule.onNodeWithText("Log in to see photos from people you follow").assertIsDisplayed()
    }

    private class FakeUiTestAuthRepository : AuthRepository {
        private val sessionFlow = MutableStateFlow<AuthSessionState>(AuthSessionState.Unauthenticated)

        override fun observeAuthSession(): Flow<AuthSessionState> = sessionFlow.asStateFlow()

        override suspend fun checkUsernameAvailability(username: String): AppResult<Boolean> =
            AppResult.Success(true)

        override suspend fun signUpWithEmail(
            email: String,
            password: String,
            username: String,
            displayName: String,
        ): AppResult<User> = AppResult.Error("Disabled in UI test")

        override suspend fun signInWithEmail(email: String, password: String): AppResult<Unit> =
            AppResult.Error("Disabled in UI test")

        override suspend fun signInWithGoogle(idToken: String): AppResult<GoogleSignInResult> =
            AppResult.Error("Disabled in UI test")

        override suspend fun completeProfileSetup(
            username: String,
            displayName: String,
        ): AppResult<User> = AppResult.Error("Disabled in UI test")

        override suspend fun getAccountSecurityStatus(
            refreshFromServer: Boolean,
        ): AppResult<AccountSecurityStatus> = AppResult.Success(AccountSecurityStatus())

        override suspend fun sendEmailVerification(): AppResult<Unit> = AppResult.Success(Unit)

        override suspend fun changePassword(
            currentPassword: String,
            newPassword: String,
        ): AppResult<Unit> = AppResult.Success(Unit)

        override suspend fun deleteAccount(currentPassword: String?): AppResult<Unit> =
            AppResult.Success(Unit)

        override suspend fun signOut(): AppResult<Unit> {
            sessionFlow.value = AuthSessionState.Unauthenticated
            return AppResult.Success(Unit)
        }
    }
}
