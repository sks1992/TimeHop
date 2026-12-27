package sk.sksv.timepassapp.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import sk.sksv.timepassapp.core.designsystem.component.TimeHopVideoPlayer
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopTheme
import sk.sksv.timepassapp.core.model.AccountSecurityStatus
import sk.sksv.timepassapp.core.model.ActivityNotification
import sk.sksv.timepassapp.core.model.ActivityType
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.Story
import sk.sksv.timepassapp.core.model.StoryGroup
import sk.sksv.timepassapp.core.model.ThemePreference
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.create.ui.CreatePostScreen
import sk.sksv.timepassapp.feature.create.ui.CreatePostUiState
import sk.sksv.timepassapp.feature.home.domain.model.FeedSectionType
import sk.sksv.timepassapp.feature.home.domain.model.HomeFeedItem
import sk.sksv.timepassapp.feature.home.ui.HomeScreen
import sk.sksv.timepassapp.feature.home.ui.HomeUiState
import sk.sksv.timepassapp.feature.notifications.ui.NotificationsScreen
import sk.sksv.timepassapp.feature.notifications.ui.NotificationsUiState
import sk.sksv.timepassapp.feature.profile.ui.ProfileScreen
import sk.sksv.timepassapp.feature.profile.ui.ProfileTab
import sk.sksv.timepassapp.feature.profile.ui.ProfileUiState
import sk.sksv.timepassapp.feature.profile.ui.SettingsScreen
import sk.sksv.timepassapp.feature.profile.ui.SettingsUiState
import sk.sksv.timepassapp.feature.reels.ui.ReelsScreen
import sk.sksv.timepassapp.feature.reels.ui.ReelsUiState
import sk.sksv.timepassapp.feature.search.ui.SearchScreen
import sk.sksv.timepassapp.feature.search.ui.SearchUiState

/**
 * Deterministic Compose UI regression suite covering Phase 1–3 screens, safety dialogs,
 * media trimmer controls, video player / Reels, Saved tab, Activity notifications, Settings security,
 * and Dark Mode without hitting live Firebase or external networks.
 */
class Phase3ScreensComposeUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun homeScreen_rendersStoriesFollowingDiscoveryAndReportDialog() {
        val followingPost = Post(
            id = "p-follow",
            authorId = "u2",
            authorUsername = "maya",
            authorDisplayName = "Maya",
            caption = "Morning latte #coffee",
            photoUrl = "https://example.invalid/p1.jpg",
            likeCount = 4,
            commentCount = 1,
        )
        val discoveryPost = Post(
            id = "p-disc",
            authorId = "u3",
            authorUsername = "sam",
            authorDisplayName = "Sam",
            caption = "Evening skyline",
            photoUrl = "https://example.invalid/p2.jpg",
        )
        val initialState = HomeUiState(
            isLoading = false,
            hasLoadedOnce = true,
            isFollowingAnyUsers = false,
            viewerDisplayName = "Alex",
            storyGroups = listOf(
                StoryGroup(
                    authorId = "u2",
                    authorUsername = "maya",
                    authorDisplayName = "Maya",
                    stories = listOf(
                        Story(id = "s1", authorId = "u2", mediaUrl = "https://example.invalid/s1.jpg"),
                    ),
                ),
            ),
            items = listOf(
                HomeFeedItem(discoveryPost, FeedSectionType.DISCOVERY),
            ),
        )
        var homeState by mutableStateOf(initialState)

        composeRule.setContent {
            TimeHopTheme {
                HomeScreen(
                    viewerUid = "u1",
                    uiState = homeState,
                    onOpenReportPost = { post ->
                        homeState = homeState.copy(reportTargetPost = post)
                    },
                    onDismissReportPost = {
                        homeState = homeState.copy(reportTargetPost = null)
                    },
                )
            }
        }

        composeRule.onNodeWithText("Your Story").assertIsDisplayed()
        composeRule.onNodeWithText("Discover on TimeHop").assertIsDisplayed()
        composeRule.onNodeWithText("Follow").assertIsDisplayed()

        // Open Report dialog via HomeScreen state trigger and verify reasons + dismissal
        homeState = homeState.copy(reportTargetPost = followingPost)
        composeRule.onNodeWithText("Report post").assertIsDisplayed()
        composeRule.onNodeWithText("Spam").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        assertEquals(null, homeState.reportTargetPost)
    }

    @Test
    fun createPostScreen_displaysMediaPickerAndVideoTrimControls() {
        var state by mutableStateOf(CreatePostUiState())

        composeRule.setContent {
            TimeHopTheme {
                CreatePostScreen(
                    uiState = state,
                    onCaptionChanged = { value -> state = state.copy(caption = value) },
                )
            }
        }

        composeRule.onNodeWithText("New Post").assertIsDisplayed()
        composeRule.onNodeWithText("Photo").assertIsDisplayed()
        composeRule.onNodeWithText("Video").assertIsDisplayed()
        composeRule.onNodeWithText("Choose from gallery").assertIsDisplayed()

        // Switch to selected video exceeding 60s so Trim Range controls render
        state = CreatePostUiState(
            selectedMediaUris = listOf("content://media/video/1"),
            selectedMediaType = MediaType.VIDEO,
            sourceVideoDurationMs = 90_000L,
            selectedVideoDurationMs = 60_000L,
            trimStartMs = 0L,
            trimEndMs = 60_000L,
            needsVideoTrim = true,
        )
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Trim clip to <= 1:00").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Apply trim").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Caption").performScrollTo().performTextInput("Road trip clip!")
        assertEquals("Road trip clip!", state.caption)
    }

    @Test
    fun videoPlayerAndReels_renderControlsAndSafetyMenu() {
        val reelPost = Post(
            id = "reel-1",
            authorId = "u2",
            authorUsername = "creator_maya",
            authorDisplayName = "Maya",
            caption = "Golden hour timelapse",
            photoUrl = "",
            mediaType = MediaType.VIDEO,
            videoUrl = "https://example.invalid/reel1.mp4",
            durationMs = 15_000L,
            likeCount = 12,
            commentCount = 3,
        )
        var screenMode by mutableStateOf("player")
        var muteToggled = false

        composeRule.setContent {
            TimeHopTheme {
                if (screenMode == "player") {
                    TimeHopVideoPlayer(
                        videoUrl = reelPost.videoUrl,
                        durationMs = reelPost.durationMs,
                        shouldPlay = false,
                        isMuted = true,
                        onToggleMute = { muteToggled = true },
                    )
                } else {
                    ReelsScreen(
                        viewerUid = "u1",
                        uiState = ReelsUiState(
                            isLoading = false,
                            hasLoadedOnce = true,
                            items = listOf(reelPost),
                            followedAuthorIds = emptySet(),
                        ),
                    )
                }
            }
        }

        composeRule.onNodeWithContentDescription("Back 5 seconds").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Forward 5 seconds").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Unmute video").performClick()
        assertTrue(muteToggled)

        screenMode = "reels"
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Reels").assertIsDisplayed()
        composeRule.onNodeWithText("@creator_maya").assertIsDisplayed()
        composeRule.onNodeWithText("Follow").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Reel actions").performClick()
        composeRule.onNodeWithText("Report Reel").assertIsDisplayed()
        composeRule.onNodeWithText("Block @creator_maya").assertIsDisplayed()
    }

    @Test
    fun searchScreen_rendersExploreUsersAndHashtagQueries() {
        val samplePost = Post(
            id = "p1",
            authorId = "u2",
            caption = "Nature walk #outdoors",
            photoUrl = "https://example.invalid/e1.jpg",
            hashtags = listOf("outdoors"),
        )
        val sampleUser = User(
            uid = "u2",
            email = "u2@example.com",
            username = "maya",
            displayName = "Maya R",
        )
        var uiState by mutableStateOf(
            SearchUiState(
                isLoadingExplore = false,
                explorePosts = listOf(samplePost),
            ),
        )

        var clickedPostId: String? = null
        composeRule.setContent {
            TimeHopTheme {
                SearchScreen(
                    uiState = uiState,
                    onPostClick = { clickedPostId = it },
                )
            }
        }

        composeRule.onNodeWithText("Search & Explore").assertIsDisplayed()
        composeRule.onNodeWithText("Explore").assertIsDisplayed()

        uiState = SearchUiState(
            query = "maya",
            hasSearched = true,
            results = listOf(sampleUser),
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Maya R").assertIsDisplayed()
        composeRule.onNodeWithText("@maya").assertIsDisplayed()

        uiState = SearchUiState(
            query = "#outdoors",
            hasSearched = true,
            hashtagResults = listOf(samplePost),
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Nature walk #outdoors").performClick()
        assertEquals("p1", clickedPostId)

        uiState = SearchUiState(
            query = "#outdoors",
            hasSearched = true,
            hashtagResults = emptyList(),
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No posts for #outdoors").assertIsDisplayed()
    }

    @Test
    fun profileScreen_switchesBetweenPostsAndSavedTabs() {
        val user = User(
            uid = "u1",
            email = "alex@example.com",
            username = "alex",
            displayName = "Alex",
            postsCount = 1,
            followersCount = 5,
            followingCount = 2,
        )
        val ownPost = Post(
            id = "own-1",
            authorId = "u1",
            caption = "My photo",
            photoUrl = "https://example.invalid/own.jpg",
        )
        val savedPost = Post(
            id = "saved-1",
            authorId = "u2",
            caption = "Saved inspiration",
            photoUrl = "https://example.invalid/saved.jpg",
        )
        var state by mutableStateOf(
            ProfileUiState(
                isLoading = false,
                user = user,
                posts = listOf(ownPost),
                savedPosts = emptyList(),
                selectedTab = ProfileTab.POSTS,
                isOwnProfile = true,
            ),
        )

        composeRule.setContent {
            TimeHopTheme {
                ProfileScreen(
                    uiState = state,
                    onSelectTab = { tab -> state = state.copy(selectedTab = tab) },
                )
            }
        }

        composeRule.onNodeWithText("@alex").assertIsDisplayed()
        composeRule.onNodeWithText("Edit profile").assertIsDisplayed()

        composeRule.onNodeWithText("Saved").performClick()
        assertEquals(ProfileTab.SAVED, state.selectedTab)
        composeRule.onNodeWithText("No saved posts yet").assertIsDisplayed()

        state = state.copy(savedPosts = listOf(savedPost))
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No saved posts yet").assertDoesNotExist()
    }

    @Test
    fun activityNotificationsAndDarkSettings_renderEventsAndSecurityFlows() {
        val notifications = listOf(
            ActivityNotification(
                id = "n1",
                recipientId = "u1",
                actorId = "u2",
                type = ActivityType.LIKE,
                postId = "p1",
                actorUsername = "maya",
                actorDisplayName = "Maya",
            ),
            ActivityNotification(
                id = "n2",
                recipientId = "u1",
                actorId = "u3",
                type = ActivityType.FOLLOW,
                actorUsername = "sam",
                actorDisplayName = "Sam",
            ),
        )
        var showSettings by mutableStateOf(false)
        var settingsState by mutableStateOf(
            SettingsUiState(
                isLoading = false,
                user = User(
                    uid = "u1",
                    email = "alex@example.com",
                    username = "alex",
                    displayName = "Alex",
                ),
                themePreference = ThemePreference.DARK,
                securityStatus = AccountSecurityStatus(
                    email = "alex@example.com",
                    isEmailVerified = false,
                    hasPasswordProvider = true,
                ),
            ),
        )

        composeRule.setContent {
            TimeHopTheme(themePreference = ThemePreference.DARK) {
                if (!showSettings) {
                    NotificationsScreen(
                        uiState = NotificationsUiState(
                            isLoading = false,
                            notifications = notifications,
                        ),
                    )
                } else {
                    SettingsScreen(
                        uiState = settingsState,
                        isPushPermissionGranted = true,
                        onChangePasswordClick = {
                            settingsState = settingsState.copy(isChangePasswordOpen = true)
                        },
                        onDeleteAccountClick = {
                            settingsState = settingsState.copy(isDeleteAccountOpen = true)
                        },
                    )
                }
            }
        }

        composeRule.onNodeWithText("Activity").assertIsDisplayed()
        composeRule.onNodeWithText("liked your post", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("started following you", substring = true).assertIsDisplayed()

        showSettings = true
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Settings").assertIsDisplayed()
        composeRule.onNodeWithText("Appearance").assertIsDisplayed()
        composeRule.onNodeWithText("Verify email address").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Change password").performScrollTo().performClick()
        assertTrue(settingsState.isChangePasswordOpen)

        composeRule.onNodeWithText("Delete account").performScrollTo().performClick()
        assertTrue(settingsState.isDeleteAccountOpen)
    }

    @Test
    fun splashScreen_displaysBrandLogoAndTagline() {
        composeRule.setContent {
            TimeHopTheme {
                TimeHopSplashScreen()
            }
        }

        composeRule.onNodeWithContentDescription("TimeHop logo").assertIsDisplayed()
        composeRule.onNodeWithText("Share moments • Connect anytime").assertIsDisplayed()
        composeRule.onAllNodesWithText("TimeHop")[0].assertIsDisplayed()
    }
}
