package cn.campora.app.design

import android.content.res.Resources
import androidx.annotation.XmlRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.xmlpull.v1.XmlPullParser
import java.util.concurrent.ConcurrentHashMap

/**
 * Loads non-drawable `<glyph>` XML files stored under `res/ui/xml/ui_ic_*.xml`.
 * Because they are compiled as `res/xml` custom data rather than `<vector>` drawables,
 * APK viewers show the XML structure without rendering direct icon image previews.
 */
internal object UiGlyphLoader {
    private val cache = ConcurrentHashMap<Int, ImageVector>()
    private val pathTokenRegex = Regex("[MLHVQCZmlhvqcz]|[-+]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][-+]?\\d+)?")

    @Composable
    fun get(@XmlRes resId: Int): ImageVector {
        cache[resId]?.let { return it }
        val resources = LocalContext.current.resources
        return load(resources, resId)
    }

    fun load(resources: Resources, @XmlRes resId: Int): ImageVector =
        cache.getOrPut(resId) {
            resources.getXml(resId).use { parser ->
                parse(parser, "glyph-$resId")
            }
        }

    internal fun parse(parser: XmlPullParser, name: String): ImageVector {
        var builder: ImageVector.Builder? = null
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "glyph" -> {
                        val w = parser.getAttributeValue(null, "w")?.toFloatOrNull() ?: 24f
                        val h = parser.getAttributeValue(null, "h")?.toFloatOrNull() ?: 24f
                        val vw = parser.getAttributeValue(null, "vw")?.toFloatOrNull() ?: 24f
                        val vh = parser.getAttributeValue(null, "vh")?.toFloatOrNull() ?: 24f
                        builder = ImageVector.Builder(name, w.dp, h.dp, vw, vh)
                    }
                    "path" -> {
                        val target = requireNotNull(builder) { "<path> appeared before <glyph> in $name" }
                        val fill = parser.getAttributeValue(null, "fill")?.let(::parseColor)
                        val stroke = parser.getAttributeValue(null, "stroke")?.let(::parseColor)
                        val strokeWidth = parser.getAttributeValue(null, "strokeWidth")?.toFloatOrNull() ?: 0f
                        val cap = when (parser.getAttributeValue(null, "cap")) {
                            "round" -> StrokeCap.Round
                            "square" -> StrokeCap.Square
                            else -> StrokeCap.Butt
                        }
                        val join = when (parser.getAttributeValue(null, "join")) {
                            "round" -> StrokeJoin.Round
                            "bevel" -> StrokeJoin.Bevel
                            else -> StrokeJoin.Miter
                        }
                        val d = parser.getAttributeValue(null, "d").orEmpty()
                        target.path(
                            fill = fill,
                            stroke = stroke,
                            strokeLineWidth = strokeWidth,
                            strokeLineCap = cap,
                            strokeLineJoin = join
                        ) {
                            applyPathData(d)
                        }
                    }
                }
            }
            event = parser.next()
        }
        return requireNotNull(builder) { "Missing <glyph> root element in $name" }.build()
    }

    private fun parseColor(raw: String): SolidColor {
        val hex = raw.trim().removePrefix("#")
        val full = if (hex.length == 6) "FF$hex" else hex
        return SolidColor(Color(full.toLong(16)))
    }

    private fun PathBuilder.applyPathData(pathData: String) {
        val tokens = pathTokenRegex.findAll(pathData).map { it.value }.toList()
        var i = 0
        var cmd = ""
        fun nextFloat(): Float = tokens[i++].toFloat()
        while (i < tokens.size) {
            val t = tokens[i]
            if (t.length == 1 && t[0].isLetter()) {
                cmd = t
                i++
                if (cmd == "Z" || cmd == "z") {
                    close()
                    continue
                }
            }
            when (cmd) {
                "M" -> { moveTo(nextFloat(), nextFloat()); cmd = "L" }
                "m" -> { moveToRelative(nextFloat(), nextFloat()); cmd = "l" }
                "L" -> lineTo(nextFloat(), nextFloat())
                "l" -> lineToRelative(nextFloat(), nextFloat())
                "H" -> horizontalLineTo(nextFloat())
                "h" -> horizontalLineToRelative(nextFloat())
                "V" -> verticalLineTo(nextFloat())
                "v" -> verticalLineToRelative(nextFloat())
                "Q" -> quadTo(nextFloat(), nextFloat(), nextFloat(), nextFloat())
                "q" -> quadToRelative(nextFloat(), nextFloat(), nextFloat(), nextFloat())
                "C" -> curveTo(nextFloat(), nextFloat(), nextFloat(), nextFloat(), nextFloat(), nextFloat())
                "c" -> curveToRelative(nextFloat(), nextFloat(), nextFloat(), nextFloat(), nextFloat(), nextFloat())
                else -> error("Unsupported glyph path command '$cmd'")
            }
        }
    }
}
