package com.campus.assistant

import android.app.Activity
import android.content.Intent
import androidx.compose.foundation.background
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
    GlasmioTheme(isDark=dark) {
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
            CompositionLocalProvider(LocalGlassBackdrop provides base,LocalBlurBackdrop provides blur) { sampled() }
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
        GlasmioNavigationBar(items=items,selectedKey=route,onSelected=onSelect,onReselect=onSelect,
            onExpand={},compactProgress=expanded,compactSize=44.dp,
            modifier=Modifier.onGloballyPositioned { onBounds(it.boundsInRoot()) })
    }
}

@Composable internal fun CampusGlasmioHeader(route:String,onMenu:()->Unit,onGo:(String)->Unit) {
    GlasmioTopBar(title=BusinessNavigation.titles[route].orEmpty(),
        modifier=Modifier.fillMaxWidth().statusBarsPadding(),
        navigation={GlasmioIconButton(onClick=onMenu){SfIcon("line.3.horizontal","打开导航")}},
        actions={
            var show by remember { mutableStateOf(false) }
            val entries=listOf("scanner" to "扫一扫","learning" to "教务学习",
                "campus_life" to "校园生活","personal" to "个人中心","settings" to "设置")
            GlasmioMenu(expanded=show,onExpandedChange={show=it},itemCount=entries.size,
                anchor={click -> GlasmioIconButton(onClick=click){SfIcon("ellipsis","更多操作")}}) { _,close ->
                entries.forEach { (id,label) -> GlasmioMenuItem(title=label,onClick={close();onGo(id)}) }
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
    GlasmioListRow(title=title,subtitle=subtitle.ifBlank { null },onClick=action,showTopSeparator=false)
}
@Composable internal fun CampusGlasmioAction(label:String,onClick:()->Unit) {
    GlasmioButton(onClick=onClick,modifier=Modifier.fillMaxWidth()){Text(label)}
}
@Composable internal fun CampusGlasmioHaptics(checked:Boolean,onChange:(Boolean)->Unit) {
    GlasmioGroupedList {
        GlasmioSwitchPreference(title={Text("触觉反馈")},checked=checked,onCheckedChange=onChange,
            switchContentDescription="触觉反馈",showTopSeparator=false)
    }
}
@Composable internal fun CampusGlasmioChoice(label:String,selected:String,options:List<Pair<String,String>>,onSelect:(String)->Unit) {
    GlasmioGroupedList {
        GlasmioListPreference(title={Text(label)},selectedValue=selected,values=options.map{it.first},
            valueText={id -> options.firstOrNull{it.first==id}?.second.orEmpty()},
            onValueSelected=onSelect,showTopSeparator=false)
    }
}
@Composable internal fun CampusGlasmioConfirm(title:String,message:String,confirmLabel:String,destructive:Boolean,
                                            onDismiss:()->Unit,onConfirm:()->Unit) {
    GlasmioAlertDialog(onDismissRequest=onDismiss,title=title,message=message,
        buttons=listOf(GlasmioAlertButtonSpec("取消",onDismiss,GlasmioAlertButtonRole.Cancel),
            GlasmioAlertButtonSpec(confirmLabel,onConfirm,
                if(destructive) GlasmioAlertButtonRole.Destructive else GlasmioAlertButtonRole.Default)))
}
@Composable internal fun CampusGlasmioSearch(query:String,onQuery:(String)->Unit,active:Boolean,
                                           onActive:(Boolean)->Unit,onClose:()->Unit) {
    var field by remember { mutableStateOf(TextFieldValue(query)) }
    GlasmioSearchBar(query=field.copy(text=query),onQueryChange={field=it;onQuery(it.text)},
        active=active,onActiveChange=onActive,onClose=onClose,placeholder="搜索设置",
        closeContentDescription="收起键盘",modifier=Modifier.fillMaxWidth())
}
@Composable internal fun CampusGlasmioSettingsHeader(section:String,onBack:()->Unit,onAuthHelp:()->Unit,
                                                    open:(String)->Unit,openSection:(String)->Unit) {
    GlasmioTopBar(title=section.ifBlank{"设置"},modifier=Modifier.fillMaxWidth(),
        navigation={GlasmioIconButton(onClick=onBack){SfIcon("chevron.left","返回")}},
        actions={
            if(section=="学校统一身份认证") GlasmioIconButton(onClick=onAuthHelp){SfIcon("info.circle","认证错误码说明")}
            if(section.isEmpty()) {
                var show by remember { mutableStateOf(false) }
                GlasmioMenu(expanded=show,onExpandedChange={show=it},itemCount=5,
                    anchor={click->GlasmioIconButton(onClick=click){SfIcon("info.circle","应用菜单")}}) { _,close ->
                    GlasmioMenuItem("报告应用问题",{close();open("https://github.com/ChenDNDN/campus-assistant/issues")})
                    GlasmioMenuItem("帮助中心",{close();open("https://github.com/ChenDNDN/campus-assistant/blob/main/README.md")})
                    GlasmioMenuItem("隐私说明",{close();openSection("隐私说明")})
                    GlasmioMenuItem("开源许可",{close();openSection("开源许可")})
                    GlasmioMenuItem("Campus Assistant",{close();openSection("关于")})
                }
            }
        })
}
@Composable internal fun CampusGlasmioDrawer(progress:Float,onGo:(String)->Unit,onClose:()->Unit) {
    // Library sheet owns dimming, glass material and dismissal; the legacy drawer
    // still owns gesture progress and routes at the host level.
    GlasmioBottomSheet(visible=progress>.5f,onDismissRequest=onClose,skipPartiallyExpanded=true,
        topBar={GlasmioSheetTopToolbar(title="导航")}) {
        LazyColumn(Modifier.fillMaxWidth().weight(1f).padding(horizontal=16.dp),
            contentPadding=PaddingValues(top=12.dp,bottom=30.dp)) {
            item { GlasmioGroupedList {
                BusinessNavigation.tabs.forEachIndexed { i,t -> GlasmioListRow(t.title,onClick={onGo(t.route)},showTopSeparator=i>0) }
            } }
            BusinessNavigation.drawerGroups.forEach { (label,ids) ->
                item { Text(label,Modifier.padding(top=20.dp,bottom=8.dp),style=MaterialTheme.typography.titleMedium) }
                item { GlasmioGroupedList {
                    ids.forEachIndexed { i,id -> GlasmioListRow(BusinessNavigation.titles.getValue(id),onClick={onGo(id)},showTopSeparator=i>0) }
                } }
            }
            item { GlasmioGroupedList(Modifier.padding(top=20.dp)) {
                GlasmioListRow("设置",onClick={onGo("settings")},showTopSeparator=false)
                GlasmioListRow("扫一扫",onClick={onGo("scanner")})
            } }
        }
    }
}
