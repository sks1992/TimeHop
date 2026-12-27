package sk.sksv.timepassapp.feature.post.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sk.sksv.timepassapp.core.designsystem.component.PostDetailSkeleton
import sk.sksv.timepassapp.core.designsystem.component.TimeHopTopBar
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopCoral
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopError
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.TimeHopShareLinks
import sk.sksv.timepassapp.feature.chat.ui.SendPostModalSheet
import sk.sksv.timepassapp.feature.create.domain.validation.PostValidator
import sk.sksv.timepassapp.feature.post.ui.components.PostCardContent
import sk.sksv.timepassapp.feature.safety.ui.BlockUserConfirmDialog
import sk.sksv.timepassapp.feature.safety.ui.ReportContentDialog
import sk.sksv.timepassapp.feature.safety.ui.shareTimeHopLink

@Composable
fun PostDetailRoute(
    postId: String,
    viewerUid: String,
    onAuthorClick: (String) -> Unit,
    onCommentClick: (String) -> Unit,
    onHashtagClick: (String) -> Unit = {},
    onMentionClick: (String) -> Unit = {},
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PostDetailViewModel = hiltViewModel(),
) {
    LaunchedEffect(postId, viewerUid) {
        viewModel.loadPost(postId = postId, viewerUid = viewerUid)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.isDeleted) {
        if (uiState.isDeleted) {
            onNavigateBack()
        }
    }

    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    var showShareSheet by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current

    fun sharePostExternal(post: Post) {
        val handle = post.authorUsername.ifBlank { post.authorDisplayName.ifBlank { "user" } }
        val url = TimeHopShareLinks.postShareUrl(post.id)
        val body = buildString {
            append("Check out @$handle's post on TimeHop")
            if (post.caption.isNotBlank()) {
                append(": \"${post.caption.trim().take(120)}\"")
            }
            append("\n$url")
        }
        shareTimeHopLink(
            context = context,
            textBody = body,
            chooserTitle = "Share post",
        )
    }

    PostDetailScreen(
        uiState = uiState,
        onAuthorClick = onAuthorClick,
        onToggleLike = viewModel::onToggleLike,
        onDoubleTapLike = viewModel::onDoubleTapLike,
        onToggleSave = viewModel::onToggleSave,
        onCommentClick = { onCommentClick(postId) },
        onShareClick = { showShareSheet = true },
        onShareLinkClick = { uiState.post?.let(::sharePostExternal) },
        onHashtagClick = onHashtagClick,
        onMentionClick = onMentionClick,
        onEditCaptionClick = viewModel::onStartEditCaption,
        onDeleteClick = { showDeleteDialog = true },
        onReportClick = viewModel::onOpenReportDialog,
        onBlockClick = viewModel::onOpenBlockDialog,
        onDismissFeedback = viewModel::onDismissActionFeedback,
        onRetry = viewModel::retry,
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    )

    if (showShareSheet) {
        SendPostModalSheet(
            viewerUid = viewerUid,
            postId = postId,
            onDismiss = { showShareSheet = false },
        )
    }

    if (uiState.isEditingCaption) {
        AlertDialog(
            onDismissRequest = viewModel::onDismissEditCaption,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(text = "Edit caption") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = uiState.editCaptionInput,
                        onValueChange = viewModel::onEditCaptionChanged,
                        placeholder = { Text(text = "Write a caption...") },
                        enabled = !uiState.isSavingCaption,
                        isError = uiState.editCaptionError != null,
                        minLines = 3,
                        maxLines = 5,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            cursorColor = MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = uiState.editCaptionError
                            ?: "${PostValidator.normalizeCaption(uiState.editCaptionInput).length}/${PostValidator.MAX_CAPTION_LENGTH}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (uiState.editCaptionError != null) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::onSaveCaption,
                    enabled = !uiState.isSavingCaption,
                ) {
                    if (uiState.isSavingCaption) {
                        CircularProgressIndicator(
                            color = TimeHopCoral,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                    } else {
                        Text(text = "Save", color = TimeHopCoral, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::onDismissEditCaption,
                    enabled = !uiState.isSavingCaption,
                ) {
                    Text(text = "Cancel")
                }
            },
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { if (!uiState.isDeleting) showDeleteDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(text = "Delete post?") },
            text = { Text(text = "This post will be permanently deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.onDeleteConfirmed()
                    },
                    enabled = !uiState.isDeleting,
                ) {
                    Text(text = "Delete", color = TimeHopError, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteDialog = false },
                    enabled = !uiState.isDeleting,
                ) {
                    Text(text = "Cancel")
                }
            },
        )
    }

    if (uiState.isReportDialogOpen) {
        ReportContentDialog(
            targetLabel = "post",
            isSubmitting = uiState.isSubmittingReport,
            errorMessage = uiState.reportError,
            onSubmit = viewModel::onSubmitReport,
            onDismiss = viewModel::onDismissReportDialog,
        )
    }

    if (uiState.isBlockDialogOpen) {
        val postAuthor = uiState.post?.let {
            it.authorUsername.ifBlank { it.authorDisplayName.ifBlank { "user" } }
        } ?: "user"
        BlockUserConfirmDialog(
            username = postAuthor,
            isCurrentlyBlocked = uiState.isAuthorBlocked,
            isSubmitting = uiState.isTogglingBlock,
            onConfirm = viewModel::onConfirmToggleBlock,
            onDismiss = viewModel::onDismissBlockDialog,
        )
    }
}

@Composable
fun PostDetailScreen(
    uiState: PostDetailUiState,
    onAuthorClick: (String) -> Unit = {},
    onToggleLike: () -> Unit = {},
    onDoubleTapLike: () -> Unit = {},
    onToggleSave: () -> Unit = {},
    onCommentClick: () -> Unit = {},
    onShareClick: () -> Unit = {},
    onShareLinkClick: () -> Unit = {},
    onHashtagClick: (String) -> Unit = {},
    onMentionClick: (String) -> Unit = {},
    onEditCaptionClick: () -> Unit = {},
    onDeleteClick: () -> Unit = {},
    onReportClick: () -> Unit = {},
    onBlockClick: () -> Unit = {},
    onDismissFeedback: () -> Unit = {},
    onRetry: () -> Unit = {},
    onNavigateBack: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showOverflowMenu by rememberSaveable { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        TimeHopTopBar(
            title = "Post",
            onNavigateBack = { if (!uiState.isDeleting) onNavigateBack() },
            actions = {
                if (uiState.isDeleting) {
                    CircularProgressIndicator(
                        color = TimeHopCoral,
                        strokeWidth = 2.dp,
                        modifier = Modifier
                            .padding(end = 16.dp)
                            .size(20.dp),
                    )
                } else if (uiState.post != null) {
                    IconButton(onClick = onShareLinkClick) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = "Share post link",
                        )
                    }
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = "Post options",
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            if (uiState.isOwnPost) {
                                DropdownMenuItem(
                                    text = { Text(text = "Edit caption") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onEditCaptionClick()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(text = "Delete post", color = TimeHopError) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = null,
                                            tint = TimeHopError,
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onDeleteClick()
                                    },
                                )
                            } else {
                                val authorLabel = uiState.post.authorUsername.ifBlank {
                                    uiState.post.authorDisplayName.ifBlank { "user" }
                                }
                                DropdownMenuItem(
                                    text = { Text(text = "Report post") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Flag,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onReportClick()
                                    },
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (uiState.isAuthorBlocked) {
                                                "Unblock @$authorLabel"
                                            } else {
                                                "Block @$authorLabel"
                                            },
                                            color = if (uiState.isAuthorBlocked) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                TimeHopError
                                            },
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Block,
                                            contentDescription = null,
                                            tint = if (uiState.isAuthorBlocked) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                TimeHopError
                                            },
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onBlockClick()
                                    },
                                )
                            }
                        }
                    }
                }
            },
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

        when {
            uiState.isLoading && uiState.post == null -> {
                PostDetailSkeleton()
            }
            uiState.post == null && uiState.errorMessage != null -> {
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
            uiState.post != null && uiState.isAuthorBlocked && !uiState.isOwnPost -> {
                val authorLabel = uiState.post.authorUsername.ifBlank {
                    uiState.post.authorDisplayName.ifBlank { "this user" }
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Block,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(44.dp),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "You blocked @$authorLabel",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Posts from accounts you block are hidden.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    TextButton(onClick = onBlockClick) {
                        Text(text = "Unblock @$authorLabel", color = TimeHopCoral)
                    }
                }
            }
            uiState.post != null -> {
                PostDetailContent(
                    post = uiState.post,
                    isLiked = uiState.isLiked,
                    isSaved = uiState.isSaved,
                    actionError = uiState.deleteError ?: uiState.likeError ?: uiState.saveError,
                    onAuthorClick = { onAuthorClick(uiState.post.authorId) },
                    onToggleLike = onToggleLike,
                    onDoubleTapLike = onDoubleTapLike,
                    onToggleSave = onToggleSave,
                    onCommentClick = onCommentClick,
                    onShareClick = onShareClick,
                    onShareLinkClick = onShareLinkClick,
                    onHashtagClick = onHashtagClick,
                    onMentionClick = onMentionClick,
                )
            }
        }
    }
}

@Composable
private fun PostDetailContent(
    post: Post,
    isLiked: Boolean,
    isSaved: Boolean,
    actionError: String?,
    onAuthorClick: () -> Unit,
    onToggleLike: () -> Unit,
    onDoubleTapLike: () -> Unit,
    onToggleSave: () -> Unit,
    onCommentClick: () -> Unit,
    onShareClick: () -> Unit,
    onShareLinkClick: () -> Unit,
    onHashtagClick: (String) -> Unit,
    onMentionClick: (String) -> Unit,
) {
    var isMuted by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
    ) {
        PostCardContent(
            post = post,
            isLiked = isLiked,
            onAuthorClick = onAuthorClick,
            onToggleLike = onToggleLike,
            onDoubleTapLike = onDoubleTapLike,
            isSaved = isSaved,
            onToggleSave = onToggleSave,
            onCommentClick = onCommentClick,
            onShareClick = onShareClick,
            onShareLinkClick = onShareLinkClick,
            onHashtagClick = onHashtagClick,
            onMentionClick = onMentionClick,
            isVideoAutoPlayEnabled = true,
            isMuted = isMuted,
            onToggleMute = { isMuted = !isMuted },
        )

        val commentsLinkText = when (post.commentCount) {
            0 -> "Add a comment..."
            1 -> "View 1 comment"
            else -> "View all ${post.commentCount} comments"
        }
        Text(
            text = commentsLinkText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onCommentClick)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        )

        if (actionError != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = actionError,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}
