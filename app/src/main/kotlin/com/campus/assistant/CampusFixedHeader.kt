package com.campus.assistant

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

internal enum class HeaderRight { Plus, Info, AuthInfo }
internal enum class CampusHeaderScene(val back:Boolean,val right:HeaderRight?) {
    Root(false,HeaderRight.Plus),
    Detail(true,null),
    SettingsRoot(true,HeaderRight.Info),
    SettingsAuth(true,HeaderRight.AuthInfo),
    SettingsDetail(true,null),
    Scanner(true,null);

    companion object {
        fun resolve(mainRoot:Boolean,settings:Boolean,section:String,scanner:Boolean)=when {
            scanner -> Scanner
            settings && section.isEmpty() -> SettingsRoot
            settings && section=="统一身份认证" -> SettingsAuth
            settings -> SettingsDetail
            mainRoot -> Root
            else -> Detail
        }
    }
}

internal class SettingsHeaderBinding(val section:String,val menu:MutableTransitionState<Boolean>,
    val back:()->Unit,val showInfo:()->Unit,val openSection:(String)->Unit,val open:(String)->Unit)

internal enum class HeaderGlyph { Menu, Close, Back, Plus, Minus, Info }

/** Matching topology for all header glyphs: three contours, four cubics each.
 * Empty strokes are collapsed, not cross-faded. Same native interpolation
 * primitive as Campus Morph; no icon bitmap or external animation runtime. */
internal object CampusHeaderGeometry {
    private fun line(x:Float,y:Float,u:Float,v:Float):FloatArray {
        val p=FloatArray(26)
        p[0]=x;p[1]=y
        for(i in 1..12) {
            p[2*i]=x+(u-x)*i/12f
            p[2*i+1]=y+(v-y)*i/12f
        }
        return p
    }
    private fun point(x:Float,y:Float)=line(x,y,x,y)
    private fun ring():FloatArray=floatArrayOf(
        4f,12f,4f,7.582f,7.582f,4f,12f,4f,
        16.418f,4f,20f,7.582f,20f,12f,
        20f,16.418f,16.418f,20f,12f,20f,
        7.582f,20f,4f,16.418f,4f,12f)
    private val shapes=mapOf(
        HeaderGlyph.Menu to listOf(line(4f,8f,20f,8f),line(4f,15.3f,14f,15.3f),point(4f,8f)),
        HeaderGlyph.Close to listOf(line(5.5f,5.5f,18.5f,18.5f),line(5.5f,18.5f,18.5f,5.5f),point(5.5f,5.5f)),
        HeaderGlyph.Back to listOf(line(5f,12f,20f,12f),line(5f,12f,12f,5f),line(5f,12f,12f,19f)),
        HeaderGlyph.Plus to listOf(line(5f,12f,19f,12f),line(12f,5f,12f,19f),point(12f,7.5f)),
        HeaderGlyph.Minus to listOf(line(5f,12f,19f,12f),point(12f,12f),point(12f,7.5f)),
        HeaderGlyph.Info to listOf(ring(),line(12f,11f,12f,16f),line(12f,7.8f,12f,8.1f))
    )
    fun morph(from:HeaderGlyph,to:HeaderGlyph):List<CampusMorphStroke> =
        shapes.getValue(from).zip(shapes.getValue(to)).map { (a,b) -> CampusMorphStroke(a,b) }
    fun blend(a:Float,b:Float,progress:Float):Float = a+(b-a)*progress.coerceIn(0f,1f)
}

@Composable private fun HeaderMorphIcon(base:HeaderGlyph,alternate:HeaderGlyph,target:HeaderGlyph,
    alternateProgress:()->Float,targetProgress:()->Float,ink:Color) {
    val first=remember(base,alternate) { CampusHeaderGeometry.morph(base,alternate) }
    val second=remember(base,target) { CampusHeaderGeometry.morph(base,target) }
    val path=remember { Path() }
    Canvas(Modifier.size(26.dp)) {
        val ap=alternateProgress()
        val tp=targetProgress()
        val sx=size.width/24f
        val sy=size.height/24f
        val stroke=Stroke(width=2.dp.toPx(),cap=StrokeCap.Round,join=StrokeJoin.Round)
        first.forEachIndexed { index,a ->
            val b=second[index]
            fun coord(i:Int)=CampusHeaderGeometry.blend(a.coordinate(i,ap),b.coordinate(i,1f),tp)
            val x=coord(0);val y=coord(1)
            if((2 until a.coordinateCount step 2).any { i -> coord(i)!=x || coord(i+1)!=y }) {
                path.reset()
                path.moveTo(x*sx,y*sy)
                for(i in 2 until a.coordinateCount step 6) {
                    path.cubicTo(coord(i)*sx,coord(i+1)*sy,coord(i+2)*sx,
                        coord(i+3)*sy,coord(i+4)*sx,coord(i+5)*sy)
                }
                drawPath(path,ink,style=stroke)
            }
        }
    }
}

@Composable private fun FixedHeaderDisc(fill:Color,enabled:Boolean,label:String,onClick:()->Unit,
    modifier:Modifier=Modifier,content:@Composable ()->Unit) {
    val source=rememberCampusPressSource()
    val pressed by source.collectIsPressedAsState()
    val overlay=if(fill.luminance()<.45f) Color.White else Color.Black
    val input=if(enabled) Modifier.clickable(interactionSource=source,indication=null,role=Role.Button,onClick=onClick)
        .semantics { contentDescription=label } else Modifier
    Box(modifier.size(CampusHeaderButtonSize).clip(CircleShape).background(fill)
        .background(overlay.copy(alpha=if(enabled && pressed) .12f else 0f)).then(input),
        contentAlignment=Alignment.Center) { content() }
}

/** One shared screen-space layer; no NavHost/AnimatedContent/page alpha ancestor.
 * Drawer translation is deliberately retained for the separate push gesture. */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun CampusFixedHeader(scene:CampusHeaderScene,settings:SettingsHeaderBinding?,
    cameraVisible:Boolean,drawerProgress:()->Float,drawerVisible:Boolean,onLeft:()->Unit,onGo:(String)->Unit) {
    val scheme=MaterialTheme.colorScheme
    val dark=LocalCampusDark.current
    val settingsScene=scene==CampusHeaderScene.SettingsRoot || scene==CampusHeaderScene.SettingsAuth ||
        scene==CampusHeaderScene.SettingsDetail
    val fill by animateColorAsState(when {
        scene==CampusHeaderScene.Scanner && cameraVisible -> Color(0xFF303030)
        dark -> CampusPalette.darkControl
        settingsScene -> Color(0xFFF3F3F3)
        else -> scheme.surfaceVariant
    },PageMotion.colorMotion(),label="header fill")
    val ink by animateColorAsState(if(scene==CampusHeaderScene.Scanner && cameraVisible) Color.White else scheme.onSurface,
        PageMotion.colorMotion(),label="header ink")
    val motion=updateTransition(scene,label="shared header scene")
    val back=motion.animateFloat(transitionSpec={PageMotion.scalar()},label="back morph") { if(it.back) 1f else 0f }
    val right=scene.right
    val opacity=motion.animateFloat(transitionSpec={PageMotion.scalar()},label="right presence") { if(it.right!=null) 1f else 0f }
    // Scope both the popup transition and its glyph to the owning root visit.
    // Discard currentState as well as targetState on navigation; do not resume
    // an unfinished exit animation when the popup is composed again.
    var menuGeneration by remember { mutableIntStateOf(0) }
    val quickMenu=remember(scene==CampusHeaderScene.Root && !drawerVisible,menuGeneration) { MutableTransitionState(false) }
    val info=remember { Animatable(if(right==null || right==HeaderRight.Plus) 0f else 1f) }
    var previousRight by remember { mutableStateOf(right) }
    LaunchedEffect(right) {
        val previous=previousRight
        previousRight=right
        if(right!=null) {
            val target=if(right==HeaderRight.Plus) 0f else 1f
            if(previous==null) info.snapTo(target)
            else info.animateTo(target,PageMotion.scalar())
        }
    }
    val minus=key(menuGeneration,scene==CampusHeaderScene.Root && !drawerVisible) {
        animateFloatAsState(if(quickMenu.targetState) 1f else 0f,
            spring(dampingRatio=Spring.DampingRatioNoBouncy,stiffness=700f),label="header plus morph")
    }
    fun navigateFromMenu(destination:String) {
        quickMenu.targetState=false
        menuGeneration++
        onGo(destination)
    }
    Box(Modifier.fillMaxWidth().graphicsLayer {
        translationX=if(drawerVisible) size.width*PushDrawerMotion.fraction*drawerProgress() else 0f
    }.windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility).height(68.dp)
        .padding(horizontal=16.dp,vertical=10.dp)) {
        FixedHeaderDisc(fill,!drawerVisible,if(scene.back) "返回" else "打开导航",onLeft,
            Modifier.align(Alignment.TopStart)) {
            HeaderMorphIcon(HeaderGlyph.Menu,HeaderGlyph.Close,HeaderGlyph.Back,drawerProgress,{back.value},ink)
        }
        if(right!=null || opacity.value>0f) Box(Modifier.align(Alignment.TopEnd)) {
            val label=when(right) {
                HeaderRight.Plus -> if(quickMenu.targetState) "收起快捷操作" else "展开快捷操作"
                HeaderRight.Info -> "应用菜单"
                HeaderRight.AuthInfo -> "认证错误码说明"
                null -> ""
            }
            FixedHeaderDisc(fill,right!=null && opacity.value>.90f && !drawerVisible &&
                (right==HeaderRight.Plus || settings!=null),label,{
                    when(right) {
                        HeaderRight.Plus -> quickMenu.targetState=!quickMenu.targetState
                        HeaderRight.Info -> settings?.showInfo?.invoke()
                        HeaderRight.AuthInfo -> settings?.openSection?.invoke("认证错误码说明")
                        null -> Unit
                    }
                },Modifier.graphicsLayer { alpha=opacity.value }) {
                HeaderMorphIcon(HeaderGlyph.Plus,HeaderGlyph.Minus,HeaderGlyph.Info,{minus.value},{info.value},ink)
            }
            if(right==HeaderRight.Plus) {
                key(menuGeneration) { CampusOverflowMenu(quickMenu,belowTrigger=true,menuWidth=campusOverflowWidth(listOf("扫一扫","设置"))) {
                    FloatingMenuRow("扫一扫",scanGlyph,ink,first=true) {
                        navigateFromMenu("scanner")
                    }
                    FloatingMenuRow("设置",Icons.Outlined.Settings,ink,last=true) {
                        navigateFromMenu("settings")
                    }
                } }
            } else if(right==HeaderRight.Info && settings!=null) {
                CampusOverflowMenu(settings.menu,belowTrigger=true,menuWidth=campusOverflowWidth(listOf("报告应用问题","帮助中心","使用条款","隐私政策","开源许可"))) {
                    FloatingMenuRow("报告应用问题",SettingsGlyphs.report,ink,first=true) {
                        settings.menu.targetState=false;settings.open("https://github.com/ChenDNDN/campus-assistant/issues")
                    }
                    FloatingMenuRow("帮助中心",SettingsGlyphs.help,ink) {
                        settings.menu.targetState=false;settings.open("https://github.com/ChenDNDN/campus-assistant/blob/main/README.md")
                    }
                    FloatingMenuRow("使用条款",SettingsGlyphs.terms,ink) { settings.menu.targetState=false;settings.openSection("使用条款") }
                    FloatingMenuRow("隐私政策",SettingsGlyphs.shield,ink) { settings.menu.targetState=false;settings.openSection("隐私政策") }
                    FloatingMenuRow("开源许可",SettingsGlyphs.code,ink,last=true) { settings.menu.targetState=false;settings.openSection("开源许可") }
                }
            }
        }
    }
}
