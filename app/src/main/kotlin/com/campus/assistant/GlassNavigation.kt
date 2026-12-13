package com.campus.assistant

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

// Two native Gaussian blur branches are composited with a continuous alpha mask.
private const val gradientMask = """
uniform shader image;
uniform float2 extent;
uniform float topMode;
uniform float headerHeight;
uniform float bottomHeight;
uniform float bottomSolid;
uniform float bottomEnabled;
half4 main(float2 p) {
    float weight = topMode > 0.5
        ? max(1.0-smoothstep(headerHeight*0.35,headerHeight,p.y),bottomEnabled*smoothstep(extent.y-bottomHeight,extent.y-bottomSolid,p.y))
        : 1.0-smoothstep(0.0,extent.x,p.x);
    return image.eval(p)*half(clamp(weight,0.0,1.0));
}
"""

@RequiresApi(33)
private fun spatialEffect(w:Float,h:Float,p:Float,density:Float,top:Boolean,header:Float,bottomHeight:Float,bottomSolid:Float,bottomEnabled:Boolean):NativeEffect {
    val weak=if(top) NativeEffect.createOffsetEffect(0f,0f)
        else NativeEffect.createBlurEffect(17f*density*p,17f*density*p,Shader.TileMode.CLAMP)
    val r=(if(top) 15f else 44f)*density*p
    val strong=NativeEffect.createBlurEffect(r,r,Shader.TileMode.CLAMP)
    val mask=RuntimeShader(gradientMask)
    mask.setFloatUniform("extent",w,h)
    mask.setFloatUniform("topMode",if(top) 1f else 0f)
    mask.setFloatUniform("headerHeight",header)
    mask.setFloatUniform("bottomHeight",bottomHeight)
    mask.setFloatUniform("bottomSolid",bottomSolid)
    mask.setFloatUniform("bottomEnabled",if(bottomEnabled) 1f else 0f)
    val masked=NativeEffect.createChainEffect(NativeEffect.createRuntimeShaderEffect(mask,"image"),strong)
    return NativeEffect.createBlendModeEffect(weak,masked,BlendMode.SRC_OVER)
}

internal fun Modifier.spatialBlur(progress:Float,top:Boolean=false,bottomHeight:Dp=112.dp,bottomSolid:Dp=39.dp,bottomEnabled:Boolean=true,topHeight:Dp=MainChromeMetrics.topBlurDp.dp):Modifier {
    if(progress<0.001f || Build.VERSION.SDK_INT<31 || (top && Build.VERSION.SDK_INT<33)) return this
    return graphicsLayer {
        if(size.width>1f && size.height>1f) {
            val r=(if(top) 15.dp else 34.dp).toPx()*progress
            val effect=if(Build.VERSION.SDK_INT>=33) runCatching {
                spatialEffect(size.width,size.height,progress,1.dp.toPx(),top,topHeight.toPx(),bottomHeight.toPx(),bottomSolid.toPx(),bottomEnabled)
            }.getOrElse {
                // Do not blur the entire page if the regional shader is unavailable.
                if(top) null else NativeEffect.createBlurEffect(r,r,Shader.TileMode.CLAMP)
            } else NativeEffect.createBlurEffect(r,r,Shader.TileMode.CLAMP)
            renderEffect=effect?.asComposeRenderEffect()
        }
    }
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
@Composable private fun mainHeaderBrush(height:Dp):Brush {
    val bg=MaterialTheme.colorScheme.background
    val status=WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val solid=((status+MainChromeMetrics.topSolidExtraDp.dp)/(status+height)).coerceIn(0f,.95f)
    return Brush.verticalGradient(0f to bg,solid to bg,
        (solid+(1f-solid)*.42f) to bg.copy(alpha=.64f),1f to Color.Transparent)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun CampusDetailHeader(onBack:()->Unit) {
    val pill=if(LocalCampusDark.current) CampusPalette.darkControl else MaterialTheme.colorScheme.surfaceVariant
    Box(Modifier.fillMaxWidth().background(mainHeaderBrush(78.dp))
        .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility).height(78.dp).padding(horizontal=16.dp,vertical=10.dp)) {
        Box(Modifier.align(Alignment.TopStart).headerDisc(pill,onBack),contentAlignment=Alignment.Center) {
            Icon(Icons.Default.ArrowBack,"返回",modifier=Modifier.size(26.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun CampusFloatingHeader(onMenu:()->Unit,onGo:(String)->Unit,
    headerHeight:Dp=78.dp,centerContent:@Composable ()->Unit={}) {
    val pill=if(LocalCampusDark.current) CampusPalette.darkControl else MaterialTheme.colorScheme.surfaceVariant.copy(alpha=1f)
    val menuState=remember { MutableTransitionState(false) }
    Box(Modifier.fillMaxWidth().background(mainHeaderBrush(headerHeight)).windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility).height(headerHeight).padding(horizontal=16.dp,vertical=10.dp)) {
        // The inner viewport is strictly between the two 48dp buttons, plus 8dp spacing.
        Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(horizontal=56.dp)
            .heightIn(min=CampusHeaderButtonSize),contentAlignment=Alignment.TopCenter) { centerContent() }
        Box(Modifier.align(Alignment.TopStart).headerDisc(pill,onMenu)
            .semantics{contentDescription="打开导航"},contentAlignment=Alignment.Center) {
            val color=MaterialTheme.colorScheme.onSurface
            Canvas(Modifier.size(24.dp)) {
                drawLine(color,Offset(size.width*0.14f,size.height*0.32f),Offset(size.width*0.86f,size.height*0.32f),2.dp.toPx(),StrokeCap.Round)
                drawLine(color,Offset(size.width*0.14f,size.height*0.65f),Offset(size.width*0.59f,size.height*0.65f),2.dp.toPx(),StrokeCap.Round)
            }
        }
        Box(Modifier.align(Alignment.TopEnd)) {
            val expanded=menuState.targetState
            Box(Modifier.headerDisc(pill){menuState.targetState=!expanded}
                .semantics { contentDescription=if(expanded) "收起快捷操作" else "展开快捷操作" },
                contentAlignment=Alignment.Center) {
                val ink=MaterialTheme.colorScheme.onSurface
                val vertical by androidx.compose.animation.core.animateFloatAsState(
                    if(expanded) 0f else 1f,tween(150),label="quick actions toggle")
                Canvas(Modifier.size(26.dp)) {
                    val arm=size.width*7f/24f
                    drawLine(ink,center-Offset(arm,0f),center+Offset(arm,0f),2.dp.toPx())
                    if(vertical>0f) drawLine(ink,center-Offset(0f,arm*vertical),center+Offset(0f,arm*vertical),2.dp.toPx())
                }
            }
            CampusOverflowMenu(menuState,belowTrigger=true,menuWidth=campusOverflowWidth(listOf("扫一扫","设置"))) {
                FloatingMenuRow("扫一扫",scanGlyph,MaterialTheme.colorScheme.onSurface,first=true) {
                    menuState.targetState=false;onGo("scanner")
                }
                FloatingMenuRow("设置",Icons.Outlined.Settings,MaterialTheme.colorScheme.onSurface,last=true) {
                    menuState.targetState=false;onGo("settings")
                }
            }
        }
    }
}

internal val scanGlyph:ImageVector by lazy {
    ImageVector.Builder("Scan",24.dp,24.dp,24f,24f).apply {
        path(stroke=SolidColor(Color.Black),strokeLineWidth=1.8f,strokeLineCap=StrokeCap.Round,
            strokeLineJoin=androidx.compose.ui.graphics.StrokeJoin.Round) {
            moveTo(3f,8f);lineTo(3f,4f);lineTo(8f,4f)
            moveTo(16f,4f);lineTo(21f,4f);lineTo(21f,8f)
            moveTo(21f,16f);lineTo(21f,20f);lineTo(16f,20f)
            moveTo(8f,20f);lineTo(3f,20f);lineTo(3f,16f)
            moveTo(3f,12f);lineTo(21f,12f)
        }
    }.build()
}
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

@Composable internal fun CampusOverflowMenu(
    state:MutableTransitionState<Boolean>,belowTrigger:Boolean=false,
    menuWidth:Dp=if(belowTrigger) 254.dp else 200.dp,content:@Composable ColumnScope.()->Unit
) {
    val transition=updateTransition(state,label="floating overflow")
    val reveal by transition.animateFloat(
        transitionSpec={tween(if(targetState) 200 else 160,easing=FastOutSlowInEasing)},
        label="overflow reveal"
    ) { if(it) 1f else 0f }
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
        if(brandLogo) Icon(androidx.compose.ui.res.painterResource(R.mipmap.ic_launcher_monochrome),null,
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
uniform float leftEnabled;
uniform float rightEnabled;
half4 main(float2 p) {
    float l=leftEnabled*(1.0-smoothstep(0.0,edge,p.x));
    float r=rightEnabled*smoothstep(extent.x-edge,extent.x,p.x);
    return image.eval(p)*half(0.65*clamp(max(l,r),0.0,1.0));
}
"""
internal fun Modifier.dailyEdgeBlur(left:Boolean,right:Boolean):Modifier {
    if(Build.VERSION.SDK_INT<33 || (!left && !right)) return this
    return graphicsLayer {
        clip=true
        if(size.width>1f && size.height>1f) renderEffect=runCatching {
            val mask=RuntimeShader(dailyEdgeMask)
            mask.setFloatUniform("extent",size.width,size.height)
            mask.setFloatUniform("edge",26.dp.toPx())
            mask.setFloatUniform("leftEnabled",if(left) 1f else 0f)
            mask.setFloatUniform("rightEnabled",if(right) 1f else 0f)
            val radius=3.dp.toPx()
            val blurred=NativeEffect.createBlurEffect(radius,radius,Shader.TileMode.CLAMP)
            val masked=NativeEffect.createChainEffect(NativeEffect.createRuntimeShaderEffect(mask,"image"),blurred)
            NativeEffect.createBlendModeEffect(NativeEffect.createOffsetEffect(0f,0f),masked,BlendMode.SRC_OVER).asComposeRenderEffect()
        }.getOrNull()
    }
}
