package sk.sksv.timepassapp.core.designsystem.component

import android.content.Context
import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Forward5
import androidx.compose.material.icons.outlined.Replay5
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.upstream.DefaultAllocator
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlinx.coroutines.delay
import sk.sksv.timepassapp.R
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopCoral
import sk.sksv.timepassapp.feature.create.domain.validation.PostValidator

/**
 * Reusable Media3 ExoPlayer surface for short-video previews, Home feed cards, and Post Detail.
 * Uses a TextureView-backed [PlayerView] so scrolling in Compose lists stays glitch-free.
 */
@Composable
fun TimeHopVideoPlayer(
    videoUrl: String,
    modifier: Modifier = Modifier,
    thumbnailUrl: String = "",
    durationMs: Long = 0L,
    shouldPlay: Boolean = true,
    isMuted: Boolean = true,
    onToggleMute: (() -> Unit)? = null,
    onDoubleTap: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var isManuallyPaused by remember(videoUrl) { mutableStateOf(false) }
    var isFirstFrameRendered by remember(videoUrl) { mutableStateOf(false) }
    var videoAspectRatio by remember(videoUrl) { mutableFloatStateOf(1f) }
    var currentPositionMs by remember(videoUrl) { mutableLongStateOf(0L) }
    var isScrubbing by remember(videoUrl) { mutableStateOf(false) }
    var scrubFraction by remember(videoUrl) { mutableFloatStateOf(0f) }
    var resolvedDurationMs by remember(videoUrl, durationMs) {
        mutableLongStateOf(durationMs.coerceAtLeast(0L))
    }
    var isLifecycleResumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

    val exoPlayer = remember(videoUrl) {
        buildMemorySafeExoPlayer(
            context = context.applicationContext,
            videoUrl = videoUrl,
            repeatMode = Player.REPEAT_MODE_ONE,
        )
    }

    DisposableEffect(exoPlayer) {
        val syncTimeline: () -> Unit = {
            val playerDuration = exoPlayer.duration
            if (playerDuration > 0L) {
                resolvedDurationMs = playerDuration
            }
            if (!isScrubbing) {
                currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
        }
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                isFirstFrameRendered = true
                syncTimeline()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                syncTimeline()
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                syncTimeline()
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                syncTimeline()
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val ratio = (videoSize.width.toFloat() * videoSize.pixelWidthHeightRatio) /
                        videoSize.height.toFloat()
                    if (ratio > 0f) {
                        videoAspectRatio = ratio
                    }
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isLifecycleResumed = true
                Lifecycle.Event.ON_PAUSE -> isLifecycleResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val effectivePlay = shouldPlay && isLifecycleResumed && !isManuallyPaused
    LaunchedEffect(exoPlayer, effectivePlay) {
        exoPlayer.playWhenReady = effectivePlay
        if (!effectivePlay) {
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
                val playerDuration = exoPlayer.duration
                if (playerDuration > 0L) {
                    resolvedDurationMs = playerDuration
                }
                if (!isScrubbing) {
                    currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                }
                delay(PROGRESS_POLL_INTERVAL_MS)
            }
        }
    }

    LaunchedEffect(exoPlayer, isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    // Reset manual pause when a card scrolls away and later scrolls back into view.
    LaunchedEffect(shouldPlay) {
        if (!shouldPlay) {
            isManuallyPaused = false
        }
    }

    val currentOnDoubleTap by rememberUpdatedState(onDoubleTap)
    val configuration = LocalConfiguration.current
    val screenWidthDp = configuration.screenWidthDp.coerceAtLeast(240).toFloat()
    val maxAdaptiveHeightDp = (configuration.screenHeightDp * MAX_VIEWPORT_HEIGHT_FRACTION)
        .coerceAtLeast(MIN_VIDEO_HEIGHT_DP)
    val adaptiveHeight = (screenWidthDp / videoAspectRatio.coerceIn(0.45f, 2.4f))
        .coerceIn(MIN_VIDEO_HEIGHT_DP, maxAdaptiveHeightDp)
        .dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(adaptiveHeight)
            .background(Color.Black)
            .pointerInput(videoUrl, currentOnDoubleTap != null) {
                detectTapGestures(
                    onTap = { isManuallyPaused = !isManuallyPaused },
                    onDoubleTap = currentOnDoubleTap?.let { callback ->
                        { callback() }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = { ctx ->
                val view = LayoutInflater.from(ctx).inflate(
                    R.layout.view_timehop_player,
                    null,
                    false,
                ) as PlayerView
                view.player = exoPlayer
                view
            },
            update = { playerView ->
                if (playerView.player !== exoPlayer) {
                    playerView.player = exoPlayer
                }
            },
            onRelease = { playerView ->
                playerView.player = null
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (!isFirstFrameRendered && thumbnailUrl.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(thumbnailUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = "Video thumbnail",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (isManuallyPaused || !shouldPlay) {
            Surface(
                color = Color.Black.copy(alpha = 0.56f),
                shape = CircleShape,
                modifier = Modifier
                    .size(56.dp)
                    .clickable(enabled = shouldPlay) {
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
                        contentDescription = "Play video",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }
        }

        val activePositionMs = if (isScrubbing && resolvedDurationMs > 0L) {
            PostValidator.calculateSeekPositionFromFraction(
                fraction = scrubFraction,
                totalDurationMs = resolvedDurationMs,
            )
        } else {
            currentPositionMs
        }
        val activeProgress = if (isScrubbing) {
            scrubFraction
        } else {
            PostValidator.calculatePlaybackProgress(
                currentPositionMs = currentPositionMs,
                totalDurationMs = resolvedDurationMs,
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
                    ),
                )
                .pointerInput(Unit) {
                    detectTapGestures { /* Consume background taps within the bottom control area */ }
                }
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            if (resolvedDurationMs > 0L) {
                Slider(
                    value = activeProgress,
                    onValueChange = { nextFraction ->
                        isScrubbing = true
                        scrubFraction = nextFraction.coerceIn(0f, 1f)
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
                        .fillMaxWidth()
                        .height(26.dp),
                )
                Spacer(modifier = Modifier.height(4.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (resolvedDurationMs > 0L || activePositionMs > 0L) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.58f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            text = PostValidator.formatPlaybackTimestamp(
                                currentPositionMs = activePositionMs,
                                totalDurationMs = resolvedDurationMs,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (resolvedDurationMs > 0L) {
                        PlayerOverlayIconButton(
                            icon = Icons.Outlined.Replay5,
                            contentDescription = "Back 5 seconds",
                            onClick = {
                                val nextMs = PostValidator.calculateClampedSeekMs(
                                    currentPositionMs = currentPositionMs,
                                    deltaMs = -SEEK_STEP_MS,
                                    totalDurationMs = resolvedDurationMs,
                                )
                                exoPlayer.seekTo(nextMs)
                                currentPositionMs = nextMs
                            },
                        )
                        PlayerOverlayIconButton(
                            icon = Icons.Outlined.Forward5,
                            contentDescription = "Forward 5 seconds",
                            onClick = {
                                val nextMs = PostValidator.calculateClampedSeekMs(
                                    currentPositionMs = currentPositionMs,
                                    deltaMs = SEEK_STEP_MS,
                                    totalDurationMs = resolvedDurationMs,
                                )
                                exoPlayer.seekTo(nextMs)
                                currentPositionMs = nextMs
                            },
                        )
                    }
                    if (onToggleMute != null) {
                        PlayerOverlayIconButton(
                            icon = if (isMuted) {
                                Icons.AutoMirrored.Filled.VolumeOff
                            } else {
                                Icons.AutoMirrored.Filled.VolumeUp
                            },
                            contentDescription = if (isMuted) "Unmute video" else "Mute video",
                            onClick = onToggleMute,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerOverlayIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Surface(
        color = Color.Black.copy(alpha = 0.58f),
        shape = CircleShape,
        modifier = Modifier
            .size(34.dp)
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private const val PROGRESS_POLL_INTERVAL_MS = 100L
private const val SEEK_STEP_MS = 5_000L
private const val MAX_VIEWPORT_HEIGHT_FRACTION = 0.56f
private const val MIN_VIDEO_HEIGHT_DP = 180f

/**
 * Builds a Media3 [ExoPlayer] configured with a bounded buffer and heap allocator so multiple
 * video surfaces (Home, Reels, Stories) never exhaust low-memory device heaps.
 */
@OptIn(UnstableApi::class)
fun buildMemorySafeExoPlayer(
    context: Context,
    videoUrl: String = "",
    repeatMode: Int = Player.REPEAT_MODE_ONE,
    maxBufferMs: Int = 6_000,
    targetBufferBytes: Int = 10 * 1024 * 1024,
): ExoPlayer {
    val loadControl = DefaultLoadControl.Builder()
        .setAllocator(DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE))
        .setBufferDurationsMs(
            /* minBufferMs = */ 1_500,
            /* maxBufferMs = */ maxBufferMs.coerceAtLeast(1_500),
            /* bufferForPlaybackMs = */ 500,
            /* bufferForPlaybackAfterRebufferMs = */ 1_000,
        )
        .setTargetBufferBytes(targetBufferBytes)
        .setPrioritizeTimeOverSizeThresholds(true)
        .build()

    return ExoPlayer.Builder(context.applicationContext)
        .setLoadControl(loadControl)
        .build()
        .apply {
            this.repeatMode = repeatMode
            playWhenReady = false
            if (videoUrl.isNotBlank()) {
                setMediaItem(MediaItem.fromUri(videoUrl))
                prepare()
            }
        }
}
