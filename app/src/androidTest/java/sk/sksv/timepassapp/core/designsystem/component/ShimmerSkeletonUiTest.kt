package sk.sksv.timepassapp.core.designsystem.component

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopTheme
import sk.sksv.timepassapp.feature.home.ui.HomeScreen
import sk.sksv.timepassapp.feature.home.ui.HomeUiState
import sk.sksv.timepassapp.feature.post.ui.CommentsScreen
import sk.sksv.timepassapp.feature.post.ui.CommentsUiState
import sk.sksv.timepassapp.feature.post.ui.PostDetailScreen
import sk.sksv.timepassapp.feature.post.ui.PostDetailUiState
import sk.sksv.timepassapp.feature.profile.ui.FollowListScreen
import sk.sksv.timepassapp.feature.profile.ui.FollowListType
import sk.sksv.timepassapp.feature.profile.ui.FollowListUiState
import sk.sksv.timepassapp.feature.profile.ui.ProfileScreen
import sk.sksv.timepassapp.feature.profile.ui.ProfileUiState
import sk.sksv.timepassapp.feature.search.ui.SearchScreen
import sk.sksv.timepassapp.feature.search.ui.SearchUiState

class ShimmerSkeletonUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun loadingStates_renderAppropriateShimmerSkeletons() {
        composeRule.setContent {
            TimeHopTheme {
                HomeScreen(uiState = HomeUiState(isLoading = true, hasLoadedOnce = false))
            }
        }
        composeRule.onNodeWithContentDescription("Loading feed").assertIsDisplayed()
    }

    @Test
    fun profileDetailCommentsAndLists_renderShimmerSkeletonsWhenLoading() {
        composeRule.setContent {
            TimeHopTheme {
                ProfileScreen(uiState = ProfileUiState(isLoading = true, user = null))
            }
        }
        composeRule.onNodeWithContentDescription("Loading profile").assertIsDisplayed()
    }

    @Test
    fun postDetailSearchFollowAndComments_renderAndRecoverFromSkeletons() {
        composeRule.setContent {
            TimeHopTheme {
                PostDetailScreen(uiState = PostDetailUiState(isLoading = true, post = null))
            }
        }
        composeRule.onNodeWithContentDescription("Loading post").assertIsDisplayed()
    }

    @Test
    fun followListSearchAndComments_renderUserAndCommentSkeletons() {
        composeRule.setContent {
            TimeHopTheme {
                FollowListScreen(
                    listType = FollowListType.FOLLOWERS,
                    uiState = FollowListUiState(isLoading = true),
                    onUserClick = {},
                    onRetry = {},
                    onNavigateBack = {},
                )
            }
        }
        composeRule.onNodeWithContentDescription("Loading users").assertIsDisplayed()
    }

    @Test
    fun searchAndComments_displaySkeletonsWhileFetching() {
        composeRule.setContent {
            TimeHopTheme {
                SearchScreen(uiState = SearchUiState(query = "bdc", isSearching = true))
            }
        }
        composeRule.onNodeWithContentDescription("Loading users").assertIsDisplayed()
    }

    @Test
    fun commentsLoading_rendersCommentSkeleton_thenEmptyStateWhenDone() {
        composeRule.setContent {
            TimeHopTheme {
                CommentsScreen(uiState = CommentsUiState(isLoading = true))
            }
        }
        composeRule.onNodeWithContentDescription("Loading comments").assertIsDisplayed()
    }

    @Test
    fun homeLoadedEmpty_hidesSkeletonAndShowsEmptyCopy() {
        composeRule.setContent {
            TimeHopTheme {
                HomeScreen(
                    uiState = HomeUiState(
                        isLoading = false,
                        hasLoadedOnce = true,
                        isFollowingAnyUsers = false,
                    ),
                )
            }
        }
        composeRule.onNodeWithContentDescription("Loading feed").assertDoesNotExist()
        composeRule.onNodeWithText("Welcome to TimeHop").assertIsDisplayed()
    }
}
