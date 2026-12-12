package com.campus.assistant

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

internal object SettingsGlyphs {
    private fun glyph(name:String,draw:PathBuilder.()->Unit):ImageVector =
        ImageVector.Builder(name,24.dp,24.dp,24f,24f).apply {
            path(stroke=SolidColor(Color.Black),strokeLineWidth=1.8f,
                strokeLineCap=StrokeCap.Round,strokeLineJoin=StrokeJoin.Round,pathBuilder=draw)
        }.build()
    val account=glyph("Account") {
        moveTo(16f,8f);curveTo(16f,13.3f,8f,13.3f,8f,8f);curveTo(8f,2.7f,16f,2.7f,16f,8f)
        moveTo(4f,21f);lineTo(4f,19f);curveTo(4f,12f,20f,12f,20f,19f);lineTo(20f,21f)
    }
    val identity=glyph("Identity") {
        moveTo(3f,5f);lineTo(21f,5f);lineTo(21f,19f);lineTo(3f,19f);close()
        moveTo(7f,9f);lineTo(10f,9f);lineTo(10f,12f);lineTo(7f,12f);close()
        moveTo(6f,16f);lineTo(11f,16f);moveTo(14f,12f);lineTo(16f,14f);lineTo(19f,10f)
    }
    val vibration=glyph("Vibration") {
        moveTo(9f,3f);lineTo(15f,3f);quadTo(17f,3f,17f,5f);lineTo(17f,19f);quadTo(17f,21f,15f,21f);lineTo(9f,21f);quadTo(7f,21f,7f,19f);lineTo(7f,5f);quadTo(7f,3f,9f,3f)
        moveTo(3f,7f);lineTo(3f,17f);moveTo(21f,7f);lineTo(21f,17f);moveTo(10f,17f);lineTo(14f,17f)
    }
    val appearance=glyph("Appearance") {
        moveTo(20f,15f);curveTo(10f,17f,7f,8f,12f,3f);curveTo(3f,3f,0f,15f,8f,20f);curveTo(13f,23f,19f,20f,20f,15f);close()
    }
    val campus=glyph("Campus") {
        moveTo(2f,8f);lineTo(12f,3f);lineTo(22f,8f);close();moveTo(4f,20f);lineTo(20f,20f)
        moveTo(6f,11f);lineTo(6f,17f);moveTo(12f,11f);lineTo(12f,17f);moveTo(18f,11f);lineTo(18f,17f)
    }
    val shield=glyph("Shield") {
        moveTo(12f,3f);lineTo(20f,6f);lineTo(20f,12f);quadTo(20f,17f,12f,21f);quadTo(4f,17f,4f,12f);lineTo(4f,6f);close()
        moveTo(9f,12f);lineTo(11f,14f);lineTo(15f,10f)
    }
    val academic=glyph("Academic") {
        moveTo(12f,5f);quadTo(7f,2f,3f,5f);lineTo(3f,19f);quadTo(8f,16f,12f,19f)
        quadTo(16f,16f,21f,19f);lineTo(21f,5f);quadTo(17f,2f,12f,5f);lineTo(12f,19f)
    }
    val clock=glyph("Clock") {
        moveTo(21f,12f);curveTo(21f,24f,3f,24f,3f,12f);curveTo(3f,0f,21f,0f,21f,12f)
        moveTo(12f,6f);lineTo(12f,12f);lineTo(16f,14f)
    }
    val location=glyph("Location") {
        moveTo(12f,22f);curveTo(9f,18f,4f,13f,4f,9f);curveTo(4f,-1f,20f,-1f,20f,9f)
        curveTo(20f,13f,15f,18f,12f,22f);close()
        moveTo(15f,9f);curveTo(15f,13f,9f,13f,9f,9f);curveTo(9f,5f,15f,5f,15f,9f)
    }
    val homework=glyph("Homework") {
        moveTo(7f,5f);lineTo(5f,5f);quadTo(3f,5f,3f,7f);lineTo(3f,19f);quadTo(3f,21f,5f,21f)
        lineTo(19f,21f);quadTo(21f,21f,21f,19f);lineTo(21f,7f);quadTo(21f,5f,19f,5f);lineTo(17f,5f)
        moveTo(7f,3f);lineTo(17f,3f);lineTo(17f,7f);lineTo(7f,7f);close()
        moveTo(7f,12f);lineTo(17f,12f);moveTo(7f,16f);lineTo(14f,16f)
    }
    val classroom=glyph("Classroom") {
        moveTo(4f,21f);lineTo(4f,3f);lineTo(18f,3f);lineTo(18f,21f);moveTo(2f,21f);lineTo(22f,21f)
        moveTo(8f,21f);lineTo(8f,7f);lineTo(15f,5f);lineTo(15f,21f);moveTo(12f,13f);lineTo(12.1f,13f)
    }
    val map=glyph("Map") {
        moveTo(3f,6f);lineTo(9f,3f);lineTo(15f,6f);lineTo(21f,3f);lineTo(21f,18f);lineTo(15f,21f);lineTo(9f,18f);lineTo(3f,21f);close()
        moveTo(9f,3f);lineTo(9f,18f);moveTo(15f,6f);lineTo(15f,21f)
    }
    val bus=glyph("Bus") {
        moveTo(5f,17f);lineTo(5f,6f);quadTo(5f,3f,12f,3f);quadTo(19f,3f,19f,6f);lineTo(19f,17f);close()
        moveTo(5f,10f);lineTo(19f,10f);moveTo(5f,17f);lineTo(5f,20f);moveTo(19f,17f);lineTo(19f,20f)
        moveTo(8f,14f);lineTo(8.1f,14f);moveTo(16f,14f);lineTo(16.1f,14f)
    }
    val exchange=glyph("Exchange") {
        moveTo(4f,8f);lineTo(20f,8f);moveTo(16f,4f);lineTo(20f,8f);lineTo(16f,12f)
        moveTo(20f,16f);lineTo(4f,16f);moveTo(8f,12f);lineTo(4f,16f);lineTo(8f,20f)
    }
    val database=glyph("Database") {
        moveTo(4f,6f);curveTo(4f,2f,20f,2f,20f,6f);curveTo(20f,10f,4f,10f,4f,6f)
        moveTo(4f,6f);lineTo(4f,18f);curveTo(4f,22f,20f,22f,20f,18f);lineTo(20f,6f)
        moveTo(4f,12f);curveTo(4f,16f,20f,16f,20f,12f)
    }
    val info=glyph("Info") {
        moveTo(22f,12f);curveTo(22f,25.3f,2f,25.3f,2f,12f);curveTo(2f,-1.3f,22f,-1.3f,22f,12f)
        moveTo(12f,11f);lineTo(12f,17f);moveTo(12f,7f);lineTo(12f,7.1f)
    }
    val download=glyph("Download") {
        moveTo(12f,3f);lineTo(12f,15f);moveTo(7f,10f);lineTo(12f,15f);lineTo(17f,10f)
        moveTo(4f,16f);lineTo(4f,21f);lineTo(20f,21f);lineTo(20f,16f)
    }
    val upload=glyph("Upload") {
        moveTo(12f,15f);lineTo(12f,3f);moveTo(7f,8f);lineTo(12f,3f);lineTo(17f,8f)
        moveTo(4f,16f);lineTo(4f,21f);lineTo(20f,21f);lineTo(20f,16f)
    }
    val report=glyph("Report") {
        moveTo(3f,4f);lineTo(21f,4f);lineTo(21f,17f);lineTo(10f,17f);lineTo(5f,21f);lineTo(5f,17f);lineTo(3f,17f);close()
        moveTo(12f,7f);lineTo(12f,11f);moveTo(12f,14f);lineTo(12f,14.1f)
    }
    val help=glyph("Help") {
        moveTo(22f,12f);curveTo(22f,25.3f,2f,25.3f,2f,12f);curveTo(2f,-1.3f,22f,-1.3f,22f,12f)
        moveTo(9f,8f);curveTo(9f,4f,16f,5f,15f,9f);quadTo(14f,11f,12f,12f);lineTo(12f,14f);moveTo(12f,17f);lineTo(12f,17.1f)
    }
    val terms=glyph("Terms") {
        moveTo(6f,3f);lineTo(15f,3f);lineTo(20f,8f);lineTo(20f,21f);lineTo(6f,21f);close()
        moveTo(15f,3f);lineTo(15f,8f);lineTo(20f,8f)
        moveTo(9f,12f);lineTo(17f,12f);moveTo(9f,16f);lineTo(17f,16f)
    }
    val code=glyph("Code") {
        moveTo(8f,6f);lineTo(2f,12f);lineTo(8f,18f);moveTo(16f,6f);lineTo(22f,12f);lineTo(16f,18f);moveTo(14f,4f);lineTo(10f,20f)
    }
}
