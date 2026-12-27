package sk.sksv.timepassapp.feature.home.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sk.sksv.timepassapp.core.designsystem.component.HomeFeedSkeleton
import sk.sksv.timepassapp.core.designsystem.component.TimeHopTopBar
import sk.sksv.timepassapp.core.designsystem.component.rememberPostMediaSourceController
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopCoral
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.ReportReason
import sk.sksv.timepassapp.core.model.TimeHopShareLinks
import sk.sksv.timepassapp.feature.chat.ui.SendPostModalSheet
import sk.sksv.timepassapp.feature.create.ui.PendingUploadsBanner
import sk.sksv.timepassapp.feature.home.domain.model.FeedSectionType
import sk.sksv.timepassapp.feature.post.ui.components.PostCardContent
import sk.sksv.timepassapp.feature.safety.ui.BlockUserConfirmDialog
import sk.sksv.timepassapp.feature.safety.ui.ReportContentDialog
import sk.sksv.timepassapp.feature.safety.ui.shareTimeHopLink
import sk.sksv.timepassapp.feature.stories.ui.HomeStoriesSection

@Composable
fun HomeRoute(
    viewerUid: String,
    onAuthorClick: (String) -> Unit,
    onPostClick: (String) -> Unit,
    onCommentClick: (String) -> Unit,
    onFindPeopleClick: () -> Unit,
    onHashtagClick: (String) -> Unit = {},
    onMentionClick: (String) -> Unit = {},
    onNotificationsClick: () -> Unit = {},
    onInboxClick: () -> Unit = {},
    onOpenStoryGroup: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    LaunchedEffect(viewerUid) {
        viewModel.onScreenEntered(viewerUid)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    HomeScreen(
        viewerUid = viewerUid,
        uiState = uiState,
        onRefresh = viewModel::refresh,
        onRetry = viewModel::retry,
        onLoadMore = viewModel::loadMore,
        onToggleLike = viewModel::onToggleLike,
        onDoubleTapLike = viewModel::onDoubleTapLike,
        onToggleSave = viewModel::onToggleSave,
        onToggleFollowAuthor = viewModel::onToggleFollowAuthor,
        onUploadStory = viewModel::onUploadStory,
        onStoryPickerError = viewModel::onStoryPickerError,
        onDismissStoryError = viewModel::onDismissStoryError,
        onRetryPendingUpload = viewModel::onRetryPendingUpload,
        onCancelOrDismissPendingUpload = viewModel::onCancelOrDismissPendingUpload,
        onOpenStoryGroup = onOpenStoryGroup,
        onOpenReportPost = viewModel::onOpenReportPost,
        onDismissReportPost = viewModel::onDismissReportPost,
        onSubmitPostReport = viewModel::onSubmitPostReport,
        onOpenBlockAuthor = viewModel::onOpenBlockAuthor,
        onDismissBlockAuthor = viewModel::onDismissBlockAuthor,
        onConfirmBlockAuthor = viewModel::onConfirmBlockAuthor,
        onDismissActionFeedback = viewModel::onDismissActionFeedback,
        onAuthorClick = onAuthorClick,
        onPostClick = onPostClick,
        onCommentClick = onCommentClick,
        onHashtagClick = onHashtagClick,
        onMentionClick = onMentionClick,
        onFindPeopleClick = onFindPeopleClick,
        onNotificationsClick = onNotificationsClick,
        onInboxClick = onInboxClick,
        modifier = modifier,
    )
}

/**
 * Home feed screen prioritizing followed users' posts first and blending suggested discovery
 * posts with inline follow actions so new users immediately see active content.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewerUid: String = "",
    uiState: HomeUiState = HomeUiState(),
    onRefresh: () -> Unit = {},
    onRetry: () -> Unit = {},
    onLoadMore: () -> Unit = {},
    onToggleLike: (String) -> Unit = {},
    onDoubleTapLike: (String) -> Unit = {},
    onToggleSave: (String) -> Unit = {},
    onToggleFollowAuthor: (String) -> Unit = {},
    onUploadStory: (String, MediaType?) -> Unit = { _, _ -> },
    onStoryPickerError: (String) -> Unit = {},
    onDismissStoryError: () -> Unit = {},
    onRetryPendingUpload: (String) -> Unit = {},
    onCancelOrDismissPendingUpload: (String) -> Unit = {},
    onOpenStoryGroup: (String) -> Unit = {},
    onOpenReportPost: (Post) -> Unit = {},
    onDismissReportPost: () -> Unit = {},
    onSubmitPostReport: (ReportReason, String) -> Unit = { _, _ -> },
    onOpenBlockAuthor: (String, String) -> Unit = { _, _ -> },
    onDismissBlockAuthor: () -> Unit = {},
    onConfirmBlockAuthor: () -> Unit = {},
    onDismissActionFeedback: () -> Unit = {},
    onAuthorClick: (String) -> Unit = {},
    onPostClick: (String) -> Unit = {},
    onCommentClick: (String) -> Unit = {},
    onHashtagClick: (String) -> Unit = {},
    onMentionClick: (String) -> Unit = {},
    onFindPeopleClick: () -> Unit = {},
    onNotificationsClick: () -> Unit = {},
    onInboxClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var postIdToShare by remember { mutableStateOf<String?>(null) }
    val storyMediaController = rememberPostMediaSourceController(
        sheetTitle = "Add to Your Story",
        onMediaSelected = { uriString, requestedType ->
            onUploadStory(uriString, requestedType)
        },
        onMultipleMediaSelected = { uriStrings, _ ->
            uriStrings.firstOrNull()?.let { onUploadStory(it, null) }
        },
        onError = onStoryPickerError,
    )
    val listState = rememberLazyListState()
    val shouldLoadMore by remember(uiState.items.size, uiState.hasMore, uiState.isLoadingMore, uiState.isRefreshing) {
        derivedStateOf {
            if (!uiState.hasMore || uiState.isLoadingMore || uiState.isRefreshing || uiState.items.isEmpty()) {
                false
            } else {
                val lastVisibleIndex = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                lastVisibleIndex >= (uiState.items.lastIndex - LOAD_MORE_PREFETCH_THRESHOLD).coerceAtLeast(0)
            }
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            onLoadMore()
        }
    }

    val followingItems = remember(uiState.items) {
        uiState.items.filter { it.section == FeedSectionType.FOLLOWING }
    }
    val discoveryItems = remember(uiState.items) {
        uiState.items.filter { it.section == FeedSectionType.DISCOVERY }
    }
    val videoPostIds = remember(uiState.items) {
        uiState.items.filter { it.post.isVideo }.map { it.post.id }.toSet()
    }
    var isFeedMuted by rememberSaveable { mutableStateOf(true) }
    val activeVideoPostId by remember(videoPostIds) {
        derivedStateOf {
            if (videoPostIds.isEmpty()) {
                null
            } else {
                val layoutInfo = listState.layoutInfo
                val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
                layoutInfo.visibleItemsInfo
                    .filter { it.key in videoPostIds }
                    .minByOrNull { item ->
                        val itemCenter = item.offset + (item.size / 2)
                        kotlin.math.abs(itemCenter - viewportCenter)
                    }
                    ?.key as? String
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        TimeHopTopBar(
            title = "TimeHop",
            isWordmark = true,
            actions = {
                IconButton(onClick = onNotificationsClick) {
                    Box {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = "Activity notifications",
                        )
                        if (uiState.unreadNotificationsCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(TimeHopCoral),
                            )
                        }
                    }
                }
                IconButton(onClick = onInboxClick) {
                    Box {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Chat,
                            contentDescription = "Messages inbox",
                        )
                        if (uiState.unreadMessagesCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(TimeHopCoral),
                            )
                        }
                    }
                }
            },
        )

        PendingUploadsBanner(
            uploads = uiState.pendingUploads,
            onRetry = onRetryPendingUpload,
            onCancelOrDismiss = onCancelOrDismissPendingUpload,
        )

        val feedback = uiState.actionFeedback
        if (feedback != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onDismissActionFeedback),
            ) {
                Text(
                    text = feedback,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }

        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when {
                uiState.isLoading && !uiState.hasLoadedOnce -> {
                    HomeFeedSkeleton()
                }
                uiState.errorMessage != null && uiState.items.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = uiState.errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        TextButton(onClick = onRetry) {
                            Text(text = "Retry", color = TimeHopCoral)
                        }
                    }
                }
                uiState.items.isEmpty() -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        HomeStoriesSection(
                            viewerUid = viewerUid,
                            viewerDisplayName = uiState.viewerDisplayName,
                            viewerPhotoUrl = uiState.viewerPhotoUrl,
                            storyGroups = uiState.storyGroups,
                            storyUploadProgress = uiState.storyUploadProgress,
                            storyUploadError = uiState.storyUploadError,
                            onDismissStoryError = onDismissStoryError,
                            onAddStoryClick = storyMediaController.openSourceSheet,
                            onOpenStoryGroup = onOpenStoryGroup,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        ) {
                            HomeEmptyState(
                                icon = Icons.Outlined.Home,
                                title = "Welcome to TimeHop",
                                subtitle = "Follow people to see their photos here.",
                                actionLabel = "Find people",
                                onActionClick = onFindPeopleClick,
                            )
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 16.dp),
                    ) {
                        item(key = "stories-bar") {
                            HomeStoriesSection(
                                viewerUid = viewerUid,
                                viewerDisplayName = uiState.viewerDisplayName,
                                viewerPhotoUrl = uiState.viewerPhotoUrl,
                                storyGroups = uiState.storyGroups,
                                storyUploadProgress = uiState.storyUploadProgress,
                                storyUploadError = uiState.storyUploadError,
                                onDismissStoryError = onDismissStoryError,
                                onAddStoryClick = storyMediaController.openSourceSheet,
                                onOpenStoryGroup = onOpenStoryGroup,
                            )
                        }

                        if (uiState.errorMessage != null) {
                            item(key = "refresh-error") {
                                Text(
                                    text = uiState.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                            }
                        }

                        items(
                            items = followingItems,
                            key = { it.post.id },
                        ) { feedItem ->
                            HomeFeedPostItem(
                                viewerUid = viewerUid,
                                feedItem = feedItem,
                                uiState = uiState,
                                activeVideoPostId = activeVideoPostId,
                                isMuted = isFeedMuted,
                                onToggleMute = { isFeedMuted = !isFeedMuted },
                                onAuthorClick = onAuthorClick,
                                onToggleLike = onToggleLike,
                                onDoubleTapLike = onDoubleTapLike,
                                onToggleSave = onToggleSave,
                                onCommentClick = onCommentClick,
                                onShareClick = { postIdToShare = it },
                                onShareLinkClick = { post ->
                                    val handle = post.authorUsername.ifBlank {
                                        post.authorDisplayName.ifBlank { "user" }
                                    }
                                    val url = TimeHopShareLinks.postShareUrl(post.id)
                                    val body = buildString {
                                        append("Check out @$handle's post on TimeHop")
                                        if (post.caption.isNotBlank()) {
                                            append(": \"${post.caption.trim().take(120)}\"")
                                        }
                                        append("\n$url")
                                    }
                                    shareTimeHopLink(context, body, "Share post")
                                },
                                onReportPostClick = onOpenReportPost,
                                onBlockAuthorClick = onOpenBlockAuthor,
                                onPostClick = onPostClick,
                                onHashtagClick = onHashtagClick,
                                onMentionClick = onMentionClick,
                                onToggleFollowAuthor = onToggleFollowAuthor,
                            )
                        }

                        if (discoveryItems.isNotEmpty()) {
                            item(key = "discovery-section-header") {
                                DiscoverySectionHeader(
                                    hasFollowedPosts = followingItems.isNotEmpty(),
                                    onFindPeopleClick = onFindPeopleClick,
                                )
                            }

                            items(
                                items = discoveryItems,
                                key = { it.post.id },
                            ) { feedItem ->
                                HomeFeedPostItem(
                                    viewerUid = viewerUid,
                                    feedItem = feedItem,
                                    uiState = uiState,
                                    activeVideoPostId = activeVideoPostId,
                                    isMuted = isFeedMuted,
                                    onToggleMute = { isFeedMuted = !isFeedMuted },
                                    onAuthorClick = onAuthorClick,
                                    onToggleLike = onToggleLike,
                                    onDoubleTapLike = onDoubleTapLike,
                                    onToggleSave = onToggleSave,
                                    onCommentClick = onCommentClick,
                                    onShareClick = { postIdToShare = it },
                                    onShareLinkClick = { post ->
                                        val handle = post.authorUsername.ifBlank {
                                            post.authorDisplayName.ifBlank { "user" }
                                        }
                                        val url = TimeHopShareLinks.postShareUrl(post.id)
                                        val body = buildString {
                                            append("Check out @$handle's post on TimeHop")
                                            if (post.caption.isNotBlank()) {
                                                append(": \"${post.caption.trim().take(120)}\"")
                                            }
                                            append("\n$url")
                                        }
                                        shareTimeHopLink(context, body, "Share post")
                                    },
                                    onReportPostClick = onOpenReportPost,
                                    onBlockAuthorClick = onOpenBlockAuthor,
                                    onPostClick = onPostClick,
                                    onHashtagClick = onHashtagClick,
                                    onMentionClick = onMentionClick,
                                    onToggleFollowAuthor = onToggleFollowAuthor,
                                )
                            }
                        }

                        if (uiState.isLoadingMore) {
                            item(key = "load-more-spinner") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 20.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(
                                        color = TimeHopCoral,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                            }
                        } else if (uiState.loadMoreError != null) {
                            item(key = "load-more-error") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = uiState.loadMoreError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                        textAlign = TextAlign.Center,
                                    )
                                    TextButton(onClick = onLoadMore) {
                                        Text(text = "Retry", color = TimeHopCoral)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val sharePostId = postIdToShare
        if (sharePostId != null && viewerUid.isNotBlank()) {
            SendPostModalSheet(
                viewerUid = viewerUid,
                postId = sharePostId,
                onDismiss = { postIdToShare = null },
            )
        }

        if (uiState.reportTargetPost != null) {
            ReportContentDialog(
                targetLabel = "post",
                isSubmitting = uiState.isSubmittingReport,
                errorMessage = uiState.reportError,
                onSubmit = onSubmitPostReport,
                onDismiss = onDismissReportPost,
            )
        }

        if (uiState.blockTargetAuthorId != null) {
            BlockUserConfirmDialog(
                username = uiState.blockTargetUsername.ifBlank { "user" },
                isCurrentlyBlocked = false,
                isSubmitting = uiState.isTogglingBlock,
                onConfirm = onConfirmBlockAuthor,
                onDismiss = onDismissBlockAuthor,
            )
        }
    }
}

@Composable
private fun HomeFeedPostItem(
    viewerUid: String,
    feedItem: sk.sksv.timepassapp.feature.home.domain.model.HomeFeedItem,
    uiState: HomeUiState,
    activeVideoPostId: String?,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onAuthorClick: (String) -> Unit,
    onToggleLike: (String) -> Unit,
    onDoubleTapLike: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onCommentClick: (String) -> Unit,
    onShareClick: (String) -> Unit,
    onShareLinkClick: (Post) -> Unit,
    onReportPostClick: (Post) -> Unit,
    onBlockAuthorClick: (String, String) -> Unit,
    onPostClick: (String) -> Unit,
    onHashtagClick: (String) -> Unit,
    onMentionClick: (String) -> Unit,
    onToggleFollowAuthor: (String) -> Unit,
) {
    val post = feedItem.post
    val isDiscovery = feedItem.section == FeedSectionType.DISCOVERY
    val isOwnPost = viewerUid.isNotBlank() && post.authorId == viewerUid
    val authorLabel = post.authorUsername.ifBlank { post.authorDisplayName.ifBlank { "user" } }
    PostCardContent(
        post = post,
        isLiked = post.id in uiState.likedPostIds,
        onAuthorClick = { onAuthorClick(post.authorId) },
        onToggleLike = { onToggleLike(post.id) },
        onDoubleTapLike = { onDoubleTapLike(post.id) },
        isSaved = post.id in uiState.savedPostIds,
        onToggleSave = { onToggleSave(post.id) },
        onCommentClick = { onCommentClick(post.id) },
        onShareClick = { onShareClick(post.id) },
        onShareLinkClick = { onShareLinkClick(post) },
        onReportPostClick = if (isOwnPost) null else ({ onReportPostClick(post) }),
        onBlockAuthorClick = if (isOwnPost || post.authorId.isBlank()) {
            null
        } else {
            { onBlockAuthorClick(post.authorId, authorLabel) }
        },
        onPostClick = { onPostClick(post.id) },
        onHashtagClick = onHashtagClick,
        onMentionClick = onMentionClick,
        showFollowAction = isDiscovery,
        isFollowingAuthor = post.authorId in uiState.followedDiscoveryAuthorIds,
        isFollowLoading = post.authorId in uiState.followingLoadingAuthorIds,
        onFollowClick = { onToggleFollowAuthor(post.authorId) },
        isVideoAutoPlayEnabled = post.id == activeVideoPostId,
        isMuted = isMuted,
        onToggleMute = onToggleMute,
        modifier = Modifier.padding(bottom = 16.dp),
    )
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
}

@Composable
private fun DiscoverySectionHeader(
    hasFollowedPosts: Boolean,
    onFindPeopleClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (hasFollowedPosts) "Suggested from TimeHop" else "Discover on TimeHop",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = if (hasFollowedPosts) {
                        "More recent posts from creators you might like"
                    } else {
                        "Follow people below to prioritize their newest posts"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onFindPeopleClick) {
                Text(text = "Search", color = TimeHopCoral, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun HomeEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String,
    onActionClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TimeHopCoral,
            modifier = Modifier.size(56.dp),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onActionClick,
            colors = ButtonDefaults.buttonColors(containerColor = TimeHopCoral),
        ) {
            Text(text = actionLabel)
        }
    }
}

private const val LOAD_MORE_PREFETCH_THRESHOLD = 2
