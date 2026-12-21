package vn.xox.xremote.android.hosts

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.ChecksumException
import com.google.zxing.DecodeHintType
import com.google.zxing.FormatException
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer

/** Reads QR codes from camera frames. [onText] runs on the analysis thread, at most once per [QUIET_MILLIS]. */
class QrAnalyzer(private val onText: (String) -> Unit) : ImageAnalysis.Analyzer {
    private val reader = MultiFormatReader().apply {
        setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE), DecodeHintType.TRY_HARDER to true))
    }
    private var quietUntil = 0L

    override fun analyze(image: ImageProxy) {
        try {
            if (System.currentTimeMillis() < quietUntil) return
            val plane = image.planes[0]
            val data = ByteArray(plane.buffer.remaining()).also { plane.buffer.get(it) }
            val source = PlanarYUVLuminanceSource(data, plane.rowStride, image.height, 0, 0, image.width, image.height, false)
            val text = reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text
            quietUntil = System.currentTimeMillis() + QUIET_MILLIS
            onText(text)
        } catch (_: NotFoundException) {
            // No code in this frame.
        } catch (_: ChecksumException) {
            // A damaged code: the next frame may be better.
        } catch (_: FormatException) {
            // Not a readable code.
        } finally {
            reader.reset()
            image.close()
        }
    }

    private companion object {
        const val QUIET_MILLIS = 1_500L
    }
}
