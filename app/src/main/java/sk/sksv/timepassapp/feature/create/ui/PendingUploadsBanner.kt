package sk.sksv.timepassapp.feature.create.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopCoral
import sk.sksv.timepassapp.feature.create.domain.model.PendingUpload
import sk.sksv.timepassapp.feature.create.domain.model.UploadJobStatus

/**
 * Persistent background upload queue status banner rendered across Home and Create Post
 * with live progress, retry controls on failure, and cancel/dismiss actions.
 */
@Composable
fun PendingUploadsBanner(
    uploads: List<PendingUpload>,
    onRetry: (String) -> Unit,
    onCancelOrDismiss: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (uploads.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        uploads.forEach { upload ->
            PendingUploadCard(
                upload = upload,
                onRetry = { onRetry(upload.id) },
                onCancelOrDismiss = { onCancelOrDismiss(upload.id) },
            )
        }
    }
}

@Composable
private fun PendingUploadCard(
    upload: PendingUpload,
    onRetry: () -> Unit,
    onCancelOrDismiss: () -> Unit,
) {
    val isFailed = upload.status == UploadJobStatus.FAILED
    val isCompleted = upload.status == UploadJobStatus.COMPLETED
    val containerColor = if (isFailed) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val contentColor = if (isFailed) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = when (upload.status) {
                        UploadJobStatus.FAILED -> Icons.Outlined.ErrorOutline
                        UploadJobStatus.COMPLETED -> Icons.Outlined.CheckCircle
                        else -> Icons.Outlined.CloudUpload
                    },
                    contentDescription = null,
                    tint = if (isFailed) MaterialTheme.colorScheme.error else TimeHopCoral,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isFailed) {
                            upload.errorMessage ?: upload.statusMessage
                        } else {
                            upload.statusMessage.ifBlank { "Uploading post..." }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (upload.caption.isNotBlank()) {
                        Text(
                            text = upload.caption,
                            style = MaterialTheme.typography.labelSmall,
                            color = contentColor.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (isFailed) {
                    TextButton(
                        onClick = onRetry,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "Retry",
                            color = TimeHopCoral,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                IconButton(
                    onClick = onCancelOrDismiss,
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = if (isCompleted || isFailed) "Dismiss" else "Cancel upload",
                        tint = contentColor.copy(alpha = 0.75f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            if (upload.status == UploadJobStatus.QUEUED ||
                upload.status == UploadJobStatus.UPLOADING ||
                upload.status == UploadJobStatus.PUBLISHING
            ) {
                Spacer(modifier = Modifier.height(6.dp))
                if (upload.status == UploadJobStatus.QUEUED) {
                    LinearProgressIndicator(
                        color = TimeHopCoral,
                        trackColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                    )
                } else {
                    LinearProgressIndicator(
                        progress = { upload.progress.coerceIn(0f, 1f) },
                        color = TimeHopCoral,
                        trackColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                    )
                }
            }
        }
    }
}
