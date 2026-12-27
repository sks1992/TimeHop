package sk.sksv.timepassapp.core.designsystem.component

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopSurfaceVariant
import sk.sksv.timepassapp.core.model.Post

/**
 * Shared 3-column post thumbnail grid used across Profile (Posts & Saved),
 * Search Explore Grid, and Hashtag Explore results.
 */
@Composable
fun PostMediaGrid(
    posts: List<Post>,
    onPostClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows = posts.chunked(GRID_COLUMNS)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        rows.forEach { rowPosts ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                rowPosts.forEach { post ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .background(TimeHopSurfaceVariant)
                            .clickable { onPostClick(post.id) },
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(post.displayImageUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = post.caption.ifBlank {
                                when {
                                    post.isVideo -> "Video post"
                                    post.isCarousel -> "Photo carousel post"
                                    else -> "Post photo"
                                }
                            },
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        val badgeIcon = when {
                            post.isVideo -> Icons.Filled.PlayArrow
                            post.isCarousel -> Icons.Filled.Collections
                            else -> null
                        }
                        if (badgeIcon != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.Black.copy(alpha = 0.58f))
                                    .padding(4.dp),
                            ) {
                                Icon(
                                    imageVector = badgeIcon,
                                    contentDescription = if (post.isVideo) "Short video" else "Carousel post",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
                repeat(GRID_COLUMNS - rowPosts.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

private const val GRID_COLUMNS = 3
