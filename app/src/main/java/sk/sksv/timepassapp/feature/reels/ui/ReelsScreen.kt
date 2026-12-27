package sk.sksv.timepassapp.feature.reels.ui

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlinx.coroutines.delay
import sk.sksv.timepassapp.R
import sk.sksv.timepassapp.core.designsystem.component.UserAvatar
import sk.sksv.timepassapp.core.designsystem.component.buildMemorySafeExoPlayer
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopCoral
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.ReportReason
import sk.sksv.timepassapp.core.model.TimeHopShareLinks
import sk.sksv.timepassapp.feature.chat.ui.SendPostModalSheet
import sk.sksv.timepassapp.feature.create.domain.validation.PostValidator
import sk.sksv.timepassapp.feature.post.ui.components.buildCaptionAnnotatedString
import sk.sksv.timepassapp.feature.safety.ui.BlockUserConfirmDialog
import sk.sksv.timepassapp.feature.safety.ui.ReportContentDialog
import sk.sksv.timepassapp.feature.safety.ui.shareTimeHopLink

private const val REELS_PREFETCH_THRESHOLD = 2
private const val PROGRESS_POLL_INTERVAL_MS = 100L
private const val HEART_BURST_DURATION_MS = 550L

@Composable
fun ReelsRoute(
    viewerUid: String,
    onAuthorClick: (String) -> Unit,
    onCommentClick: (String) -> Unit,
    onHashtagClick: (String) -> Unit,
    onMentionClick: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: ReelsViewModel = hiltViewModel(),
) {
    LaunchedEffect(viewerUid) {
        viewModel.onScreenEntered(viewerUid)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ReelsScreen(
        viewerUid = viewerUid,
        uiState = uiState,
        onRefresh = viewModel::refresh,
        onRetry = viewModel::retry,
        onLoadMore = viewModel::loadMore,
        onToggleLike = viewModel::onToggleLike,
        onDoubleTapLike = viewModel::onDoubleTapLike,
        onToggleSave = viewModel::onToggleSave,
        onToggleFollowAuthor = viewModel::onToggleFollowAuthor,
        onAuthorClick = onAuthorClick,
        onCommentClick = onCommentClick,
        onHashtagClick = onHashtagClick,
        onMentionClick = onMentionClick,
        onOpenReportReel = viewModel::onOpenReportReel,
        onDismissReportReel = viewModel::onDismissReportReel,
        onSubmitReelReport = viewModel::onSubmitReelReport,
        onOpenBlockAuthor = viewModel::onOpenBlockAuthor,
        onDismissBlockAuthor = viewModel::onDismissBlockAuthor,
        onConfirmBlockAuthor = viewModel::onConfirmBlockAuthor,
        onDismissActionFeedback = viewModel::onDismissActionFeedback,
        onDismissError = viewModel::onDismissError,
        modifier = modifier,
    )
}

/**
 * Full-screen short video Reels feed backed by [VerticalPager] and a bounded Media3
 * player pool that preloads adjacent clips while releasing off-window players immediately.
 */
@Composable
fun ReelsScreen(
    viewerUid: String,
    uiState: ReelsUiState,
    onRefresh: () -> Unit = {},
    onRetry: () -> Unit = {},
    onLoadMore: () -> Unit = {},
    onToggleLike: (String) -> Unit = {},
    onDoubleTapLike: (String) -> Unit = {},
    onToggleSave: (String) -> Unit = {},
    onToggleFollowAuthor: (String) -> Unit = {},
    onAuthorClick: (String) -> Unit = {},
    onCommentClick: (String) -> Unit = {},
    onHashtagClick: (String) -> Unit = {},
    onMentionClick: (String) -> Unit = {},
    onOpenReportReel: (Post) -> Unit = {},
    onDismissReportReel: () -> Unit = {},
    onSubmitReelReport: (ReportReason, String) -> Unit = { _, _ -> },
    onOpenBlockAuthor: (String, String) -> Unit = { _, _ -> },
    onDismissBlockAuthor: () -> Unit = {},
    onConfirmBlockAuthor: () -> Unit = {},
    onDismissActionFeedback: () -> Unit = {},
    onDismissError: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isMuted by rememberSaveable { mutableStateOf(false) }
    var replayTrigger by remember { mutableIntStateOf(0) }
    var activePostId by remember { mutableStateOf<String?>(null) }
    var postToShare by remember { mutableStateOf<Post?>(null) }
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

    val playerPool = remember(context) { ReelsPlayerPool(context.applicationContext) }
    DisposableEffect(playerPool) {
        onDispose { playerPool.releaseAll() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        when {
            uiState.isLoading && !uiState.hasLoadedOnce -> {
                CircularProgressIndicator(
                    color = TimeHopCoral,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            uiState.errorMessage != null && uiState.items.isEmpty() -> {
                ReelsEmptyOrErrorState(
                    title = "Unable to load Reels",
                    subtitle = uiState.errorMessage,
                    actionLabel = "Retry",
                    onActionClick = onRetry,
                )
            }
            uiState.items.isEmpty() -> {
                ReelsEmptyOrErrorState(
                    title = "No short videos yet",
                    subtitle = "Upload a short video from Create to watch and discover Reels here.",
                    actionLabel = "Refresh",
                    onActionClick = onRefresh,
                )
            }
            else -> {
                val pagerState = rememberPagerState(pageCount = { uiState.items.size })

                LaunchedEffect(pagerState.currentPage) {
                    replayTrigger = 0
                }

                // Keep only [currentPage .. currentPage + 1] prepared in the pool for instant swipe + low heap usage
                LaunchedEffect(pagerState.currentPage, uiState.items) {
                    activePostId = uiState.items.getOrNull(pagerState.currentPage)?.id
                    val windowIndices = pagerState.currentPage..
                        ((pagerState.currentPage + 1).coerceAtMost(uiState.items.lastIndex))
                    val activeEntries = windowIndices.map { idx ->
                        val item = uiState.items[idx]
                        item.id to item.videoUrl
                    }
                    playerPool.syncWindow(activeEntries)

                    if (
                        uiState.hasMore &&
                        !uiState.isLoadingMore &&
                        pagerState.currentPage >= (uiState.items.lastIndex - REELS_PREFETCH_THRESHOLD).coerceAtLeast(0)
                    ) {
                        onLoadMore()
                    }
                }

                VerticalPager(
                    state = pagerState,
                    beyondViewportPageCount = 0,
                    key = { index -> uiState.items[index].id },
                    modifier = Modifier.fillMaxSize(),
                ) { pageIndex ->
                    val post = uiState.items[pageIndex]
                    val isCurrentPage = pagerState.currentPage == pageIndex && !pagerState.isScrollInProgress
                    val exoPlayer = playerPool.getOrCreate(post.id, post.videoUrl)

                    ReelPageItem(
                        viewerUid = viewerUid,
                        post = post,
                        exoPlayer = exoPlayer,
                        isCurrentPage = isCurrentPage,
                        replaySignal = if (post.id == activePostId) replayTrigger else 0,
                        isLifecycleResumed = isLifecycleResumed,
                        isMuted = isMuted,
                        isLiked = post.id in uiState.likedPostIds,
                        isSaved = post.id in uiState.savedPostIds,
                        isFollowingAuthor = post.authorId in uiState.followedAuthorIds,
                        isFollowLoading = post.authorId in uiState.followingLoadingAuthorIds,
                        onToggleMute = { isMuted = !isMuted },
                        onToggleLike = { onToggleLike(post.id) },
                        onDoubleTapLike = { onDoubleTapLike(post.id) },
                        onToggleSave = { onToggleSave(post.id) },
                        onCommentClick = { onCommentClick(post.id) },
                        onShareClick = { postToShare = post },
                        onFollowClick = { onToggleFollowAuthor(post.authorId) },
                        onAuthorClick = { onAuthorClick(post.authorId) },
                        onHashtagClick = onHashtagClick,
                        onMentionClick = onMentionClick,
                    )
                }
            }
        }

        // Top overlay header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.62f), Color.Transparent),
                    ),
                ),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Reels",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (uiState.items.isNotEmpty()) {
                    IconButton(
                        onClick = { replayTrigger++ },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Replay,
                            contentDescription = "Restart video from beginning",
                            tint = Color.White,
                        )
                    }
                }
                IconButton(onClick = { isMuted = !isMuted }) {
                    Icon(
                        imageVector = if (isMuted) {
                            Icons.AutoMirrored.Filled.VolumeOff
                        } else {
                            Icons.AutoMirrored.Filled.VolumeUp
                        },
                        contentDescription = if (isMuted) "Unmute Reels" else "Mute Reels",
                        tint = Color.White,
                    )
                }
                val currentReel = uiState.items.firstOrNull { it.id == activePostId }
                    ?: uiState.items.firstOrNull()
                if (currentReel != null) {
                    var showReelMenu by remember { mutableStateOf(false) }
                    val authorLabel = currentReel.authorUsername.ifBlank {
                        currentReel.authorDisplayName.ifBlank { "user" }
                    }
                    Box {
                        IconButton(onClick = { showReelMenu = true }) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = "Reel actions",
                                tint = Color.White,
                            )
                        }
                        DropdownMenu(
                            expanded = showReelMenu,
                            onDismissRequest = { showReelMenu = false },
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            DropdownMenuItem(
                                text = { Text(text = "Share link") },
                                leadingIcon = {
                                    Icon(imageVector = Icons.Outlined.Share, contentDescription = null)
                                },
                                onClick = {
                                    showReelMenu = false
                                    shareReelPost(context, currentReel)
                                },
                            )
                            if (currentReel.authorId.isNotBlank() && currentReel.authorId != viewerUid) {
                                DropdownMenuItem(
                                    text = { Text(text = "Report Reel") },
                                    leadingIcon = {
                                        Icon(imageVector = Icons.Outlined.Flag, contentDescription = null)
                                    },
                                    onClick = {
                                        showReelMenu = false
                                        onOpenReportReel(currentReel)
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
                                        showReelMenu = false
                                        onOpenBlockAuthor(currentReel.authorId, authorLabel)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        val feedback = uiState.actionFeedback
        if (feedback != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 60.dp, start = 16.dp, end = 16.dp)
                    .clickable(onClick = onDismissActionFeedback),
            ) {
                Text(
                    text = feedback,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }

        val transientError = uiState.errorMessage ?: uiState.loadMoreError
        if (transientError != null && uiState.items.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 60.dp, start = 16.dp, end = 16.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = transientError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onDismissError) {
                        Text(text = "OK", color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
        }

        val shareTarget = postToShare
        if (shareTarget != null) {
            SendPostModalSheet(
                viewerUid = viewerUid,
                postId = shareTarget.id,
                onDismiss = { postToShare = null },
                onExternalShare = { shareReelPost(context, shareTarget) },
            )
        }

        if (uiState.reportTargetPost != null) {
            ReportContentDialog(
                targetLabel = "Reel",
                isSubmitting = uiState.isSubmittingReport,
                errorMessage = uiState.reportError,
                onSubmit = onSubmitReelReport,
                onDismiss = onDismissReportReel,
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
private fun ReelPageItem(
    viewerUid: String,
    post: Post,
    exoPlayer: ExoPlayer,
    isCurrentPage: Boolean,
    replaySignal: Int,
    isLifecycleResumed: Boolean,
    isMuted: Boolean,
    isLiked: Boolean,
    isSaved: Boolean,
    isFollowingAuthor: Boolean,
    isFollowLoading: Boolean,
    onToggleMute: () -> Unit,
    onToggleLike: () -> Unit,
    onDoubleTapLike: () -> Unit,
    onToggleSave: () -> Unit,
    onCommentClick: () -> Unit,
    onShareClick: () -> Unit,
    onFollowClick: () -> Unit,
    onAuthorClick: () -> Unit,
    onHashtagClick: (String) -> Unit,
    onMentionClick: (String) -> Unit,
) {
    var isManuallyPaused by remember(post.id) { mutableStateOf(false) }
    var isBuffering by remember(post.id) { mutableStateOf(false) }
    var isFirstFrameRendered by remember(post.id) { mutableStateOf(false) }
    var showHeartBurst by remember { mutableStateOf(false) }
    var isCaptionExpanded by remember(post.id) { mutableStateOf(false) }

    var currentPositionMs by remember(post.id) { mutableLongStateOf(0L) }
    var resolvedDurationMs by remember(post.id, post.durationMs) {
        mutableLongStateOf(post.durationMs.coerceAtLeast(0L))
    }
    var isScrubbing by remember(post.id) { mutableStateOf(false) }
    var scrubFraction by remember(post.id) { mutableFloatStateOf(0f) }

    val currentIsLiked by rememberUpdatedState(isLiked)
    val currentOnDoubleTapLike by rememberUpdatedState(onDoubleTapLike)

    LaunchedEffect(showHeartBurst) {
        if (showHeartBurst) {
            delay(HEART_BURST_DURATION_MS)
            showHeartBurst = false
        }
    }

    val burstScale by animateFloatAsState(
        targetValue = if (showHeartBurst) 1f else 0.6f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "reelHeartBurstScale",
    )

    DisposableEffect(exoPlayer, post.id) {
        val syncTimeline: () -> Unit = {
            val dur = exoPlayer.duration
            if (dur > 0L) resolvedDurationMs = dur
            if (!isScrubbing) currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
        }
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                isFirstFrameRendered = true
                syncTimeline()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                syncTimeline()
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                syncTimeline()
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    LaunchedEffect(isCurrentPage) {
        if (!isCurrentPage) {
            isManuallyPaused = false
            exoPlayer.playWhenReady = false
            exoPlayer.pause()
            exoPlayer.seekTo(0L)
            currentPositionMs = 0L
        }
    }

    LaunchedEffect(replaySignal) {
        if (replaySignal > 0 && isCurrentPage) {
            isManuallyPaused = false
            isScrubbing = false
            if (exoPlayer.playbackState == Player.STATE_IDLE) {
                exoPlayer.prepare()
            }
            exoPlayer.seekTo(0L)
            currentPositionMs = 0L
            exoPlayer.playWhenReady = true
            exoPlayer.play()
        }
    }

    val shouldPlay = isCurrentPage && isLifecycleResumed && !isManuallyPaused
    LaunchedEffect(exoPlayer, shouldPlay) {
        exoPlayer.playWhenReady = shouldPlay
        if (!shouldPlay) {
            exoPlayer.pause()
            currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
        } else {
            if (exoPlayer.playbackState == Player.STATE_IDLE) {
                exoPlayer.prepare()
            }
            if (exoPlayer.playbackState == Player.STATE_ENDED) {
                exoPlayer.seekTo(0L)
            }
            exoPlayer.play()
            while (true) {
                val dur = exoPlayer.duration
                if (dur > 0L) resolvedDurationMs = dur
                if (!isScrubbing) {
                    currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                }
                delay(PROGRESS_POLL_INTERVAL_MS)
            }
        }
    }

    LaunchedEffect(exoPlayer, isMuted, isCurrentPage) {
        exoPlayer.volume = if (!isCurrentPage || isMuted) 0f else 1f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(post.id) {
                detectTapGestures(
                    onTap = { isManuallyPaused = !isManuallyPaused },
                    onDoubleTap = {
                        if (!currentIsLiked) {
                            showHeartBurst = true
                        }
                        currentOnDoubleTapLike()
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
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
            update = { view ->
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
            },
            onRelease = { view ->
                view.player = null
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (!isFirstFrameRendered && post.thumbnailUrl.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(post.thumbnailUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = "Reel thumbnail",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (isManuallyPaused) {
            Surface(
                color = Color.Black.copy(alpha = 0.56f),
                shape = CircleShape,
                modifier = Modifier
                    .size(64.dp)
                    .clickable {
                        isManuallyPaused = false
                        if (exoPlayer.playbackState == Player.STATE_IDLE) {
                            exoPlayer.prepare()
                        }
                        if (exoPlayer.playbackState == Player.STATE_ENDED) {
                            exoPlayer.seekTo(0L)
                        }
                        exoPlayer.playWhenReady = true
                        exoPlayer.play()
                    },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Resume Reel",
                        tint = Color.White,
                        modifier = Modifier.size(38.dp),
                    )
                }
            }
        } else if (isBuffering && shouldPlay) {
            CircularProgressIndicator(
                color = Color.White.copy(alpha = 0.85f),
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(40.dp),
            )
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = showHeartBurst,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Icon(
                imageVector = Icons.Filled.Favorite,
                contentDescription = null,
                tint = TimeHopCoral,
                modifier = Modifier
                    .size(92.dp)
                    .scale(burstScale),
            )
        }

        // Bottom scrim + overlay controls
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f)),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .pointerInput(Unit) {
                    detectTapGestures { /* Consume overlay taps so bottom bar/scrubber don't pause/like */ }
                }
                .padding(start = 16.dp, end = 12.dp, bottom = 10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
            ) {
                // Creator profile + Follow chip + expandable caption
                val authorLabel = post.authorUsername.ifBlank {
                    post.authorDisplayName.ifBlank { "user" }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp, bottom = 8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.clickable(onClick = onAuthorClick),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            UserAvatar(
                                photoUrl = post.authorPhotoUrl,
                                displayName = post.authorDisplayName.ifBlank { authorLabel },
                                size = 38.dp,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "@$authorLabel",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        if (post.authorId.isNotBlank() && post.authorId != viewerUid) {
                            Spacer(modifier = Modifier.width(10.dp))
                            OutlinedButton(
                                onClick = onFollowClick,
                                enabled = !isFollowLoading,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isFollowingAuthor) Color.White.copy(alpha = 0.6f) else TimeHopCoral,
                                ),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (isFollowingAuthor) {
                                        Color.Transparent
                                    } else {
                                        TimeHopCoral.copy(alpha = 0.9f)
                                    },
                                    contentColor = Color.White,
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp),
                            ) {
                                if (isFollowLoading) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 1.5.dp,
                                        modifier = Modifier.size(14.dp),
                                    )
                                } else {
                                    Text(
                                        text = if (isFollowingAuthor) "Following" else "Follow",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }

                    if (post.caption.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val annotatedCaption = remember(post.caption, authorLabel) {
                            buildCaptionAnnotatedString(
                                authorLabel = authorLabel,
                                caption = post.caption,
                                onHashtagClick = onHashtagClick,
                                onMentionClick = onMentionClick,
                            )
                        }
                        var canExpand by remember(post.id, post.caption) { mutableStateOf(false) }
                        Text(
                            text = annotatedCaption,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            maxLines = if (isCaptionExpanded) 8 else 2,
                            overflow = TextOverflow.Ellipsis,
                            onTextLayout = { result ->
                                if (!isCaptionExpanded) {
                                    canExpand = result.hasVisualOverflow
                                }
                            },
                            modifier = Modifier.clickable { isCaptionExpanded = !isCaptionExpanded },
                        )
                        if (canExpand || isCaptionExpanded) {
                            Text(
                                text = if (isCaptionExpanded) "less" else "more",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.75f),
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .clickable { isCaptionExpanded = !isCaptionExpanded },
                            )
                        }
                    }
                }

                // Right-side vertical action bar: Like, Comment, Bookmark, Share
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(bottom = 8.dp),
                ) {
                    ReelActionButton(
                        icon = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        tint = if (isLiked) TimeHopCoral else Color.White,
                        contentDescription = if (isLiked) "Unlike" else "Like",
                        label = post.likeCount.toString(),
                        onClick = onToggleLike,
                    )
                    ReelActionButton(
                        icon = Icons.Outlined.ChatBubbleOutline,
                        tint = Color.White,
                        contentDescription = "Comments",
                        label = post.commentCount.toString(),
                        onClick = onCommentClick,
                    )
                    ReelActionButton(
                        icon = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        tint = if (isSaved) TimeHopCoral else Color.White,
                        contentDescription = if (isSaved) "Remove bookmark" else "Save Reel",
                        label = null,
                        onClick = onToggleSave,
                    )
                    ReelActionButton(
                        icon = Icons.Outlined.Share,
                        tint = Color.White,
                        contentDescription = "Share Reel",
                        label = null,
                        onClick = onShareClick,
                    )
                }
            }

            // Seekable scrubber bar & timestamp
            val activePositionMs = if (isScrubbing && resolvedDurationMs > 0L) {
                PostValidator.calculateSeekPositionFromFraction(scrubFraction, resolvedDurationMs)
            } else {
                currentPositionMs
            }
            val activeProgress = if (isScrubbing) {
                scrubFraction
            } else {
                PostValidator.calculatePlaybackProgress(currentPositionMs, resolvedDurationMs)
            }

            if (resolvedDurationMs > 0L) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Slider(
                        value = activeProgress,
                        onValueChange = { next ->
                            isScrubbing = true
                            scrubFraction = next.coerceIn(0f, 1f)
                        },
                        onValueChangeFinished = {
                            val targetMs = PostValidator.calculateSeekPositionFromFraction(
                                fraction = scrubFraction,
                                totalDurationMs = resolvedDurationMs,
                            )
                            exoPlayer.seekTo(targetMs)
                            currentPositionMs = targetMs
                            isScrubbing = false
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = TimeHopCoral,
                            activeTrackColor = TimeHopCoral,
                            inactiveTrackColor = Color.White.copy(alpha = 0.35f),
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(24.dp),
                    )
                    Text(
                        text = PostValidator.formatPlaybackTimestamp(
                            currentPositionMs = activePositionMs,
                            totalDurationMs = resolvedDurationMs,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.9f),
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.clickable(onClick = onToggleMute),
                    ) {
                        Text(
                            text = if (isMuted) "Muted" else "Audio on",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReelActionButton(
    icon: ImageVector,
    tint: Color,
    contentDescription: String,
    label: String?,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(30.dp),
            )
        }
        if (label != null) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun ReelsEmptyOrErrorState(
    title: String,
    subtitle: String,
    actionLabel: String,
    onActionClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Outlined.PlayCircle,
            contentDescription = null,
            tint = TimeHopCoral,
            modifier = Modifier.size(64.dp),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.72f),
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onActionClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = TimeHopCoral,
                contentColor = Color.White,
            ),
        ) {
            Text(text = actionLabel)
        }
    }
}

private fun shareReelPost(context: Context, post: Post) {
    val author = post.authorUsername.ifBlank { post.authorDisplayName.ifBlank { "TimeHop creator" } }
    val deepLink = TimeHopShareLinks.postShareUrl(post.id)
    val shareBody = buildString {
        append("Watch @$author on TimeHop")
        if (post.caption.isNotBlank()) {
            append(": \"${post.caption.trim().take(120)}\"")
        }
        append("\n$deepLink")
    }
    shareTimeHopLink(
        context = context,
        textBody = shareBody,
        chooserTitle = "Share Reel",
    )
}

/**
 * Bounded Media3 [ExoPlayer] pool scoped to [ReelsScreen].
 * Keeps only the current page plus immediate neighbors (`currentPage +- 1`) prepared so swiping
 * between clips feels instant while preventing player/codec leaks.
 */
@Stable
private class ReelsPlayerPool(
    private val appContext: Context,
) {
    private val players = LinkedHashMap<String, ExoPlayer>()
    private val boundUrls = mutableMapOf<String, String>()

    fun getOrCreate(postId: String, videoUrl: String): ExoPlayer {
        val existing = players[postId]
        if (existing != null && boundUrls[postId] == videoUrl) {
            return existing
        }
        existing?.release()
        val created = buildMemorySafeExoPlayer(
            context = appContext,
            videoUrl = videoUrl,
            repeatMode = Player.REPEAT_MODE_ONE,
            maxBufferMs = 4_000,
            targetBufferBytes = 6 * 1024 * 1024,
        )
        players[postId] = created
        boundUrls[postId] = videoUrl
        return created
    }

    fun syncWindow(activeEntries: List<Pair<String, String>>) {
        val activeIds = activeEntries.map { it.first }.toSet()
        val iterator = players.entries.iterator()
        while (iterator.hasNext()) {
            val (id, player) = iterator.next()
            if (id !in activeIds) {
                player.release()
                boundUrls.remove(id)
                iterator.remove()
            }
        }
        for ((postId, videoUrl) in activeEntries) {
            getOrCreate(postId, videoUrl)
        }
    }

    fun releaseAll() {
        players.values.forEach { it.release() }
        players.clear()
        boundUrls.clear()
    }
}
