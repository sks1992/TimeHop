package sk.sksv.timepassapp.feature.notifications.ui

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import sk.sksv.timepassapp.core.designsystem.component.EmptyTabPlaceholder
import sk.sksv.timepassapp.core.designsystem.component.TimeHopTopBar
import sk.sksv.timepassapp.core.designsystem.component.UserAvatar
import sk.sksv.timepassapp.core.designsystem.component.UserListSkeleton
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopBorder
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopCoral
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopCoralSoft
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopSurfaceVariant
import sk.sksv.timepassapp.core.model.ActivityNotification
import sk.sksv.timepassapp.core.model.ActivityType
import java.text.DateFormat
import java.util.Date

@Composable
fun NotificationsRoute(
    viewerUid: String,
    onUserClick: (String) -> Unit,
    onPostClick: (String) -> Unit,
    onCommentsClick: (String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NotificationsViewModel = hiltViewModel(),
) {
    LaunchedEffect(viewerUid) {
        viewModel.loadNotifications(viewerUid)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    NotificationsScreen(
        uiState = uiState,
        onNotificationClick = { item ->
            when (item.type) {
                ActivityType.LIKE -> if (item.postId.isNotBlank()) onPostClick(item.postId)
                ActivityType.COMMENT -> if (item.postId.isNotBlank()) onCommentsClick(item.postId)
                ActivityType.FOLLOW -> if (item.actorId.isNotBlank()) onUserClick(item.actorId)
                ActivityType.MENTION -> if (item.postId.isNotBlank()) {
                    if (item.commentText.isNotBlank()) onCommentsClick(item.postId) else onPostClick(item.postId)
                }
            }
        },
        onActorClick = onUserClick,
        onRetry = viewModel::retry,
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    )
}

@Composable
fun NotificationsScreen(
    uiState: NotificationsUiState,
    onNotificationClick: (ActivityNotification) -> Unit = {},
    onActorClick: (String) -> Unit = {},
    onRetry: () -> Unit = {},
    onNavigateBack: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        TimeHopTopBar(
            title = "Activity",
            onNavigateBack = onNavigateBack,
        )

        when {
            uiState.isLoading && uiState.notifications.isEmpty() -> {
                UserListSkeleton()
            }
            uiState.errorMessage != null && uiState.notifications.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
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
            uiState.notifications.isEmpty() -> {
                EmptyTabPlaceholder(
                    icon = Icons.Outlined.Notifications,
                    title = "No activity yet",
                    subtitle = "When people like, comment on your posts, or follow you, it appears here.",
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    items(
                        items = uiState.notifications,
                        key = { it.id },
                    ) { item ->
                        NotificationRow(
                            notification = item,
                            onRowClick = { onNotificationClick(item) },
                            onActorClick = { onActorClick(item.actorId) },
                        )
                        HorizontalDivider(color = TimeHopBorder.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationRow(
    notification: ActivityNotification,
    onRowClick: () -> Unit,
    onActorClick: () -> Unit,
) {
    val actorLabel = notification.actorUsername.ifBlank {
        notification.actorDisplayName.ifBlank { "Someone" }
    }
    val rowBackground = if (!notification.isRead) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
    } else {
        Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBackground)
            .clickable(onClick = onRowClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.clickable(onClick = onActorClick),
        ) {
            UserAvatar(
                photoUrl = notification.actorPhotoUrl,
                displayName = notification.actorDisplayName.ifBlank { actorLabel },
                size = 42.dp,
            )
            if (!notification.isRead) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                        append(actorLabel)
                    }
                    append(" ")
                    when (notification.type) {
                        ActivityType.LIKE -> append("liked your post.")
                        ActivityType.FOLLOW -> append("started following you.")
                        ActivityType.COMMENT -> {
                            if (notification.commentText.isNotBlank()) {
                                append("commented: \"${notification.commentText}\"")
                            } else {
                                append("commented on your post.")
                            }
                        }
                        ActivityType.MENTION -> {
                            if (notification.commentText.isNotBlank()) {
                                append("mentioned you: \"${notification.commentText}\"")
                            } else {
                                append("mentioned you in a post.")
                            }
                        }
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (notification.createdAtMillis > 0L) {
                Spacer(modifier = Modifier.height(4.dp))
                val formattedDate = DateFormat.getDateTimeInstance(
                    DateFormat.MEDIUM,
                    DateFormat.SHORT,
                ).format(Date(notification.createdAtMillis))
                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (notification.type != ActivityType.FOLLOW && notification.postThumbnailUrl.isNotBlank()) {
            Spacer(modifier = Modifier.width(12.dp))
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(notification.postThumbnailUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = "Post thumbnail",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(TimeHopSurfaceVariant),
            )
        }
    }
}
