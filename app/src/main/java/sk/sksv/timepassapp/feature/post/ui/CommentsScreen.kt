package sk.sksv.timepassapp.feature.post.ui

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sk.sksv.timepassapp.core.designsystem.component.CommentsSkeleton
import sk.sksv.timepassapp.core.designsystem.component.TimeHopTopBar
import sk.sksv.timepassapp.core.designsystem.component.UserAvatar
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopCoral
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopError
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopTextSecondary
import sk.sksv.timepassapp.core.model.Comment
import sk.sksv.timepassapp.feature.post.ui.components.MentionSuggestionsBar
import sk.sksv.timepassapp.feature.post.ui.components.buildCaptionAnnotatedString
import sk.sksv.timepassapp.feature.safety.ui.BlockUserConfirmDialog
import sk.sksv.timepassapp.feature.safety.ui.ReportContentDialog
import java.text.DateFormat
import java.util.Date

@Composable
fun CommentsRoute(
    postId: String,
    viewerUid: String,
    onAuthorClick: (String) -> Unit,
    onMentionClick: (String) -> Unit = {},
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CommentsViewModel = hiltViewModel(),
) {
    LaunchedEffect(postId, viewerUid) {
        viewModel.loadComments(postId = postId, viewerUid = viewerUid)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var pendingDeleteCommentId by rememberSaveable { mutableStateOf<String?>(null) }

    CommentsScreen(
        uiState = uiState,
        onInputChanged = viewModel::onInputChanged,
        onSelectMention = viewModel::onSelectMentionSuggestion,
        onSubmit = viewModel::onSubmitComment,
        onStartReply = viewModel::onStartReply,
        onCancelReply = viewModel::onCancelReply,
        onToggleCommentLike = viewModel::onToggleCommentLike,
        onDeleteCommentClick = { commentId -> pendingDeleteCommentId = commentId },
        onReportCommentClick = viewModel::onOpenReportComment,
        onBlockCommentAuthorClick = viewModel::onOpenBlockCommentAuthor,
        onDismissFeedback = viewModel::onDismissActionFeedback,
        onRetry = viewModel::retry,
        onAuthorClick = onAuthorClick,
        onMentionClick = onMentionClick,
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    )

    if (uiState.reportTargetComment != null) {
        ReportContentDialog(
            targetLabel = "comment",
            isSubmitting = uiState.isSubmittingReport,
            errorMessage = uiState.reportError,
            onSubmit = viewModel::onSubmitCommentReport,
            onDismiss = viewModel::onDismissReportComment,
        )
    }

    if (uiState.blockTargetAuthorId != null) {
        BlockUserConfirmDialog(
            username = uiState.blockTargetUsername.ifBlank { "user" },
            isCurrentlyBlocked = false,
            isSubmitting = uiState.isTogglingBlock,
            onConfirm = viewModel::onConfirmBlockCommentAuthor,
            onDismiss = viewModel::onDismissBlockCommentAuthor,
        )
    }

    val commentToDelete = pendingDeleteCommentId
    if (commentToDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteCommentId = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(text = "Delete comment?") },
            text = { Text(text = "This comment will be permanently removed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteCommentId = null
                        viewModel.onDeleteComment(commentToDelete)
                    },
                ) {
                    Text(text = "Delete", color = TimeHopError, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteCommentId = null }) {
                    Text(text = "Cancel")
                }
            },
        )
    }
}

/** Threaded post comments screen supporting replies, comment likes, and `@mention` autocomplete/links. */
@Composable
fun CommentsScreen(
    uiState: CommentsUiState,
    onInputChanged: (String) -> Unit = {},
    onSelectMention: (String) -> Unit = {},
    onSubmit: () -> Unit = {},
    onStartReply: (Comment) -> Unit = {},
    onCancelReply: () -> Unit = {},
    onToggleCommentLike: (String) -> Unit = {},
    onDeleteCommentClick: (String) -> Unit = {},
    onReportCommentClick: (Comment) -> Unit = {},
    onBlockCommentAuthorClick: (String, String) -> Unit = { _, _ -> },
    onDismissFeedback: () -> Unit = {},
    onRetry: () -> Unit = {},
    onAuthorClick: (String) -> Unit = {},
    onMentionClick: (String) -> Unit = {},
    onNavigateBack: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(uiState.comments.size) {
        if (uiState.comments.isNotEmpty() && uiState.replyingToComment == null) {
            listState.animateScrollToItem(uiState.comments.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        TimeHopTopBar(
            title = "Comments",
            onNavigateBack = onNavigateBack,
        )

        val feedback = uiState.actionFeedback
        if (feedback != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onDismissFeedback),
            ) {
                Text(
                    text = feedback,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when {
                uiState.isLoading && uiState.comments.isEmpty() -> {
                    CommentsSkeleton()
                }
                uiState.errorMessage != null && uiState.comments.isEmpty() -> {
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
                uiState.comments.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = null,
                            tint = TimeHopCoral,
                            modifier = Modifier.size(48.dp),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No comments yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Start the conversation on this post.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TimeHopTextSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 8.dp),
                    ) {
                        items(
                            items = uiState.comments,
                            key = { it.id },
                        ) { comment ->
                            val commentAuthor = comment.authorUsername.ifBlank {
                                comment.authorDisplayName.ifBlank { "user" }
                            }
                            CommentRow(
                                comment = comment,
                                isOwnComment = uiState.viewerUid.isNotBlank() && comment.authorId == uiState.viewerUid,
                                canDelete = uiState.canDeleteComment(comment),
                                isDeleting = uiState.deletingCommentId == comment.id,
                                isLiking = comment.id in uiState.likingCommentIds,
                                onAuthorClick = { onAuthorClick(comment.authorId) },
                                onMentionClick = onMentionClick,
                                onReplyClick = { onStartReply(comment) },
                                onLikeClick = { onToggleCommentLike(comment.id) },
                                onDeleteClick = { onDeleteCommentClick(comment.id) },
                                onReportClick = { onReportCommentClick(comment) },
                                onBlockAuthorClick = { onBlockCommentAuthorClick(comment.authorId, commentAuthor) },
                            )
                        }
                    }
                }
            }
        }

        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
                if (uiState.mentionSuggestions.isNotEmpty()) {
                    MentionSuggestionsBar(
                        suggestions = uiState.mentionSuggestions,
                        onSelectUsername = onSelectMention,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
                val replyTarget = uiState.replyingToComment
                if (replyTarget != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        val handle = replyTarget.authorUsername.ifBlank { replyTarget.authorDisplayName }
                        Text(
                            text = "Replying to @$handle",
                            style = MaterialTheme.typography.labelMedium,
                            color = TimeHopCoral,
                            fontWeight = FontWeight.Medium,
                        )
                        IconButton(
                            onClick = onCancelReply,
                            modifier = Modifier.size(24.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cancel reply",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                if (uiState.deleteError != null) {
                    Text(
                        text = uiState.deleteError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }
                if (uiState.submitError != null) {
                    Text(
                        text = uiState.submitError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = uiState.inputText,
                        onValueChange = onInputChanged,
                        placeholder = {
                            Text(
                                text = if (uiState.replyingToComment != null) {
                                    "Write a reply..."
                                } else {
                                    "Add a comment..."
                                },
                            )
                        },
                        singleLine = false,
                        maxLines = 3,
                        enabled = !uiState.isSubmitting,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (uiState.inputText.isNotBlank() && !uiState.isSubmitting) {
                                    onSubmit()
                                }
                            },
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    if (uiState.isSubmitting) {
                        CircularProgressIndicator(
                            color = TimeHopCoral,
                            strokeWidth = 2.dp,
                            modifier = Modifier
                                .padding(horizontal = 10.dp)
                                .size(24.dp),
                        )
                    } else {
                        val canSend = uiState.inputText.isNotBlank()
                        IconButton(
                            onClick = onSubmit,
                            enabled = canSend,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Post comment",
                                tint = if (canSend) TimeHopCoral else TimeHopTextSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentRow(
    comment: Comment,
    isOwnComment: Boolean,
    canDelete: Boolean,
    isDeleting: Boolean,
    isLiking: Boolean,
    onAuthorClick: () -> Unit,
    onMentionClick: (String) -> Unit,
    onReplyClick: () -> Unit,
    onLikeClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onReportClick: () -> Unit,
    onBlockAuthorClick: () -> Unit,
) {
    val authorLabel = comment.authorUsername.ifBlank {
        comment.authorDisplayName.ifBlank { "user" }
    }
    val startPadding = if (comment.isReply) 52.dp else 16.dp
    val hasSafetyMenu = !isOwnComment && comment.authorId.isNotBlank()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = startPadding,
                end = if (canDelete || hasSafetyMenu) 8.dp else 16.dp,
                top = 8.dp,
                bottom = 8.dp,
            ),
        verticalAlignment = Alignment.Top,
    ) {
        UserAvatar(
            photoUrl = comment.authorPhotoUrl,
            displayName = comment.authorDisplayName.ifBlank { authorLabel },
            size = if (comment.isReply) 28.dp else 34.dp,
            modifier = Modifier.clickable(onClick = onAuthorClick),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            if (comment.isReply && comment.replyToUsername.isNotBlank()) {
                Text(
                    text = "Replying to @${comment.replyToUsername}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(2.dp))
            }
            Text(
                text = buildCaptionAnnotatedString(
                    authorLabel = authorLabel,
                    caption = comment.text,
                    onHashtagClick = null,
                    onMentionClick = onMentionClick,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (comment.createdAtMillis > 0L) {
                    val formattedDate = DateFormat.getDateTimeInstance(
                        DateFormat.MEDIUM,
                        DateFormat.SHORT,
                    ).format(Date(comment.createdAtMillis))
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = "Reply",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable(onClick = onReplyClick),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.clickable(enabled = !isLiking, onClick = onLikeClick),
                ) {
                    Icon(
                        imageVector = if (comment.isLikedByViewer) {
                            Icons.Filled.Favorite
                        } else {
                            Icons.Outlined.FavoriteBorder
                        },
                        contentDescription = if (comment.isLikedByViewer) "Unlike comment" else "Like comment",
                        tint = if (comment.isLikedByViewer) TimeHopCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                    if (comment.likeCount > 0) {
                        Text(
                            text = comment.likeCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (comment.isLikedByViewer) {
                                TimeHopCoral
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }
        if (isDeleting) {
            CircularProgressIndicator(
                color = TimeHopCoral,
                strokeWidth = 2.dp,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .size(18.dp),
            )
        } else if (hasSafetyMenu) {
            var showCommentMenu by rememberSaveable(comment.id) { mutableStateOf(false) }
            Box {
                IconButton(
                    onClick = { showCommentMenu = true },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "Comment actions",
                        tint = TimeHopTextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                DropdownMenu(
                    expanded = showCommentMenu,
                    onDismissRequest = { showCommentMenu = false },
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    DropdownMenuItem(
                        text = { Text(text = "Report comment") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Outlined.Flag, contentDescription = null)
                        },
                        onClick = {
                            showCommentMenu = false
                            onReportClick()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Block @$authorLabel",
                                color = MaterialTheme.colorScheme.error,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Block,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = {
                            showCommentMenu = false
                            onBlockAuthorClick()
                        },
                    )
                    if (canDelete) {
                        DropdownMenuItem(
                            text = { Text(text = "Delete comment", color = TimeHopError) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = TimeHopError,
                                )
                            },
                            onClick = {
                                showCommentMenu = false
                                onDeleteClick()
                            },
                        )
                    }
                }
            }
        } else if (canDelete) {
            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Delete comment",
                    tint = TimeHopTextSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
