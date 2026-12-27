package sk.sksv.timepassapp.feature.search.ui

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.safety.FakeSafetyRepository
import sk.sksv.timepassapp.feature.safety.domain.usecase.ObserveBlockedUserIdsUseCase
import sk.sksv.timepassapp.feature.search.FakeSearchRepository
import sk.sksv.timepassapp.feature.search.domain.usecase.GetExplorePostsUseCase
import sk.sksv.timepassapp.feature.search.domain.usecase.SearchPostsByHashtagUseCase
import sk.sksv.timepassapp.feature.search.domain.usecase.SearchUsersUseCase
import sk.sksv.timepassapp.testing.MainDispatcherRule

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val users = listOf(
        User(uid = "u1", email = "b@x.com", username = "bdc_12", displayName = "Bdc"),
        User(uid = "u2", email = "s@x.com", username = "sandeep_kumar", displayName = "Sandeep kumar"),
    )

    private val posts = listOf(
        Post(id = "p1", authorId = "u1", caption = "Sunset #Nature", photoUrl = "img1", hashtags = listOf("nature"), createdAtMillis = 200L),
        Post(id = "p2", authorId = "u2", caption = "Coffee", photoUrl = "img2", hashtags = listOf("coffee"), createdAtMillis = 100L),
    )

    private fun buildViewModel(
        repo: FakeSearchRepository,
        safetyRepo: FakeSafetyRepository = FakeSafetyRepository(),
    ) = SearchViewModel(
        searchUsersUseCase = SearchUsersUseCase(repo),
        searchPostsByHashtagUseCase = SearchPostsByHashtagUseCase(repo),
        getExplorePostsUseCase = GetExplorePostsUseCase(repo),
        observeBlockedUserIdsUseCase = ObserveBlockedUserIdsUseCase(safetyRepo),
    )

    @Test
    fun exploreLoadsInitially_debouncedSearchFindsUsers_andClearRestoresExplore() = runTest {
        val repo = FakeSearchRepository(users = users, posts = posts)
        val viewModel = buildViewModel(repo)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoadingExplore)
        assertEquals(listOf("p1", "p2"), viewModel.uiState.value.explorePosts.map { it.id })

        viewModel.onQueryChanged("Bdc")
        advanceTimeBy(300L)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isSearching)
        assertTrue(viewModel.uiState.value.hasSearched)
        assertEquals(listOf("u1"), viewModel.uiState.value.results.map { it.uid })
        assertNull(viewModel.uiState.value.errorMessage)

        viewModel.onClearQuery()
        assertEquals("", viewModel.uiState.value.query)
        assertFalse(viewModel.uiState.value.hasSearched)
        assertTrue(viewModel.uiState.value.results.isEmpty())
    }

    @Test
    fun hashtagSearch_queriesMatchingPosts_andRetryRecoversFromError() = runTest {
        val repo = FakeSearchRepository(users = users, posts = posts).apply {
            searchError = "Network error"
        }
        val viewModel = buildViewModel(repo)

        viewModel.onQueryChanged("#nature")
        viewModel.onSearchSubmit()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isHashtagQuery)
        assertEquals("Network error", viewModel.uiState.value.errorMessage)
        assertTrue(viewModel.uiState.value.hashtagResults.isEmpty())

        repo.searchError = null
        viewModel.onSearchSubmit()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals(listOf("p1"), viewModel.uiState.value.hashtagResults.map { it.id })
    }

    @Test
    fun blockedUsers_areFilteredFromExploreUsersAndHashtagResults() = runTest {
        val repo = FakeSearchRepository(users = users, posts = posts)
        val safetyRepo = FakeSafetyRepository().apply { seedBlocked("viewer-1", "u2") }
        val viewModel = buildViewModel(repo, safetyRepo = safetyRepo)
        viewModel.onViewerChanged("viewer-1")
        advanceUntilIdle()

        assertEquals(listOf("p1"), viewModel.uiState.value.explorePosts.map { it.id })

        viewModel.onQueryChanged("sandeep")
        viewModel.onSearchSubmit()
        advanceUntilIdle()
        assertEquals(emptyList<String>(), viewModel.uiState.value.results.map { it.uid })
    }
}
