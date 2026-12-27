package sk.sksv.timepassapp.feature.chat.ui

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import sk.sksv.timepassapp.core.designsystem.component.TimeHopTopBar
import sk.sksv.timepassapp.core.designsystem.component.UserAvatar
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopCoral
import sk.sksv.timepassapp.core.model.ChatMessage
import sk.sksv.timepassapp.core.model.Post
import java.text.DateFormat
import java.util.Date

@Composable
fun ChatThreadRoute(
    chatId: String,
    viewerUid: String,
    otherUid: String,
    onAuthorClick: (String) -> Unit,
    onPostClick: (String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ChatThreadViewModel = hiltViewModel(),
) {
    LaunchedEffect(chatId, viewerUid, otherUid) {
        viewModel.onScreenEntered(
            chatId = chatId,
            viewerUid = viewerUid,
            otherUid = otherUid,
        )
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ChatThreadScreen(
        viewerUid = viewerUid,
        otherUid = otherUid,
        uiState = uiState,
        onDraftChanged = viewModel::onDraftChanged,
        onSendClick = viewModel::onSendClick,
        onRetry = viewModel::retry,
        onAuthorClick = onAuthorClick,
        onPostClick = onPostClick,
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    )
}

/** Real-time 1-to-1 conversation screen with text bubbles, embedded shared posts, and auto mark-read. */
@Composable
fun ChatThreadScreen(
    viewerUid: String,
    otherUid: String,
    uiState: ChatThreadUiState,
    onDraftChanged: (String) -> Unit = {},
    onSendClick: () -> Unit = {},
    onRetry: () -> Unit = {},
    onAuthorClick: (String) -> Unit = {},
    onPostClick: (String) -> Unit = {},
    onNavigateBack: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    val otherUser = uiState.otherUser
    val title = otherUser?.username?.takeIf { it.isNotBlank() }?.let { "@$it" }
        ?: otherUser?.displayName?.takeIf { it.isNotBlank() }
        ?: "Chat"

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        TimeHopTopBar(
            title = title,
            onNavigateBack = onNavigateBack,
            actions = {
                if (otherUser != null) {
                    IconButton(onClick = { onAuthorClick(otherUid) }) {
                        UserAvatar(
                            photoUrl = otherUser.photoUrl,
                            displayName = otherUser.displayName.ifBlank { otherUser.username },
                            size = 32.dp,
                        )
                    }
                }
            },
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when {
                uiState.isLoading && uiState.messages.isEmpty() -> {
                    CircularProgressIndicator(
                        color = TimeHopCoral,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                uiState.errorMessage != null && uiState.messages.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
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
                uiState.messages.isEmpty() -> {
                    Text(
                        text = "Say hello to start your conversation.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                    )
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(
                            items = uiState.messages,
                            key = { it.id },
                        ) { message ->
                            ChatMessageBubble(
                                message = message,
                                isOutgoing = message.senderId == viewerUid,
                                onPostClick = onPostClick,
                            )
                        }
                    }
                }
            }
        }

        if (uiState.sendError != null) {
            Text(
                text = uiState.sendError,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = uiState.draftMessage,
                onValueChange = onDraftChanged,
                placeholder = { Text(text = "Message...") },
                maxLines = 4,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onSendClick,
                enabled = !uiState.isSending && uiState.draftMessage.isNotBlank(),
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (!uiState.isSending && uiState.draftMessage.isNotBlank()) {
                            TimeHopCoral
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                    ),
            ) {
                if (uiState.isSending) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send message",
                        tint = if (uiState.draftMessage.isNotBlank()) {
                            Color.White
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessage,
    isOutgoing: Boolean,
    onPostClick: (String) -> Unit,
) {
    val alignment = if (isOutgoing) Alignment.CenterEnd else Alignment.CenterStart
    val bubbleShape = if (isOutgoing) {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp)
    } else {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 4.dp)
    }
    val bubbleColor = if (isOutgoing) TimeHopCoral else MaterialTheme.colorScheme.surfaceVariant
    val contentColor = if (isOutgoing) Color.White else MaterialTheme.colorScheme.onSurface

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = alignment,
    ) {
        Column(
            horizontalAlignment = if (isOutgoing) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 280.dp),
        ) {
            if (message.sharedPost != null) {
                SharedPostBubblePreview(
                    post = message.sharedPost,
                    onClick = { onPostClick(message.sharedPost.id) },
                )
                if (message.text.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                }
            } else if (message.sharedPostId != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.clickable { onPostClick(message.sharedPostId) },
                ) {
                    Text(
                        text = "View shared post",
                        style = MaterialTheme.typography.labelMedium,
                        color = TimeHopCoral,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
                if (message.text.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }

            if (message.text.isNotBlank()) {
                Surface(
                    shape = bubbleShape,
                    color = bubbleColor,
                ) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            if (message.createdAtMillis > 0L) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(message.createdAtMillis)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SharedPostBubblePreview(
    post: Post,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 1.dp,
        modifier = Modifier
            .widthIn(min = 190.dp, max = 250.dp)
            .clickable(onClick = onClick),
    ) {
        Column {
            if (post.authorUsername.isNotBlank()) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    UserAvatar(
                        photoUrl = post.authorPhotoUrl,
                        displayName = post.authorUsername,
                        size = 22.dp,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "@${post.authorUsername}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (post.displayImageUrl.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(post.displayImageUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = post.caption.ifBlank { "Shared post" },
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (post.isVideo) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.55f),
                            shape = CircleShape,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
            if (post.caption.isNotBlank()) {
                Text(
                    text = post.caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
        }
    }
}
