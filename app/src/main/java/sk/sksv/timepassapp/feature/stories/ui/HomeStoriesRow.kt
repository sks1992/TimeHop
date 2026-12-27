package sk.sksv.timepassapp.feature.stories.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import sk.sksv.timepassapp.core.designsystem.component.UserAvatar
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopCoral
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopCoralDark
import sk.sksv.timepassapp.core.model.StoryGroup

/**
 * Horizontal Stories tray shown at the top of the Home feed:
 * "Your Story" circle (+ badge to add, tap ring to view if active) followed by followed creators' stories.
 */
@Composable
fun HomeStoriesSection(
    viewerUid: String,
    viewerDisplayName: String,
    viewerPhotoUrl: String?,
    storyGroups: List<StoryGroup>,
    storyUploadProgress: Int?,
    storyUploadError: String?,
    onDismissStoryError: () -> Unit,
    onAddStoryClick: () -> Unit,
    onOpenStoryGroup: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ownGroup = storyGroups.firstOrNull { it.authorId == viewerUid }
    val otherGroups = storyGroups.filter { it.authorId != viewerUid }

    Column(modifier = modifier.fillMaxWidth()) {
        if (storyUploadProgress != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "Sharing story... $storyUploadProgress%",
                    style = MaterialTheme.typography.labelSmall,
                    color = TimeHopCoral,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { (storyUploadProgress / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape),
                    color = TimeHopCoral,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
        }

        if (storyUploadError != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = storyUploadError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onDismissStoryError) {
                    Text(text = "Dismiss", color = TimeHopCoral)
                }
            }
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "your-story") {
                YourStoryAvatarItem(
                    photoUrl = ownGroup?.authorPhotoUrl ?: viewerPhotoUrl,
                    displayName = ownGroup?.authorUsername?.ifBlank { viewerDisplayName } ?: viewerDisplayName,
                    hasActiveStory = ownGroup != null,
                    hasUnviewed = ownGroup != null,
                    onRingClick = {
                        if (ownGroup != null) {
                            onOpenStoryGroup(ownGroup.authorId)
                        } else {
                            onAddStoryClick()
                        }
                    },
                    onAddBadgeClick = onAddStoryClick,
                )
            }

            items(
                items = otherGroups,
                key = { it.authorId },
            ) { group ->
                StoryCreatorAvatarItem(
                    group = group,
                    onClick = { onOpenStoryGroup(group.authorId) },
                )
            }
        }

        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
        )
    }
}

@Composable
private fun YourStoryAvatarItem(
    photoUrl: String?,
    displayName: String,
    hasActiveStory: Boolean,
    hasUnviewed: Boolean,
    onRingClick: () -> Unit,
    onAddBadgeClick: () -> Unit,
) {
    Column(
        modifier = Modifier.width(72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(66.dp),
            contentAlignment = Alignment.Center,
        ) {
            StoryRingContainer(
                hasActiveStory = hasActiveStory,
                hasUnviewed = hasUnviewed,
                onClick = onRingClick,
            ) {
                UserAvatar(
                    photoUrl = photoUrl,
                    displayName = displayName.ifBlank { "You" },
                    size = 56.dp,
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(TimeHopCoral)
                    .clickable(onClick = onAddBadgeClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add story",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Your Story",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun StoryCreatorAvatarItem(
    group: StoryGroup,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier.width(72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        StoryRingContainer(
            hasActiveStory = true,
            hasUnviewed = group.hasUnviewed,
            onClick = onClick,
        ) {
            UserAvatar(
                photoUrl = group.authorPhotoUrl,
                displayName = group.authorUsername.ifBlank { "?" },
                size = 56.dp,
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = group.authorUsername.ifBlank { "user" },
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (group.hasUnviewed) FontWeight.SemiBold else FontWeight.Normal,
            color = if (group.hasUnviewed) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun StoryRingContainer(
    hasActiveStory: Boolean,
    hasUnviewed: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val ringModifier = when {
        hasActiveStory && hasUnviewed -> Modifier.border(
            width = 2.5.dp,
            brush = Brush.linearGradient(
                colors = listOf(TimeHopCoral, TimeHopCoralDark, Color(0xFFF39C6B)),
            ),
            shape = CircleShape,
        )
        hasActiveStory -> Modifier.border(
            width = 1.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
            shape = CircleShape,
        )
        else -> Modifier.border(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            shape = CircleShape,
        )
    }

    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(CircleShape)
            .then(ringModifier)
            .clickable(onClick = onClick)
            .padding(4.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
