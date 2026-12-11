package com.campus.assistant

import android.os.Build
import android.graphics.RuntimeShader
import android.graphics.BlendMode
import android.graphics.RenderEffect as NativeEffect
import android.graphics.Shader
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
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

internal fun Modifier.spatialBlur(progress:Float,top:Boolean=false,bottomHeight:Dp=112.dp,bottomSolid:Dp=39.dp,bottomEnabled:Boolean=true):Modifier {
    if(progress<0.001f || Build.VERSION.SDK_INT<31 || (top && Build.VERSION.SDK_INT<33)) return this
    return graphicsLayer {
        if(size.width>1f && size.height>1f) {
            val r=(if(top) 15.dp else 34.dp).toPx()*progress
            val effect=if(Build.VERSION.SDK_INT>=33) runCatching {
                spatialEffect(size.width,size.height,progress,1.dp.toPx(),top,112.dp.toPx(),bottomHeight.toPx(),bottomSolid.toPx(),bottomEnabled)
            }.getOrElse {
                // Do not blur the entire page if the regional shader is unavailable.
                if(top) null else NativeEffect.createBlurEffect(r,r,Shader.TileMode.CLAMP)
            } else NativeEffect.createBlurEffect(r,r,Shader.TileMode.CLAMP)
            renderEffect=effect?.asComposeRenderEffect()
        }
    }
}

/**
 * Cache a ladder of nearby blur strengths and blend only adjacent stages.
 * Mixing the untouched page with a fully blurred page leaves readable ghosts
 * throughout a slow gesture. Nearby kernels preserve continuous defocus.
 */
@Composable internal fun Modifier.drawerBackdropBlur(progress:()->Float):Modifier {
    if(Build.VERSION.SDK_INT<31) return this
    val source=rememberGraphicsLayer()
    val lower=rememberGraphicsLayer()
    val upper=rememberGraphicsLayer()
    return drawWithCache {
        val effects=DrawerMotion.blurStops.map { strength ->
            if(strength==0f || size.width<=1f || size.height<=1f) null else {
                val radius=34.dp.toPx()*strength
                val native=if(Build.VERSION.SDK_INT>=33) runCatching {
                    spatialEffect(size.width,size.height,strength,1.dp.toPx(),false,112.dp.toPx(),
                        112.dp.toPx(),39.dp.toPx(),true)
                }.getOrElse { NativeEffect.createBlurEffect(radius,radius,Shader.TileMode.CLAMP) }
                else NativeEffect.createBlurEffect(radius,radius,Shader.TileMode.CLAMP)
                native.asComposeRenderEffect()
            }
        }
        var lastLower=-1
        var lastUpper=-1
        onDrawWithContent {
            val strength=DrawerMotion.backdrop(progress())
            if(strength<=0f) drawContent()
            else {
                val blend=DrawerMotion.blurBlend(strength)
                source.record { this@onDrawWithContent.drawContent() }
                if(lastLower!=blend.lower) {
                    lower.renderEffect=effects[blend.lower]
                    lastLower=blend.lower
                }
                if(lastUpper!=blend.upper) {
                    upper.renderEffect=effects[blend.upper]
                    lastUpper=blend.upper
                }
                if(blend.lower==0) drawLayer(source)
                else {
                    lower.record { drawLayer(source) }
                    drawLayer(lower)
                }
                if(blend.fraction>0f && blend.upper!=blend.lower) {
                    upper.record { drawLayer(source) }
                    upper.alpha=blend.fraction
                    drawLayer(upper)
                }
            }
        }
    }
}

/** Incoming menu itself resolves from blurred to sharp. Cache the small
 * foreground kernels so pointer updates never allocate a native blur graph. */
@Composable private fun Modifier.drawerForegroundBlur(strength:Float,maxRadius:Dp):Modifier {
    if(Build.VERSION.SDK_INT<31) return this
    val density=androidx.compose.ui.platform.LocalDensity.current
    val kernels=remember(density,maxRadius) {
        with(density) {
            (0..24).map { step ->
                if(step==0) null else {
                    val radius=maxRadius.toPx()*step/24f
                    NativeEffect.createBlurEffect(radius,radius,Shader.TileMode.DECAL).asComposeRenderEffect()
                }
            }
        }
    }
    return graphicsLayer {
        renderEffect=kernels[(strength.coerceIn(0f,1f)*24f+0.5f).toInt().coerceIn(0,24)]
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
            Box(Modifier.size(CampusHeaderButtonSize).campusShadow(CampusElevation.Floating,CampusHeaderCorner).clip(CircleShape).background(pill)
                .campusClickable(enabled=!morphing,role=Role.Button){menuState.targetState=true},
                contentAlignment=Alignment.Center) { Icon(Icons.Default.MoreVert,"更多操作") }
            CampusOverflowMenu(menuState,menuWidth=campusOverflowWidth(listOf("扫一扫","教务学习","校园生活","个人中心","设置"))) {
                FloatingMenuRow("扫一扫",scanGlyph,MaterialTheme.colorScheme.onSurface,first=true) {
                    menuState.targetState=false;onGo("scanner")
                }
                listOf(
                    Triple("learning","教务学习",Icons.Default.List),
                    Triple("campus_life","校园生活",Icons.Default.Home),
                    Triple("personal","个人中心",Icons.Default.Person),
                    Triple("settings","设置",Icons.Outlined.Settings)
                ).forEach { (route,label,icon) ->
                    FloatingMenuRow(label,icon,MaterialTheme.colorScheme.onSurface,last=route=="settings") {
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

/** Home overlays the trigger; settings opens below it. Shadow margins do not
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
            val panel=if(dark) CampusPalette.darkControl else Color.White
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

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun CampusGlassMenu(progress:Float,onGo:(String)->Unit,onClose:()->Unit) {
    val ink=MaterialTheme.colorScheme.onSurface
    val bg=MaterialTheme.colorScheme.background
    val glass=LocalCampusDesign.current==CampusDesignTheme.LIQUID_GLASS
    val light=if(glass) !LocalCampusDark.current else bg==Color.White
    val capsule=if(light) Color.White.copy(alpha=0.96f) else Color(0xFF303030).copy(alpha=0.96f)
    val capsuleBorder=if(light) Color(0xFFE9E9E9) else Color(0xFF494949)
    val safeTop=WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val safeBottom=WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
    val primary=BusinessNavigation.tabs.map { it.route to it.title }
    val groups=BusinessNavigation.drawerGroups
    val interactive=progress>=0.995f
    val motion=DrawerMotion.foreground(progress)
    val textOpacity=motion.opacity
    val fullyOpen=progress>=1f
    val drawerAlpha by animateFloatAsState(
        targetValue=if(fullyOpen) 1f else 0f,
        animationSpec=tween(if(fullyOpen) 180 else 120,easing=FastOutSlowInEasing),
        label="drawer footer at fully open")
    val listState=rememberCampusListState("drawer")
    val buttonAlpha=drawerAlpha
    val footerEnabled=fullyOpen && drawerAlpha>=.99f
    val closeLatest by rememberUpdatedState(onClose)
    // Parent detects blank taps only; child clickable/scroll gestures consume their own events.
    Box(Modifier.fillMaxSize().background(bg.copy(alpha=DrawerMotion.backdrop(progress)*0.06f))
        .pointerInput(Unit) { detectTapGestures(onTap={closeLatest()}) }) {
        LazyColumn(Modifier.fillMaxSize().graphicsLayer {
                translationX=-motion.slide*size.width*0.22f
                alpha=textOpacity
            }.drawerForegroundBlur(motion.blur,9.dp).padding(horizontal=18.dp),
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
            .background(Brush.verticalGradient(0f to Color.Transparent,1f to bg.copy(alpha=0.28f*drawerAlpha))))
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .graphicsLayer { alpha=buttonAlpha }
            .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility).padding(start=18.dp,end=18.dp,top=14.dp,bottom=14.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
            if(glass) {
                val tap=rememberCampusGlassHaptic()
                io.github.neoruaa.glasmio.glass.GlassSurface(modifier=Modifier.height(52.dp).campusGlassOutline(),shape=CircleShape,
                    material=io.github.neoruaa.glasmio.glass.NavigationGlassMaterial.Clear,enabled=footerEnabled,
                    onClick={tap();onClose()}) {
                    Row(Modifier.padding(horizontal=22.dp),verticalAlignment=Alignment.CenterVertically) {
                        Icon(Icons.Default.ArrowBack,"返回当前页面",tint=ink)
                        Spacer(Modifier.width(10.dp));Text("返回",color=ink,fontSize=16.sp,fontWeight=FontWeight.Medium)
                    }
                }
                CampusClearIconButton(onClick={onGo("settings")},size=52.dp,enabled=footerEnabled) {
                    Icon(Icons.Outlined.Settings,"设置",tint=ink,modifier=Modifier.size(27.dp))
                }
            } else {
            val returnSource=rememberCampusPressSource()
            val returnPressed by returnSource.collectIsPressedAsState()
            val primaryColor=MaterialTheme.colorScheme.primary
            Row(Modifier.height(52.dp).clip(RoundedCornerShape(50))
                .background(primaryColor)
                .background(if(returnPressed) Color.Black.copy(alpha=0.13f) else Color.Transparent)
                .clickable(enabled=footerEnabled,role=Role.Button,interactionSource=returnSource,indication=null,onClick=onClose)
                .padding(horizontal=22.dp),verticalAlignment=Alignment.CenterVertically) {
                val foreground=MaterialTheme.colorScheme.onPrimary
                Icon(Icons.Default.ArrowBack,"返回当前页面",tint=foreground)
                Spacer(Modifier.width(10.dp))
                Text("返回",fontSize=16.sp,fontWeight=FontWeight.Medium,color=foreground)
            }
            Row(Modifier.height(52.dp).clip(RoundedCornerShape(50)).background(capsule)
                .border(1.dp,capsuleBorder,RoundedCornerShape(50)),
                verticalAlignment=Alignment.CenterVertically) {
                DrawerFooterButton(footerEnabled,light,{onGo("settings")}) {
                    Icon(Icons.Outlined.Settings,"设置",tint=ink,modifier=Modifier.size(27.dp))
                }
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
