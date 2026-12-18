package cn.campora.app.feature.scanner

import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.Result
import com.google.zxing.ResultMetadataType
import java.nio.ByteBuffer
import org.junit.Assert.*
import org.junit.Test
import zxingcpp.BarcodeReader.Format

class ScanCodesTest {
    @Test fun paddedRowsSkipChromaAndCanBeReused() {
        val target = ByteBuffer.allocate(8)
        repeat(2) {
            NativeScanReader.packRows(byteArrayOf(1, 2, 3, 4, 5, 6, 99), 3, 2, 4, target)
            assertEquals(0, target.position())
            assertArrayEquals(byteArrayOf(1, 2, 3, 0, 4, 5, 6, 0), target.array())
            target.position(8)
        }
        NativeScanReader.packRows(byteArrayOf(6, 5, 4, 3, 2, 1, 99), 3, 2, 3, target)
        assertArrayEquals(byteArrayOf(6, 5, 4, 3, 2, 1), target.array().copyOf(6))
    }

    @Test fun profilesEnableQrFamilyAndBoundSearch() {
        val fast = NativeScanReader.options(false)
        val deep = NativeScanReader.options(true)
        assertTrue(Format.QR_CODE in fast.formats)
        assertTrue(fast.tryInvert && fast.tryRotate)
        assertFalse(fast.tryHarder || fast.tryDenoise || fast.tryDownscale)
        assertTrue(deep.tryHarder && deep.tryDenoise && deep.tryDownscale)
        assertEquals(12, deep.maxNumberOfSymbols)
        assertEquals(BarcodeFormat.QR_CODE, NativeScanReader.family(Format.MICRO_QR_CODE))
        assertEquals(BarcodeFormat.QR_CODE, NativeScanReader.family(Format.RMQR_CODE))
        assertEquals(BarcodeFormat.PDF_417, NativeScanReader.family(Format.MICRO_PDF_417))
        assertEquals(BarcodeFormat.MAXICODE, NativeScanReader.family(Format.MAXI_CODE))
        assertNull(NativeScanReader.family(Format.NONE))
    }

    @Test fun resultOwnsOnlyItsFrameAndDropsBlanksAndDuplicates() {
        fun code(text: String) = Result(text, null, emptyArray(), BarcodeFormat.QR_CODE)
        val frame = listOf(code(" "), code("0")) + (0..18).map { code(it.toString()) }
        val first = requireNotNull(ScanCodes.batch(frame))
        assertEquals("0", first.text)
        ScanCodes.batch(listOf(code("other")))
        val batch = first.resultMetadata[ResultMetadataType.OTHER] as ScanCodes.Batch
        assertEquals((0..11).map { it.toString() }, batch.texts)
        assertNull(ScanCodes.batch(listOf(code(""))))
    }

    @Test fun transparentPngAndLowContrastFallback() {
        val m = MultiFormatWriter().encode("campora-test", BarcodeFormat.QR_CODE, 183, 183)
        for (ink in listOf(0xff000000.toInt(), 0x24000000)) {
            val y = ByteArray(183 * 183) { ScanCodes.onWhite(if (m[it % 183, it / 183]) ink else 0) }
            val image = PlanarYUVLuminanceSource(y, 183, 183, 0, 0, 183, 183, false)
            assertEquals(listOf("campora-test"), ScanCodes.photo(image))
        }
        assertEquals(255, ScanCodes.onWhite(0).toInt() and 255)
    }

    @Test fun blankFrameProducesNoResult() {
        val image = PlanarYUVLuminanceSource(ByteArray(160 * 160) { 42 }, 160, 160, 0, 0, 160, 160, false)
        assertTrue(ScanCodes.photo(image).isEmpty())
    }
}
