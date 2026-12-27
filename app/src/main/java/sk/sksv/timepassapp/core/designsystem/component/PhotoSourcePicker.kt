package sk.sksv.timepassapp.core.designsystem.component

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import sk.sksv.timepassapp.core.common.createCameraTempImageUri
import sk.sksv.timepassapp.core.common.createCameraTempVideoUri
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopBackground
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopCoral
import sk.sksv.timepassapp.core.model.MediaType
import sk.sksv.timepassapp.feature.create.domain.validation.PostValidator

/** Actions exposed by [rememberPhotoSourceController] for picking from camera or gallery. */
@Stable
class PhotoSourceController(
    val openSourceSheet: () -> Unit,
    val launchCamera: () -> Unit,
    val launchGallery: () -> Unit,
)

/** Actions exposed by [rememberPostMediaSourceController] for picking/capturing photos (up to 5) or short videos. */
@Stable
class PostMediaSourceController(
    val openSourceSheet: () -> Unit,
    val launchPhotoCamera: () -> Unit,
    val launchVideoCamera: () -> Unit,
    val launchGallery: () -> Unit,
    val launchAddMorePhotos: () -> Unit,
)

/**
 * Coordinates camera capture (via FileProvider + TakePicture) and gallery selection (PickVisualMedia),
 * rendering an optional bottom sheet for choosing between them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberPhotoSourceController(
    sheetTitle: String,
    onPhotoSelected: (String) -> Unit,
    onError: (String) -> Unit,
): PhotoSourceController {
    val context = LocalContext.current
    var showSheet by rememberSaveable { mutableStateOf(false) }
    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onPhotoSelected(uri.toString())
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val capturedUri = pendingCameraUriString
        pendingCameraUriString = null
        if (success && capturedUri != null) {
            onPhotoSelected(capturedUri)
        }
    }

    val launchCameraAction: () -> Unit = {
        showSheet = false
        try {
            val captureUri: Uri = createCameraTempImageUri(context)
            pendingCameraUriString = captureUri.toString()
            cameraLauncher.launch(captureUri)
        } catch (_: ActivityNotFoundException) {
            pendingCameraUriString = null
            onError("No camera app found on this device")
        } catch (_: Exception) {
            pendingCameraUriString = null
            onError("Unable to open camera")
        }
    }

    val launchGalleryAction: () -> Unit = {
        showSheet = false
        galleryLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
    }

    if (showSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
            ) {
                Text(
                    text = sheetTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                )
                PhotoSourceOptionRow(
                    icon = Icons.Outlined.CameraAlt,
                    label = "Take photo",
                    onClick = launchCameraAction,
                )
                PhotoSourceOptionRow(
                    icon = Icons.Outlined.PhotoLibrary,
                    label = "Choose from gallery",
                    onClick = launchGalleryAction,
                )
            }
        }
    }

    return remember(launchCameraAction, launchGalleryAction) {
        PhotoSourceController(
            openSourceSheet = { showSheet = true },
            launchCamera = launchCameraAction,
            launchGallery = launchGalleryAction,
        )
    }
}

/**
 * Coordinates photo capture, short video capture, and gallery photo/video selection
 * for creating posts.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberPostMediaSourceController(
    sheetTitle: String,
    onMediaSelected: (uriString: String, requestedType: MediaType?) -> Unit,
    onMultipleMediaSelected: (uriStrings: List<String>, append: Boolean) -> Unit = { _, _ -> },
    onError: (String) -> Unit,
): PostMediaSourceController {
    val context = LocalContext.current
    var showSheet by rememberSaveable { mutableStateOf(false) }
    var pendingPhotoUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingVideoUriString by rememberSaveable { mutableStateOf<String?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(PostValidator.MAX_CAROUSEL_PHOTOS),
    ) { uris ->
        if (uris.isNotEmpty()) {
            onMultipleMediaSelected(uris.map { it.toString() }, false)
        }
    }

    val addMorePhotosLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(PostValidator.MAX_CAROUSEL_PHOTOS),
    ) { uris ->
        if (uris.isNotEmpty()) {
            onMultipleMediaSelected(uris.map { it.toString() }, true)
        }
    }

    val photoCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val capturedUri = pendingPhotoUriString
        pendingPhotoUriString = null
        if (success && capturedUri != null) {
            onMediaSelected(capturedUri, MediaType.IMAGE)
        }
    }

    val videoCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo(),
    ) { success ->
        val capturedUri = pendingVideoUriString
        pendingVideoUriString = null
        if (success && capturedUri != null) {
            onMediaSelected(capturedUri, MediaType.VIDEO)
        }
    }

    val launchPhotoCameraAction: () -> Unit = {
        showSheet = false
        try {
            val captureUri: Uri = createCameraTempImageUri(context)
            pendingPhotoUriString = captureUri.toString()
            photoCameraLauncher.launch(captureUri)
        } catch (_: ActivityNotFoundException) {
            pendingPhotoUriString = null
            onError("No camera app found on this device")
        } catch (_: Exception) {
            pendingPhotoUriString = null
            onError("Unable to open camera")
        }
    }

    val launchVideoCameraAction: () -> Unit = {
        showSheet = false
        try {
            val captureUri: Uri = createCameraTempVideoUri(context)
            pendingVideoUriString = captureUri.toString()
            videoCameraLauncher.launch(captureUri)
        } catch (_: ActivityNotFoundException) {
            pendingVideoUriString = null
            onError("No video camera app found on this device")
        } catch (_: Exception) {
            pendingVideoUriString = null
            onError("Unable to record video")
        }
    }

    val launchGalleryAction: () -> Unit = {
        showSheet = false
        galleryLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
        )
    }

    val launchAddMorePhotosAction: () -> Unit = {
        showSheet = false
        addMorePhotosLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
    }

    if (showSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
            ) {
                Text(
                    text = sheetTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                )
                PhotoSourceOptionRow(
                    icon = Icons.Outlined.CameraAlt,
                    label = "Take photo",
                    onClick = launchPhotoCameraAction,
                )
                PhotoSourceOptionRow(
                    icon = Icons.Outlined.Videocam,
                    label = "Record short video",
                    onClick = launchVideoCameraAction,
                )
                PhotoSourceOptionRow(
                    icon = Icons.Outlined.PhotoLibrary,
                    label = "Choose photos (up to 5) or video",
                    onClick = launchGalleryAction,
                )
            }
        }
    }

    return remember(launchPhotoCameraAction, launchVideoCameraAction, launchGalleryAction, launchAddMorePhotosAction) {
        PostMediaSourceController(
            openSourceSheet = { showSheet = true },
            launchPhotoCamera = launchPhotoCameraAction,
            launchVideoCamera = launchVideoCameraAction,
            launchGallery = launchGalleryAction,
            launchAddMorePhotos = launchAddMorePhotosAction,
        )
    }
}

@Composable
private fun PhotoSourceOptionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TimeHopCoral,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}
