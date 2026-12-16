package cn.campora.app.feature.scanner

import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.multi.GenericMultipleBarcodeReader
import com.google.zxing.multi.qrcode.QRCodeMultiReader
import com.journeyapps.barcodescanner.Decoder
import cn.campora.app.data.*

internal object ScanCodes {
    val formats=listOf(BarcodeFormat.QR_CODE,BarcodeFormat.DATA_MATRIX,BarcodeFormat.AZTEC,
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
            for(r in results) if(r.text.isNotBlank() && found.size<12) found[r.text]=r
        }
        try { add(QRCodeMultiReader().decodeMultiple(image,hints)) } catch(_:ReaderException) {}
        try { add(GenericMultipleBarcodeReader(MultiFormatReader()).decodeMultiple(image,hints)) }
        catch(_:ReaderException) {}
        return found.values.toList()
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
        return found.take(12)
    }

    // Rotate the work across preview frames. Multi-symbol search runs only after
    // detection and stays on the JourneyApps decoding thread.
    class Camera:Decoder(MultiFormatReader().apply { setHints(hints) }) {
        private var frame=0
        @Volatile var latest:List<String> = emptyList()
            private set
        override fun decode(source:LuminanceSource):Result? {
            val mode=frame++ % 6
            val adjusted=if(mode==1 || mode==2) enhance(source) else source
            val input=if(mode==2 || mode==5) adjusted.invert() else adjusted
            val image=BinaryBitmap(if(mode==3 || mode==5) GlobalHistogramBinarizer(input) else HybridBinarizer(input))
            val first=super.decode(image) ?: return null
            val others=runCatching { read(image) }.getOrDefault(emptyList())
            latest=(listOf(first.text)+others.map { it.text }).distinct()
            return first
        }
    }
}
