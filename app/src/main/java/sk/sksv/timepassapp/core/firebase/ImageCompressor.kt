package sk.sksv.timepassapp.core.firebase

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import sk.sksv.timepassapp.core.common.DispatcherProvider
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt

/** Downscales and JPEG-compresses picked/captured images while respecting EXIF orientation. */
@Singleton
class ImageCompressor @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dispatchers: DispatcherProvider,
) {
    suspend fun compressToJpeg(
        uri: Uri,
        maxDimensionPx: Int = 1080,
        quality: Int = 85,
        maxBytes: Int? = null,
    ): ByteArray = withContext(dispatchers.io) {
        val resolver = context.contentResolver

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsStream = resolver.openInputStream(uri) ?: error("Unable to open selected image")
        boundsStream.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }

        require(bounds.outWidth > 0 && bounds.outHeight > 0) {
            "Selected file is not a valid image"
        }

        val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx)
        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: error("Unable to decode selected image")

        val orientation = resolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } ?: ExifInterface.ORIENTATION_NORMAL

        val oriented = rotateIfNeeded(decoded, orientation)
        if (oriented !== decoded) decoded.recycle()
        var scaled = scaleDownIfNeeded(oriented, maxDimensionPx)
        if (scaled !== oriented) oriented.recycle()

        try {
            var currentQuality = quality
            var bytes = compressBitmap(scaled, currentQuality)
            if (maxBytes != null) {
                while (bytes.size > maxBytes && currentQuality > MIN_JPEG_QUALITY) {
                    currentQuality = (currentQuality - 15).coerceAtLeast(MIN_JPEG_QUALITY)
                    bytes = compressBitmap(scaled, currentQuality)
                }
                while (bytes.size > maxBytes && max(scaled.width, scaled.height) > MIN_DIMENSION_PX) {
                    val nextMax = (max(scaled.width, scaled.height) * 0.75f).roundToInt()
                        .coerceAtLeast(MIN_DIMENSION_PX)
                    val smaller = scaleDownIfNeeded(scaled, nextMax)
                    if (smaller !== scaled) {
                        scaled.recycle()
                        scaled = smaller
                    }
                    bytes = compressBitmap(scaled, currentQuality)
                }
            }
            bytes
        } finally {
            scaled.recycle()
        }
    }

    suspend fun compressToDataUri(
        uri: Uri,
        maxDimensionPx: Int = 480,
        quality: Int = 80,
        maxBytes: Int = 200_000,
    ): String {
        val bytes = compressToJpeg(
            uri = uri,
            maxDimensionPx = maxDimensionPx,
            quality = quality,
            maxBytes = maxBytes,
        )
        val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
        return "data:image/jpeg;base64,$encoded"
    }

    private fun compressBitmap(bitmap: Bitmap, quality: Int): ByteArray =
        ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            out.toByteArray()
        }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        val largest = max(width, height)
        while (largest / (inSampleSize * 2) >= maxDim) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun rotateIfNeeded(bitmap: Bitmap, orientation: Int): Bitmap {
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val targetWidth = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val targetHeight = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
    }

    private companion object {
        const val MIN_JPEG_QUALITY = 35
        const val MIN_DIMENSION_PX = 160
    }
}
