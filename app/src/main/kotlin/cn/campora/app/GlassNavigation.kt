package cn.campora.app

import android.os.Build
import androidx.compose.ui.graphics.luminance
import android.graphics.RuntimeShader
import android.graphics.BlendMode
import android.graphics.RenderEffect as NativeEffect
import android.graphics.Shader
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.flow.collect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp

internal val CampusHeaderButtonSize=48.dp
internal val LocalPageTop=staticCompositionLocalOf { 12.dp }
internal val LocalPageBottom=staticCompositionLocalOf { 12.dp }

// Two-stage native Gaussian blur pyramid composited with continuous alpha masks.
private const val gradientMask = """
uniform shader image;
uniform float2 extent;
uniform float topMode;
uniform float headerHeight;
uniform float bottomHeight;
uniform float bottomSolid;
uniform float bottomEnabled;
uniform float topStart;
uniform float topEnd;
uniform float bottomBandStart;
uniform float bottomBandEnd;
half4 main(float2 p) {
    float topW = 1.0 - smoothstep(headerHeight * topStart, headerHeight * topEnd, p.y);
    float botW = bottomEnabled * smoothstep(extent.y - bottomHeight * bottomBandStart, extent.y - bottomSolid * bottomBandEnd, p.y);
    float weight = topMode > 0.5 ? max(topW, botW) : 1.0 - smoothstep(0.0, extent.x, p.x);
    return image.eval(p) * half(clamp(weight, 0.0, 1.0));
}
"""

@RequiresApi(33)
private fun maskedBlurStage(
    blur: NativeEffect,
    w: Float,
    h: Float,
    top: Boolean,
    header: Float,
    bottomHeight: Float,
    bottomSolid: Float,
    bottomEnabled: Boolean,
    topStart: Float,
    topEnd: Float,
    bottomBandStart: Float,
    bottomBandEnd: Float
): NativeEffect {
    val mask = RuntimeShader(gradientMask)
    mask.setFloatUniform("extent", w, h)
    mask.setFloatUniform("topMode", if (top) 1f else 0f)
    mask.setFloatUniform("headerHeight", header)
    mask.setFloatUniform("bottomHeight", bottomHeight)
    mask.setFloatUniform("bottomSolid", bottomSolid)
    mask.setFloatUniform("bottomEnabled", if (bottomEnabled) 1f else 0f)
    mask.setFloatUniform("topStart", topStart)
    mask.setFloatUniform("topEnd", topEnd)
    mask.setFloatUniform("bottomBandStart", bottomBandStart)
    mask.setFloatUniform("bottomBandEnd", bottomBandEnd)
    return NativeEffect.createChainEffect(NativeEffect.createRuntimeShaderEffect(mask, "image"), blur)
}

@RequiresApi(33)
private fun spatialEffect(w:Float,h:Float,p:Float,density:Float,top:Boolean,header:Float,bottomHeight:Float,bottomSolid:Float,bottomEnabled:Boolean):NativeEffect {
    if (!top) {
        val weak = NativeEffect.createBlurEffect(17f * density * p, 17f * density * p, Shader.TileMode.CLAMP)
        val strong = NativeEffect.createBlurEffect(44f * density * p, 44f * density * p, Shader.TileMode.CLAMP)
        val masked = maskedBlurStage(strong, w, h, false, header, bottomHeight, bottomSolid, bottomEnabled, 0f, 1f, 1f, 1f)
        return NativeEffect.createBlendModeEffect(weak, masked, BlendMode.SRC_OVER)
    }
    val sharp = NativeEffect.createOffsetEffect(0f, 0f)
    val midBlur = NativeEffect.createBlurEffect(6f * density * p, 6f * density * p, Shader.TileMode.CLAMP)
    val strongBlur = NativeEffect.createBlurEffect(18f * density * p, 18f * density * p, Shader.TileMode.CLAMP)
    val midMasked = maskedBlurStage(
        midBlur, w, h, true, header, bottomHeight, bottomSolid, bottomEnabled,
        topStart = 0.58f, topEnd = 1.00f, bottomBandStart = 1.00f, bottomBandEnd = 1.35f
    )
    val stage1 = NativeEffect.createBlendModeEffect(sharp, midMasked, BlendMode.SRC_OVER)
    val strongMasked = maskedBlurStage(
        strongBlur, w, h, true, header, bottomHeight, bottomSolid, bottomEnabled,
        topStart = 0.30f, topEnd = 0.78f, bottomBandStart = 0.78f, bottomBandEnd = 1.00f
    )
    return NativeEffect.createBlendModeEffect(stage1, strongMasked, BlendMode.SRC_OVER)
}

internal fun Modifier.spatialBlur(progress:Float,top:Boolean=false,bottomHeight:Dp=112.dp,bottomSolid:Dp=39.dp,bottomEnabled:Boolean=true,topHeight:Dp=MainChromeMetrics.topBlurDp.dp):Modifier {
    if(progress<0.001f || Build.VERSION.SDK_INT<31 || (top && Build.VERSION.SDK_INT<33)) return this
    return composed {
        // One cache per measured layer. Changing size/density/blur inputs
        // invalidates the cache; animation frames with unchanged inputs reuse it.
        val cache=remember { SpatialEffectCache() }
        graphicsLayer {
            if(size.width>1f && size.height>1f) {
                val density=1.dp.toPx()
                val key=SpatialEffectKey(size.width,size.height,progress,density,top,
                    topHeight.toPx(),bottomHeight.toPx(),bottomSolid.toPx(),bottomEnabled)
                if(cache.key!=key) {
                    val r=(if(top) 15.dp else 34.dp).toPx()*progress
                    val effect=if(Build.VERSION.SDK_INT>=33) runCatching {
                        spatialEffect(key.width,key.height,key.progress,key.density,key.top,
                            key.header,key.bottomHeight,key.bottomSolid,key.bottomEnabled)
                    }.getOrElse {
                        if(top) null else NativeEffect.createBlurEffect(r,r,Shader.TileMode.CLAMP)
                    } else NativeEffect.createBlurEffect(r,r,Shader.TileMode.CLAMP)
                    cache.effect=effect?.asComposeRenderEffect()
                    cache.key=key
                }
                renderEffect=cache.effect
            } else renderEffect=null
        }
    }
}

private data class SpatialEffectKey(val width:Float,val height:Float,val progress:Float,val density:Float,
    val top:Boolean,val header:Float,val bottomHeight:Float,val bottomSolid:Float,val bottomEnabled:Boolean)
private class SpatialEffectCache {
    var key:SpatialEffectKey?=null
    var effect:androidx.compose.ui.graphics.RenderEffect?=null
}

/** A sibling placed ABOVE sampled content and BELOW actual navigation controls.
 * Use only over opaque chrome so the translucent gradient stays interactive. */
internal fun Modifier.blockChromeTouches():Modifier=pointerInput(Unit) {
    awaitPointerEventScope {
        while(true) awaitPointerEvent().changes.forEach { it.consume() }
    }
}

/** The solid stop is shared with the root's input guard, including the status-bar inset. */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun mainHeaderBrush(height:Dp):Brush {
    val bg=MaterialTheme.colorScheme.background
    val status=WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val solid=((status+6.dp)/(status+height)).coerceIn(0f,.95f)
    return Brush.verticalGradient(0f to bg,solid to bg,
        (solid+(1f-solid)*.45f) to bg.copy(alpha=.48f),1f to Color.Transparent)
}
/** Use one clipped disc for fill and pressed state, including camera controls.
 * No inset IconButton ripple or outer shadow can alter the apparent diameter. */
@Composable internal fun Modifier.headerDisc(fill:Color,onClick:()->Unit):Modifier {
    val source=rememberCampusPressSource()
    val pressed by source.collectIsPressedAsState()
    val overlay=if(fill.luminance()<.45f) Color.White else Color.Black
    return size(CampusHeaderButtonSize).clip(CircleShape).background(fill)
        .background(overlay.copy(alpha=if(pressed) .12f else 0f))
        .clickable(interactionSource=source,indication=null,role=Role.Button,onClick=onClick)
}

/** Only the gradient and page-specific center content travel with the destination.
 * Buttons are rendered exactly once by CampusFixedHeader above the page layers. */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun CampusPageHeaderBackdrop(height:Dp=78.dp,centerContent:@Composable ()->Unit={}) {
    Box(Modifier.fillMaxWidth().background(mainHeaderBrush(height))
        .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility).height(height).padding(horizontal=16.dp,vertical=10.dp)) {
        Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(horizontal=56.dp)
            .heightIn(min=CampusHeaderButtonSize),contentAlignment=Alignment.TopCenter) { centerContent() }
    }
}

internal val scanGlyph:ImageVector @Composable get() = UiGlyphLoader.get(R.xml.ui_ic_scan_frame)
private val LocalOverflowInteractive=staticCompositionLocalOf { true }

/** Both menus open below the trigger. Shadow margins do not
 * affect the visible card's position. */
internal class CampusPopupAnchor(private val margin:Int,private val belowGap:Int?=null):PopupPositionProvider {
    override fun calculatePosition(anchorBounds:IntRect,windowSize:IntSize,
        layoutDirection:LayoutDirection,popupContentSize:IntSize):IntOffset {
        val width=(popupContentSize.width-2*margin).coerceAtLeast(0)
        val height=(popupContentSize.height-2*margin).coerceAtLeast(0)
        val left=(anchorBounds.right-width).coerceIn(0,(windowSize.width-width).coerceAtLeast(0))
        val desiredTop=if(belowGap!=null) {
            val below=anchorBounds.bottom+belowGap
            if(below+height<=windowSize.height) below else anchorBounds.top-belowGap-height
        } else if(anchorBounds.top+height<=windowSize.height) anchorBounds.top
            else anchorBounds.bottom-height
        val top=desiredTop.coerceIn(0,(windowSize.height-height).coerceAtLeast(0))
        return IntOffset(left-margin,top-margin)
    }
}

/** A visit-scoped menu. Selection is single-shot and only runs once the
 * actual closing transition has settled, never on a later visit. */
internal class CampusOverflowActionQueue {
    private var pending by mutableStateOf<(() -> Unit)?>(null)
    val awaitingAction:Boolean get()=pending!=null
    fun offer(openSettled:Boolean,action:()->Unit):Boolean {
        if(!openSettled || awaitingAction) return false
        pending=action
        return true
    }
    fun ready(closedSettled:Boolean)=closedSettled && awaitingAction
    fun dispatch(closedSettled:Boolean) {
        if(!ready(closedSettled)) return
        val action=pending
        pending=null
        action?.invoke()
    }
    fun discard() { pending=null }
}
internal class CampusOverflowSelection {
    val state=MutableTransitionState(false)
    private val actions=CampusOverflowActionQueue()
    private val closedSettled:Boolean get()=!state.currentState && !state.targetState && state.isIdle
    val isOpenOrClosing:Boolean get()=!closedSettled || awaitingAction
    val awaitingAction:Boolean get()=actions.awaitingAction
    fun select(action:()->Unit):Boolean {
        if(!actions.offer(state.targetState && state.currentState && state.isIdle,action)) return false
        state.targetState=false
        return true
    }
    fun ready():Boolean=actions.ready(closedSettled)
    fun dispatchIfClosed() { actions.dispatch(closedSettled) }
    fun discard() {
        actions.discard()
        state.targetState=false
    }
}

@Composable internal fun CampusOverflowSelectionEffect(selection:CampusOverflowSelection) {
    // Wait for the composed popup to actually finish, not a guessed delay.
    LaunchedEffect(selection) {
        snapshotFlow { selection.ready() }.collect { ready ->
            if(ready) {
                withFrameNanos { }
                selection.dispatchIfClosed()
            }
        }
    }
    DisposableEffect(selection) { onDispose { selection.discard() } }
}

@Composable internal fun campusOverflowReveal(state:MutableTransitionState<Boolean>):State<Float> {
    val transition=updateTransition(state,label="floating overflow")
    return transition.animateFloat(
        transitionSpec={tween(if(targetState) 200 else 160,easing=FastOutSlowInEasing)},
        label="overflow reveal"
    ) { if(it) 1f else 0f }
}

@Composable internal fun CampusOverflowMenu(
    state:MutableTransitionState<Boolean>,belowTrigger:Boolean=false,
    menuWidth:Dp=if(belowTrigger) 254.dp else 200.dp,
    revealState:State<Float>?=null,content:@Composable ColumnScope.()->Unit
) {
    val reveal by (revealState ?: campusOverflowReveal(state))
    if(state.currentState || state.targetState || !state.isIdle) {
        val padding=23.dp
        val density=androidx.compose.ui.platform.LocalDensity.current
        val anchor=remember(density,belowTrigger) {
            with(density) { CampusPopupAnchor(padding.roundToPx(),if(belowTrigger) 4.dp.roundToPx() else null) }
        }
        Popup(popupPositionProvider=anchor,onDismissRequest={state.targetState=false},
            properties=PopupProperties(focusable=true,dismissOnBackPress=true,
                dismissOnClickOutside=true,clippingEnabled=false)) {
            val dark=MaterialTheme.colorScheme.background==CampusPalette.darkBackground
            val corner=24.dp
            val shape=RoundedCornerShape(corner)
            val panel=if(dark) CampusPalette.darkPopup else Color.White
            val outline=if(dark) CampusPalette.darkOutline else Color(0xFFE8E8E8)
            val interactive=state.targetState && state.isIdle
            // Keep the final card layout stable while revealing it from the trigger's top-right corner.
            Box(Modifier.graphicsLayer {
                val p=reveal.coerceIn(0f,1f)
                val pad=padding.toPx()
                transformOrigin=TransformOrigin(
                    (1f-pad/size.width.coerceAtLeast(1f)).coerceIn(0f,1f),
                    (pad/size.height.coerceAtLeast(1f)).coerceIn(0f,1f))
                scaleX=.90f+.10f*p
                scaleY=.90f+.10f*p
                alpha=p
            }.pointerInput(state) {
                // The transparent shadow margin overlaps the lower edge of the trigger.
                detectTapGestures { if(it.y<padding.toPx()) state.targetState=false }
            }.padding(padding)) {
                CompositionLocalProvider(LocalOverflowInteractive provides interactive) {
                    Column(Modifier.widthIn(max=menuWidth).width(menuWidth)
                        .campusShadow(CampusElevation.Menu,corner)
                        .clip(shape).background(panel).border(.5.dp,outline,shape),content=content)
                }
            }
        }
    }
}
@Composable internal fun FloatingMenuRow(
    label:String,icon:ImageVector,ink:Color,subtitle:String="",brandLogo:Boolean=false,
    first:Boolean=false,last:Boolean=false,interactive:Boolean=LocalOverflowInteractive.current,onClick:()->Unit
) {
    val interaction=rememberCampusPressSource()
    val pressed by interaction.collectIsPressedAsState()
    val dark=LocalCampusDark.current
    val pitch=campusOverflowPitch()
    val edge=CampusOverflowMetrics.edge
    val top=if(first) edge else 0.dp
    val bottom=if(last) edge else 0.dp
    // Put edge padding INSIDE the pressable/painted row. Parent clips the
    // highlight to the card contour; no unpainted stripe at either end.
    Row(Modifier.fillMaxWidth().height(pitch+top+bottom)
        .background(if(pressed && interactive) (if(dark) Color.White else Color.Black).copy(alpha=0.10f) else Color.Transparent)
        .clickable(enabled=interactive,interactionSource=interaction,indication=null,role=Role.Button,onClick=onClick)
        .padding(top=top,bottom=bottom)
        .padding(horizontal=CampusOverflowMetrics.horizontal),verticalAlignment=Alignment.CenterVertically) {
        if(brandLogo) Icon(androidx.compose.ui.res.painterResource(R.drawable.brand_mark_mono),null,
            tint=ink,modifier=Modifier.size(CampusOverflowMetrics.iconSize))
        else Icon(icon,null,tint=ink,modifier=Modifier.size(CampusOverflowMetrics.iconSize))
        Spacer(Modifier.width(CampusOverflowMetrics.iconGap))
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.Center) {
            Text(label,color=ink,fontSize=17.sp,fontWeight=FontWeight.Medium,
                maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            if(subtitle.isNotEmpty()) Text(subtitle,color=MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize=14.sp,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
}


private const val dailyEdgeMask="""
uniform shader image;
uniform float2 extent;
uniform float edge;
uniform float leftOffset;
uniform float leftEnabled;
uniform float rightEnabled;
half4 main(float2 p) {
    float l=leftEnabled*(1.0-smoothstep(leftOffset,leftOffset+edge,p.x))*step(leftOffset,p.x);
    float r=rightEnabled*smoothstep(extent.x-edge,extent.x,p.x);
    return image.eval(p)*half(0.65*clamp(max(l,r),0.0,1.0));
}
"""
internal fun Modifier.dailyEdgeBlur(left:Boolean,right:Boolean,leftOffsetPx:Float=0f):Modifier {
    if(Build.VERSION.SDK_INT<33 || (!left && !right)) return this
    return graphicsLayer {
        clip=true
        if(size.width>1f && size.height>1f) renderEffect=runCatching {
            val mask=RuntimeShader(dailyEdgeMask)
            mask.setFloatUniform("extent",size.width,size.height)
            mask.setFloatUniform("edge",26.dp.toPx())
            mask.setFloatUniform("leftOffset",leftOffsetPx.coerceAtLeast(0f))
            mask.setFloatUniform("leftEnabled",if(left) 1f else 0f)
            mask.setFloatUniform("rightEnabled",if(right) 1f else 0f)
            val radius=3.dp.toPx()
            val blurred=NativeEffect.createBlurEffect(radius,radius,Shader.TileMode.CLAMP)
            val masked=NativeEffect.createChainEffect(NativeEffect.createRuntimeShaderEffect(mask,"image"),blurred)
            NativeEffect.createBlendModeEffect(NativeEffect.createOffsetEffect(0f,0f),masked,BlendMode.SRC_OVER).asComposeRenderEffect()
        }.getOrNull()
    }
}
