package sk.sksv.timepassapp.core.common

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/** Creates a temporary FileProvider URI in cacheDir/camera_photos for camera capture. */
fun createCameraTempImageUri(context: Context): Uri {
    val photoDir = File(context.cacheDir, "camera_photos").apply { mkdirs() }
    val photoFile = File.createTempFile("capture_", ".jpg", photoDir)
    return FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        photoFile,
    )
}

/** Creates a temporary FileProvider URI in cacheDir/camera_videos for camera video capture. */
fun createCameraTempVideoUri(context: Context): Uri {
    val videoDir = File(context.cacheDir, "camera_videos").apply { mkdirs() }
    val videoFile = File.createTempFile("capture_video_", ".mp4", videoDir)
    return FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        videoFile,
    )
}
