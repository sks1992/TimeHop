package sk.sksv.timepassapp.feature.search.domain

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.search.FakeSearchRepository
import sk.sksv.timepassapp.feature.search.domain.usecase.SearchUsersUseCase

class SearchUsersUseCaseTest {

    private val sampleUsers = listOf(
        User(uid = "u1", email = "a@x.com", username = "alex_k", displayName = "Alex Kim"),
        User(uid = "u2", email = "b@x.com", username = "maya", displayName = "Maya Sharma"),
    )

    @Test
    fun blankOrAtOnlyQuery_returnsEmptyWithoutCallingRepository() = runTest {
        val repo = FakeSearchRepository(sampleUsers)
        val useCase = SearchUsersUseCase(repo)

        val blank = useCase("   ") as AppResult.Success
        val atOnly = useCase("  @  ") as AppResult.Success

        assertTrue(blank.data.isEmpty())
        assertTrue(atOnly.data.isEmpty())
        assertTrue(repo.recordedQueries.isEmpty())
    }

    @Test
    fun queryNormalizesUppercaseAndLeadingAt_matchingUsernameAndDisplayName() = runTest {
        val repo = FakeSearchRepository(sampleUsers)
        val useCase = SearchUsersUseCase(repo)

        val byHandle = useCase("  @ALEX ") as AppResult.Success
        assertEquals(listOf("alex"), repo.recordedQueries)
        assertEquals(listOf("u1"), byHandle.data.map { it.uid })

        val byDisplayName = useCase("Sharma") as AppResult.Success
        assertEquals(listOf("u2"), byDisplayName.data.map { it.uid })
    }
}
