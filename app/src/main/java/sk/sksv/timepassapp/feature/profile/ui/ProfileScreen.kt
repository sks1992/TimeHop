package sk.sksv.timepassapp.feature.profile.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import sk.sksv.timepassapp.core.designsystem.component.EmptyTabPlaceholder
import sk.sksv.timepassapp.core.designsystem.component.PostMediaGrid
import sk.sksv.timepassapp.core.designsystem.component.ProfileSkeleton
import sk.sksv.timepassapp.core.designsystem.component.TimeHopTopBar
import sk.sksv.timepassapp.core.designsystem.component.UserAvatar
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopBorder
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopCoral
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopSurfaceVariant
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopTextPrimary
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.TimeHopShareLinks
import sk.sksv.timepassapp.core.model.User
import sk.sksv.timepassapp.feature.safety.ui.BlockUserConfirmDialog
import sk.sksv.timepassapp.feature.safety.ui.shareTimeHopLink

@Composable
fun ProfileRoute(
    targetUid: String = "",
    targetUsername: String = "",
    viewerUid: String,
    onEditProfileClick: () -> Unit,
    onFollowersClick: (String) -> Unit,
    onFollowingClick: (String) -> Unit,
    onPostClick: (String) -> Unit,
    onOpenChat: (chatId: String, otherUid: String) -> Unit = { _, _ -> },
    onSettingsClick: () -> Unit = {},
    onNavigateBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    LaunchedEffect(targetUid, targetUsername, viewerUid) {
        if (targetUsername.isNotBlank()) {
            viewModel.loadProfileByUsername(username = targetUsername, viewerUid = viewerUid)
        } else {
            viewModel.loadProfile(targetUid = targetUid, viewerUid = viewerUid)
        }
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val resolvedUid = uiState.user?.uid ?: targetUid
    ProfileScreen(
        uiState = uiState,
        onEditProfileClick = onEditProfileClick,
        onToggleFollowClick = viewModel::onToggleFollow,
        onToggleBlockClick = viewModel::onToggleBlock,
        onMessageClick = { viewModel.onMessageClick(onOpenChat) },
        onSelectTab = viewModel::onSelectTab,
        onFollowersClick = { if (resolvedUid.isNotBlank()) onFollowersClick(resolvedUid) },
        onFollowingClick = { if (resolvedUid.isNotBlank()) onFollowingClick(resolvedUid) },
        onPostClick = onPostClick,
        onRetry = viewModel::retry,
        onSettingsClick = onSettingsClick,
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    )
}

/** Displays own or another user's profile header, bio, counts, follow toggle, and Posts/Saved grids. */
@Composable
fun ProfileScreen(
    uiState: ProfileUiState,
    onEditProfileClick: () -> Unit = {},
    onToggleFollowClick: () -> Unit = {},
    onToggleBlockClick: () -> Unit = {},
    onMessageClick: () -> Unit = {},
    onSelectTab: (ProfileTab) -> Unit = {},
    onFollowersClick: () -> Unit = {},
    onFollowingClick: () -> Unit = {},
    onPostClick: (String) -> Unit = {},
    onRetry: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onNavigateBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showOverflowMenu by rememberSaveable { mutableStateOf(false) }
    var showBlockDialog by rememberSaveable { mutableStateOf(false) }
    val topBarTitle = uiState.user?.username?.takeIf { it.isNotBlank() }?.let { "@$it" }
        ?: "Profile"

    Column(modifier = modifier.fillMaxSize()) {
        TimeHopTopBar(
            title = topBarTitle,
            onNavigateBack = onNavigateBack,
            actions = {
                val user = uiState.user
                if (user != null) {
                    IconButton(
                        onClick = {
                            val handle = user.username.ifBlank { user.displayName.ifBlank { "user" } }
                            val shareUrl = TimeHopShareLinks.userShareUrl(user.uid)
                            shareTimeHopLink(
                                context = context,
                                textBody = "Check out @$handle on TimeHop: $shareUrl",
                                chooserTitle = "Share profile",
                            )
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = "Share profile",
                        )
                    }
                }
                if (uiState.isOwnProfile) {
                    IconButton(onClick = onSettingsClick) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Settings",
                        )
                    }
                } else if (uiState.user != null) {
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = "More options",
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (uiState.isBlockedByViewer) {
                                            "Unblock @${uiState.user.username}"
                                        } else {
                                            "Block @${uiState.user.username}"
                                        },
                                        color = if (uiState.isBlockedByViewer) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        },
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Block,
                                        contentDescription = null,
                                        tint = if (uiState.isBlockedByViewer) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        },
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    showBlockDialog = true
                                },
                            )
                        }
                    }
                }
            },
        )

        when {
            uiState.isLoading && uiState.user == null -> {
                ProfileSkeleton()
            }
            uiState.user == null && uiState.errorMessage != null -> {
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
            uiState.user != null -> {
                ProfileContent(
                    user = uiState.user,
                    displayedPosts = uiState.displayedPosts,
                    selectedTab = uiState.selectedTab,
                    isOwnProfile = uiState.isOwnProfile,
                    isFollowing = uiState.isFollowing,
                    isFollowUpdating = uiState.isFollowUpdating,
                    isBlockedByViewer = uiState.isBlockedByViewer,
                    isOpeningChat = uiState.isOpeningChat,
                    actionError = uiState.actionError,
                    onEditProfileClick = onEditProfileClick,
                    onToggleFollowClick = onToggleFollowClick,
                    onRequestUnblockClick = { showBlockDialog = true },
                    onMessageClick = onMessageClick,
                    onSelectTab = onSelectTab,
                    onFollowersClick = onFollowersClick,
                    onFollowingClick = onFollowingClick,
                    onPostClick = onPostClick,
                )
            }
        }

        if (showBlockDialog && uiState.user != null) {
            BlockUserConfirmDialog(
                username = uiState.user.username,
                isCurrentlyBlocked = uiState.isBlockedByViewer,
                isSubmitting = uiState.isBlockUpdating,
                onConfirm = {
                    showBlockDialog = false
                    onToggleBlockClick()
                },
                onDismiss = { showBlockDialog = false },
            )
        }
    }
}

@Composable
private fun ProfileContent(
    user: User,
    displayedPosts: List<Post>,
    selectedTab: ProfileTab,
    isOwnProfile: Boolean,
    isFollowing: Boolean,
    isFollowUpdating: Boolean,
    isBlockedByViewer: Boolean,
    isOpeningChat: Boolean,
    actionError: String?,
    onEditProfileClick: () -> Unit,
    onToggleFollowClick: () -> Unit,
    onRequestUnblockClick: () -> Unit,
    onMessageClick: () -> Unit,
    onSelectTab: (ProfileTab) -> Unit,
    onFollowersClick: () -> Unit,
    onFollowingClick: () -> Unit,
    onPostClick: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                UserAvatar(
                    photoUrl = user.photoUrl,
                    displayName = user.displayName,
                    size = 84.dp,
                )
                Spacer(modifier = Modifier.width(20.dp))
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    ProfileStat(count = user.postsCount, label = "Posts")
                    ProfileStat(
                        count = user.followersCount,
                        label = "Followers",
                        onClick = onFollowersClick,
                    )
                    ProfileStat(
                        count = user.followingCount,
                        label = "Following",
                        onClick = onFollowingClick,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = user.displayName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (user.bio.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = user.bio,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            if (isOwnProfile) {
                OutlinedButton(
                    onClick = onEditProfileClick,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp),
                ) {
                    Text(
                        text = "Edit profile",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            } else if (isBlockedByViewer) {
                OutlinedButton(
                    onClick = onRequestUnblockClick,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp),
                ) {
                    Text(
                        text = "Unblock @${user.username}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FollowActionButton(
                        isFollowing = isFollowing,
                        isUpdating = isFollowUpdating,
                        onClick = onToggleFollowClick,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = onMessageClick,
                        enabled = !isOpeningChat,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onBackground,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                    ) {
                        if (isOpeningChat) {
                            CircularProgressIndicator(
                                color = TimeHopCoral,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Text(
                                text = "Message",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            if (actionError != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = actionError,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
        if (isOwnProfile) {
            ProfileTabBar(
                selectedTab = selectedTab,
                onSelectTab = onSelectTab,
            )
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
        }
        if (isBlockedByViewer && !isOwnProfile) {
            EmptyTabPlaceholder(
                icon = Icons.Outlined.Block,
                title = "@${user.username} is blocked",
                subtitle = "Unblock this account to see their posts again.",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp),
            )
        } else if (displayedPosts.isEmpty()) {
            val isSavedTab = isOwnProfile && selectedTab == ProfileTab.SAVED
            EmptyTabPlaceholder(
                icon = if (isSavedTab) Icons.Outlined.BookmarkBorder else Icons.Outlined.GridOn,
                title = if (isSavedTab) "No saved posts yet" else "No posts yet",
                subtitle = if (isSavedTab) {
                    "Bookmark photos and short videos you want to revisit."
                } else {
                    "Photos and videos shared on this profile will appear here."
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp),
            )
        } else {
            ProfilePhotoGrid(
                posts = displayedPosts,
                onPostClick = onPostClick,
            )
        }
    }
}

@Composable
private fun ProfileTabBar(
    selectedTab: ProfileTab,
    onSelectTab: (ProfileTab) -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        ProfileTabItem(
            icon = Icons.Outlined.GridOn,
            label = "Posts",
            selected = selectedTab == ProfileTab.POSTS,
            onClick = { onSelectTab(ProfileTab.POSTS) },
            modifier = Modifier.weight(1f),
        )
        ProfileTabItem(
            icon = Icons.Outlined.BookmarkBorder,
            label = "Saved",
            selected = selectedTab == ProfileTab.SAVED,
            onClick = { onSelectTab(ProfileTab.SAVED) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ProfileTabItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor = if (selected) TimeHopCoral else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(top = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(if (selected) TimeHopCoral else Color.Transparent),
        )
    }
}

@Composable
private fun ProfilePhotoGrid(
    posts: List<Post>,
    onPostClick: (String) -> Unit,
) {
    PostMediaGrid(
        posts = posts,
        onPostClick = onPostClick,
    )
}

@Composable
private fun FollowActionButton(
    isFollowing: Boolean,
    isUpdating: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (isFollowing) {
        OutlinedButton(
            onClick = onClick,
            enabled = !isUpdating,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.onBackground,
            ),
            modifier = modifier
                .fillMaxWidth()
                .height(40.dp),
        ) {
            if (isUpdating) {
                CircularProgressIndicator(
                    color = TimeHopCoral,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp),
                )
            } else {
                Text(
                    text = "Following",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    } else {
        Button(
            onClick = onClick,
            enabled = !isUpdating,
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = TimeHopCoral,
                contentColor = Color.White,
            ),
            modifier = modifier
                .fillMaxWidth()
                .height(40.dp),
        ) {
            if (isUpdating) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp),
                )
            } else {
                Text(
                    text = "Follow",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun ProfileStat(
    count: Int,
    label: String,
    onClick: (() -> Unit)? = null,
) {
    val modifier = if (onClick != null) {
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    } else {
        Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private const val GRID_COLUMNS = 3
