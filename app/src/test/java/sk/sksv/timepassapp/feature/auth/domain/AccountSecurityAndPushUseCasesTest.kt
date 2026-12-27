package sk.sksv.timepassapp.feature.auth.domain

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.AccountSecurityStatus
import sk.sksv.timepassapp.core.model.AuthSessionState
import sk.sksv.timepassapp.feature.auth.FakeAuthRepository
import sk.sksv.timepassapp.feature.auth.domain.usecase.ChangePasswordUseCase
import sk.sksv.timepassapp.feature.auth.domain.usecase.DeleteAccountUseCase
import sk.sksv.timepassapp.feature.auth.domain.usecase.GetAccountSecurityStatusUseCase
import sk.sksv.timepassapp.feature.auth.domain.usecase.SendEmailVerificationUseCase
import sk.sksv.timepassapp.feature.notifications.FakePushRepository
import sk.sksv.timepassapp.feature.notifications.domain.usecase.SyncPushTokenUseCase

class AccountSecurityAndPushUseCasesTest {

    @Test
    fun changePasswordUseCase_validatesCurrentNewAndConfirmPasswords() = runTest {
        val repo = FakeAuthRepository()
        val changePassword = ChangePasswordUseCase(repo)

        assertTrue(changePassword("", "newPass1", "newPass1") is AppResult.Error)
        assertTrue(changePassword("oldPass", "123", "123") is AppResult.Error)
        assertTrue(changePassword("oldPass", "newPass1", "mismatch") is AppResult.Error)
        assertTrue(changePassword("samePass", "samePass", "samePass") is AppResult.Error)

        val valid = changePassword("oldPass1", "newPass2", "newPass2")
        assertEquals(AppResult.Success(Unit), valid)
        assertEquals("oldPass1" to "newPass2", repo.lastChangedPasswordArgs)
    }

    @Test
    fun deleteAccountUseCase_requiresPasswordOrDeletePhrase_andCleansSession() = runTest {
        val repo = FakeAuthRepository(AuthSessionState.Authenticated("u1", "u1@x.com"))
        val deleteAccount = DeleteAccountUseCase(repo)

        val missingPassword = deleteAccount(currentPassword = "", requiresPassword = true)
        assertTrue(missingPassword is AppResult.Error)

        val wrongPhrase = deleteAccount(requiresPassword = false, confirmationText = "YES")
        assertTrue(wrongPhrase is AppResult.Error)
        assertEquals(0, repo.deleteAccountCalls)

        val googleDelete = deleteAccount(requiresPassword = false, confirmationText = " delete ")
        assertEquals(AppResult.Success(Unit), googleDelete)
        assertEquals(1, repo.deleteAccountCalls)
        assertEquals(null, repo.lastDeleteAccountPassword)

        val passwordDelete = deleteAccount(currentPassword = "secret12", requiresPassword = true)
        assertEquals(AppResult.Success(Unit), passwordDelete)
        assertEquals(2, repo.deleteAccountCalls)
        assertEquals("secret12", repo.lastDeleteAccountPassword)
    }

    @Test
    fun verificationAndSecurityStatusUseCases_refreshAndSendVerification() = runTest {
        val repo = FakeAuthRepository().apply {
            securityStatus = AccountSecurityStatus(
                email = "alex@example.com",
                isEmailVerified = false,
                hasPasswordProvider = true,
            )
            refreshedSecurityStatus = AccountSecurityStatus(
                email = "alex@example.com",
                isEmailVerified = true,
                hasPasswordProvider = true,
            )
        }
        val getStatus = GetAccountSecurityStatusUseCase(repo)
        val sendVerification = SendEmailVerificationUseCase(repo)

        assertEquals(AppResult.Success(Unit), sendVerification())
        assertEquals(1, repo.sendVerificationCalls)

        val refreshed = getStatus(refreshFromServer = true)
        assertTrue((refreshed as AppResult.Success).data.isEmailVerified)
        assertTrue(sendVerification() is AppResult.Error)
    }

    @Test
    fun syncPushTokenUseCase_rejectsBlankUid_andSyncsOrRemovesToken() = runTest {
        val pushRepo = FakePushRepository(currentToken = "token-abc")
        val useCase = SyncPushTokenUseCase(pushRepo)

        assertTrue(useCase.syncCurrentToken("   ") is AppResult.Error)

        val synced = useCase.syncCurrentToken("u1")
        assertEquals(AppResult.Success("token-abc"), synced)
        assertEquals("token-abc", pushRepo.tokensByUid["u1"])

        val removed = useCase.removeCurrentToken("u1")
        assertEquals(AppResult.Success(Unit), removed)
        assertEquals(listOf("u1"), pushRepo.removedUids)
        assertTrue("u1" !in pushRepo.tokensByUid)
    }
}
