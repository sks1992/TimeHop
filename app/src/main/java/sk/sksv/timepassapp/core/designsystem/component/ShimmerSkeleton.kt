package sk.sksv.timepassapp.core.designsystem.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Animated linear shimmer brush matching TimeHop's current light or dark surface palette. */
@Composable
fun rememberShimmerBrush(): Brush {
    val baseColor = MaterialTheme.colorScheme.surfaceVariant
    val highlightColor = MaterialTheme.colorScheme.surface
    val transition = rememberInfiniteTransition(label = "timeHopShimmer")
    val translate by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1200f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerTranslate",
    )
    return Brush.linearGradient(
        colors = listOf(baseColor, highlightColor, baseColor),
        start = Offset(x = translate - 350f, y = translate - 350f),
        end = Offset(x = translate, y = translate),
    )
}

@Composable
fun ShimmerBox(
    brush: Brush,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(6.dp),
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(brush),
    )
}

@Composable
fun ShimmerCircle(
    brush: Brush,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    ShimmerBox(
        brush = brush,
        shape = CircleShape,
        modifier = modifier.size(size),
    )
}

@Composable
fun ShimmerLine(
    brush: Brush,
    modifier: Modifier = Modifier,
    widthFraction: Float = 1f,
    height: Dp = 12.dp,
) {
    ShimmerBox(
        brush = brush,
        shape = RoundedCornerShape(height / 2),
        modifier = modifier
            .fillMaxWidth(widthFraction)
            .height(height),
    )
}

/** Facebook/Instagram-style skeleton for Home feed posts. */
@Composable
fun HomeFeedSkeleton(
    modifier: Modifier = Modifier,
    itemCount: Int = 2,
) {
    val brush = rememberShimmerBrush()
    Column(
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = "Loading feed" },
    ) {
        repeat(itemCount) { index ->
            PostCardSkeleton(brush = brush)
            if (index < itemCount - 1) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }
        }
    }
}

/** Skeleton placeholder for single Post detail loading. */
@Composable
fun PostDetailSkeleton(modifier: Modifier = Modifier) {
    val brush = rememberShimmerBrush()
    Column(
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = "Loading post" },
    ) {
        PostCardSkeleton(brush = brush)
    }
}

@Composable
private fun PostCardSkeleton(brush: Brush) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShimmerCircle(brush = brush, size = 38.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                ShimmerLine(brush = brush, widthFraction = 0.36f, height = 13.dp)
                Spacer(modifier = Modifier.height(6.dp))
                ShimmerLine(brush = brush, widthFraction = 0.24f, height = 11.dp)
            }
        }
        ShimmerBox(
            brush = brush,
            shape = RoundedCornerShape(0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        )
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ShimmerCircle(brush = brush, size = 24.dp)
            ShimmerCircle(brush = brush, size = 24.dp)
        }
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            ShimmerLine(brush = brush, widthFraction = 0.72f, height = 12.dp)
            Spacer(modifier = Modifier.height(8.dp))
            ShimmerLine(brush = brush, widthFraction = 0.42f, height = 11.dp)
        }
    }
}

/** Skeleton placeholder mirroring the Profile header, action button, and 3-column grid. */
@Composable
fun ProfileSkeleton(modifier: Modifier = Modifier) {
    val brush = rememberShimmerBrush()
    Column(
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = "Loading profile" },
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
                ShimmerCircle(brush = brush, size = 84.dp)
                Spacer(modifier = Modifier.width(20.dp))
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    repeat(3) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            ShimmerBox(brush = brush, modifier = Modifier.size(width = 32.dp, height = 18.dp))
                            Spacer(modifier = Modifier.height(6.dp))
                            ShimmerBox(brush = brush, modifier = Modifier.size(width = 52.dp, height = 11.dp))
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            ShimmerLine(brush = brush, widthFraction = 0.35f, height = 15.dp)
            Spacer(modifier = Modifier.height(8.dp))
            ShimmerLine(brush = brush, widthFraction = 0.65f, height = 12.dp)
            Spacer(modifier = Modifier.height(16.dp))
            ShimmerBox(
                brush = brush,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
            )
        }
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(16.dp))
        repeat(2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                repeat(3) {
                    ShimmerBox(
                        brush = brush,
                        shape = RoundedCornerShape(0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f),
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}

/** Skeleton placeholder for Search and Follow user lists. */
@Composable
fun UserListSkeleton(
    modifier: Modifier = Modifier,
    rowCount: Int = 6,
) {
    val brush = rememberShimmerBrush()
    Column(
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = "Loading users" },
    ) {
        repeat(rowCount) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ShimmerCircle(brush = brush, size = 48.dp)
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    ShimmerLine(brush = brush, widthFraction = 0.45f, height = 14.dp)
                    Spacer(modifier = Modifier.height(6.dp))
                    ShimmerLine(brush = brush, widthFraction = 0.28f, height = 11.dp)
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

/** Skeleton placeholder for chronological comments lists. */
@Composable
fun CommentsSkeleton(
    modifier: Modifier = Modifier,
    rowCount: Int = 6,
) {
    val brush = rememberShimmerBrush()
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(vertical = 8.dp)
            .semantics { contentDescription = "Loading comments" },
    ) {
        repeat(rowCount) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                ShimmerCircle(brush = brush, size = 34.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    ShimmerLine(brush = brush, widthFraction = 0.82f, height = 13.dp)
                    Spacer(modifier = Modifier.height(6.dp))
                    ShimmerLine(brush = brush, widthFraction = 0.46f, height = 11.dp)
                    Spacer(modifier = Modifier.height(6.dp))
                    ShimmerLine(brush = brush, widthFraction = 0.25f, height = 10.dp)
                }
            }
        }
    }
}
