package com.campus.assistant

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
    val palette=io.github.neoruaa.glasmio.core.LocalGlassColors.current
    val colors=if(cameraVisible) io.github.neoruaa.glasmio.core.defaultGlassColors(true) else palette
    val ink=if(cameraVisible) Color.White else MaterialTheme.colorScheme.onSurface
    CompositionLocalProvider(LocalCampusDark provides (cameraVisible || LocalCampusDark.current),
        io.github.neoruaa.glasmio.core.LocalGlassColors provides colors) {
        // Same topbar, horizontal inset, vertical center and iconButtonSize as
        // home navigation. Ignoring-visibility insets keep alignment in immersive mode.
        Box(Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
            io.github.neoruaa.glasmio.ui.GlasmioTopBar(title="扫一扫",
                modifier=Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility),
                navigation={CampusGlassHeaderButton(onBack,camera=cameraVisible) {
                    Icon(Icons.Default.ArrowBack,"返回",tint=ink,modifier=Modifier.size(24.dp))
                }})
        }
        if(showActions) Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility).padding(20.dp),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
            error?.let { Text(it,color=ink,fontSize=13.sp,modifier=Modifier.background(
                if(cameraVisible) Color.Black.copy(alpha=.55f) else MaterialTheme.colorScheme.surface,
                RoundedCornerShape(16.dp)).campusGlassOutline(RoundedCornerShape(16.dp)).padding(10.dp)) }
            if(cameraVisible) Text("将二维码或条形码对准取景框",fontSize=14.sp,color=Color.White.copy(alpha=.86f))
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                GlassScannerAction(ScannerGlyphs.image,"选择图片",ink,enabled,cameraVisible,false,onGallery)
                if(cameraVisible && hasFlash) GlassScannerAction(if(torch) ScannerGlyphs.torchOn else ScannerGlyphs.torchOff,
                    if(torch) "关闭手电筒" else "打开手电筒",ink,enabled,true,torch,onTorch)
            }
        }
    }
}

@Composable private fun GlassScannerAction(icon:ImageVector,label:String,ink:Color,enabled:Boolean,
    camera:Boolean,selected:Boolean,onClick:()->Unit) {
    val tap=rememberCampusGlassHaptic()
    io.github.neoruaa.glasmio.glass.GlassSurface(
        modifier=Modifier.size(52.dp).campusGlassOutline(),shape=CircleShape,
        material=io.github.neoruaa.glasmio.glass.NavigationGlassMaterial.Clear,
        // Native TextureView is not an ordinary Compose backdrop. Use Clear
        // material's non-sampling fallback while the camera is showing.
        sampleBackdrop=!camera,enabled=enabled,
        navigationSurfaceColor=if(selected) Color.White.copy(alpha=.85f) else null,
        onClick={tap();onClick()}) {
        Icon(icon,label,tint=if(selected) Color.Black else ink,modifier=Modifier.size(26.dp))
    }
}
