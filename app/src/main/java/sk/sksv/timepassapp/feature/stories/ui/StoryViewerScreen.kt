package sk.sksv.timepassapp.feature.stories.ui

import android.view.LayoutInflater
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import sk.sksv.timepassapp.R
import sk.sksv.timepassapp.core.designsystem.component.UserAvatar
import sk.sksv.timepassapp.core.designsystem.component.buildMemorySafeExoPlayer
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopCoral
import sk.sksv.timepassapp.core.model.Story
import sk.sksv.timepassapp.core.model.StoryGroup
import sk.sksv.timepassapp.core.model.StoryViewer
import kotlin.math.abs

private const val PHOTO_STORY_DURATION_MS = 5_000L
private const val TAP_HOLD_THRESHOLD_MS = 240L
private const val TAP_SLOP_PX = 28f

@Composable
fun StoryViewerRoute(
    viewerUid: String,
    initialAuthorId: String,
    onAuthorClick: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: StoryViewerViewModel = hiltViewModel(),
) {
    LaunchedEffect(viewerUid, initialAuthorId) {
        viewModel.onScreenEntered(
            viewerUid = viewerUid,
            initialAuthorId = initialAuthorId,
        )
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.isClosed) {
        if (uiState.isClosed) {
            onClose()
        }
    }

    StoryViewerScreen(
        viewerUid = viewerUid,
        uiState = uiState,
        onGroupPageChanged = viewModel::onGroupPageChanged,
        onNextStory = viewModel::onNextStory,
        onPreviousStory = viewModel::onPreviousStory,
        onOpenViewersSheet = viewModel::onOpenViewersSheet,
        onDismissViewersSheet = viewModel::onDismissViewersSheet,
        onRequestDeleteCurrentStory = viewModel::onRequestDeleteCurrentStory,
        onDismissDeleteDialog = viewModel::onDismissDeleteDialog,
        onConfirmDeleteStory = viewModel::onConfirmDeleteStory,
        onAuthorClick = onAuthorClick,
        onClose = onClose,
        modifier = modifier,
    )
}

/** Full-screen ephemeral Story viewer with segmented progress bars, tap/hold controls, and Seen-By list. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryViewerScreen(
    viewerUid: String,
    uiState: StoryViewerUiState,
    onGroupPageChanged: (Int) -> Unit,
    onNextStory: () -> Unit,
    onPreviousStory: () -> Unit,
    onOpenViewersSheet: () -> Unit,
    onDismissViewersSheet: () -> Unit,
    onRequestDeleteCurrentStory: () -> Unit,
    onDismissDeleteDialog: () -> Unit,
    onConfirmDeleteStory: () -> Unit,
    onAuthorClick: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isMuted by rememberSaveable { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        when {
            uiState.isLoading -> {
                CircularProgressIndicator(
                    color = TimeHopCoral,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            uiState.errorMessage != null && uiState.storyGroups.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = uiState.errorMessage,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    TextButton(onClick = onClose) {
                        Text(text = "Close", color = TimeHopCoral)
                    }
                }
            }
            uiState.storyGroups.isNotEmpty() -> {
                val pagerState = rememberPagerState(
                    initialPage = uiState.currentGroupIndex.coerceIn(0, uiState.storyGroups.lastIndex),
                    pageCount = { uiState.storyGroups.size },
                )

                LaunchedEffect(uiState.currentGroupIndex, uiState.storyGroups.size) {
                    val target = uiState.currentGroupIndex.coerceIn(0, uiState.storyGroups.lastIndex)
                    if (pagerState.currentPage != target && !pagerState.isScrollInProgress) {
                        pagerState.animateScrollToPage(target)
                    }
                }

                LaunchedEffect(pagerState) {
                    snapshotFlow { pagerState.settledPage }
                        .distinctUntilChanged()
                        .collect { settled ->
                            onGroupPageChanged(settled)
                        }
                }

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                ) { pageIndex ->
                    val group = uiState.storyGroups[pageIndex]
                    val segmentIndex = uiState.storyIndexForGroup(pageIndex)
                    val story = group.stories.getOrNull(segmentIndex)
                    val isPageVisible = pagerState.currentPage == pageIndex && !pagerState.isScrollInProgress
                    val isBlockedByOverlay = uiState.isViewersSheetOpen || uiState.pendingDeleteStoryId != null

                    if (story != null) {
                        StoryGroupPage(
                            viewerUid = viewerUid,
                            group = group,
                            story = story,
                            segmentIndex = segmentIndex,
                            isPageVisible = isPageVisible,
                            isBlockedByOverlay = isBlockedByOverlay,
                            isMuted = isMuted,
                            onToggleMute = { isMuted = !isMuted },
                            onNextStory = onNextStory,
                            onPreviousStory = onPreviousStory,
                            onOpenViewersSheet = onOpenViewersSheet,
                            onRequestDelete = onRequestDeleteCurrentStory,
                            onAuthorClick = { onAuthorClick(group.authorId) },
                            onClose = onClose,
                        )
                    }
                }
            }
        }

        if (uiState.isViewersSheetOpen) {
            ModalBottomSheet(
                onDismissRequest = onDismissViewersSheet,
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                StoryViewersSheetContent(
                    isLoading = uiState.isLoadingViewers,
                    viewers = uiState.viewers,
                    errorMessage = uiState.viewersError,
                    onViewerClick = { uid ->
                        onDismissViewersSheet()
                        onAuthorClick(uid)
                    },
                )
            }
        }

        if (uiState.pendingDeleteStoryId != null) {
            AlertDialog(
                onDismissRequest = { if (!uiState.isDeleting) onDismissDeleteDialog() },
                title = { Text(text = "Delete story?") },
                text = { Text(text = "This story will be removed immediately for everyone.") },
                confirmButton = {
                    TextButton(
                        onClick = onConfirmDeleteStory,
                        enabled = !uiState.isDeleting,
                    ) {
                        Text(
                            text = if (uiState.isDeleting) "Deleting..." else "Delete",
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = onDismissDeleteDialog,
                        enabled = !uiState.isDeleting,
                    ) {
                        Text(text = "Cancel")
                    }
                },
            )
        }
    }
}

@Composable
private fun StoryGroupPage(
    viewerUid: String,
    group: StoryGroup,
    story: Story,
    segmentIndex: Int,
    isPageVisible: Boolean,
    isBlockedByOverlay: Boolean,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onNextStory: () -> Unit,
    onPreviousStory: () -> Unit,
    onOpenViewersSheet: () -> Unit,
    onRequestDelete: () -> Unit,
    onAuthorClick: () -> Unit,
    onClose: () -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isLifecycleResumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isLifecycleResumed = true
                Lifecycle.Event.ON_PAUSE -> isLifecycleResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var isPressedPause by remember(story.id) { mutableStateOf(false) }
    var mediaReady by remember(story.id) { mutableStateOf(false) }
    var segmentProgress by remember(story.id, segmentIndex) { mutableFloatStateOf(0f) }

    val isPlaybackActive = isPageVisible && isLifecycleResumed && !isPressedPause && !isBlockedByOverlay
    val currentOnNext by rememberUpdatedState(onNextStory)
    val currentOnPrevious by rememberUpdatedState(onPreviousStory)

    if (!story.isVideo) {
        LaunchedEffect(story.id, segmentIndex, isPlaybackActive, mediaReady) {
            if (!isPageVisible) {
                segmentProgress = 0f
                return@LaunchedEffect
            }
            if (!mediaReady) return@LaunchedEffect
            var elapsedMs = (segmentProgress * PHOTO_STORY_DURATION_MS).toLong()
            var lastTickMs = System.currentTimeMillis()
            while (isPlaybackActive && elapsedMs < PHOTO_STORY_DURATION_MS) {
                delay(16L)
                val now = System.currentTimeMillis()
                elapsedMs += (now - lastTickMs).coerceIn(0L, 100L)
                lastTickMs = now
                segmentProgress = (elapsedMs.toFloat() / PHOTO_STORY_DURATION_MS).coerceIn(0f, 1f)
            }
            if (isPlaybackActive && elapsedMs >= PHOTO_STORY_DURATION_MS) {
                segmentProgress = 1f
                currentOnNext()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(story.id, segmentIndex) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val downTime = System.currentTimeMillis()
                        isPressedPause = true
                        var pointerUpPosition = down.position
                        var pointerReleasedCleanly = false
                        var movedTooMuch = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (abs(change.position.x - down.position.x) > TAP_SLOP_PX ||
                                abs(change.position.y - down.position.y) > TAP_SLOP_PX
                            ) {
                                movedTooMuch = true
                                break
                            }
                            if (change.changedToUpIgnoreConsumed()) {
                                pointerUpPosition = change.position
                                pointerReleasedCleanly = true
                                break
                            }
                        }

                        isPressedPause = false
                        val pressDuration = System.currentTimeMillis() - downTime
                        if (pointerReleasedCleanly && !movedTooMuch && pressDuration <= TAP_HOLD_THRESHOLD_MS) {
                            if (pointerUpPosition.x < size.width * 0.35f) {
                                if (segmentIndex == 0) {
                                    segmentProgress = 0f
                                }
                                currentOnPrevious()
                            } else {
                                currentOnNext()
                            }
                        }
                    }
                },
        ) {
            if (story.isVideo) {
                StoryVideoContent(
                    videoUrl = story.mediaUrl,
                    thumbnailUrl = story.thumbnailUrl,
                    fallbackDurationMs = story.durationMs,
                    isPageVisible = isPageVisible,
                    isPlaybackActive = isPlaybackActive,
                    isMuted = isMuted,
                    onProgressChanged = { segmentProgress = it },
                    onReady = { mediaReady = true },
                    onEnded = { currentOnNext() },
                )
            } else {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(story.mediaUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = "Story by ${group.authorUsername}",
                    contentScale = ContentScale.Fit,
                    onSuccess = { mediaReady = true },
                    onError = { mediaReady = true },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            if (!mediaReady) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier
                        .size(32.dp)
                        .align(Alignment.Center),
                )
            }
        }

        // Top gradient scrim for segmented progress bar and creator header legibility
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .align(Alignment.TopCenter),
        ) {
            StoryProgressBarRow(
                totalSegments = group.stories.size,
                activeIndex = segmentIndex,
                activeProgress = segmentProgress,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onAuthorClick),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    UserAvatar(
                        photoUrl = group.authorPhotoUrl,
                        displayName = group.authorUsername.ifBlank { "?" },
                        size = 36.dp,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = group.authorUsername.ifBlank { "user" },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = formatStoryRelativeTime(story.createdAtMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f),
                        )
                    }
                }

                if (story.isVideo) {
                    IconButton(onClick = onToggleMute) {
                        Icon(
                            imageVector = if (isMuted) {
                                Icons.AutoMirrored.Filled.VolumeOff
                            } else {
                                Icons.AutoMirrored.Filled.VolumeUp
                            },
                            contentDescription = if (isMuted) "Unmute story" else "Mute story",
                            tint = Color.White,
                        )
                    }
                }

                if (story.authorId == viewerUid) {
                    IconButton(onClick = onRequestDelete) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Delete story",
                            tint = Color.White,
                        )
                    }
                }

                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close story viewer",
                        tint = Color.White,
                    )
                }
            }
        }

        if (story.authorId == viewerUid) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 16.dp, vertical = 18.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenViewersSheet),
                color = Color.Black.copy(alpha = 0.55f),
                shape = CircleShape,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Visibility,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Seen by",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun StoryProgressBarRow(
    totalSegments: Int,
    activeIndex: Int,
    activeProgress: Float,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (index in 0 until totalSegments) {
            val fill = when {
                index < activeIndex -> 1f
                index == activeIndex -> activeProgress.coerceIn(0f, 1f)
                else -> 0f
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.35f)),
            ) {
                if (fill > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fill)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White),
                    )
                }
            }
        }
    }
}

@Composable
private fun StoryVideoContent(
    videoUrl: String,
    thumbnailUrl: String,
    fallbackDurationMs: Long,
    isPageVisible: Boolean,
    isPlaybackActive: Boolean,
    isMuted: Boolean,
    onProgressChanged: (Float) -> Unit,
    onReady: () -> Unit,
    onEnded: () -> Unit,
) {
    val context = LocalContext.current
    val currentOnEnded by rememberUpdatedState(onEnded)
    val currentOnReady by rememberUpdatedState(onReady)
    var isFirstFrameRendered by remember(videoUrl) { mutableStateOf(false) }

    val exoPlayer = remember(videoUrl) {
        buildMemorySafeExoPlayer(
            context = context,
            videoUrl = videoUrl,
            repeatMode = Player.REPEAT_MODE_OFF,
        )
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                isFirstFrameRendered = true
                currentOnReady()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    currentOnReady()
                } else if (playbackState == Player.STATE_ENDED) {
                    onProgressChanged(1f)
                    currentOnEnded()
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(exoPlayer, isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    LaunchedEffect(exoPlayer, isPageVisible, isPlaybackActive) {
        if (!isPageVisible) {
            exoPlayer.playWhenReady = false
            exoPlayer.seekTo(0L)
            onProgressChanged(0f)
            return@LaunchedEffect
        }
        exoPlayer.playWhenReady = isPlaybackActive
        while (isPageVisible) {
            val totalMs = exoPlayer.duration.takeIf { it > 0L }
                ?: fallbackDurationMs.takeIf { it > 0L }
                ?: 1L
            onProgressChanged((exoPlayer.currentPosition.toFloat() / totalMs).coerceIn(0f, 1f))
            delay(32L)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { viewContext ->
                (LayoutInflater.from(viewContext).inflate(
                    R.layout.view_timehop_player,
                    null,
                    false,
                ) as PlayerView).apply {
                    player = exoPlayer
                }
            },
            update = { playerView ->
                if (playerView.player !== exoPlayer) {
                    playerView.player = exoPlayer
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (!isFirstFrameRendered && thumbnailUrl.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(thumbnailUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun StoryViewersSheetContent(
    isLoading: Boolean,
    viewers: List<StoryViewer>,
    errorMessage: String?,
    onViewerClick: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 24.dp),
    ) {
        Text(
            text = if (isLoading) "Seen by" else "Seen by ${viewers.size}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        )

        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = TimeHopCoral, modifier = Modifier.size(28.dp))
                }
            }
            errorMessage != null -> {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                )
            }
            viewers.isEmpty() -> {
                Text(
                    text = "No views yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
                )
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 12.dp),
                ) {
                    items(
                        items = viewers,
                        key = { it.uid },
                    ) { viewer ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onViewerClick(viewer.uid) }
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            UserAvatar(
                                photoUrl = viewer.photoUrl,
                                displayName = viewer.displayName.ifBlank { viewer.username },
                                size = 40.dp,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = viewer.displayName.ifBlank { viewer.username },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "@${viewer.username}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = formatStoryRelativeTime(viewer.viewedAtMillis),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatStoryRelativeTime(timestampMillis: Long): String {
    if (timestampMillis <= 0L) return "Just now"
    val diffMs = (System.currentTimeMillis() - timestampMillis).coerceAtLeast(0L)
    val minutes = diffMs / 60_000L
    val hours = diffMs / 3_600_000L
    return when {
        minutes < 1L -> "Just now"
        hours < 1L -> "${minutes}m"
        else -> "${hours}h"
    }
}
