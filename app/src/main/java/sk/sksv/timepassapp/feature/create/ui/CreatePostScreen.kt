package sk.sksv.timepassapp.feature.create.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import sk.sksv.timepassapp.core.designsystem.component.TimeHopTopBar
import sk.sksv.timepassapp.core.designsystem.component.TimeHopVideoPlayer
import sk.sksv.timepassapp.core.designsystem.component.rememberPostMediaSourceController
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopBorder
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopCoral
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopCoralSoft
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopSurfaceVariant
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopTextPrimary
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.feature.auth.ui.components.AuthPrimaryButton
import sk.sksv.timepassapp.feature.create.domain.validation.PostValidator
import sk.sksv.timepassapp.feature.post.ui.components.MentionSuggestionsBar

@Composable
fun CreatePostRoute(
    currentUserId: String,
    onPostCreated: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CreatePostViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(currentUserId) {
        viewModel.observeQueue(currentUserId)
    }

    LaunchedEffect(uiState.isPublished) {
        if (uiState.isPublished) {
            viewModel.onPublishedHandled()
            onPostCreated()
        }
    }

    val mediaSourceController = rememberPostMediaSourceController(
        sheetTitle = "Add photos or a short video",
        onMediaSelected = viewModel::onMediaSelected,
        onMultipleMediaSelected = viewModel::onMultipleMediaSelected,
        onError = viewModel::onPhotoError,
    )

    CreatePostScreen(
        uiState = uiState,
        onTakePhotoClick = mediaSourceController.launchPhotoCamera,
        onRecordVideoClick = mediaSourceController.launchVideoCamera,
        onChooseGalleryClick = mediaSourceController.launchGallery,
        onAddMorePhotosClick = mediaSourceController.launchAddMorePhotos,
        onChangeMediaClick = mediaSourceController.openSourceSheet,
        onRemovePhotoAt = viewModel::onRemovePhotoAt,
        onRemoveMediaClick = viewModel::onRemovePhoto,
        onTrimRangeChanged = viewModel::onTrimRangeChanged,
        onApplyTrim = viewModel::onApplyTrim,
        onRetryPendingUpload = viewModel::onRetryPendingUpload,
        onCancelOrDismissPendingUpload = viewModel::onCancelOrDismissPendingUpload,
        onCaptionChanged = { value -> viewModel.onCaptionChanged(value, currentUserId) },
        onSelectMention = viewModel::onSelectMentionSuggestion,
        onShareClick = { viewModel.onPublish(currentUserId) },
        modifier = modifier,
    )
}

/** Screen for selecting or capturing photos (up to 5) or a short video, adding a caption, and sharing a post. */
@Composable
fun CreatePostScreen(
    uiState: CreatePostUiState,
    onTakePhotoClick: () -> Unit = {},
    onRecordVideoClick: () -> Unit = {},
    onChooseGalleryClick: () -> Unit = {},
    onAddMorePhotosClick: () -> Unit = {},
    onChangeMediaClick: () -> Unit = {},
    onRemovePhotoAt: (Int) -> Unit = {},
    onRemoveMediaClick: () -> Unit = {},
    onTrimRangeChanged: (Long, Long) -> Unit = { _, _ -> },
    onApplyTrim: () -> Unit = {},
    onRetryPendingUpload: (String) -> Unit = {},
    onCancelOrDismissPendingUpload: (String) -> Unit = {},
    onCaptionChanged: (String) -> Unit = {},
    onSelectMention: (String) -> Unit = {},
    onShareClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        TimeHopTopBar(
            title = "New Post",
            actions = {
                if (uiState.isPublishing) {
                    CircularProgressIndicator(
                        color = TimeHopCoral,
                        strokeWidth = 2.dp,
                        modifier = Modifier
                            .padding(end = 16.dp)
                            .size(20.dp),
                    )
                } else {
                    TextButton(
                        onClick = onShareClick,
                        enabled = uiState.canPublish,
                    ) {
                        Text(
                            text = "Share",
                            color = if (uiState.canPublish) {
                                TimeHopCoral
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
        ) {
            if (uiState.pendingUploads.isNotEmpty()) {
                PendingUploadsBanner(
                    uploads = uiState.pendingUploads,
                    onRetry = onRetryPendingUpload,
                    onCancelOrDismiss = onCancelOrDismissPendingUpload,
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (uiState.selectedMediaUris.isEmpty()) {
                EmptyMediaSelectorCard(
                    onTakePhotoClick = onTakePhotoClick,
                    onRecordVideoClick = onRecordVideoClick,
                    onChooseGalleryClick = onChooseGalleryClick,
                    enabled = !uiState.isPublishing && !uiState.isValidatingMedia,
                )
            } else {
                if (uiState.selectedMediaType == MediaType.VIDEO) {
                    var isPreviewMuted by rememberSaveable { mutableStateOf(false) }
                    TimeHopVideoPlayer(
                        videoUrl = uiState.selectedMediaUris.first(),
                        durationMs = uiState.sourceVideoDurationMs,
                        shouldPlay = !uiState.isPublishing && !uiState.isTrimming,
                        isMuted = isPreviewMuted,
                        onToggleMute = { isPreviewMuted = !isPreviewMuted },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
                    )
                } else if (uiState.selectedMediaUris.size == 1) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(uiState.selectedMediaUris.first())
                            .crossfade(true)
                            .build(),
                        contentDescription = "Selected post photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(TimeHopSurfaceVariant)
                            .border(1.dp, TimeHopBorder, RoundedCornerShape(12.dp)),
                    )
                } else {
                    val uris = uiState.selectedMediaUris
                    val pagerState = rememberPagerState(pageCount = { uris.size })
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(TimeHopSurfaceVariant)
                            .border(1.dp, TimeHopBorder, RoundedCornerShape(12.dp)),
                    ) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize(),
                        ) { page ->
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(uris[page])
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "Selected photo ${page + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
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
                                text = "${pagerState.currentPage + 1}/${uris.size}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        if (!uiState.isPublishing) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.6f),
                                shape = CircleShape,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(10.dp)
                                    .size(30.dp),
                            ) {
                                IconButton(
                                    onClick = { onRemovePhotoAt(pagerState.currentPage) },
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Remove photo",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                        Surface(
                            color = Color.Black.copy(alpha = 0.42f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 10.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                repeat(uris.size) { index ->
                                    val active = index == pagerState.currentPage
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
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (uiState.canAddMorePhotos) {
                        TextButton(
                            onClick = onAddMorePhotosClick,
                            enabled = !uiState.isPublishing,
                        ) {
                            Text(
                                text = "+ Add photos (${uiState.selectedMediaUris.size}/${PostValidator.MAX_CAROUSEL_PHOTOS})",
                                color = TimeHopCoral,
                            )
                        }
                    }
                    TextButton(
                        onClick = onChangeMediaClick,
                        enabled = !uiState.isPublishing,
                    ) {
                        Text(
                            text = "Replace",
                            color = TimeHopCoral,
                        )
                    }
                    TextButton(
                        onClick = onRemoveMediaClick,
                        enabled = !uiState.isPublishing && !uiState.isTrimming,
                    ) {
                        Text(
                            text = "Clear",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (uiState.selectedMediaType == MediaType.VIDEO && uiState.sourceVideoDurationMs > 0L) {
                    Spacer(modifier = Modifier.height(10.dp))
                    VideoTrimmerCard(
                        sourceDurationMs = uiState.sourceVideoDurationMs,
                        trimStartMs = uiState.trimStartMs,
                        trimEndMs = uiState.trimEndMs,
                        needsVideoTrim = uiState.needsVideoTrim,
                        isTrimming = uiState.isTrimming,
                        trimProgress = uiState.trimProgress,
                        trimError = uiState.trimError,
                        canApplyTrim = uiState.hasCustomTrimRange && !uiState.isTrimming && !uiState.isPublishing,
                        onRangeChanged = onTrimRangeChanged,
                        onApplyTrim = onApplyTrim,
                    )
                }
            }

            if (uiState.isPublishing && uiState.uploadProgress != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = uiState.uploadStatusText ?: "Uploading...",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = TimeHopCoral,
                )
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { uiState.uploadProgress.coerceIn(0f, 1f) },
                    color = TimeHopCoral,
                    trackColor = TimeHopCoralSoft,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                )
            }

            Spacer(modifier = Modifier.height(18.dp))
            if (uiState.mentionSuggestions.isNotEmpty()) {
                MentionSuggestionsBar(
                    suggestions = uiState.mentionSuggestions,
                    onSelectUsername = onSelectMention,
                )
            }
            OutlinedTextField(
                value = uiState.caption,
                onValueChange = onCaptionChanged,
                label = { Text(text = "Caption") },
                placeholder = { Text(text = "Write a caption...") },
                enabled = !uiState.isPublishing,
                isError = uiState.captionError != null,
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    cursorColor = MaterialTheme.colorScheme.primary,
                    focusedLabelColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            val captionSupport = uiState.captionError
                ?: "${PostValidator.normalizeCaption(uiState.caption).length}/${PostValidator.MAX_CAPTION_LENGTH}"
            Text(
                text = captionSupport,
                style = MaterialTheme.typography.labelMedium,
                color = if (uiState.captionError != null) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, top = 4.dp),
            )

            if (uiState.errorMessage != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = uiState.errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
            AuthPrimaryButton(
                text = "Share post",
                isLoading = uiState.isPublishing,
                enabled = uiState.canPublish,
                onClick = onShareClick,
            )
        }
    }
}

@Composable
private fun EmptyMediaSelectorCard(
    onTakePhotoClick: () -> Unit,
    onRecordVideoClick: () -> Unit,
    onChooseGalleryClick: () -> Unit,
    enabled: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .padding(horizontal = 20.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.AddPhotoAlternate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp),
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Share a Photo or Short Video",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Photos up to 10 MB • Videos up to 60s (50 MB)",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onTakePhotoClick,
                enabled = enabled,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onBackground),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.CameraAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "Photo")
            }
            OutlinedButton(
                onClick = onRecordVideoClick,
                enabled = enabled,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onBackground),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Videocam,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "Video")
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onChooseGalleryClick,
            enabled = enabled,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onBackground),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.PhotoLibrary,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = "Choose from gallery")
        }
    }
}

@Composable
private fun VideoTrimmerCard(
    sourceDurationMs: Long,
    trimStartMs: Long,
    trimEndMs: Long,
    needsVideoTrim: Boolean,
    isTrimming: Boolean,
    trimProgress: Float?,
    trimError: String?,
    canApplyTrim: Boolean,
    onRangeChanged: (Long, Long) -> Unit,
    onApplyTrim: () -> Unit,
) {
    val selectedDurationMs = (trimEndMs - trimStartMs).coerceAtLeast(0L)
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (needsVideoTrim) "Trim clip to <= 1:00" else "Trim video clip",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (needsVideoTrim) TimeHopCoral else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${PostValidator.formatDuration(trimStartMs)} – ${PostValidator.formatDuration(trimEndMs)} (${PostValidator.formatDuration(selectedDurationMs)})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            RangeSlider(
                value = trimStartMs.toFloat()..trimEndMs.toFloat(),
                onValueChange = { range ->
                    onRangeChanged(range.start.toLong(), range.endInclusive.toLong())
                },
                valueRange = 0f..sourceDurationMs.toFloat().coerceAtLeast(1000f),
                enabled = !isTrimming,
                colors = SliderDefaults.colors(
                    thumbColor = TimeHopCoral,
                    activeTrackColor = TimeHopCoral,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            if (trimError != null) {
                Text(
                    text = trimError,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            if (isTrimming) {
                val pct = ((trimProgress ?: 0f) * 100f).toInt().coerceIn(0, 100)
                Text(
                    text = "Trimming video locally... $pct%",
                    style = MaterialTheme.typography.labelSmall,
                    color = TimeHopCoral,
                )
                Spacer(modifier = Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { (trimProgress ?: 0f).coerceIn(0f, 1f) },
                    color = TimeHopCoral,
                    trackColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    OutlinedButton(
                        onClick = onApplyTrim,
                        enabled = canApplyTrim,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(text = "Apply trim")
                    }
                }
            }
        }
    }
}
