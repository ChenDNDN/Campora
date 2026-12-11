package com.campus.assistant

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight

/** Native preview is not sampled as a Compose backdrop. The scanner's
 * translucent chrome is intentionally safe for TextureView composition. */
@Composable internal fun GlassScanReticle(modifier:Modifier=Modifier) {
    Canvas(modifier) {
        val side=minOf(size.width*.74f,size.height*.43f)
        val l=(size.width-side)/2f
        val t=(size.height-side)/2f-size.height*.025f
        val r=l+side;val b=t+side
        val radius=24.dp.toPx().coerceAtMost(side/4f)
        val aperture=Path().apply{addRoundRect(RoundRect(Rect(l,t,r,b),CornerRadius(radius,radius)))}
        clipPath(aperture,ClipOp.Difference) { drawRect(Color.Black.copy(alpha=.48f)) }
        drawRoundRect(Color.White.copy(alpha=.22f),Offset(l,t),Size(side,side),
            CornerRadius(radius),style=Stroke(1.dp.toPx()))
        val length=side*.17f
        val stroke=Stroke(width=3.dp.toPx(),cap=StrokeCap.Round)
        for(sx in listOf(-1f,1f)) for(sy in listOf(-1f,1f)) {
            val x=if(sx<0) l else r;val y=if(sy<0) t else b
            val corner=Path().apply {
                moveTo(x-sx*length,y);lineTo(x-sx*radius,y)
                quadraticBezierTo(x,y,x,y-sy*radius);lineTo(x,y-sy*length)
            }
            drawPath(corner,Color.White,style=stroke)
        }
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun BoxScope.GlassScannerChrome(cameraVisible:Boolean,hasFlash:Boolean,torch:Boolean,
    showActions:Boolean,enabled:Boolean,error:String?,onBack:()->Unit,onGallery:()->Unit,onTorch:()->Unit) {
    val ink=if(cameraVisible) Color.White else MaterialTheme.colorScheme.onSurface
    val fill=if(cameraVisible) Color.Black.copy(alpha=.46f) else MaterialTheme.colorScheme.surface.copy(alpha=.94f)
    val rim=if(cameraVisible) Color.White.copy(alpha=.23f) else MaterialTheme.colorScheme.outlineVariant
    Box(Modifier.align(Alignment.TopCenter).fillMaxWidth()
        .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility).padding(horizontal=20.dp,vertical=12.dp)
        .height(52.dp),contentAlignment=Alignment.Center) {
        Surface(modifier=Modifier.align(Alignment.CenterStart).size(48.dp).border(1.dp,rim,CircleShape),
            shape=CircleShape,color=fill) {
            IconButton(onClick=onBack,interactionSource=rememberCampusPressSource()) {
                Icon(Icons.Default.Close,"关闭扫一扫",tint=ink,modifier=Modifier.size(24.dp))
            }
        }
        Text("扫一扫",fontSize=19.sp,fontWeight=FontWeight.SemiBold,color=ink)
    }
    if(showActions) Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
        .background(Brush.verticalGradient(listOf(Color.Transparent,if(cameraVisible) Color.Black.copy(alpha=.60f) else Color.Transparent)))
        .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
        .padding(start=20.dp,end=20.dp,top=28.dp,bottom=24.dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(16.dp)) {
        error?.let { Text(it,color=ink,fontSize=13.sp,modifier=Modifier.background(fill,RoundedCornerShape(16.dp)).padding(12.dp)) }
        if(cameraVisible) Text("将二维码或条形码对准取景框",fontSize=14.sp,color=Color.White.copy(alpha=.86f))
        val pair=cameraVisible && hasFlash
        Surface(modifier=Modifier.width(if(pair) 216.dp else 112.dp).height(76.dp).border(1.dp,rim,CircleShape),
            shape=CircleShape,color=fill) {
            Row(Modifier.fillMaxSize().padding(horizontal=6.dp),verticalAlignment=Alignment.CenterVertically,
                horizontalArrangement=Arrangement.SpaceEvenly) {
                GlassScannerAction(ScannerGlyphs.image,"相册",ink,enabled,onGallery,Modifier.weight(1f))
                if(pair) {
                    Box(Modifier.width(1.dp).height(32.dp).background(rim))
                    GlassScannerAction(if(torch) ScannerGlyphs.torchOn else ScannerGlyphs.torchOff,
                        if(torch) "关闭补光" else "补光",ink,enabled,onTorch,Modifier.weight(1f),torch)
                }
            }
        }
    }
}
@Composable private fun GlassScannerAction(icon:ImageVector,label:String,ink:Color,enabled:Boolean,
    onClick:()->Unit,modifier:Modifier=Modifier,selected:Boolean=false) {
    Column(modifier.padding(4.dp).fillMaxHeight().background(
        if(selected) Color.White.copy(alpha=.20f) else Color.Transparent,CircleShape)
        .campusClickable(enabled=enabled,onClick=onClick),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
        Icon(icon,label,tint=ink.copy(alpha=if(enabled) 1f else .45f),modifier=Modifier.size(25.dp))
        Spacer(Modifier.height(4.dp))
        Text(label,fontSize=11.sp,color=ink.copy(alpha=if(enabled) 1f else .45f))
    }
}
