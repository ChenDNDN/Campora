package com.campus.assistant

import android.os.Build
import android.graphics.RuntimeShader
import android.graphics.BlendMode
import android.graphics.RenderEffect as NativeEffect
import android.graphics.Shader
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.constrainHeight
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
internal val CampusHeaderCorner=24.dp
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
half4 main(float2 p) {
    float weight = topMode > 0.5
        ? max(1.0-smoothstep(headerHeight*0.35,headerHeight,p.y),smoothstep(extent.y-bottomHeight,extent.y-bottomSolid,p.y))
        : 1.0-smoothstep(0.0,extent.x,p.x);
    return image.eval(p)*half(clamp(weight,0.0,1.0));
}
"""

@RequiresApi(33)
private fun spatialEffect(w:Float,h:Float,p:Float,density:Float,top:Boolean,header:Float,bottomHeight:Float,bottomSolid:Float):NativeEffect {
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
    val masked=NativeEffect.createChainEffect(NativeEffect.createRuntimeShaderEffect(mask,"image"),strong)
    return NativeEffect.createBlendModeEffect(weak,masked,BlendMode.SRC_OVER)
}

internal fun Modifier.spatialBlur(progress:Float,top:Boolean=false,bottomHeight:Dp=112.dp,bottomSolid:Dp=39.dp):Modifier {
    if(progress<0.001f || Build.VERSION.SDK_INT<31 || (top && Build.VERSION.SDK_INT<33)) return this
    return graphicsLayer {
        if(size.width>1f && size.height>1f) {
            val r=(if(top) 15.dp else 34.dp).toPx()*progress
            val effect=if(Build.VERSION.SDK_INT>=33) runCatching {
                spatialEffect(size.width,size.height,progress,1.dp.toPx(),top,112.dp.toPx(),bottomHeight.toPx(),bottomSolid.toPx())
            }.getOrElse {
                NativeEffect.createBlurEffect(r,r,Shader.TileMode.CLAMP)
            } else NativeEffect.createBlurEffect(r,r,Shader.TileMode.CLAMP)
            renderEffect=effect.asComposeRenderEffect()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun CampusFloatingHeader(onMenu:()->Unit,onGo:(String)->Unit) {
    val bg=MaterialTheme.colorScheme.background
    val pill=MaterialTheme.colorScheme.surfaceVariant.copy(alpha=1f)
    val menuState=remember { MutableTransitionState(false) }
    Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(
        0f to bg.copy(alpha=0.92f),0.42f to bg.copy(alpha=0.64f),1f to Color.Transparent
    )).windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility).height(78.dp).padding(horizontal=16.dp,vertical=10.dp)) {
        Box(Modifier.align(Alignment.TopStart).size(CampusHeaderButtonSize).campusShadow(CampusElevation.Floating,CampusHeaderCorner).clip(CircleShape)
            .background(pill).campusClickable(role=Role.Button,onClick=onMenu)
            .semantics{contentDescription="打开导航"},contentAlignment=Alignment.Center) {
            val color=MaterialTheme.colorScheme.onSurface
            Canvas(Modifier.size(24.dp)) {
                drawLine(color,Offset(size.width*0.14f,size.height*0.32f),Offset(size.width*0.86f,size.height*0.32f),2.dp.toPx(),StrokeCap.Round)
                drawLine(color,Offset(size.width*0.14f,size.height*0.65f),Offset(size.width*0.59f,size.height*0.65f),2.dp.toPx(),StrokeCap.Round)
            }
        }
        Box(Modifier.align(Alignment.TopEnd)) {
            val morphing=menuState.currentState || menuState.targetState || !menuState.isIdle
            Box(Modifier.size(CampusHeaderButtonSize).campusShadow(CampusElevation.Floating,CampusHeaderCorner,if(morphing) 0f else 1f).clip(CircleShape).background(pill)
                .campusClickable(enabled=!morphing,role=Role.Button){menuState.targetState=true},
                contentAlignment=Alignment.Center) { Icon(Icons.Default.MoreVert,"更多操作") }
            CampusOverflowMenu(menuState) {
                FloatingMenuRow("扫一扫",scanGlyph,MaterialTheme.colorScheme.onSurface) {
                    menuState.targetState=false;onGo("scanner")
                }
                HorizontalDivider(Modifier.padding(horizontal=12.dp,vertical=3.dp))
                listOf(
                    Triple("learning","教务学习",Icons.Default.List),
                    Triple("campus_life","校园生活",Icons.Default.Home),
                    Triple("personal","个人中心",Icons.Default.Person),
                    Triple("settings","设置",Icons.Outlined.Settings)
                ).forEach { (route,label,icon) ->
                    FloatingMenuRow(label,icon,MaterialTheme.colorScheme.onSurface) {
                        menuState.targetState=false;onGo(route)
                    }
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

internal class CampusPopupAnchor(private val margin:Int,private val gap:Int):PopupPositionProvider {
    override fun calculatePosition(anchorBounds:IntRect,windowSize:IntSize,
        layoutDirection:LayoutDirection,popupContentSize:IntSize):IntOffset =
        IntOffset(anchorBounds.right-popupContentSize.width+margin,anchorBounds.top+gap-margin)
}

internal data class MenuMorphBounds(val left:Float,val width:Float,val height:Float)
internal fun menuMorphBounds(fullWidth:Float,fullHeight:Float,base:Float,progress:Float):MenuMorphBounds {
    val p=progress.coerceIn(0f,1f)
    val w=minOf(fullWidth,base+(fullWidth-base)*p)
    val h=minOf(fullHeight,base+(fullHeight-base)*p)
    return MenuMorphBounds(fullWidth-w,w,h)
}

@Composable internal fun CampusOverflowMenu(
    state:MutableTransitionState<Boolean>,belowAnchor:Boolean=false,content:@Composable ColumnScope.()->Unit
) {
    val transition=updateTransition(state,label="floating overflow")
    val reveal by transition.animateFloat(
        transitionSpec={tween(if(targetState) 220 else 170,easing=FastOutSlowInEasing)},
        label="overflow reveal"
    ) { if(it) 1f else 0f }
    if(state.currentState || state.targetState || !state.isIdle) {
        val padding=23.dp
        val density=androidx.compose.ui.platform.LocalDensity.current
        val anchor=remember(density,belowAnchor) {
            with(density) { CampusPopupAnchor(padding.roundToPx(),if(belowAnchor) 54.dp.roundToPx() else 0) }
        }
        Popup(popupPositionProvider=anchor,
            onDismissRequest={state.targetState=false},
            properties=PopupProperties(focusable=true,dismissOnBackPress=true,
                dismissOnClickOutside=true,clippingEnabled=false)) {
            val dark=MaterialTheme.colorScheme.background==CampusPalette.darkBackground
            val corner=if(belowAnchor) 16.dp else CampusHeaderCorner
            val panel=if(dark) CampusPalette.darkControl else Color.White
            val start=MaterialTheme.colorScheme.surfaceVariant
            val outline=if(dark) CampusPalette.darkOutline else Color(0xFFE8E8E8)
            val p=reveal.coerceIn(0f,1f)
            val color=if(belowAnchor) panel else lerp(start,panel,p)
            val contentAlpha=((p-.38f)/.62f).coerceIn(0f,1f)
            val interactive=state.targetState && state.isIdle && p>=.999f
            Box(Modifier.padding(padding)) {
                Layout(
                    modifier=Modifier.drawWithCache {
                        val bounds=menuMorphBounds(size.width,size.height,CampusHeaderButtonSize.toPx(),p)
                        val origin=Offset(bounds.left,0f)
                        val extent=Size(bounds.width,bounds.height)
                        val r=corner.toPx().coerceAtMost(minOf(extent.width,extent.height)/2f)
                        val rect=Rect(origin,extent)
                        val path=Path().apply { addRoundRect(RoundRect(rect,CornerRadius(r))) }
                        val rings=campusShadowRings(CampusElevation.Menu,dark,if(belowAnchor) p else .35f+.65f*p)
                        onDrawWithContent {
                            if(!belowAnchor || p>0f) {
                                drawCampusRings(rings,origin,extent,r)
                                drawRoundRect(color.copy(alpha=if(belowAnchor) (p*4f).coerceIn(0f,1f) else 1f),
                                    topLeft=origin,size=extent,cornerRadius=CornerRadius(r))
                                clipPath(path) { this@onDrawWithContent.drawContent() }
                                val line=.5.dp.toPx()
                                val inset=line/2
                                if(extent.width>line && extent.height>line)
                                    drawRoundRect(outline.copy(alpha=if(belowAnchor) p else 1f),
                                        topLeft=origin+Offset(inset,inset),
                                        size=Size(extent.width-line,extent.height-line),
                                        cornerRadius=CornerRadius((r-inset).coerceAtLeast(0f)),style=Stroke(line))
                            }
                        }
                    },
                    content={
                        CompositionLocalProvider(LocalOverflowInteractive provides interactive) {
                            Column(Modifier.widthIn(min=144.dp,max=288.dp).width(IntrinsicSize.Max)
                                .graphicsLayer { alpha=contentAlpha }
                                .then(if(belowAnchor) Modifier.padding(vertical=6.dp) else Modifier),
                                content=content)
                        }
                        if(!belowAnchor) Box(Modifier.size(CampusHeaderButtonSize)
                            .graphicsLayer { alpha=(1f-p*3f).coerceIn(0f,1f) },
                            contentAlignment=Alignment.Center) { Icon(Icons.Default.MoreVert,null) }
                    }
                ) { children,constraints ->
                    val full=children.first().measure(constraints.copy(minWidth=0,minHeight=0))
                    val glyph=children.getOrNull(1)?.measure(constraints.copy(minWidth=0,minHeight=0))
                    val w=constraints.constrainWidth(full.width)
                    val h=constraints.constrainHeight(full.height)
                    val bounds=menuMorphBounds(w.toFloat(),h.toFloat(),CampusHeaderButtonSize.toPx(),p)
                    layout(w,h) {
                        full.place(bounds.left.toInt(),0)
                        glyph?.place(w-glyph.width,0)
                    }
                }
            }
        }
    }
}
@Composable internal fun FloatingMenuRow(
    label:String,icon:ImageVector,ink:Color,subtitle:String="",onClick:()->Unit
) {
    val interaction=rememberCampusPressSource()
    val pressed by interaction.collectIsPressedAsState()
    val enabled=LocalOverflowInteractive.current
    val dark=MaterialTheme.colorScheme.background==CampusPalette.darkBackground
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp)
        .background(if(pressed) (if(dark) Color.White else Color.Black).copy(alpha=0.09f) else Color.Transparent)
        .clickable(enabled=enabled,interactionSource=interaction,indication=null,role=Role.Button,onClick=onClick)
        .padding(horizontal=16.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically) {
        Icon(icon,null,tint=ink,modifier=Modifier.size(21.dp))
        Spacer(Modifier.width(14.dp))
        Column {
            Text(label,color=ink,fontSize=15.sp)
            if(subtitle.isNotEmpty()) Text(subtitle,color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=12.sp)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun CampusGlassMenu(progress:Float,onGo:(String)->Unit,onClose:()->Unit) {
    val ink=MaterialTheme.colorScheme.onSurface
    val bg=MaterialTheme.colorScheme.background
    val light=bg==Color.White
    val capsule=if(light) Color.White.copy(alpha=0.96f) else Color(0xFF303030).copy(alpha=0.96f)
    val capsuleBorder=if(light) Color(0xFFE9E9E9) else Color(0xFF494949)
    val safeTop=WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val safeBottom=WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
    val primary=BusinessNavigation.tabs.map { it.route to it.title }
    val groups=BusinessNavigation.drawerGroups
    val interactive=progress>=0.995f
    val textOpacity=(progress*1.6f).coerceIn(0f,1f)
    val buttonProgress=((progress-0.12f)/0.72f).coerceIn(0f,1f)
    val drawerAlpha=buttonProgress*buttonProgress*(3f-2f*buttonProgress)
    val listState=rememberCampusListState("drawer")
    var verticalDrag by remember { mutableStateOf(false) }
    val scrollAlpha by animateFloatAsState(
        if(listState.isScrollInProgress || verticalDrag) 0f else 1f,
        animationSpec=tween(if(listState.isScrollInProgress || verticalDrag) 130 else 190,easing=FastOutSlowInEasing),
        label="drawer footer scroll fade")
    val buttonAlpha=drawerAlpha*scrollAlpha
    val footerEnabled=interactive && !verticalDrag && !listState.isScrollInProgress && scrollAlpha>0.98f
    val closeLatest by rememberUpdatedState(onClose)
    // Parent detects blank taps only; child clickable/scroll gestures consume their own events.
    Box(Modifier.fillMaxSize().background(bg.copy(alpha=progress*0.10f))
        .pointerInput(Unit) { detectTapGestures(onTap={closeLatest()}) }) {
        LazyColumn(Modifier.fillMaxSize().graphicsLayer {
                translationX=-(1f-progress)*size.width*0.38f
                alpha=textOpacity
            }.padding(horizontal=18.dp).pointerInput(Unit) {
                awaitEachGesture {
                    val down=awaitFirstDown(requireUnconsumed=false,pass=PointerEventPass.Initial)
                    try {
                        do {
                            val event=awaitPointerEvent(PointerEventPass.Initial)
                            val change=event.changes.firstOrNull { it.id==down.id } ?: break
                            val delta=change.position-down.position
                            if(kotlin.math.abs(delta.y)>viewConfiguration.touchSlop &&
                                kotlin.math.abs(delta.y)>kotlin.math.abs(delta.x)) verticalDrag=true
                        } while(change.pressed)
                    } finally { verticalDrag=false }
                }
            },
            state=listState,
            userScrollEnabled=interactive,
            contentPadding=PaddingValues(top=safeTop+60.dp,bottom=safeBottom+94.dp)) {
            items(primary) { (id,label) ->
                Box(Modifier.height(62.dp),contentAlignment=Alignment.CenterStart) {
                    Row(Modifier.widthIn(max=230.dp).fillParentMaxWidth(0.64f).height(56.dp)
                        .clip(RoundedCornerShape(50))
                        .campusClickable(enabled=interactive,role=Role.Button){onGo(id)}
                        .padding(horizontal=20.dp),verticalAlignment=Alignment.CenterVertically) {
                        BottomGlyph(id,false,ink)
                        Spacer(Modifier.width(20.dp))
                        Text(label,fontSize=25.sp,fontWeight=FontWeight.Medium,color=ink)
                    }
                }
            }
            groups.forEach { (label,ids) ->
                item { Text(label,Modifier.padding(start=12.dp,top=24.dp,bottom=10.dp),fontSize=17.sp,fontWeight=FontWeight.Medium,color=ink) }
                items(ids,key={it}) { id ->
                    Box(Modifier.height(52.dp).padding(start=12.dp),contentAlignment=Alignment.CenterStart) {
                        Box(Modifier.height(48.dp).clip(RoundedCornerShape(50))
                            .campusClickable(enabled=interactive,role=Role.Button){onGo(id)}
                            .padding(horizontal=18.dp),contentAlignment=Alignment.CenterStart) {
                            Text(BusinessNavigation.titles.getValue(id),fontSize=18.sp,color=ink,fontWeight=FontWeight.Normal)
                        }
                    }
                }
            }
        }
        // The footer is independent of the translated list. Fade the full-width
        // background in place, so no moving rectangular edge can cross the screen.
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .height(safeBottom+88.dp)
            .background(Brush.verticalGradient(0f to Color.Transparent,1f to bg.copy(alpha=0.55f*drawerAlpha))))
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .graphicsLayer { alpha=buttonAlpha }
            .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility).padding(start=18.dp,end=18.dp,top=14.dp,bottom=14.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
            val returnSource=rememberCampusPressSource()
            val returnPressed by returnSource.collectIsPressedAsState()
            val primaryColor=MaterialTheme.colorScheme.primary
            Row(Modifier.height(52.dp).campusShadow(CampusElevation.Floating,26.dp).clip(RoundedCornerShape(50))
                .background(primaryColor)
                .background(if(returnPressed) Color.Black.copy(alpha=0.13f) else Color.Transparent)
                .clickable(enabled=footerEnabled,role=Role.Button,interactionSource=returnSource,indication=null,onClick=onClose)
                .padding(horizontal=22.dp),verticalAlignment=Alignment.CenterVertically) {
                val foreground=MaterialTheme.colorScheme.onPrimary
                Icon(Icons.Default.ArrowBack,"返回当前页面",tint=foreground)
                Spacer(Modifier.width(10.dp))
                Text("返回",fontSize=16.sp,fontWeight=FontWeight.Medium,color=foreground)
            }
            Row(Modifier.height(52.dp).campusShadow(CampusElevation.Floating,26.dp).clip(RoundedCornerShape(50)).background(capsule)
                .border(1.dp,capsuleBorder,RoundedCornerShape(50)),
                verticalAlignment=Alignment.CenterVertically) {
                DrawerFooterButton(footerEnabled,light,{onGo("settings")}) {
                    Icon(Icons.Outlined.Settings,"设置",tint=ink,modifier=Modifier.size(27.dp))
                }
            }
        }
    }
}

@Composable private fun DrawerFooterButton(enabled:Boolean,light:Boolean,onClick:()->Unit,content:@Composable ()->Unit) {
    val source=rememberCampusPressSource()
    val pressed by source.collectIsPressedAsState()
    val overlay=if(light) Color.Black.copy(alpha=0.10f) else Color.White.copy(alpha=0.12f)
    Box(Modifier.width(56.dp).fillMaxHeight().clip(CircleShape)
        .background(if(pressed) overlay else Color.Transparent)
        .clickable(enabled=enabled,role=Role.Button,interactionSource=source,indication=null,onClick=onClick),
        contentAlignment=Alignment.Center) { content() }
}
