package sk.sksv.timepassapp.feature.profile.ui

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.chat.FakeChatRepository
import sk.sksv.timepassapp.feature.chat.domain.usecase.GetOrCreateChatUseCase
import sk.sksv.timepassapp.feature.create.FakePostRepository
import sk.sksv.timepassapp.feature.notifications.FakeNotificationRepository
import sk.sksv.timepassapp.feature.notifications.domain.usecase.CreateActivityNotificationUseCase
import sk.sksv.timepassapp.feature.post.FakeBookmarkRepository
import sk.sksv.timepassapp.feature.post.domain.usecase.GetSavedPostsUseCase
import sk.sksv.timepassapp.feature.profile.FakeFollowRepository
import sk.sksv.timepassapp.feature.profile.FakeProfileRepository
import sk.sksv.timepassapp.feature.profile.domain.usecase.GetFollowersUseCase
import sk.sksv.timepassapp.feature.profile.domain.usecase.GetFollowingUseCase
import sk.sksv.timepassapp.feature.profile.domain.usecase.GetUserPostsUseCase
import sk.sksv.timepassapp.feature.profile.domain.usecase.GetUserProfileUseCase
import sk.sksv.timepassapp.feature.profile.domain.usecase.ObserveFollowStatusUseCase
import sk.sksv.timepassapp.feature.profile.domain.usecase.ToggleFollowUseCase
import sk.sksv.timepassapp.feature.profile.domain.usecase.UpdateProfileUseCase
import sk.sksv.timepassapp.feature.profile.domain.usecase.UploadProfilePhotoUseCase
import sk.sksv.timepassapp.feature.safety.FakeSafetyRepository
import sk.sksv.timepassapp.feature.safety.domain.usecase.ObserveBlockedUserIdsUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ToggleBlockUserUseCase
import sk.sksv.timepassapp.feature.search.FakeSearchRepository
import sk.sksv.timepassapp.feature.search.domain.usecase.GetUserByUsernameUseCase
import sk.sksv.timepassapp.testing.MainDispatcherRule

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileAndEditProfileViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val sampleUser = User(
        uid = "u1",
        email = "alex@example.com",
        username = "alex",
        displayName = "Alex",
        bio = "Hello",
        postsCount = 4,
        followersCount = 10,
        followingCount = 8,
    )

    @Test
    fun profileViewModel_loadsOwnAndOtherProfilesAndTogglesFollow() = runTest {
        val otherUser = sampleUser.copy(uid = "u2", username = "maya", displayName = "Maya")
        val profileRepo = FakeProfileRepository(sampleUser).apply { putUser(otherUser) }
        val followRepo = FakeFollowRepository(mapOf(sampleUser.uid to sampleUser, otherUser.uid to otherUser))
        val savedPost = Post(id = "p3", authorId = "u2", caption = "Maya post", photoUrl = "data:image/jpeg;base64,p3", createdAtMillis = 300L)
        val postRepo = FakePostRepository().apply {
            seedPosts(
                Post(id = "p1", authorId = "u1", caption = "Older", photoUrl = "data:image/jpeg;base64,p1", createdAtMillis = 100L),
                Post(id = "p2", authorId = "u1", caption = "Newer", photoUrl = "data:image/jpeg;base64,p2", createdAtMillis = 200L),
                savedPost,
            )
        }
        val bookmarkRepo = FakeBookmarkRepository(
            postLookup = { id -> if (id == "p3") savedPost else null },
        ).apply {
            seedSaved("u1", "p3")
        }
        val notificationRepo = FakeNotificationRepository()
        val chatRepo = FakeChatRepository()
        val safetyRepo = FakeSafetyRepository()
        val viewModel = ProfileViewModel(
            getUserProfileUseCase = GetUserProfileUseCase(profileRepo),
            observeFollowStatusUseCase = ObserveFollowStatusUseCase(followRepo),
            toggleFollowUseCase = ToggleFollowUseCase(followRepo),
            getUserPostsUseCase = GetUserPostsUseCase(postRepo),
            getSavedPostsUseCase = GetSavedPostsUseCase(bookmarkRepo),
            createActivityNotificationUseCase = CreateActivityNotificationUseCase(notificationRepo),
            getOrCreateChatUseCase = GetOrCreateChatUseCase(chatRepo),
            observeBlockedUserIdsUseCase = ObserveBlockedUserIdsUseCase(safetyRepo),
            toggleBlockUserUseCase = ToggleBlockUserUseCase(safetyRepo),
            getUserByUsernameUseCase = GetUserByUsernameUseCase(FakeSearchRepository(listOf(sampleUser, otherUser))),
        )

        viewModel.loadProfile(targetUid = "u1", viewerUid = "u1")
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.isOwnProfile)
        assertEquals(ProfileTab.POSTS, viewModel.uiState.value.selectedTab)
        assertEquals("alex", viewModel.uiState.value.user?.username)
        assertEquals(listOf("p2", "p1"), viewModel.uiState.value.posts.map { it.id })
        assertEquals(listOf("p3"), viewModel.uiState.value.savedPosts.map { it.id })

        viewModel.onSelectTab(ProfileTab.SAVED)
        assertEquals(ProfileTab.SAVED, viewModel.uiState.value.selectedTab)
        assertEquals(listOf("p3"), viewModel.uiState.value.displayedPosts.map { it.id })
        viewModel.onSelectTab(ProfileTab.POSTS)

        postRepo.deletePost(postId = "p2", requesterId = "u1")
        advanceUntilIdle()
        assertEquals(listOf("p1"), viewModel.uiState.value.posts.map { it.id })

        // Calling onToggleFollow on own profile does nothing
        viewModel.onToggleFollow()
        advanceUntilIdle()
        assertEquals(0, followRepo.toggleCalls)

        profileRepo.putUser(sampleUser.copy(bio = "Updated bio"))
        advanceUntilIdle()
        assertEquals("Updated bio", viewModel.uiState.value.user?.bio)

        viewModel.loadProfile(targetUid = "u2", viewerUid = "u1")
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isOwnProfile)
        assertEquals(ProfileTab.POSTS, viewModel.uiState.value.selectedTab)
        viewModel.onSelectTab(ProfileTab.SAVED)
        assertEquals(ProfileTab.POSTS, viewModel.uiState.value.selectedTab)
        assertFalse(viewModel.uiState.value.isFollowing)
        assertEquals("maya", viewModel.uiState.value.user?.username)

        viewModel.onToggleFollow()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isFollowing)
        assertNull(viewModel.uiState.value.actionError)

        followRepo.toggleError = "Network failed"
        viewModel.onToggleFollow()
        advanceUntilIdle()
        assertEquals("Network failed", viewModel.uiState.value.actionError)
    }

    @Test
    fun followListViewModel_loadsFollowersAndFollowingAndHandlesRetry() = runTest {
        val otherUser = sampleUser.copy(uid = "u2", username = "maya", displayName = "Maya")
        val followRepo = FakeFollowRepository(mapOf(sampleUser.uid to sampleUser, otherUser.uid to otherUser)).apply {
            seedFollow("u1", "u2")
            followersError = "Temporary failure"
        }
        val viewModel = FollowListViewModel(
            getFollowersUseCase = GetFollowersUseCase(followRepo),
            getFollowingUseCase = GetFollowingUseCase(followRepo),
        )

        viewModel.load(uid = "u2", type = FollowListType.FOLLOWERS)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals("Temporary failure", viewModel.uiState.value.errorMessage)

        followRepo.followersError = null
        viewModel.retry()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals(listOf(sampleUser), viewModel.uiState.value.users)

        val followingVm = FollowListViewModel(
            getFollowersUseCase = GetFollowersUseCase(followRepo),
            getFollowingUseCase = GetFollowingUseCase(followRepo),
        )
        followingVm.load(uid = "u1", type = FollowListType.FOLLOWING)
        advanceUntilIdle()
        assertEquals(listOf(otherUser), followingVm.uiState.value.users)
    }

    @Test
    fun editProfileViewModel_loadsInitialFieldsValidatesAndSavesWithPhoto() = runTest {
        val repo = FakeProfileRepository(sampleUser).apply {
            uploadedUrlToReturn = "https://cdn.example.com/u1/new-avatar.jpg"
        }
        val uploadUseCase = UploadProfilePhotoUseCase(repo)
        val viewModel = EditProfileViewModel(
            getUserProfileUseCase = GetUserProfileUseCase(repo),
            updateProfileUseCase = UpdateProfileUseCase(repo, uploadUseCase),
        )

        viewModel.loadInitialProfile("u1")
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals("Alex", viewModel.uiState.value.displayName)
        assertEquals("Hello", viewModel.uiState.value.bio)

        viewModel.onDisplayNameChanged("   ")
        viewModel.onSave()
        assertNotNull(viewModel.uiState.value.displayNameError)
        assertFalse(viewModel.uiState.value.isSaved)

        viewModel.onDisplayNameChanged("Alex K")
        viewModel.onBioChanged("Film & travel")
        viewModel.onPhotoSelected("content://media/photo1")
        viewModel.onSave()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isSaving)
        assertTrue(viewModel.uiState.value.isSaved)
        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals("https://cdn.example.com/u1/new-avatar.jpg", repo.lastUpdatedPhotoUrl)
    }

    @Test
    fun editProfileViewModel_acceptsCameraFileProviderUriAndSurfacesCameraErrors() = runTest {
        val repo = FakeProfileRepository(sampleUser).apply {
            uploadedUrlToReturn = "https://cdn.example.com/u1/camera-avatar.jpg"
        }
        val uploadUseCase = UploadProfilePhotoUseCase(repo)
        val viewModel = EditProfileViewModel(
            getUserProfileUseCase = GetUserProfileUseCase(repo),
            updateProfileUseCase = UpdateProfileUseCase(repo, uploadUseCase),
        )

        viewModel.loadInitialProfile("u1")
        advanceUntilIdle()

        viewModel.onPhotoCaptureFailed("No camera app found on this device")
        assertEquals("No camera app found on this device", viewModel.uiState.value.errorMessage)

        val cameraUri = "content://sk.sksv.timepassapp.fileprovider/camera_photos/capture_123.jpg"
        viewModel.onPhotoSelected(cameraUri)
        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals(cameraUri, viewModel.uiState.value.selectedPhotoUri)

        viewModel.onSave()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isSaved)
        assertEquals("https://cdn.example.com/u1/camera-avatar.jpg", repo.lastUpdatedPhotoUrl)
    }

    @Test
    fun profileViewModel_loadsByMentionUsernameAndTogglesBlock() = runTest {
        val otherUser = sampleUser.copy(uid = "u2", username = "maya", displayName = "Maya")
        val profileRepo = FakeProfileRepository(sampleUser).apply { putUser(otherUser) }
        val followRepo = FakeFollowRepository(mapOf(sampleUser.uid to sampleUser, otherUser.uid to otherUser))
        val safetyRepo = FakeSafetyRepository()
        val viewModel = ProfileViewModel(
            getUserProfileUseCase = GetUserProfileUseCase(profileRepo),
            observeFollowStatusUseCase = ObserveFollowStatusUseCase(followRepo),
            toggleFollowUseCase = ToggleFollowUseCase(followRepo),
            getUserPostsUseCase = GetUserPostsUseCase(FakePostRepository()),
            getSavedPostsUseCase = GetSavedPostsUseCase(FakeBookmarkRepository()),
            createActivityNotificationUseCase = CreateActivityNotificationUseCase(FakeNotificationRepository()),
            getOrCreateChatUseCase = GetOrCreateChatUseCase(FakeChatRepository()),
            getUserByUsernameUseCase = GetUserByUsernameUseCase(FakeSearchRepository(listOf(sampleUser, otherUser))),
            observeBlockedUserIdsUseCase = ObserveBlockedUserIdsUseCase(safetyRepo),
            toggleBlockUserUseCase = ToggleBlockUserUseCase(safetyRepo),
        )

        viewModel.loadProfileByUsername(username = "@maya", viewerUid = "u1")
        advanceUntilIdle()
        assertEquals("u2", viewModel.uiState.value.user?.uid)
        assertFalse(viewModel.uiState.value.isBlockedByViewer)

        viewModel.onToggleBlock()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isBlockedByViewer)

        viewModel.onToggleBlock()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isBlockedByViewer)
    }
}
