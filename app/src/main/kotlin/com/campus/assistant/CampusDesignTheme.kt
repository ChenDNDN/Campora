package com.campus.assistant

import android.app.Activity
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import io.github.neoruaa.glasmio.core.GlassAppearance
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.icons.GlasmioIconProvider
import io.github.neoruaa.glasmio.icons.GlasmioIconResolver
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.glass.*
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.preference.GlasmioListPreference
import io.github.neoruaa.glasmio.preference.GlasmioSwitchPreference
import io.github.neoruaa.glasmio.scaffold.GlasmioListPage
import io.github.neoruaa.glasmio.ui.*

internal enum class CampusDesignTheme(val id:String,val label:String) {
    CLASSIC("classic","经典"), LIQUID_GLASS("liquid_glass","Liquid Glass");
    companion object {
        fun fromId(id:String?)=when(id) {
            "glass","liquid_glass" -> LIQUID_GLASS
            else -> CLASSIC
        }
    }
}
internal val LocalCampusDesign=staticCompositionLocalOf { CampusDesignTheme.CLASSIC }
internal val LocalCampusDark=staticCompositionLocalOf { false }

/** A new task, not a force-kill. The new ViewModel reads the already committed DataStore. */
internal fun restartCampusActivity(activity:Activity) {
    activity.startActivity(Intent(activity,MainActivity::class.java).apply {
        flags=Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
    })
}

@Composable internal fun CampusGlasmioTheme(dark:Boolean,content:@Composable ()->Unit) {
    GlasmioTheme(isDark=dark,appearance=GlassAppearance(glassDiffusion=0f)) {
        // Stable, non-recursive source for ordinary controls embedded in page bodies.
        GlasmioBackdropHost(sampledColor=GlasmioTheme.colors.groupedBackground,
            modifier=Modifier.fillMaxSize()) {
            GlasmioTextSelectionHost { content() }
        }
    }
}

/** Real page recording for floating controls. Ordinary body controls sample the
 * outer uniform source, not the recording that contains themselves. */
@Composable internal fun CampusPageLayers(modifier:Modifier,sampled:@Composable BoxScope.()->Unit,
                                            overlay:@Composable BoxScope.()->Unit) {
    if(LocalCampusDesign.current==CampusDesignTheme.CLASSIC) {
        Box(modifier) { sampled();overlay() }
    } else {
        val base=LocalGlassBackdrop.current
        val blur=LocalBlurBackdrop.current
        GlasmioBackdropHost(modifier=modifier,sampledContent={
            CompositionLocalProvider(LocalGlassBackdrop provides base,LocalBlurBackdrop provides blur) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { sampled() }
            }
        },overlayContent={overlay()})
    }
}

@Composable internal fun CampusGlasmioBottomBar(route:String,onBounds:(Rect)->Unit,onSelect:(String)->Unit) {
    val items=remember { listOf(
        GlasmioTabItem("home","首页",SfSymbol.House),
        GlasmioTabItem("schedule","课程表",SfSymbol.SquareStack),
        GlasmioTabItem("services","更多",SfSymbol.Ellipsis)
    ) }
    val expanded=remember { mutableFloatStateOf(0f) }
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal=20.dp,vertical=8.dp),
        contentAlignment=Alignment.Center) {
        // The library owns the optical lens and gestures; only its symbol resolver
        // is replaced by our original vector silhouettes. No navigation vibration.
        val resolver=remember(route) { GlasmioIconResolver { name ->
            when(name) {
                "house","house.fill" -> ClassicTabVectors.get("home",route=="home")
                "square.stack","square.stack.fill" -> ClassicTabVectors.get("schedule",route=="schedule")
                "ellipsis" -> ClassicTabVectors.get("services",route=="services")
                else -> null
            }
        } }
        val colors=LocalGlassColors.current
        CompositionLocalProvider(LocalCampusHaptics provides false,LocalGlassColors provides colors.copy(accent=colors.content)) {
            GlasmioIconProvider(resolver=resolver) {
                GlasmioNavigationBar(items=items,selectedKey=route,onSelected=onSelect,onReselect=onSelect,
                    onExpand={},compactProgress=expanded,compactSize=44.dp,
                    modifier=Modifier.onGloballyPositioned { onBounds(it.boundsInRoot()) })
            }
        }
    }
}

private data class GlassMenuEntry(val route:String,val label:String,val icon:ImageVector)

@Composable internal fun CampusGlasmioHeader(route:String,onMenu:()->Unit,onGo:(String)->Unit) {
    val tap=rememberCampusGlassHaptic()
    val latestGo by rememberUpdatedState(onGo)
    GlasmioTopBar(title=BusinessNavigation.titles[route].orEmpty(),
        modifier=Modifier.fillMaxWidth().statusBarsPadding(),
        navigation={GlasmioIconButton(onClick={tap();onMenu()}){SfIcon("line.3.horizontal","打开导航")}},
        actions={
            var show by remember { mutableStateOf(false) }
            var pending by remember { mutableStateOf<String?>(null) }
            val entries=remember { listOf(
                GlassMenuEntry("scanner","扫一扫",scanGlyph),
                GlassMenuEntry("learning","教务学习",Icons.Default.List),
                GlassMenuEntry("campus_life","校园生活",Icons.Default.Home),
                GlassMenuEntry("personal","个人中心",Icons.Default.Person),
                GlassMenuEntry("settings","设置",Icons.Outlined.Settings)) }
            GlasmioMenu(expanded=show,onExpandedChange={show=it},itemCount=entries.size,
                menuWidth=204.dp, onClosed={pending?.let { id -> pending=null;latestGo(id) }},
                anchor={click -> GlasmioIconButton(onClick={tap();click()}){SfIcon("ellipsis","更多操作")}}) { _,close ->
                entries.forEach { item ->
                    GlasmioMenuItem(title=item.label,onClick={tap();pending=item.route;close()},
                        icon={Icon(item.icon,null,modifier=Modifier.size(21.dp))},rowHeight=48.dp)
                }
            }
        })
}

@Composable internal fun CampusGlasmioPage(state:LazyListState,padding:PaddingValues,content:LazyListScope.()->Unit) {
    GlasmioListPage(state=state,contentPadding=padding,content=content)
}
@Composable internal fun CampusGlasmioCard(content:@Composable ColumnScope.()->Unit) {
    GlasmioCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(7.dp),content=content)
    }
}
@Composable internal fun CampusGlasmioRow(title:String,subtitle:String,action:(()->Unit)?) {
    val tap=rememberCampusGlassHaptic()
    GlasmioListRow(title=title,subtitle=subtitle.ifBlank { null },onClick=action?.let { run -> { tap();run() } },showTopSeparator=false)
}
@Composable internal fun CampusGlasmioAction(label:String,onClick:()->Unit) {
    val tap=rememberCampusGlassHaptic()
    GlasmioButton(onClick={tap();onClick()},modifier=Modifier.fillMaxWidth()){Text(label)}
}
@Composable internal fun CampusGlasmioHaptics(checked:Boolean,onChange:(Boolean)->Unit) {
    val tap=rememberCampusGlassHaptic()
    GlasmioGroupedList {
        GlasmioSwitchPreference(title={Text("触觉反馈")},checked=checked,onCheckedChange={tap();onChange(it)},
            showTopSeparator=false)
    }
}
@Composable internal fun CampusGlasmioChoice(label:String,selected:String,options:List<Pair<String,String>>,onSelect:(String)->Unit) {
    val tap=rememberCampusGlassHaptic()
    GlasmioGroupedList {
        GlasmioListPreference(modifier=Modifier.campusGlassTapFeedback(),title={Text(label)},selectedValue=selected,values=options.map{it.first},
            valueText={id -> options.firstOrNull{it.first==id}?.second.orEmpty()},
            onValueSelected={tap();onSelect(it)},showTopSeparator=false)
    }
}
@Composable internal fun CampusGlasmioConfirm(title:String,message:String,confirmLabel:String,destructive:Boolean,
                                            onDismiss:()->Unit,onConfirm:()->Unit) {
    val tap=rememberCampusGlassHaptic()
    GlasmioAlertDialog(onDismissRequest=onDismiss,title=title,message=message,
        buttons=listOf(GlasmioAlertButtonSpec("取消",{tap();onDismiss()},GlasmioAlertButtonRole.Cancel),
            GlasmioAlertButtonSpec(confirmLabel,{tap();onConfirm()},
                if(destructive) GlasmioAlertButtonRole.Destructive else GlasmioAlertButtonRole.Default)))
}
/** Keep all chrome on one stable, fully opaque recording; do not record the IME
 * or animate the opacity of a sampled RenderNode when its dimensions change. */
@Composable internal fun CampusGlasmioSearch(query:String,onQuery:(String)->Unit,active:Boolean,
                                           expansion:Float,onActive:(Boolean)->Unit,onClose:()->Unit) {
    val tap=rememberCampusGlassHaptic()
    val focusRequester=remember { FocusRequester() }
    val ink=MaterialTheme.colorScheme.onSurface
    val muted=MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        GlassSurface(modifier=Modifier.weight(1f).height(48.dp),shape=CircleShape,
            material=NavigationGlassMaterial.Clear) {
            Row(Modifier.fillMaxSize().padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically) {
                Icon(Icons.Default.Search,"搜索设置",modifier=Modifier.size(22.dp).clickable(interactionSource=null,indication=null) { focusRequester.requestFocus() },tint=ink)
                Spacer(Modifier.width(10.dp))
                BasicTextField(value=query,onValueChange=onQuery,singleLine=true,
                    modifier=Modifier.weight(1f).focusRequester(focusRequester).onFocusChanged {
                        if(it.isFocused && !active) { tap();onActive(true) }
                    },textStyle=MaterialTheme.typography.bodyLarge.copy(color=ink),
                    cursorBrush=SolidColor(ink),keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),
                    keyboardActions=KeyboardActions(onSearch={onClose()}),
                    decorationBox={inner -> Box { if(query.isEmpty()) Text("搜索设置",color=muted);inner() } })
                if(query.isNotEmpty()) Icon(Icons.Default.Close,"清空搜索文字",
                    modifier=Modifier.size(28.dp).campusClickable { onQuery("") }.padding(4.dp),tint=muted)
            }
        }
        val e=expansion.coerceIn(0f,1f)
        if(e>.01f) Box(Modifier.width(56.dp*e).height(48.dp).clipToBounds(),
            contentAlignment=Alignment.CenterEnd) {
            GlassSurface(modifier=Modifier.requiredSize(44.dp).graphicsLayer {
                scaleX=.86f+.14f*e;scaleY=scaleX
            },shape=CircleShape,material=NavigationGlassMaterial.Clear,enabled=active && e>.8f,
                onClick={tap();onClose()}) { Icon(Icons.Default.Close,"收起键盘",tint=ink) }
        }
    }
}
@Composable internal fun CampusClearIconButton(onClick:()->Unit,modifier:Modifier=Modifier,
                                              size:Dp=44.dp,enabled:Boolean=true,content:@Composable BoxScope.()->Unit) {
    val tap=rememberCampusGlassHaptic()
    GlassSurface(modifier=modifier.size(size),shape=CircleShape,material=NavigationGlassMaterial.Clear,
        enabled=enabled,onClick={tap();onClick()},content=content)
}
@Composable internal fun CampusGlasmioSettingsHeader(section:String,onBack:()->Unit,onAuthHelp:()->Unit,
                                                    open:(String)->Unit,openSection:(String)->Unit) {
    // Avoid the toolbar action group's merged material recording in moving
    // settings pages. Each standalone Clear button uses the stable host source.
    val tap=rememberCampusGlassHaptic()
    val latestOpen by rememberUpdatedState(open)
    val latestSection by rememberUpdatedState(openSection)
    val ink=MaterialTheme.colorScheme.onSurface
    Box(Modifier.fillMaxWidth().height(64.dp).padding(horizontal=16.dp),
        contentAlignment=Alignment.Center) {
        Text(section.ifBlank{"设置"},modifier=Modifier.padding(horizontal=58.dp),
            style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
        CampusClearIconButton(onBack,Modifier.align(Alignment.CenterStart)) { Icon(Icons.Default.ArrowBack,"返回",tint=ink) }
        if(section=="学校统一身份认证") CampusClearIconButton(onAuthHelp,Modifier.align(Alignment.CenterEnd)) {
            Icon(Icons.Default.Info,"认证错误码说明",tint=ink)
        }
        if(section.isEmpty()) Box(Modifier.align(Alignment.CenterEnd)) {
            var show by remember { mutableStateOf(false) }
            var next by remember { mutableStateOf<Int?>(null) }
            val labels=listOf("报告应用问题","帮助中心","隐私说明","开源许可","Campus Assistant")
            val icons=listOf(SettingsGlyphs.report,SettingsGlyphs.help,SettingsGlyphs.shield,SettingsGlyphs.code)
            GlasmioMenu(expanded=show,onExpandedChange={show=it},itemCount=5,menuWidth=218.dp,
                forceBelowAnchor=true,onClosed={
                    val item=next;next=null
                    when(item) {
                        0 -> latestOpen("https://github.com/ChenDNDN/campus-assistant/issues")
                        1 -> latestOpen("https://github.com/ChenDNDN/campus-assistant/blob/main/README.md")
                        2 -> latestSection("隐私说明")
                        3 -> latestSection("开源许可")
                        4 -> latestSection("关于")
                        else -> Unit
                    }
                },anchor={click->CampusClearIconButton(click){Icon(Icons.Default.Info,"应用菜单",tint=ink)}}) { _,close ->
                labels.forEachIndexed { i,label ->
                    GlasmioMenuItem(title=label,onClick={tap();next=i;close()},
                        rowHeight=48.dp,subtitle=if(i==4) BuildConfig.VERSION_NAME else null,
                        icon={
                            if(i==4) Icon(painterResource(R.mipmap.ic_launcher_monochrome),null,modifier=Modifier.size(23.dp))
                            else Icon(icons[i],null,modifier=Modifier.size(21.dp))
                        })
                }
            }
        }
    }
}
