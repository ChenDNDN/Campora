package cn.campora.app.feature.scanner

import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.multi.GenericMultipleBarcodeReader
import com.google.zxing.multi.qrcode.QRCodeMultiReader
import com.journeyapps.barcodescanner.Decoder


internal object ScanCodes {
    const val LIMIT = 12
    private val formats=listOf(BarcodeFormat.QR_CODE,BarcodeFormat.DATA_MATRIX,BarcodeFormat.AZTEC,
        BarcodeFormat.PDF_417,BarcodeFormat.EAN_8,BarcodeFormat.EAN_13,BarcodeFormat.UPC_A,
        BarcodeFormat.UPC_E,BarcodeFormat.CODE_39,BarcodeFormat.CODE_93,BarcodeFormat.CODE_128,
        BarcodeFormat.ITF,BarcodeFormat.CODABAR,BarcodeFormat.RSS_14,BarcodeFormat.RSS_EXPANDED)
    private val hints=mapOf(DecodeHintType.TRY_HARDER to true,DecodeHintType.POSSIBLE_FORMATS to formats)
    fun label(text:String):String=when {
        text.startsWith("WIFI:",true) -> "Wi-Fi 配置"
        text.startsWith("BEGIN:VCARD",true) || text.startsWith("MECARD:",true) -> "联系人"
        text.contains("BEGIN:VEVENT",true) -> "日历事件"
        text.startsWith("https://",true) || text.startsWith("http://",true) -> "网页链接"
        text.startsWith("mailto:",true) -> "电子邮件"
        text.startsWith("tel:",true) -> "电话"
        else -> "识别结果"
    }

    fun read(image:BinaryBitmap):List<Result> {
        val found=linkedMapOf<String,Result>()
        fun add(results:Array<Result>) {
            for(r in results) if(r.text.isNotBlank() && found.size<LIMIT) found[r.text]=r
        }
        try { add(QRCodeMultiReader().decodeMultiple(image,hints)) } catch(_:ReaderException) {}
        try { add(GenericMultipleBarcodeReader(MultiFormatReader()).decodeMultiple(image,hints)) }
        catch(_:ReaderException) {}
        return found.values.toList()
    }

    // Flatten transparent PNG pixels against white before computing luminance.
    fun onWhite(argb: Int): Byte {
        val alpha = argb ushr 24
        val y = (77 * (argb shr 16 and 255) + 150 * (argb shr 8 and 255) + 29 * (argb and 255)) ushr 8
        return (255 - ((255 - y) * alpha + 127) / 255).toByte()
    }

    // Stretch dim frames before thresholding, leaving normal contrast and near-flat noise alone.
    fun enhance(source:LuminanceSource):LuminanceSource {
        val pixels=source.matrix
        val size=source.width*source.height
        var lo=255
        var hi=0
        for(i in 0 until size) {
            val value=pixels[i].toInt() and 255
            lo=minOf(lo,value)
            hi=maxOf(hi,value)
            if(hi-lo>=160) return source
        }
        if(hi-lo<12) return source
        val stretched=ByteArray(size) { (((pixels[it].toInt() and 255)-lo)*255/(hi-lo)).toByte() }
        return PlanarYUVLuminanceSource(stretched,source.width,source.height,0,0,source.width,source.height,false)
    }

    fun photo(source:LuminanceSource):List<String> {
        val input=enhance(source)
        val found=linkedSetOf<String>()
        for(luminance in listOf(input,input.invert())) {
            var codes=read(BinaryBitmap(HybridBinarizer(luminance)))
            if(codes.isEmpty()) codes=read(BinaryBitmap(GlobalHistogramBinarizer(luminance)))
            found.addAll(codes.map { it.text })
        }
        return found.take(LIMIT)
    }

    // Carry the list with the result that produced it, even when the UI thread is busy.
    data class Batch(val texts: List<String>)

    fun batch(codes: List<Result>): Result? {
        val valid = codes.filter { !it.text.isNullOrBlank() }.distinctBy { it.text }.take(LIMIT)
        return valid.firstOrNull()?.apply {
            putMetadata(ResultMetadataType.OTHER, Batch(valid.map { it.text }))
        }
    }

    class Camera : Decoder(MultiFormatReader().apply { setHints(hints) }) {
        private var frame = 0
        private val native by lazy(LazyThreadSafetyMode.NONE) { NativeScanReader.create() }

        override fun decode(source: LuminanceSource): Result? {
            val mode = frame++ % 12
            val reader = native
            if (reader != null) {
                val hits = try {
                    reader.read(if (mode % 6 == 3) enhance(source) else source, detailed = mode % 6 == 3)
                } catch (_: RuntimeException) {
                    null
                } catch (_: LinkageError) {
                    null
                }
                if (hits != null) {
                    if (hits.isNotEmpty()) return batch(hits)
                    // Periodically try a different binarizer/decoder on hard scenes.
                    if (mode % 6 != 5) return null
                    return fallback(source, invert = mode == 11, global = true)
                }
            }
            val step = mode % 6
            return fallback(
                if (step == 1 || step == 2) enhance(source) else source,
                invert = step == 2 || step == 5,
                global = step == 3 || step == 5
            )
        }

        private fun fallback(source: LuminanceSource, invert: Boolean, global: Boolean): Result? {
            val input = if (invert) source.invert() else source
            val image = BinaryBitmap(if (global) GlobalHistogramBinarizer(input) else HybridBinarizer(input))
            val first = super.decode(image) ?: return null
            val others = try { read(image) } catch (_: RuntimeException) { emptyList() }
            return batch(listOf(first) + others)
        }
    }
}
