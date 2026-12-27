package sk.sksv.timepassapp.feature.post.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlinx.coroutines.delay
import sk.sksv.timepassapp.core.designsystem.component.TimeHopVideoPlayer
import sk.sksv.timepassapp.core.designsystem.component.UserAvatar
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopCoral
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopSurfaceVariant
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.core.model.User
import java.text.DateFormat
import java.util.Date

/**
 * Shared post card body rendered in both Home Feed and Post Detail.
 * Supports instantaneous heart toggle, double-tap photo like/unlike toggle with
 * animated heart burst on like, and optional single-tap navigation via [onPostClick].
 */
@Composable
fun PostCardContent(
    post: Post,
    onAuthorClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLiked: Boolean = false,
    onToggleLike: () -> Unit = {},
    onDoubleTapLike: () -> Unit = {},
    isSaved: Boolean = false,
    onToggleSave: (() -> Unit)? = null,
    onCommentClick: (() -> Unit)? = null,
    onShareClick: (() -> Unit)? = null,
    onShareLinkClick: (() -> Unit)? = null,
    onReportPostClick: (() -> Unit)? = null,
    onBlockAuthorClick: (() -> Unit)? = null,
    onPostClick: (() -> Unit)? = null,
    onHashtagClick: ((String) -> Unit)? = null,
    onMentionClick: ((String) -> Unit)? = null,
    showFollowAction: Boolean = false,
    isFollowingAuthor: Boolean = false,
    isFollowLoading: Boolean = false,
    onFollowClick: (() -> Unit)? = null,
    isVideoAutoPlayEnabled: Boolean = true,
    isMuted: Boolean = true,
    onToggleMute: (() -> Unit)? = null,
) {
    val authorLabel = post.authorUsername.ifBlank { post.authorDisplayName.ifBlank { "user" } }
    var showHeartBurst by remember { mutableStateOf(false) }

    val currentIsLiked by rememberUpdatedState(isLiked)
    val currentOnDoubleTap by rememberUpdatedState(onDoubleTapLike)
    val currentOnPostClick by rememberUpdatedState(onPostClick)
    val hasPostClick = onPostClick != null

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
        label = "heartBurstScale",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onAuthorClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            UserAvatar(
                photoUrl = post.authorPhotoUrl,
                displayName = post.authorDisplayName.ifBlank { authorLabel },
                size = 38.dp,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                if (post.authorDisplayName.isNotBlank()) {
                    Text(
                        text = post.authorDisplayName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = "@$authorLabel",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (showFollowAction && onFollowClick != null) {
                TextButton(
                    onClick = onFollowClick,
                    enabled = !isFollowLoading,
                ) {
                    if (isFollowLoading) {
                        CircularProgressIndicator(
                            color = TimeHopCoral,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                    } else {
                        Text(
                            text = if (isFollowingAuthor) "Following" else "Follow",
                            fontWeight = FontWeight.SemiBold,
                            color = if (isFollowingAuthor) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                TimeHopCoral
                            },
                        )
                    }
                }
            }
            if (onShareLinkClick != null || onReportPostClick != null || onBlockAuthorClick != null) {
                var showPostMenu by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { showPostMenu = true }) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "Post actions",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    DropdownMenu(
                        expanded = showPostMenu,
                        onDismissRequest = { showPostMenu = false },
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        if (onShareLinkClick != null) {
                            DropdownMenuItem(
                                text = { Text(text = "Share link") },
                                leadingIcon = {
                                    Icon(imageVector = Icons.Outlined.Share, contentDescription = null)
                                },
                                onClick = {
                                    showPostMenu = false
                                    onShareLinkClick()
                                },
                            )
                        }
                        if (onReportPostClick != null) {
                            DropdownMenuItem(
                                text = { Text(text = "Report post") },
                                leadingIcon = {
                                    Icon(imageVector = Icons.Outlined.Flag, contentDescription = null)
                                },
                                onClick = {
                                    showPostMenu = false
                                    onReportPostClick()
                                },
                            )
                        }
                        if (onBlockAuthorClick != null) {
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
                                    showPostMenu = false
                                    onBlockAuthorClick()
                                },
                            )
                        }
                    }
                }
            }
        }

        val mediaBoxModifier = if (post.isVideo) {
            Modifier
                .fillMaxWidth()
                .background(Color.Black)
        } else {
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .pointerInput(post.id, hasPostClick) {
                    detectTapGestures(
                        onTap = if (hasPostClick) {
                            { currentOnPostClick?.invoke() }
                        } else {
                            null
                        },
                        onDoubleTap = {
                            if (!currentIsLiked) {
                                showHeartBurst = true
                            }
                            currentOnDoubleTap()
                        },
                    )
                }
        }

        Box(
            modifier = mediaBoxModifier,
            contentAlignment = Alignment.Center,
        ) {
            if (post.isVideo) {
                TimeHopVideoPlayer(
                    videoUrl = post.videoUrl,
                    thumbnailUrl = post.displayImageUrl,
                    durationMs = post.durationMs,
                    shouldPlay = isVideoAutoPlayEnabled,
                    isMuted = isMuted,
                    onToggleMute = onToggleMute,
                    onDoubleTap = {
                        if (!currentIsLiked) {
                            showHeartBurst = true
                        }
                        currentOnDoubleTap()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else if (post.isCarousel) {
                val urls = post.mediaUrls
                val pagerState = rememberPagerState(pageCount = { urls.size })
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.matchParentSize(),
                ) { page ->
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(urls[page])
                            .crossfade(true)
                            .build(),
                        contentDescription = post.caption.ifBlank { "Post photo ${page + 1}" },
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    )
                }
                Surface(
                    color = Color.Black.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                ) {
                    Text(
                        text = "${pagerState.currentPage + 1}/${urls.size}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                CarouselPageDots(
                    pageCount = urls.size,
                    currentPage = pagerState.currentPage,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp),
                )
            } else {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(post.displayImageUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = post.caption.ifBlank { "Post photo" },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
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
                    tint = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier
                        .size(88.dp)
                        .scale(burstScale),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 44.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onToggleLike)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Icon(
                    imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (isLiked) "Unlike post" else "Like post",
                    tint = if (isLiked) TimeHopCoral else MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${post.likeCount}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            val commentAction = onCommentClick ?: onPostClick
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 44.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .let { base -> if (commentAction != null) base.clickable(onClick = commentAction) else base }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = "Comments",
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${post.commentCount}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
            }
            if (onShareClick != null) {
                IconButton(onClick = onShareClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Send,
                        contentDescription = "Send post in chat",
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
            if (onShareLinkClick != null) {
                IconButton(onClick = onShareLinkClick) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = "Share post link",
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
            if (onToggleSave != null) {
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onToggleSave) {
                    Icon(
                        imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (isSaved) "Remove bookmark" else "Save post",
                        tint = if (isSaved) TimeHopCoral else MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(23.dp),
                    )
                }
            }
        }

        val footerModifier = Modifier
            .fillMaxWidth()
            .let { base -> if (onPostClick != null) base.clickable(onClick = onPostClick) else base }

        Column(modifier = footerModifier) {
            if (post.caption.isNotBlank()) {
                Text(
                    text = buildCaptionAnnotatedString(
                        authorLabel = authorLabel,
                        caption = post.caption,
                        onHashtagClick = onHashtagClick,
                        onMentionClick = onMentionClick,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            if (post.createdAtMillis > 0L) {
                val formattedDate = DateFormat.getDateTimeInstance(
                    DateFormat.MEDIUM,
                    DateFormat.SHORT,
                ).format(Date(post.createdAtMillis))
                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun CarouselPageDots(
    pageCount: Int,
    currentPage: Int,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = Color.Black.copy(alpha = 0.42f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(pageCount) { index ->
                val active = index == currentPage
                Box(
                    modifier = Modifier
                        .size(if (active) 7.dp else 5.dp)
                        .clip(CircleShape)
                        .background(
                            if (active) TimeHopCoral else Color.White.copy(alpha = 0.65f),
                        ),
                )
            }
        }
    }
}

fun buildCaptionAnnotatedString(
    authorLabel: String,
    caption: String,
    onHashtagClick: ((String) -> Unit)?,
    onMentionClick: ((String) -> Unit)? = null,
) = buildAnnotatedString {
    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
        append(authorLabel)
    }
    append("  ")
    appendRichCaptionBody(
        text = caption,
        onHashtagClick = onHashtagClick,
        onMentionClick = onMentionClick,
    )
}

/** Appends rich `#hashtag` and `@mention` clickable links onto an [AnnotatedString.Builder]. */
fun androidx.compose.ui.text.AnnotatedString.Builder.appendRichCaptionBody(
    text: String,
    onHashtagClick: ((String) -> Unit)? = null,
    onMentionClick: ((String) -> Unit)? = null,
) {
    var cursor = 0
    for (match in CAPTION_TOKEN_REGEX.findAll(text)) {
        val start = match.range.first
        val endExclusive = match.range.last + 1
        if (start > cursor) {
            append(text.substring(cursor, start))
        }
        val rawToken = match.value
        val style = SpanStyle(color = TimeHopCoral, fontWeight = FontWeight.Medium)
        if (rawToken.startsWith("#")) {
            val tag = rawToken.drop(1).lowercase()
            if (onHashtagClick != null) {
                withLink(
                    LinkAnnotation.Clickable(
                        tag = "hashtag_$tag",
                        linkInteractionListener = { onHashtagClick(tag) },
                    ),
                ) {
                    withStyle(style) { append(rawToken) }
                }
            } else {
                withStyle(style) { append(rawToken) }
            }
        } else if (rawToken.startsWith("@")) {
            val username = rawToken.drop(1).lowercase()
            if (onMentionClick != null) {
                withLink(
                    LinkAnnotation.Clickable(
                        tag = "mention_$username",
                        linkInteractionListener = { onMentionClick(username) },
                    ),
                ) {
                    withStyle(style) { append(rawToken) }
                }
            } else {
                withStyle(style) { append(rawToken) }
            }
        }
        cursor = endExclusive
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}

private val CAPTION_TOKEN_REGEX = Regex("#([A-Za-z0-9_]{1,40})|@([A-Za-z0-9_.]{1,30})")
private const val HEART_BURST_DURATION_MS = 550L

/** Horizontal chip strip suggesting matching `@username` accounts during `@mention` typing. */
@Composable
fun MentionSuggestionsBar(
    suggestions: List<User>,
    onSelectUsername: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (suggestions.isEmpty()) return
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(
            items = suggestions,
            key = { it.uid },
        ) { user ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.clickable { onSelectUsername(user.username) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    UserAvatar(
                        photoUrl = user.photoUrl,
                        displayName = user.displayName.ifBlank { user.username },
                        size = 22.dp,
                    )
                    Text(
                        text = "@${user.username}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}
