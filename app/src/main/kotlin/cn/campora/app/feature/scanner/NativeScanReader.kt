package cn.campora.app.feature.scanner

import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.LuminanceSource
import com.google.zxing.Result
import java.nio.ByteBuffer
import zxingcpp.BarcodeReader
import zxingcpp.BarcodeReader.Format

/** One instance per decoding worker. Keep JNI loading and pixel copies off the UI thread. */
internal class NativeScanReader {
    private val reader = BarcodeReader()
    private val fast = options(thorough = false)
    private val thorough = options(thorough = true)
    private var preview: Bitmap? = null
    private var buffer = ByteBuffer.allocate(0)

    fun read(source: LuminanceSource, detailed: Boolean): List<Result> {
        val width = source.width
        val height = source.height
        val image = preview?.takeIf { it.width == width && it.height == height }
            ?: Bitmap.createBitmap(width, height, Bitmap.Config.ALPHA_8).also {
                preview?.recycle()
                preview = it
                buffer = ByteBuffer.allocate(it.byteCount)
            }
        // Android pads ALPHA_8 rows. Never interpret padding or YUV chroma as pixels.
        packRows(source.matrix, width, height, image.rowBytes, buffer)
        image.copyPixelsFromBuffer(buffer)
        return read(image, detailed)
    }

    fun read(image: Bitmap, detailed: Boolean): List<Result> {
        reader.options = if (detailed) thorough else fast
        return reader.read(image).asSequence()
            .filter { it.error == null && !it.text.isNullOrBlank() }
            .sortedBy {
                val p = it.position
                val dx = (p.topLeft.x + p.topRight.x + p.bottomLeft.x + p.bottomRight.x) * 0.25 - image.width * 0.5
                val dy = (p.topLeft.y + p.topRight.y + p.bottomLeft.y + p.bottomRight.y) * 0.25 - image.height * 0.5
                dx * dx + dy * dy
            }
            .distinctBy { it.text }
            .mapNotNull { code -> family(code.format)?.let { Result(code.text, code.bytes, emptyArray(), it) } }
            .toList()
    }

    companion object {
        fun create(): NativeScanReader? = try {
            NativeScanReader()
        } catch (_: LinkageError) {
            null
        } catch (_: RuntimeException) {
            null
        }

        fun options(thorough: Boolean) = BarcodeReader.Options(
            formats = setOf(
                Format.QR_CODE, Format.DATA_MATRIX, Format.AZTEC, Format.PDF_417, Format.MAXI_CODE,
                Format.EAN_UPC, Format.CODE_39, Format.CODE_93, Format.CODE_128,
                Format.DATA_BAR, Format.ITF, Format.CODABAR
            ),
            tryRotate = true,
            tryInvert = true,
            tryHarder = thorough,
            tryDownscale = thorough,
            tryDenoise = thorough,
            minLineCount = 3,
            maxNumberOfSymbols = ScanCodes.LIMIT,
            textMode = BarcodeReader.TextMode.PLAIN
        )

        fun packRows(y: ByteArray, width: Int, height: Int, stride: Int, target: ByteBuffer) {
            target.clear()
            if (stride == width) target.put(y, 0, width * height)
            else repeat(height) { row ->
                target.position(row * stride)
                target.put(y, row * width, width)
            }
            target.rewind()
        }

        // JourneyApps exposes only the Java ZXing enum. Map variants to their parent family.
        fun family(format: Format): BarcodeFormat? = when (format) {
            Format.QR_CODE_MODEL_1, Format.QR_CODE_MODEL_2, Format.MICRO_QR_CODE,
            Format.RMQR_CODE, Format.QR_CODE -> BarcodeFormat.QR_CODE
            Format.MICRO_PDF_417, Format.COMPACT_PDF_417, Format.PDF_417 -> BarcodeFormat.PDF_417
            Format.AZTEC_RUNE, Format.AZTEC, Format.AZTEC_CODE -> BarcodeFormat.AZTEC
            Format.MAXI_CODE -> BarcodeFormat.MAXICODE
            Format.DATA_MATRIX -> BarcodeFormat.DATA_MATRIX
            Format.DATA_BAR_EXP, Format.DATA_BAR_EXP_STK -> BarcodeFormat.RSS_EXPANDED
            Format.DATA_BAR, Format.DATA_BAR_LTD, Format.DATA_BAR_OMNI,
            Format.DATA_BAR_STK, Format.DATA_BAR_STK_OMNI -> BarcodeFormat.RSS_14
            Format.CODE_39_STD, Format.CODE_39_EXT, Format.CODE_39, Format.CODE_32, Format.PZN -> BarcodeFormat.CODE_39
            Format.CODE_93 -> BarcodeFormat.CODE_93
            Format.CODE_128 -> BarcodeFormat.CODE_128
            Format.ITF, Format.ITF_14 -> BarcodeFormat.ITF
            Format.CODABAR -> BarcodeFormat.CODABAR
            Format.UPC_A -> BarcodeFormat.UPC_A
            Format.UPC_E -> BarcodeFormat.UPC_E
            Format.EAN_8 -> BarcodeFormat.EAN_8
            Format.EAN_13, Format.ISBN -> BarcodeFormat.EAN_13
            else -> null
        }
    }
}
