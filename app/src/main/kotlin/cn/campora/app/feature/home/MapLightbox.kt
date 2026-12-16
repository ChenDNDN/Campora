package cn.campora.app.feature.home

import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.ceil

private data class MapRegion(val bounds:Rect,val image:ImageBitmap)

@Composable internal fun MapLightbox(asset:String,title:String,close:()->Unit) {
    val assets=LocalContext.current.assets
    Dialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false)) {
        var viewport by remember { mutableStateOf(IntSize.Zero) }
        var dimensions by remember(asset) { mutableStateOf(IntSize.Zero) }
        var overview by remember(asset) { mutableStateOf<ImageBitmap?>(null) }
        var details by remember(asset) { mutableStateOf(emptyList<MapRegion>()) }
        var failed by remember(asset) { mutableStateOf(false) }
        var zoom by remember(asset) { mutableFloatStateOf(1f) }
        var pan by remember(asset) { mutableStateOf(Offset.Zero) }
        val fit=if(dimensions.width==0 || viewport.width==0 || viewport.height==0) 1f else
            minOf(viewport.width.toFloat()/dimensions.width,viewport.height.toFloat()/dimensions.height)
        val viewportCenter=Offset(viewport.width/2f,viewport.height/2f)
        fun transform(focus:Offset,delta:Offset,factor:Float) {
            val next=(zoom*factor).coerceIn(1f,maxOf(6f,2f/fit))
            val position=focus-viewportCenter+(pan+viewportCenter-focus)*(next/zoom)+delta
            val x=((dimensions.width*fit*next-viewport.width)/2).coerceAtLeast(0f)
            val y=((dimensions.height*fit*next-viewport.height)/2).coerceAtLeast(0f)
            pan=Offset(position.x.coerceIn(-x,x),position.y.coerceIn(-y,y))
            zoom=next
        }
        // Keep a cheap overview in motion. Decode the visible rectangle at source
        // resolution once the fingers settle, without a full-size GPU texture.
        LaunchedEffect(asset) {
            try {
                val decoder=withContext(Dispatchers.IO) {
                    assets.open(asset).use { requireNotNull(BitmapRegionDecoder.newInstance(it)) }
                }
                try {
                    val w=decoder.width
                    val h=decoder.height
                    dimensions=IntSize(w,h)
                    overview=withContext(Dispatchers.IO) {
                        requireNotNull(decoder.decodeRegion(Rect(0,0,w,h),BitmapFactory.Options().apply { inSampleSize=2 })).asImageBitmap()
                    }
                    snapshotFlow { Triple(viewport,zoom,pan) }.collectLatest { (screen,magnification,offset) ->
                        if(screen.width==0 || screen.height==0) return@collectLatest
                        val scale=minOf(screen.width.toFloat()/w,screen.height.toFloat()/h)*magnification
                        if(scale<=.5f) { details=emptyList(); return@collectLatest }
                        delay(65)
                        val cx=w/2f-offset.x/scale
                        val cy=h/2f-offset.y/scale
                        val dx=screen.width/(2*scale)
                        val dy=screen.height/(2*scale)
                        val bounds=Rect((cx-dx).toInt().coerceAtLeast(0),(cy-dy).toInt().coerceAtLeast(0),
                            ceil(cx+dx).toInt().coerceAtMost(w),ceil(cy+dy).toInt().coerceAtMost(h))
                        // Split large viewports too. A 4128 px asset can exceed a
                        // device's texture limit even when only its visible area is decoded.
                        details=withContext(Dispatchers.IO) {
                            buildList {
                                for(y in bounds.top until bounds.bottom step 2048) {
                                    for(x in bounds.left until bounds.right step 2048) {
                                        ensureActive()
                                        val region=Rect(x,y,minOf(x+2048,bounds.right),minOf(y+2048,bounds.bottom))
                                        val pixels=requireNotNull(decoder.decodeRegion(region,null))
                                        add(MapRegion(region,pixels.asImageBitmap()))
                                    }
                                }
                            }
                        }
                    }
                } finally { decoder.recycle() }
            } catch(e:CancellationException) { throw e }
              catch(_:Exception) { failed=true }
        }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=.96f)).onSizeChanged { viewport=it;zoom=1f;pan=Offset.Zero }) {
            Canvas(Modifier.fillMaxSize().semantics { contentDescription=title }
                .pointerInput(dimensions,viewport) {
                    detectTransformGestures { focus,delta,factor,_ -> transform(focus,delta,factor) }
                }.pointerInput(dimensions,viewport) {
                    detectTapGestures(onDoubleTap={ transform(it,Offset.Zero,if(zoom>1f) 1f/zoom else maxOf(2f,1f/fit)) },
                        onTap={ point ->
                            val relative=point-viewportCenter-pan
                            if(kotlin.math.abs(relative.x)>dimensions.width*fit*zoom/2 ||
                                kotlin.math.abs(relative.y)>dimensions.height*fit*zoom/2) close()
                        })
                }) {
                val scale=fit*zoom
                withTransform({
                    translate(viewportCenter.x+pan.x-dimensions.width*scale/2,viewportCenter.y+pan.y-dimensions.height*scale/2)
                    scale(scale,scale,Offset.Zero)
                }) {
                    overview?.let { drawImage(it,dstSize=dimensions) }
                    details.forEach { drawImage(it.image,Offset(it.bounds.left.toFloat(),it.bounds.top.toFloat())) }
                }
            }
            if(failed) Text("地图加载失败",Modifier.align(Alignment.Center),color=Color.White)
            else if(overview==null) CircularProgressIndicator(Modifier.align(Alignment.Center),color=Color.White)
            Row(Modifier.fillMaxWidth().safeDrawingPadding().padding(horizontal=12.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.End) {
                FilledTonalButton(onClick={zoom=1f;pan=Offset.Zero},enabled=zoom>1f) { Text("重置") }
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(onClick=close) { Text("关闭") }
            }
        }
    }
}
