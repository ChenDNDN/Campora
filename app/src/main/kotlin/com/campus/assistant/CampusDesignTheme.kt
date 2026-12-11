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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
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

/** Keep Glasmio's original moving lens, gesture recognition, transforms,
 * physics, and selected-content sampling plane. Only palette and glyphs
 * are supplied by the app; neither glyph shape nor tint is route-driven here. */
@Composable internal fun CampusGlasmioBottomBar(route:String,onBounds:(Rect)->Unit,onSelect:(String)->Unit) {
    val items=remember { listOf(
        GlasmioTabItem("home","首页",SfSymbol.House),
        GlasmioTabItem("schedule","课程表",SfSymbol.SquareStack),
        GlasmioTabItem("services","更多",SfSymbol.Ellipsis)
    ) }
    val expanded=remember { mutableFloatStateOf(0f) }
    val resolver=remember { GlasmioIconResolver { name ->
        when(name) {
            "house","house.fill" -> ClassicTabVectors.get("home",false)
            "square.stack","square.stack.fill" -> ClassicTabVectors.get("schedule",false)
            "ellipsis" -> ClassicTabVectors.get("services",false)
            else -> null
        }
    } }
    val colors=LocalGlassColors.current
    // Opaque and distinct: the stock lens's hidden accent plane supplies
    // the covered ink, while the ordinary plane uses normal ink. Do not
    // collapse accent to content or recolor a glyph based on route.
    val navigationColors=colors.copy(
        content=if(colors.isDark) Color(0xFFAAAAAF) else Color(0xFF66666B),
        accent=if(colors.isDark) Color.White else Color.Black
    )
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal=20.dp,vertical=8.dp),
        contentAlignment=Alignment.Center) {
        CompositionLocalProvider(
            LocalCampusHaptics provides false,
            LocalGlassColors provides navigationColors
        ) {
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
    val e=expansion.coerceIn(0f,1f)
    Box(Modifier.fillMaxWidth().height(48.dp),contentAlignment=Alignment.CenterEnd) {
        GlassSurface(modifier=Modifier.fillMaxWidth().padding(end=56.dp*e).height(48.dp),shape=CircleShape,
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
        // Fixed circle, no width clipping. One progress controls scale, opacity and space.
        if(e>.005f) Box(Modifier.size(48.dp).graphicsLayer {
            transformOrigin=TransformOrigin.Center
            val scale=.18f+.82f*e
            scaleX=scale;scaleY=scale;alpha=(e*1.4f).coerceIn(0f,1f)
            translationX=-18.dp.toPx()*(1f-e)
        },contentAlignment=Alignment.Center) {
            GlassSurface(modifier=Modifier.size(48.dp),shape=CircleShape,
                material=NavigationGlassMaterial.Clear,
                onClick=if(active && e>.8f) ({tap();onClose()}) else null) {
                Icon(Icons.Default.Close,"收起键盘",modifier=Modifier.size(24.dp),tint=ink)
            }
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
                                                    onOpenMenu:()->Unit,menuOpen:Boolean) {
    val ink=MaterialTheme.colorScheme.onSurface
    Box(Modifier.fillMaxWidth().height(64.dp).padding(horizontal=16.dp),contentAlignment=Alignment.Center) {
        Text(section.ifBlank{"设置"},modifier=Modifier.padding(horizontal=58.dp),
            style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
        CampusClearIconButton(onBack,Modifier.align(Alignment.CenterStart)) { Icon(Icons.Default.ArrowBack,"返回",tint=ink) }
        if(section=="学校统一身份认证") CampusClearIconButton(onAuthHelp,Modifier.align(Alignment.CenterEnd)) {
            Icon(Icons.Default.Info,"认证错误码说明",tint=ink)
        }
        if(section.isEmpty() && !menuOpen) CampusClearIconButton(onOpenMenu,Modifier.align(Alignment.CenterEnd)) {
            Icon(Icons.Default.Info,"应用菜单",tint=ink)
        }
    }
}

/** In-window menu. No independently animated Popup survives a second back. */
@Composable internal fun CampusGlasmioSettingsMenu(top:Dp,onDismiss:()->Unit,
                                                   open:(String)->Unit,openSection:(String)->Unit) {
    val ink=MaterialTheme.colorScheme.onSurface
    val muted=MaterialTheme.colorScheme.onSurfaceVariant
    val labels=listOf("报告应用问题","帮助中心","隐私说明","开源许可","Campus Assistant")
    val icons=listOf(SettingsGlyphs.report,SettingsGlyphs.help,SettingsGlyphs.shield,SettingsGlyphs.code)
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared=true }
    val reveal by animateFloatAsState(if(appeared) 1f else 0f,spring(dampingRatio=.84f,stiffness=500f),label="settings clear menu")
    val dismissLatest by rememberUpdatedState(onDismiss)
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { dismissLatest() } })
        Box(Modifier.align(Alignment.TopEnd).padding(top=top+64.dp,end=16.dp,start=16.dp)
            .widthIn(max=242.dp).fillMaxWidth().graphicsLayer {
                val p=reveal.coerceIn(0f,1f)
                transformOrigin=TransformOrigin(1f,0f)
                scaleX=.94f+.06f*p;scaleY=scaleX;alpha=p
            }) {
            GlassSurface(modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(30.dp),
                material=NavigationGlassMaterial.Clear) {
                Column(Modifier.fillMaxWidth().padding(vertical=10.dp)) {
                    labels.forEachIndexed { index,label ->
                        val brand=index==4
                        Row(Modifier.fillMaxWidth().heightIn(min=if(brand) 70.dp else 50.dp)
                            .campusClickable {
                                onDismiss()
                                when(index) {
                                    0 -> open("https://github.com/ChenDNDN/campus-assistant/issues")
                                    1 -> open("https://github.com/ChenDNDN/campus-assistant/blob/main/README.md")
                                    2 -> openSection("隐私说明")
                                    3 -> openSection("开源许可")
                                    4 -> openSection("关于")
                                }
                            }.padding(horizontal=16.dp,vertical=if(brand) 12.dp else 10.dp),
                            verticalAlignment=Alignment.CenterVertically) {
                            if(brand) Icon(painterResource(R.mipmap.ic_launcher_monochrome),null,tint=ink,modifier=Modifier.size(23.dp))
                            else Icon(icons[index],null,tint=ink,modifier=Modifier.size(21.dp))
                            Spacer(Modifier.width(13.dp))
                            Column(Modifier.weight(1f)) {
                                Text(label,color=ink,fontSize=16.sp,fontWeight=FontWeight.Medium)
                                if(brand) Text(BuildConfig.VERSION_NAME,color=muted,fontSize=13.sp,modifier=Modifier.padding(top=4.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
