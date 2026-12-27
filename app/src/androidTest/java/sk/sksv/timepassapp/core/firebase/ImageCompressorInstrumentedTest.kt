package sk.sksv.timepassapp.core.firebase

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import sk.sksv.timepassapp.core.common.DefaultDispatcherProvider
import sk.sksv.timepassapp.core.common.createCameraTempImageUri
import kotlin.math.max

@RunWith(AndroidJUnit4::class)
class ImageCompressorInstrumentedTest {

    @Test
    fun compressToDataUri_downscalesCameraUriAndLoadsInCoil() = runTest {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val uri = createCameraTempImageUri(context)

        val sourceBitmap = Bitmap.createBitmap(2000, 1500, Bitmap.Config.ARGB_8888)
        try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                assertTrue(sourceBitmap.compress(Bitmap.CompressFormat.JPEG, 90, out))
            } ?: error("Failed to open output stream for $uri")
        } finally {
            sourceBitmap.recycle()
        }

        val compressor = ImageCompressor(context, DefaultDispatcherProvider())
        val compressedBytes = compressor.compressToJpeg(uri, maxDimensionPx = 720)
        assertTrue(compressedBytes.isNotEmpty())

        val decoded = BitmapFactory.decodeByteArray(compressedBytes, 0, compressedBytes.size)
        assertNotNull(decoded)
        try {
            assertEquals(720, max(decoded.width, decoded.height))
        } finally {
            decoded.recycle()
        }

        val dataUri = compressor.compressToDataUri(uri, maxDimensionPx = 480, maxBytes = 180_000)
        assertTrue(dataUri.startsWith("data:image/jpeg;base64,"))
        assertTrue(dataUri.length < 260_000)

        val imageLoader = SingletonImageLoader.get(context)
        val result = imageLoader.execute(
            ImageRequest.Builder(context)
                .data(dataUri)
                .build(),
        )
        assertTrue("Expected Coil to decode Data URI, got $result", result is SuccessResult)
    }
}
