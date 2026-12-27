package sk.sksv.timepassapp.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import sk.sksv.timepassapp.feature.chat.ui.ChatThreadRoute
import sk.sksv.timepassapp.feature.chat.ui.InboxRoute
import sk.sksv.timepassapp.feature.create.ui.CreatePostRoute
import sk.sksv.timepassapp.feature.home.ui.HomeRoute
import sk.sksv.timepassapp.feature.notifications.ui.NotificationsRoute
import sk.sksv.timepassapp.feature.post.ui.CommentsRoute
import sk.sksv.timepassapp.feature.post.ui.PostDetailRoute
import sk.sksv.timepassapp.feature.profile.ui.EditProfileRoute
import sk.sksv.timepassapp.feature.profile.ui.FollowListRoute
import sk.sksv.timepassapp.feature.profile.ui.FollowListType
import sk.sksv.timepassapp.feature.profile.ui.ProfileRoute
import sk.sksv.timepassapp.feature.profile.ui.SettingsRoute
import sk.sksv.timepassapp.feature.reels.ui.ReelsRoute
import sk.sksv.timepassapp.feature.search.ui.HashtagExploreRoute
import sk.sksv.timepassapp.feature.search.ui.SearchRoute
import sk.sksv.timepassapp.feature.stories.ui.StoryViewerRoute

/** Navigation graph hosting the four top-level tabs and profile/post sub-routes. */
@Composable
fun TimeHopNavHost(
    navController: NavHostController,
    currentUserId: String,
    onSignOut: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val navigateToFollowList: (String, FollowListType) -> Unit = { uid, type ->
        navController.navigate(AppRoutes.followList(uid, type.name)) {
            launchSingleTop = true
        }
    }
    val navigateToPostDetail: (String) -> Unit = { postId ->
        navController.navigate(AppRoutes.postDetail(postId)) {
            launchSingleTop = true
        }
    }
    val navigateToComments: (String) -> Unit = { postId ->
        navController.navigate(AppRoutes.comments(postId)) {
            launchSingleTop = true
        }
    }
    val navigateToUserProfile: (String) -> Unit = { userId ->
        navController.navigate(AppRoutes.userProfile(userId)) {
            launchSingleTop = true
        }
    }
    val navigateToUserMention: (String) -> Unit = { username ->
        navController.navigate(AppRoutes.userProfileByMention(username)) {
            launchSingleTop = true
        }
    }
    val navigateToEditProfile: () -> Unit = {
        navController.navigate(AppRoutes.EDIT_PROFILE) {
            launchSingleTop = true
        }
    }
    val navigateToSettings: () -> Unit = {
        navController.navigate(AppRoutes.SETTINGS) {
            launchSingleTop = true
        }
    }
    val navigateToNotifications: () -> Unit = {
        navController.navigate(AppRoutes.NOTIFICATIONS) {
            launchSingleTop = true
        }
    }
    val navigateToHashtagExplore: (String) -> Unit = { tag ->
        navController.navigate(AppRoutes.hashtagExplore(tag)) {
            launchSingleTop = true
        }
    }
    val navigateToStoryViewer: (String) -> Unit = { authorId ->
        navController.navigate(AppRoutes.storyViewer(authorId)) {
            launchSingleTop = true
        }
    }
    val navigateToInbox: () -> Unit = {
        navController.navigate(AppRoutes.INBOX) {
            launchSingleTop = true
        }
    }
    val navigateToChatThread: (String, String) -> Unit = { chatId, otherUid ->
        navController.navigate(AppRoutes.chatThread(chatId, otherUid)) {
            launchSingleTop = true
        }
    }
    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    NavHost(
        navController = navController,
        startDestination = TopLevelDestination.HOME.route,
        modifier = modifier,
    ) {
        composable(TopLevelDestination.HOME.route) {
            HomeRoute(
                viewerUid = currentUserId,
                onAuthorClick = navigateToUserProfile,
                onPostClick = navigateToPostDetail,
                onCommentClick = navigateToComments,
                onHashtagClick = navigateToHashtagExplore,
                onMentionClick = navigateToUserMention,
                onFindPeopleClick = { navigateToTab(TopLevelDestination.SEARCH.route) },
                onNotificationsClick = navigateToNotifications,
                onInboxClick = navigateToInbox,
                onOpenStoryGroup = navigateToStoryViewer,
            )
        }
        composable(TopLevelDestination.SEARCH.route) {
            SearchRoute(
                viewerUid = currentUserId,
                onUserClick = navigateToUserProfile,
                onPostClick = navigateToPostDetail,
            )
        }
        composable(TopLevelDestination.REELS.route) {
            ReelsRoute(
                viewerUid = currentUserId,
                onAuthorClick = navigateToUserProfile,
                onCommentClick = navigateToComments,
                onHashtagClick = navigateToHashtagExplore,
                onMentionClick = navigateToUserMention,
            )
        }
        composable(TopLevelDestination.CREATE.route) {
            CreatePostRoute(
                currentUserId = currentUserId,
                onPostCreated = { navigateToTab(TopLevelDestination.PROFILE.route) },
            )
        }
        composable(TopLevelDestination.PROFILE.route) {
            ProfileRoute(
                targetUid = currentUserId,
                viewerUid = currentUserId,
                onEditProfileClick = navigateToEditProfile,
                onFollowersClick = { uid -> navigateToFollowList(uid, FollowListType.FOLLOWERS) },
                onFollowingClick = { uid -> navigateToFollowList(uid, FollowListType.FOLLOWING) },
                onPostClick = navigateToPostDetail,
                onOpenChat = navigateToChatThread,
                onSettingsClick = navigateToSettings,
            )
        }
        composable(AppRoutes.EDIT_PROFILE) {
            EditProfileRoute(
                currentUid = currentUserId,
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(AppRoutes.SETTINGS) {
            SettingsRoute(
                currentUid = currentUserId,
                onEditProfileClick = navigateToEditProfile,
                onSignOut = onSignOut,
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(AppRoutes.NOTIFICATIONS) {
            NotificationsRoute(
                viewerUid = currentUserId,
                onUserClick = navigateToUserProfile,
                onPostClick = navigateToPostDetail,
                onCommentsClick = navigateToComments,
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(
            route = AppRoutes.USER_PROFILE,
            arguments = listOf(navArgument(AppRoutes.USER_PROFILE_ARG) { type = NavType.StringType }),
        ) { backStackEntry ->
            val targetUid = backStackEntry.arguments?.getString(AppRoutes.USER_PROFILE_ARG).orEmpty()
            ProfileRoute(
                targetUid = targetUid,
                viewerUid = currentUserId,
                onEditProfileClick = navigateToEditProfile,
                onFollowersClick = { uid -> navigateToFollowList(uid, FollowListType.FOLLOWERS) },
                onFollowingClick = { uid -> navigateToFollowList(uid, FollowListType.FOLLOWING) },
                onPostClick = navigateToPostDetail,
                onOpenChat = navigateToChatThread,
                onSettingsClick = navigateToSettings,
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(
            route = AppRoutes.MENTION_PROFILE,
            arguments = listOf(navArgument(AppRoutes.MENTION_USERNAME_ARG) { type = NavType.StringType }),
        ) { backStackEntry ->
            val mentionUsername = backStackEntry.arguments?.getString(AppRoutes.MENTION_USERNAME_ARG).orEmpty()
            ProfileRoute(
                targetUsername = mentionUsername,
                viewerUid = currentUserId,
                onEditProfileClick = navigateToEditProfile,
                onFollowersClick = { uid -> navigateToFollowList(uid, FollowListType.FOLLOWERS) },
                onFollowingClick = { uid -> navigateToFollowList(uid, FollowListType.FOLLOWING) },
                onPostClick = navigateToPostDetail,
                onOpenChat = navigateToChatThread,
                onSettingsClick = navigateToSettings,
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(
            route = AppRoutes.FOLLOW_LIST,
            arguments = listOf(
                navArgument(AppRoutes.USER_PROFILE_ARG) { type = NavType.StringType },
                navArgument(AppRoutes.FOLLOW_LIST_TYPE_ARG) { type = NavType.StringType },
            ),
        ) { backStackEntry ->
            val targetUid = backStackEntry.arguments?.getString(AppRoutes.USER_PROFILE_ARG).orEmpty()
            val typeArg = backStackEntry.arguments?.getString(AppRoutes.FOLLOW_LIST_TYPE_ARG)
            val listType = FollowListType.entries.firstOrNull { it.name == typeArg }
                ?: FollowListType.FOLLOWERS
            FollowListRoute(
                targetUid = targetUid,
                listType = listType,
                onUserClick = navigateToUserProfile,
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(
            route = AppRoutes.POST_DETAIL,
            arguments = listOf(navArgument(AppRoutes.POST_ID_ARG) { type = NavType.StringType }),
        ) { backStackEntry ->
            val postId = backStackEntry.arguments?.getString(AppRoutes.POST_ID_ARG).orEmpty()
            PostDetailRoute(
                postId = postId,
                viewerUid = currentUserId,
                onAuthorClick = navigateToUserProfile,
                onCommentClick = navigateToComments,
                onHashtagClick = navigateToHashtagExplore,
                onMentionClick = navigateToUserMention,
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(
            route = AppRoutes.HASHTAG_EXPLORE,
            arguments = listOf(navArgument(AppRoutes.HASHTAG_ARG) { type = NavType.StringType }),
        ) { backStackEntry ->
            val tag = backStackEntry.arguments?.getString(AppRoutes.HASHTAG_ARG).orEmpty()
            HashtagExploreRoute(
                hashtag = tag,
                onPostClick = navigateToPostDetail,
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(
            route = AppRoutes.STORY_VIEWER,
            arguments = listOf(navArgument(AppRoutes.STORY_AUTHOR_ARG) { type = NavType.StringType }),
        ) { backStackEntry ->
            val authorId = backStackEntry.arguments?.getString(AppRoutes.STORY_AUTHOR_ARG).orEmpty()
            StoryViewerRoute(
                viewerUid = currentUserId,
                initialAuthorId = authorId,
                onAuthorClick = navigateToUserProfile,
                onClose = { navController.popBackStack() },
            )
        }
        composable(AppRoutes.INBOX) {
            InboxRoute(
                viewerUid = currentUserId,
                onOpenChat = navigateToChatThread,
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(
            route = AppRoutes.CHAT_THREAD,
            arguments = listOf(
                navArgument(AppRoutes.CHAT_ID_ARG) { type = NavType.StringType },
                navArgument(AppRoutes.CHAT_OTHER_UID_ARG) { type = NavType.StringType },
            ),
        ) { backStackEntry ->
            val chatId = backStackEntry.arguments?.getString(AppRoutes.CHAT_ID_ARG).orEmpty()
            val otherUid = backStackEntry.arguments?.getString(AppRoutes.CHAT_OTHER_UID_ARG).orEmpty()
            ChatThreadRoute(
                chatId = chatId,
                viewerUid = currentUserId,
                otherUid = otherUid,
                onAuthorClick = navigateToUserProfile,
                onPostClick = navigateToPostDetail,
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(
            route = AppRoutes.COMMENTS,
            arguments = listOf(navArgument(AppRoutes.POST_ID_ARG) { type = NavType.StringType }),
        ) { backStackEntry ->
            val postId = backStackEntry.arguments?.getString(AppRoutes.POST_ID_ARG).orEmpty()
            CommentsRoute(
                postId = postId,
                viewerUid = currentUserId,
                onAuthorClick = navigateToUserProfile,
                onMentionClick = navigateToUserMention,
                onNavigateBack = { navController.popBackStack() },
            )
        }
    }
}
