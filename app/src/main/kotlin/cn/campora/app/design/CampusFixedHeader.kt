package cn.campora.app.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import cn.campora.app.motion.*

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

internal class SettingsHeaderBinding(val section:String,val menu:CampusOverflowSelection,val canPreviewBack:Boolean,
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

@Composable private fun FixedHeaderDisc(fill:Color,borderColor:Color,elevated:Boolean,enabled:Boolean,label:String,onClick:()->Unit,
    modifier:Modifier=Modifier,content:@Composable ()->Unit) {
    val source=rememberCampusPressSource()
    val pressed by source.collectIsPressedAsState()
    val overlay=if(fill.luminance()<.45f) Color.White else Color.Black
    val input=if(enabled) Modifier.clickable(interactionSource=source,indication=null,role=Role.Button,onClick=onClick)
        .semantics { contentDescription=label } else Modifier
    Box(modifier.size(CampusHeaderButtonSize)
        .then(if(elevated) Modifier.campusShadow(CampusElevation.Content,CampusHeaderButtonSize/2,strength=.85f) else Modifier)
        .clip(CircleShape).background(fill)
        .then(if(borderColor.alpha>0f) Modifier.border(.5.dp,borderColor,CircleShape) else Modifier)
        .background(overlay.copy(alpha=if(enabled && pressed) .12f else 0f)).then(input),
        contentAlignment=Alignment.Center) { content() }
}

/** Standalone top-left back disc matching CampusFixedHeader's exact 48dp geometry and 26dp vector Back glyph. */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun CampusHeaderBackDisc(dark:Boolean,ink:Color,onClick:()->Unit) {
    val fill=if(dark) CampusPalette.darkCard else CampusPalette.lightCard
    val border=CampusPalette.cardBorder(dark)
    Box(
        Modifier.fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
            .height(68.dp)
            .padding(horizontal=16.dp,vertical=10.dp)
    ) {
        FixedHeaderDisc(
            fill=fill,
            borderColor=border,
            elevated=!dark,
            enabled=true,
            label="返回",
            onClick=onClick,
            modifier=Modifier.align(Alignment.TopStart)
        ) {
            HeaderMorphIcon(
                base=HeaderGlyph.Back,
                alternate=HeaderGlyph.Back,
                target=HeaderGlyph.Back,
                alternateProgress={ 0f },
                targetProgress={ 0f },
                ink=ink
            )
        }
    }
}

/** One shared screen-space layer; no NavHost/AnimatedContent/page alpha ancestor.
 * Drawer translation is deliberately retained for the separate push gesture. */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun CampusFixedHeader(scene:CampusHeaderScene,motion:CampusMotionController,settings:SettingsHeaderBinding?,
    cameraVisible:Boolean,drawerProgress:()->Float,drawerVisible:Boolean,authOverlayProgress:()->Float={ 0f },onLeft:()->Unit,onGo:(String)->Unit) {
    val scheme=MaterialTheme.colorScheme
    val dark=LocalCampusDark.current
    fun fillFor(s:CampusHeaderScene)=when {
        s==CampusHeaderScene.Scanner && cameraVisible -> Color(0xFF303030)
        dark -> CampusPalette.darkCard
        else -> CampusPalette.lightCard
    }
    fun borderFor(s:CampusHeaderScene)=when {
        s==CampusHeaderScene.Scanner && cameraVisible -> Color.Transparent
        else -> CampusPalette.cardBorder(dark)
    }
    fun inkFor(s:CampusHeaderScene)=if(s==CampusHeaderScene.Scanner && cameraVisible) Color.White else scheme.onSurface
    val source=motion.from.header
    val destination=motion.to.header
    val authFrac=authOverlayProgress().coerceIn(0f,1f)
    val fill=androidx.compose.ui.graphics.lerp(
        androidx.compose.ui.graphics.lerp(fillFor(source),fillFor(destination),motion.fraction),
        if(dark) CampusPalette.darkCard else CampusPalette.lightCard,
        authFrac
    )
    val discBorder=androidx.compose.ui.graphics.lerp(
        androidx.compose.ui.graphics.lerp(borderFor(source),borderFor(destination),motion.fraction),
        CampusPalette.cardBorder(dark),
        authFrac
    )
    val discElevated=!dark && (!(scene==CampusHeaderScene.Scanner && cameraVisible) || authFrac>0.5f)
    val ink=androidx.compose.ui.graphics.lerp(
        androidx.compose.ui.graphics.lerp(inkFor(source),inkFor(destination),motion.fraction),
        scheme.onSurface,
        authFrac
    )
    val right=scene.right
    val showRight=source.right!=null || destination.right!=null
    fun rightOpacity()=motion.value { if(it.header.right!=null) 1f else 0f } * (1f-authFrac)
    fun infoProgress():Float {
        // An appearing/disappearing slot fades its own glyph without morphing to an unrelated one.
        val a=source.right ?: destination.right
        val b=destination.right ?: source.right
        return CampusHeaderGeometry.blend(if(a==HeaderRight.Info || a==HeaderRight.AuthInfo) 1f else 0f,
            if(b==HeaderRight.Info || b==HeaderRight.AuthInfo) 1f else 0f,motion.fraction)
    }
    // Popup lifetime is bound to a settled screen visit. Close before dispatch,
    // then discard the complete visit state when navigating away.
    val menuEligible=scene==CampusHeaderScene.Root && !drawerVisible && !motion.busy
    val quickMenu=remember(menuEligible) { CampusOverflowSelection() }
    val quickReveal=campusOverflowReveal(quickMenu.state)
    if(menuEligible) CampusOverflowSelectionEffect(quickMenu)
    val settingsMenu=settings?.menu
    val settingsEligible=right==HeaderRight.Info && settingsMenu!=null && !motion.busy
    if(settingsEligible && settingsMenu!=null) CampusOverflowSelectionEffect(settingsMenu)
    val menuClosing=quickMenu.awaitingAction || settingsMenu?.awaitingAction==true
    fun navigateFromMenu(destination:String) {
        quickMenu.select { onGo(destination) }
    }
    Box(Modifier.fillMaxWidth().graphicsLayer {
        translationX=if(drawerVisible) size.width*PushDrawerMotion.fraction*drawerProgress() else 0f
    }.windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility).height(68.dp)
        .padding(horizontal=16.dp,vertical=10.dp)) {
        FixedHeaderDisc(fill,discBorder,discElevated,!drawerVisible && !motion.gesturing && !menuClosing,if(scene.back || authFrac>0.5f) "返回" else "打开导航",onLeft,
            Modifier.align(Alignment.TopStart)) {
            HeaderMorphIcon(HeaderGlyph.Menu,HeaderGlyph.Close,HeaderGlyph.Back,drawerProgress,{ maxOf(motion.value { if(it.header.back) 1f else 0f },authOverlayProgress().coerceIn(0f,1f)) },ink)
        }
        if(showRight) Box(Modifier.align(Alignment.TopEnd)) {
            val label=when(right) {
                HeaderRight.Plus -> if(quickMenu.state.targetState) "收起快捷操作" else "展开快捷操作"
                HeaderRight.Info -> "应用菜单"
                HeaderRight.AuthInfo -> "认证错误码说明"
                null -> ""
            }
            FixedHeaderDisc(fill,discBorder,discElevated,right!=null && authFrac<0.05f && !motion.busy && rightOpacity()>.90f && !drawerVisible && !menuClosing &&
                (right==HeaderRight.Plus || settings!=null),label,{
                    when(right) {
                        HeaderRight.Plus -> quickMenu.state.targetState=!quickMenu.state.targetState
                        HeaderRight.Info -> settings?.showInfo?.invoke()
                        HeaderRight.AuthInfo -> settings?.openSection?.invoke("认证错误码说明")
                        null -> Unit
                    }
                },Modifier.graphicsLayer { alpha=rightOpacity() }) {
                HeaderMorphIcon(HeaderGlyph.Plus,HeaderGlyph.Minus,HeaderGlyph.Info,{quickReveal.value},{infoProgress()},ink)
            }
            if(right==HeaderRight.Plus && menuEligible) {
                CampusOverflowMenu(quickMenu.state,belowTrigger=true,menuWidth=campusOverflowWidth(listOf("扫一扫","下载内容","设置")),revealState=quickReveal) {
                    FloatingMenuRow("扫一扫",scanGlyph,ink,first=true) {
                        navigateFromMenu("scanner")
                    }
                    FloatingMenuRow("下载内容",SettingsGlyphs.download,ink) {
                        navigateFromMenu("downloads")
                    }
                    FloatingMenuRow("设置",Icons.Outlined.Settings,ink,last=true) {
                        navigateFromMenu("settings")
                    }
                }
            } else if(settingsEligible && settings!=null) {
                CampusOverflowMenu(settings.menu.state,belowTrigger=true,menuWidth=campusOverflowWidth(listOf("报告应用问题","帮助中心","使用条款","隐私政策","开源许可"))) {
                    FloatingMenuRow("报告应用问题",SettingsGlyphs.report,ink,first=true) {
                        settings.menu.select { settings.open("https://github.com/ChenDNDN/Campora-Android/issues") }
                    }
                    FloatingMenuRow("帮助中心",SettingsGlyphs.help,ink) {
                        settings.menu.select { settings.open("https://github.com/ChenDNDN/Campora-Android/blob/main/README.md") }
                    }
                    FloatingMenuRow("使用条款",SettingsGlyphs.terms,ink) { settings.menu.select { settings.openSection("使用条款") } }
                    FloatingMenuRow("隐私政策",SettingsGlyphs.shield,ink) { settings.menu.select { settings.openSection("隐私政策") } }
                    FloatingMenuRow("开源许可",SettingsGlyphs.code,ink,last=true) { settings.menu.select { settings.openSection("开源许可") } }
                }
            }
        }
    }
}
