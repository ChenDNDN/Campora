package com.campus.assistant

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.drawscope.DrawScope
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
import kotlin.math.sign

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
    var pressed by remember { mutableStateOf(false) }
    val pressScale by animateFloatAsState(if(pressed || dragging) 1f else 0f,
        spring(dampingRatio=.55f,stiffness=520f),label="glass press volume")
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
            position.animateTo(index.toFloat(),spring(dampingRatio=.55f,stiffness=480f),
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
    val optics=GlassOptics.forTheme(dark)
    val optical=Build.VERSION.SDK_INT>=33 && shader!=null && hardwareBlur
    // Haze stays in its own rectangular child: the parent clips the *result*,
    // so refraction can sample real pixels even near the curved edge.
    val blurModifier=if(hardwareBlur && backdrop!=null) Modifier.hazeEffect(state=backdrop) {
        blurEnabled=true
        blurRadius=(if(optical) optics.blurDp else 15f).dp
        backgroundColor=scheme.background
        tints=listOf(HazeTint(surface.copy(alpha=if(optical) 0f else .12f)))
        noiseFactor=0f
    } else Modifier
    val opticalModifier=if(Build.VERSION.SDK_INT>=33 && shader!=null && optical)
        shader.modifier({position.value},{pressScale},{direction},last,surface,dark,optics)
        else Modifier
    val geometric= !hardwareBlur
    val baseTint=if(geometric) Brush.verticalGradient(listOf(
        lerp(surface,Color.White,if(dark) .23f else .55f).copy(alpha=.89f),
        surface.copy(alpha=.64f),
        lerp(surface,Color.Black,if(dark) .24f else .10f).copy(alpha=.90f)
    )) else Brush.verticalGradient(listOf(surface.copy(alpha=.10f),surface.copy(alpha=.035f),
        surface.copy(alpha=.11f)))

    Box(Modifier.fillMaxWidth().navigationBarsPadding()
        .padding(start=20.dp,end=20.dp,top=4.dp,bottom=10.dp),contentAlignment=Alignment.Center) {
        Box(Modifier.fillMaxWidth().height(62.dp)
            .onGloballyPositioned { latestBounds(it.boundsInRoot()) }
            .shadow(if(geometric) 14.dp else 8.dp,CircleShape,clip=false).clip(CircleShape)
            .pointerInput(last) {
                awaitEachGesture {
                    val down=awaitFirstDown(requireUnconsumed=false,pass=PointerEventPass.Initial)
                    pressed=true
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
                        pressed=false
                        if(horizontal && !finished) {
                            dragging=false
                            settle(latestSelected,from=visual)
                        }
                    }
                }
            }.selectableGroup()) {
            // Only the backdrop receives RenderEffect. Glyphs and touch targets
            // are siblings, so neither enters the shader's input sampler.
            Box(Modifier.matchParentSize().then(opticalModifier).then(blurModifier)
                .then(if(optical) Modifier else Modifier.background(baseTint)))
            if(!optical) Canvas(Modifier.matchParentSize()) {
                val dp=1.dp.toPx()
                if(size.width<=1f || size.height<=1f) return@Canvas
                val g=glassGeometry(size.width,size.height,dp,position.value,last,pressScale)
                val bounds=Size(g.width,g.height)
                val start=Offset(g.x-g.width/2f,g.y-g.height/2f)
                // A faint center tint on hardware; old Android uses a stronger
                // material to keep contrast without sampling the page.
                drawRoundRect(
                    brush=Brush.verticalGradient(listOf(
                        lerp(lens,Color.White,.25f).copy(alpha=if(geometric) .42f else .12f),
                        lens.copy(alpha=if(geometric) .27f else .055f),
                        lens.copy(alpha=if(geometric) .42f else .10f)
                    ),startY=start.y,endY=start.y+g.height),
                    topLeft=start,size=bounds,cornerRadius=CornerRadius(g.height/2f))
                glassLighting(start,bounds,dp,if(dark) .78f else .92f)
                glassLighting(Offset.Zero,size,dp,if(dark) .70f else .90f)
            }
            Row(Modifier.fillMaxSize().padding(5.dp),verticalAlignment=Alignment.CenterVertically) {
                destinations.forEachIndexed { index,item ->
                    // Selection semantics tracks committed route; the icon's visual
                    // state and scale follow the continuous lens instead.
                    val influence=(1f-abs(position.value-index)).coerceIn(0f,1f)
                    val active=route==item.route
                    val distance=position.value-index
                    val magneticTarget=if(pressed || dragging) distance.sign *
                        (1f-abs(abs(distance)-.48f)/.72f).coerceIn(0f,1f)*5f else 0f
                    val magnetic by animateFloatAsState(magneticTarget,
                        spring(dampingRatio=.55f,stiffness=650f),label="magnetic tab pull")
                    val glyphScale by animateFloatAsState(1f+.08f*influence+(if(pressed || dragging) .04f*influence else 0f),
                        spring(dampingRatio=.55f,stiffness=620f),label="magnetic tab scale")
                    Box(Modifier.weight(1f).fillMaxHeight().clip(CircleShape)
                        .selectable(selected=active,role=Role.Tab,interactionSource=null,
                            indication=null,onClick={
                                tick()
                                settle(index)
                                latestSelect(item.route)
                            }).semantics { contentDescription=item.label },
                        contentAlignment=Alignment.Center) {
                        Box(Modifier.graphicsLayer {
                            translationX=magnetic.dp.toPx()
                            scaleX=glyphScale
                            scaleY=glyphScale
                        }) {
                            BottomGlyph(item.route,influence>=.5f,lerp(inactive,ink,influence),cutout=lens)
                        }
                    }
                }
            }
        }
    }
}

/** Geometric three-pass lighting for API <=32. No shader or CPU blur. */
private fun DrawScope.glassLighting(origin:Offset,bounds:Size,dp:Float,intensity:Float) {
    if(bounds.width<=2f*dp || bounds.height<=2f*dp) return
    val diagonal=Brush.linearGradient(
        0f to Color.White.copy(alpha=intensity),
        .24f to Color.White.copy(alpha=.26f),
        .48f to Color.White.copy(alpha=.08f),
        .72f to Color.White.copy(alpha=.12f),
        1f to Color.White.copy(alpha=intensity*.70f),
        start=origin,end=origin+Offset(bounds.width,bounds.height))
    val inset=dp*.5f
    drawRoundRect(diagonal,origin+Offset(inset,inset),
        Size(bounds.width-dp,bounds.height-dp),CornerRadius((bounds.height-dp)/2f),
        style=Stroke(dp))
    // Nested narrow translucent rims approximate Fresnel falloff inward.
    for(i in 1..3) {
        val offset=(i+.5f)*dp
        val w=bounds.width-2f*offset
        val h=bounds.height-2f*offset
        if(w>0f && h>0f) drawRoundRect(
            brush=Brush.linearGradient(listOf(
                Color.White.copy(alpha=intensity*.15f/i),
                Color.White.copy(alpha=.025f/i),
                Color.White.copy(alpha=intensity*.10f/i)
            ),start=origin,end=origin+Offset(bounds.width,bounds.height)),
            topLeft=origin+Offset(offset,offset),size=Size(w,h),
            cornerRadius=CornerRadius(min(w,h)/2f),style=Stroke(dp))
    }
    val offset=2.5f*dp
    val w=bounds.width-2f*offset
    val h=bounds.height-2f*offset
    if(w>0f && h>0f) drawRoundRect(
        brush=Brush.verticalGradient(0f to Color.Transparent,.65f to Color.Transparent,
            1f to Color.Black.copy(alpha=.15f),startY=origin.y,endY=origin.y+bounds.height),
        topLeft=origin+Offset(offset,offset),size=Size(w,h),
        cornerRadius=CornerRadius(min(w,h)/2f),style=Stroke(dp*1.5f))
}
