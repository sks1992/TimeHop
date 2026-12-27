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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sk.sksv.timepassapp.core.designsystem.component.TimeHopTopBar
import sk.sksv.timepassapp.core.designsystem.component.UserAvatar
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopCoral
import sk.sksv.timepassapp.core.model.ChatThread
import sk.sksv.timepassapp.core.model.User
import java.text.DateFormat
import java.util.Date

@Composable
fun InboxRoute(
    viewerUid: String,
    onOpenChat: (chatId: String, otherUid: String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: InboxViewModel = hiltViewModel(),
) {
    LaunchedEffect(viewerUid) {
        viewModel.onScreenEntered(viewerUid)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    InboxScreen(
        viewerUid = viewerUid,
        uiState = uiState,
        onOpenChat = onOpenChat,
        onRetry = viewModel::retry,
        onOpenNewChatSheet = viewModel::onOpenNewChatSheet,
        onDismissNewChatSheet = viewModel::onDismissNewChatSheet,
        onRecipientQueryChanged = viewModel::onRecipientQueryChanged,
        onStartChatWithUser = { otherUid ->
            viewModel.onStartChatWithUser(otherUid, onOpenChat)
        },
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    )
}

/** Real-time 1-to-1 Messages inbox ordered by most recent conversation activity. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    viewerUid: String,
    uiState: InboxUiState,
    onOpenChat: (chatId: String, otherUid: String) -> Unit = { _, _ -> },
    onRetry: () -> Unit = {},
    onOpenNewChatSheet: () -> Unit = {},
    onDismissNewChatSheet: () -> Unit = {},
    onRecipientQueryChanged: (String) -> Unit = {},
    onStartChatWithUser: (String) -> Unit = {},
    onNavigateBack: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        TimeHopTopBar(
            title = "Messages",
            onNavigateBack = onNavigateBack,
            actions = {
                IconButton(onClick = onOpenNewChatSheet) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "New message",
                    )
                }
            },
        )

        when {
            uiState.isLoading && uiState.threads.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = TimeHopCoral)
                }
            }
            uiState.errorMessage != null && uiState.threads.isEmpty() -> {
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
            uiState.threads.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Chat,
                        contentDescription = null,
                        tint = TimeHopCoral,
                        modifier = Modifier.size(56.dp),
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "No messages yet",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Start a private 1-to-1 conversation or share a post with a friend.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = onOpenNewChatSheet,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TimeHopCoral,
                            contentColor = Color.White,
                        ),
                    ) {
                        Text(text = "New message")
                    }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 6.dp),
                ) {
                    items(
                        items = uiState.threads,
                        key = { it.id },
                    ) { thread ->
                        val otherUid = thread.otherParticipant?.uid
                            ?: thread.participantIds.firstOrNull { it != viewerUid }.orEmpty()
                        InboxThreadRow(
                            viewerUid = viewerUid,
                            thread = thread,
                            onClick = {
                                if (otherUid.isNotBlank()) {
                                    onOpenChat(thread.id, otherUid)
                                }
                            },
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        )
                    }
                }
            }
        }

        if (uiState.isNewChatSheetOpen) {
            ModalBottomSheet(
                onDismissRequest = onDismissNewChatSheet,
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                NewMessageRecipientSheetContent(
                    query = uiState.recipientQuery,
                    isSearching = uiState.isSearchingRecipients,
                    isCreating = uiState.isCreatingChat,
                    recipients = uiState.recipients,
                    errorMessage = uiState.newChatError,
                    onQueryChanged = onRecipientQueryChanged,
                    onSelectUser = onStartChatWithUser,
                )
            }
        }
    }
}

@Composable
private fun InboxThreadRow(
    viewerUid: String,
    thread: ChatThread,
    onClick: () -> Unit,
) {
    val user = thread.otherParticipant
    val displayName = user?.displayName?.ifBlank { user.username } ?: "TimeHop User"
    val username = user?.username.orEmpty()
    val hasUnread = thread.unreadCount > 0
    val preview = when {
        thread.lastMessage.isBlank() -> "Tap to send a message"
        thread.lastMessageSenderId == viewerUid -> "You: ${thread.lastMessage}"
        else -> thread.lastMessage
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UserAvatar(
            photoUrl = user?.photoUrl,
            displayName = displayName,
            size = 48.dp,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (username.isNotBlank()) "$displayName (@$username)" else displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (thread.lastUpdatedAtMillis > 0L) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatChatRelativeTime(thread.lastUpdatedAtMillis),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasUnread) TimeHopCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (hasUnread) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (hasUnread) {
                        MaterialTheme.colorScheme.onBackground
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (hasUnread) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = TimeHopCoral,
                        shape = CircleShape,
                    ) {
                        Text(
                            text = if (thread.unreadCount > 99) "99+" else thread.unreadCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NewMessageRecipientSheetContent(
    query: String,
    isSearching: Boolean,
    isCreating: Boolean,
    recipients: List<User>,
    errorMessage: String?,
    onQueryChanged: (String) -> Unit,
    onSelectUser: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
    ) {
        Text(
            text = "New message",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChanged,
            singleLine = true,
            leadingIcon = {
                Icon(imageVector = Icons.Outlined.Search, contentDescription = null)
            },
            placeholder = { Text(text = "Search people by name or @username") },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Spacer(modifier = Modifier.height(10.dp))

        when {
            isSearching || isCreating -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = TimeHopCoral, modifier = Modifier.size(28.dp))
                }
            }
            recipients.isEmpty() -> {
                Text(
                    text = "No matching users found",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp),
                )
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp),
                ) {
                    items(
                        items = recipients,
                        key = { it.uid },
                    ) { user ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectUser(user.uid) }
                                .padding(horizontal = 6.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            UserAvatar(
                                photoUrl = user.photoUrl,
                                displayName = user.displayName.ifBlank { user.username },
                                size = 40.dp,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = user.displayName.ifBlank { user.username },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "@${user.username}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatChatRelativeTime(timestampMillis: Long): String {
    if (timestampMillis <= 0L) return ""
    val diffMs = (System.currentTimeMillis() - timestampMillis).coerceAtLeast(0L)
    val minutes = diffMs / 60_000L
    val hours = diffMs / 3_600_000L
    val days = diffMs / 86_400_000L
    return when {
        minutes < 1L -> "Now"
        hours < 1L -> "${minutes}m"
        days < 1L -> "${hours}h"
        days < 7L -> "${days}d"
        else -> DateFormat.getDateInstance(DateFormat.SHORT).format(Date(timestampMillis))
    }
}
