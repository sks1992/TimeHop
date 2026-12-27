package sk.sksv.timepassapp.feature.safety

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.model.DeepLinkTarget
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.ReportReason
import sk.sksv.timepassapp.core.model.ReportTargetType
import sk.sksv.timepassapp.core.model.TimeHopShareLinks
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.home.FakeHomeFeedRepository
import sk.sksv.timepassapp.feature.home.domain.usecase.GetHomeFeedUseCase
import sk.sksv.timepassapp.feature.home.domain.usecase.RefreshHomeFeedUseCase
import sk.sksv.timepassapp.feature.home.ui.HomeViewModel
import sk.sksv.timepassapp.feature.notifications.FakeNotificationRepository
import sk.sksv.timepassapp.feature.notifications.domain.usecase.CreateActivityNotificationUseCase
import sk.sksv.timepassapp.feature.notifications.domain.usecase.ObserveUnreadNotificationsCountUseCase
import sk.sksv.timepassapp.feature.post.FakeBookmarkRepository
import sk.sksv.timepassapp.feature.post.FakeLikeRepository
import sk.sksv.timepassapp.feature.post.domain.usecase.GetLikedPostIdsUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.GetSavedPostIdsUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ToggleLikeUseCase
import sk.sksv.timepassapp.feature.post.domain.usecase.ToggleSavePostUseCase
import sk.sksv.timepassapp.feature.profile.FakeFollowRepository
import sk.sksv.timepassapp.feature.profile.FakeProfileRepository
import sk.sksv.timepassapp.feature.profile.domain.usecase.GetUserProfileUseCase
import sk.sksv.timepassapp.feature.profile.domain.usecase.ToggleFollowUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ObserveBlockedUserIdsUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ObserveBlockedUsersUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ParseDeepLinkUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ReportContentUseCase
import sk.sksv.timepassapp.feature.safety.domain.usecase.ToggleBlockUserUseCase
import sk.sksv.timepassapp.feature.stories.FakeStoryRepository
import sk.sksv.timepassapp.feature.stories.domain.usecase.GetActiveStoriesUseCase
import sk.sksv.timepassapp.feature.stories.domain.usecase.PublishStoryUseCase
import sk.sksv.timepassapp.feature.chat.FakeChatRepository
import sk.sksv.timepassapp.feature.chat.domain.usecase.ObserveChatUnreadCountUseCase
import sk.sksv.timepassapp.feature.create.FakeMediaStorageRepository
import sk.sksv.timepassapp.feature.create.FakeUploadQueueRepository
import sk.sksv.timepassapp.feature.create.domain.usecase.ManagePendingUploadUseCase
import sk.sksv.timepassapp.feature.create.domain.usecase.ObservePendingUploadsUseCase
import sk.sksv.timepassapp.feature.create.domain.usecase.ValidateAndUploadMediaUseCase
import sk.sksv.timepassapp.testing.MainDispatcherRule

@OptIn(ExperimentalCoroutinesApi::class)
class SafetyAndDeepLinkTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val parseDeepLink = ParseDeepLinkUseCase()

    @Test
    fun parseDeepLink_mapsCustomSchemesAndHttpsAppLinks() {
        assertEquals(
            DeepLinkTarget.PostDetail("post_123"),
            parseDeepLink("timehop://post/post_123"),
        )
        assertEquals(
            DeepLinkTarget.PostDetail("post_456"),
            parseDeepLink(TimeHopShareLinks.postShareUrl("post_456")),
        )
        assertEquals(
            DeepLinkTarget.UserProfile("uid_789"),
            parseDeepLink("timehop://user/uid_789"),
        )
        assertEquals(
            DeepLinkTarget.UserProfile("uid_789"),
            parseDeepLink("https://www.timehop.app/user/uid_789"),
        )
        assertEquals(
            DeepLinkTarget.UserMention("maya_r"),
            parseDeepLink("https://timehop.app/@maya_r"),
        )
        assertEquals(
            DeepLinkTarget.UserMention("maya_r"),
            parseDeepLink("timehop://u/@maya_r"),
        )
        assertNull(parseDeepLink("https://otherdomain.example/post/1"))
        assertNull(parseDeepLink("   "))
        assertNull(parseDeepLink(null))
    }

    @Test
    fun toggleBlockAndReportUseCases_validateInputsAndPersist() = runTest {
        val repo = FakeSafetyRepository(
            knownUsers = mapOf("u2" to User(uid = "u2", email = "u2@x.com", username = "maya", displayName = "Maya")),
        )
        val toggleBlock = ToggleBlockUserUseCase(repo)
        val observeIds = ObserveBlockedUserIdsUseCase(repo)
        val observeUsers = ObserveBlockedUsersUseCase(repo)
        val reportContent = ReportContentUseCase(repo)

        val selfBlock = toggleBlock(viewerUid = "u1", targetUid = "u1", block = true)
        assertTrue(selfBlock is AppResult.Error)

        val blocked = toggleBlock(viewerUid = "u1", targetUid = "u2", block = true)
        assertEquals(AppResult.Success(true), blocked)
        assertEquals(setOf("u2"), observeIds("u1").first())

        val unblocked = toggleBlock(viewerUid = "u1", targetUid = "u2", block = false)
        assertEquals(AppResult.Success(false), unblocked)
        assertEquals(AppResult.Success(emptyList<sk.sksv.timepassapp.core.model.BlockedUser>()), observeUsers("u1").first())

        val tooLongDetails = reportContent(
            reporterId = "u1",
            targetType = ReportTargetType.POST,
            targetId = "p1",
            reason = ReportReason.SPAM,
            details = "a".repeat(ReportContentUseCase.MAX_DETAILS_LENGTH + 1),
        )
        assertTrue(tooLongDetails is AppResult.Error)

        val validReport = reportContent(
            reporterId = "u1",
            targetType = ReportTargetType.COMMENT,
            targetId = "p1/c1",
            targetAuthorId = "u2",
            reason = ReportReason.HARASSMENT,
            details = "  Abusive reply  ",
        )
        assertTrue(validReport is AppResult.Success)
        assertEquals(1, repo.submittedReports.size)
        assertEquals("Abusive reply", repo.submittedReports.first().details)
        assertEquals(ReportTargetType.COMMENT, repo.submittedReports.first().targetType)
    }

    @Test
    fun homeViewModel_blocksAuthorLive_andFiltersFeedImmediately() = runTest {
        val u1 = User(uid = "u1", email = "u1@x.com", username = "alex", displayName = "Alex")
        val u2 = User(uid = "u2", email = "u2@x.com", username = "maya", displayName = "Maya")
        val u3 = User(uid = "u3", email = "u3@x.com", username = "sam", displayName = "Sam")
        val feedRepo = FakeHomeFeedRepository().apply {
            seedFeed(
                followedUserIds = setOf("u2", "u3"),
                posts = listOf(
                    Post(id = "p2", authorId = "u2", authorUsername = "maya", caption = "Maya post", photoUrl = "img2", createdAtMillis = 200L),
                    Post(id = "p3", authorId = "u3", authorUsername = "sam", caption = "Sam post", photoUrl = "img3", createdAtMillis = 100L),
                ),
            )
        }
        val safetyRepo = FakeSafetyRepository(mapOf("u2" to u2, "u3" to u3))
        val followRepo = FakeFollowRepository(mapOf("u1" to u1, "u2" to u2, "u3" to u3))
        val vm = HomeViewModel(
            getHomeFeedUseCase = GetHomeFeedUseCase(feedRepo),
            refreshHomeFeedUseCase = RefreshHomeFeedUseCase(feedRepo),
            getLikedPostIdsUseCase = GetLikedPostIdsUseCase(FakeLikeRepository()),
            toggleLikeUseCase = ToggleLikeUseCase(FakeLikeRepository()),
            getSavedPostIdsUseCase = GetSavedPostIdsUseCase(FakeBookmarkRepository()),
            toggleSavePostUseCase = ToggleSavePostUseCase(FakeBookmarkRepository()),
            toggleFollowUseCase = ToggleFollowUseCase(followRepo),
            observeUnreadNotificationsCountUseCase = ObserveUnreadNotificationsCountUseCase(FakeNotificationRepository()),
            createActivityNotificationUseCase = CreateActivityNotificationUseCase(FakeNotificationRepository()),
            getActiveStoriesUseCase = GetActiveStoriesUseCase(FakeStoryRepository()),
            validateAndUploadMediaUseCase = ValidateAndUploadMediaUseCase(FakeMediaStorageRepository()),
            publishStoryUseCase = PublishStoryUseCase(FakeStoryRepository()),
            getUserProfileUseCase = GetUserProfileUseCase(FakeProfileRepository(u1)),
            observeChatUnreadCountUseCase = ObserveChatUnreadCountUseCase(FakeChatRepository()),
            observePendingUploadsUseCase = ObservePendingUploadsUseCase(FakeUploadQueueRepository()),
            managePendingUploadUseCase = ManagePendingUploadUseCase(FakeUploadQueueRepository()),
            observeBlockedUserIdsUseCase = ObserveBlockedUserIdsUseCase(safetyRepo),
            toggleBlockUserUseCase = ToggleBlockUserUseCase(safetyRepo),
            reportContentUseCase = ReportContentUseCase(safetyRepo),
        )

        vm.onScreenEntered("u1")
        advanceUntilIdle()
        assertEquals(listOf("p2", "p3"), vm.uiState.value.items.map { it.post.id })

        vm.onOpenBlockAuthor("u2", "maya")
        vm.onConfirmBlockAuthor()
        advanceUntilIdle()

        assertEquals(listOf("p3"), vm.uiState.value.items.map { it.post.id })
        assertEquals("Blocked @maya", vm.uiState.value.actionFeedback)
    }
}
