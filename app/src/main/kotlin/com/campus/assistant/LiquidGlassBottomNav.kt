package com.campus.assistant

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min

/** The source is the placed page layout, never the capsule itself. */
@Composable
internal fun LiquidGlassBottomNav(
    route:String,
    backdrop:HazeState?,
    onBounds:(Rect)->Unit,
    onSelect:(String)->Unit
) {
    val scheme=MaterialTheme.colorScheme
    val dark=scheme.background==CampusPalette.darkBackground
    val tier=glassRenderingTier(Build.VERSION.SDK_INT)
    val hardwareBlur=tier!=GlassRenderingTier.GEOMETRIC && backdrop!=null
    val surface=scheme.surfaceVariant
    val lens=lerp(surface,scheme.onSurface,if(dark) .22f else .10f)
    val inactive=if(dark) CampusPalette.darkInactiveGlyph else scheme.onSurfaceVariant
    val ink=scheme.onSurface
    val haptic=LocalHapticFeedback.current
    val haptics by rememberUpdatedState(LocalCampusHaptics.current)
    val latestHaptic by rememberUpdatedState(haptic)
    val latestSelect by rememberUpdatedState(onSelect)
    val latestBounds by rememberUpdatedState(onBounds)
    val last=destinations.lastIndex
    val selected=destinations.indexOfFirst { it.route==route }.coerceAtLeast(0)
    val latestSelected by rememberUpdatedState(selected)
    val position=remember { Animatable(selected.toFloat()) }
    val scope=rememberCoroutineScope()
    var animation by remember { mutableStateOf<Job?>(null) }
    var dragging by remember { mutableStateOf(false) }
    var target by remember { mutableIntStateOf(selected) }
    var direction by remember { mutableFloatStateOf(1f) }

    fun tick() {
        if(haptics) latestHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    fun settle(index:Int,velocity:Float=0f,from:Float?=null) {
        animation?.cancel()
        target=index
        direction=when {
            index>(from?:position.value) -> 1f
            index<(from?:position.value) -> -1f
            else -> direction
        }
        animation=scope.launch(start=CoroutineStart.UNDISPATCHED) {
            if(from!=null) position.snapTo(from)
            position.animateTo(index.toFloat(),spring(dampingRatio=.76f,stiffness=480f),
                initialVelocity=velocity.coerceIn(-7f,7f))
        }
    }
    LaunchedEffect(selected) {
        if(!dragging && target!=selected) settle(selected)
    }

    // A native shader is only instantiated on API 33+. If a vendor rejects
    // AGSL, keep the same motion and use the hardware-blurred Canvas lens.
    val shader=remember(tier) {
        if(Build.VERSION.SDK_INT>=33 && tier==GlassRenderingTier.SHADER)
            runCatching { GlassAgslLens() }.getOrNull()
        else null
    }
    val rim=Brush.verticalGradient(listOf(
        Color.White.copy(alpha=if(dark) .50f else .96f),
        Color.White.copy(alpha=if(dark) .12f else .25f),
        scheme.onSurface.copy(alpha=if(dark) .12f else .19f),
        Color.White.copy(alpha=if(dark) .22f else .75f)
    ))
    // Older platforms never attach hazeSource or hazeEffect. The three stops
    // create a purely geometric material, including the brighter upper lip.
    val tint=Brush.verticalGradient(listOf(
        lerp(surface,Color.White,if(dark) .13f else .40f).copy(alpha=if(hardwareBlur) .32f else .92f),
        surface.copy(alpha=if(hardwareBlur) .17f else .70f),
        lerp(surface,Color.Black,if(dark) .12f else .045f).copy(alpha=if(hardwareBlur) .31f else .88f)
    ))
    val blurModifier=if(hardwareBlur && backdrop!=null) Modifier.hazeEffect(state=backdrop) {
        blurEnabled=true // API 31 is intentionally enabled; verify vendor devices.
        blurRadius=22.dp
        backgroundColor=scheme.background
        tints=listOf(HazeTint(surface.copy(alpha=if(dark) .30f else .22f)))
        noiseFactor=0f
    } else Modifier

    Box(Modifier.fillMaxWidth().navigationBarsPadding()
        .padding(start=20.dp,end=20.dp,top=4.dp,bottom=10.dp),contentAlignment=Alignment.Center) {
        Box(Modifier.fillMaxWidth().height(62.dp)
            .onGloballyPositioned { latestBounds(it.boundsInRoot()) }
            .shadow(9.dp,CircleShape,clip=false).clip(CircleShape)
            .then(blurModifier).background(tint).border(1.dp,rim,CircleShape)
            .pointerInput(last) {
                awaitEachGesture {
                    val down=awaitFirstDown(requireUnconsumed=false,pass=PointerEventPass.Initial)
                    val inset=5.dp.toPx()
                    val slot=((size.width-2f*inset)/(last+1)).coerceAtLeast(1f)
                    fun raw(x:Float)=(x-inset)/slot-.5f
                    val tracker=VelocityTracker()
                    tracker.addPosition(down.uptimeMillis,down.position)
                    var previousRaw=raw(down.position.x)
                    var visual=position.value
                    var horizontal=false
                    var rejected=false
                    var finished=false
                    try {
                        while(true) {
                            val event=awaitPointerEvent(PointerEventPass.Initial)
                            val change=event.changes.firstOrNull { it.id==down.id } ?: break
                            if(event.changes.count { it.pressed }>1) break
                            tracker.addPosition(change.uptimeMillis,change.position)
                            if(!change.pressed) {
                                if(horizontal) {
                                    change.consume()
                                    val velocity=tracker.calculateVelocity().x/slot
                                    val index=GlassMotion.target(visual,velocity,last)
                                    dragging=false
                                    settle(index,velocity,visual)
                                    if(index!=latestSelected) latestSelect(destinations[index].route)
                                }
                                finished=true
                                break
                            }
                            if(!horizontal && !rejected) {
                                val delta=change.position-down.position
                                if(abs(delta.x)>viewConfiguration.touchSlop && abs(delta.x)>abs(delta.y)) {
                                    horizontal=true
                                    dragging=true
                                    animation?.cancel()
                                } else if(abs(delta.y)>viewConfiguration.touchSlop) {
                                    rejected=true
                                    change.consume()
                                }
                            }
                            if(rejected) change.consume()
                            if(horizontal) {
                                change.consume()
                                val nextRaw=raw(change.position.x)
                                if(nextRaw!=previousRaw) direction=if(nextRaw>previousRaw) 1f else -1f
                                if(GlassMotion.crossedCenters(previousRaw,nextRaw,last)>0) tick()
                                previousRaw=nextRaw
                                visual=GlassMotion.rubberBand(nextRaw,last)
                                val frame=visual
                                animation?.cancel()
                                animation=scope.launch(start=CoroutineStart.UNDISPATCHED) { position.snapTo(frame) }
                            }
                        }
                    } finally {
                        if(horizontal && !finished) {
                            dragging=false
                            settle(latestSelected,from=visual)
                        }
                    }
                }
            }.selectableGroup()) {
            Canvas(Modifier.fillMaxSize().padding(5.dp)) {
                val slot=size.width/(last+1)
                if(slot<=0f || size.height<=0f) return@Canvas
                val p=position.value
                val t=GlassMotion.tension(p,last)
                val baseWidth=(slot-6.dp.toPx()).coerceAtLeast(1f)
                val baseHeight=min(size.height,baseWidth)
                val width=baseWidth*(1f+.28f*t)
                val height=GlassMotion.conservedHeight(baseWidth,baseHeight,width)
                val center=Offset((p+.5f)*slot,size.height/2f)
                if(Build.VERSION.SDK_INT>=33 && shader!=null) {
                    shader.draw(this,center,width,height,slot,t,direction,lens,dark)
                } else {
                    val topLeft=Offset(center.x-width/2f,center.y-height/2f)
                    val geometry=Size(width,height)
                    val radius=CornerRadius(height/2f)
                    drawRoundRect(
                        brush=Brush.verticalGradient(listOf(
                            lerp(lens,Color.White,if(dark) .21f else .40f).copy(alpha=.87f),
                            lens.copy(alpha=.69f),
                            lerp(lens,Color.Black,.10f).copy(alpha=.76f)
                        ),startY=topLeft.y,endY=topLeft.y+height),
                        topLeft=topLeft,size=geometry,cornerRadius=radius)
                    drawRoundRect(
                        brush=Brush.verticalGradient(listOf(
                            Color.White.copy(alpha=if(dark) .65f else .95f),
                            Color.White.copy(alpha=.07f),Color.White.copy(alpha=.32f)
                        ),startY=topLeft.y,endY=topLeft.y+height),
                        topLeft=topLeft,size=geometry,cornerRadius=radius,style=Stroke(1.dp.toPx()))
                }
            }
            Row(Modifier.fillMaxSize().padding(5.dp),verticalAlignment=Alignment.CenterVertically) {
                destinations.forEachIndexed { index,item ->
                    // Selection semantics tracks committed route; the icon's visual
                    // state and scale follow the continuous lens instead.
                    val influence=(1f-abs(position.value-index)).coerceIn(0f,1f)
                    val active=route==item.route
                    Box(Modifier.weight(1f).fillMaxHeight().clip(CircleShape)
                        .selectable(selected=active,role=Role.Tab,interactionSource=null,
                            indication=null,onClick={
                                tick()
                                settle(index)
                                latestSelect(item.route)
                            }).semantics { contentDescription=item.label },
                        contentAlignment=Alignment.Center) {
                        Box(Modifier.graphicsLayer {
                            val emphasis=(1f-abs(position.value-index)).coerceIn(0f,1f)
                            scaleX=1f+.09f*emphasis
                            scaleY=scaleX
                        }) {
                            BottomGlyph(item.route,influence>=.5f,lerp(inactive,ink,influence),cutout=lens)
                        }
                    }
                }
            }
        }
    }
}
