package sk.sksv.timepassapp.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Search
import androidx.compose.ui.graphics.vector.ImageVector
import sk.sksv.timepassapp.R

/** Top-level bottom navigation tabs for the TimeHop app shell. */
enum class TopLevelDestination(
    val route: String,
    @param:StringRes val labelResId: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME(
        route = "home",
        labelResId = R.string.nav_home,
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
    ),
    SEARCH(
        route = "search",
        labelResId = R.string.nav_search,
        selectedIcon = Icons.Filled.Search,
        unselectedIcon = Icons.Outlined.Search,
    ),
    REELS(
        route = "reels",
        labelResId = R.string.nav_reels,
        selectedIcon = Icons.Filled.PlayCircle,
        unselectedIcon = Icons.Outlined.PlayCircle,
    ),
    CREATE(
        route = "create",
        labelResId = R.string.nav_create,
        selectedIcon = Icons.Filled.AddBox,
        unselectedIcon = Icons.Outlined.AddBox,
    ),
    PROFILE(
        route = "profile",
        labelResId = R.string.nav_profile,
        selectedIcon = Icons.Filled.Person,
        unselectedIcon = Icons.Outlined.Person,
    ),
}

/** Secondary routes pushed on top of the main TimeHop tabs. */
object AppRoutes {
    const val EDIT_PROFILE = "edit_profile"
    const val SETTINGS = "settings"
    const val NOTIFICATIONS = "notifications"
    const val USER_PROFILE_ARG = "userId"
    const val USER_PROFILE = "profile/{$USER_PROFILE_ARG}"
    const val FOLLOW_LIST_TYPE_ARG = "listType"
    const val FOLLOW_LIST = "follow_list/{$USER_PROFILE_ARG}/{$FOLLOW_LIST_TYPE_ARG}"
    const val POST_ID_ARG = "postId"
    const val POST_DETAIL = "post/{$POST_ID_ARG}"
    const val COMMENTS = "post/{$POST_ID_ARG}/comments"
    const val HASHTAG_ARG = "tag"
    const val HASHTAG_EXPLORE = "explore/{$HASHTAG_ARG}"
    const val STORY_AUTHOR_ARG = "storyAuthorId"
    const val STORY_VIEWER = "stories/{$STORY_AUTHOR_ARG}"
    const val INBOX = "inbox"
    const val CHAT_ID_ARG = "chatId"
    const val CHAT_OTHER_UID_ARG = "otherUid"
    const val CHAT_THREAD = "chat/{$CHAT_ID_ARG}/{$CHAT_OTHER_UID_ARG}"
    const val MENTION_USERNAME_ARG = "mentionUsername"
    const val MENTION_PROFILE = "profile_mention/{$MENTION_USERNAME_ARG}"

    fun userProfile(userId: String): String = "profile/$userId"
    fun userProfileByMention(username: String): String =
        "profile_mention/${username.trim().removePrefix("@")}"
    fun followList(userId: String, listType: String): String = "follow_list/$userId/$listType"
    fun postDetail(postId: String): String = "post/$postId"
    fun comments(postId: String): String = "post/$postId/comments"
    fun hashtagExplore(tag: String): String = "explore/$tag"
    fun storyViewer(authorId: String): String = "stories/$authorId"
    fun chatThread(chatId: String, otherUid: String): String = "chat/$chatId/$otherUid"
}
