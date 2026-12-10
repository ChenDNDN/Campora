package com.campus.assistant

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.LocalIndication
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

private data class SettingEntry(val title:String,val icon:ImageVector,val sub:String="",val trailing:String="",val keywords:String="",val checked:Boolean?=null,val action:()->Unit)

private val appIconVector: ImageVector by lazy {
    ImageVector.Builder(
        name = "AppIconSetting",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(7.5f, 3.5f)
            lineTo(16.5f, 3.5f)
            quadTo(20.5f, 3.5f, 20.5f, 7.5f)
            lineTo(20.5f, 16.5f)
            quadTo(20.5f, 20.5f, 16.5f, 20.5f)
            lineTo(7.5f, 20.5f)
            quadTo(3.5f, 20.5f, 3.5f, 16.5f)
            lineTo(3.5f, 7.5f)
            quadTo(3.5f, 3.5f, 7.5f, 3.5f)
            close()
        }
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(12f, 8.2f)
            curveTo(9.9f, 8.2f, 8.2f, 9.9f, 8.2f, 12f)
            curveTo(8.2f, 14.1f, 9.9f, 15.8f, 12f, 15.8f)
            curveTo(14.1f, 15.8f, 15.8f, 14.1f, 15.8f, 12f)
            curveTo(15.8f, 9.9f, 14.1f, 8.2f, 12f, 8.2f)
            close()
        }
    }.build()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun NativeSettings(
    data:JSONObject,mode:String,campus:String,appIcon:AppIconOption,hapticsEnabled:Boolean,vm:CampusViewModel,
    importBackup:()->Unit,exportBackup:()->Unit,open:(String)->Unit,onBack:()->Unit
) {
    var sectionStack by rememberSaveable { mutableStateOf(arrayListOf("")) }
    val section=sectionStack.last()
    fun openSection(value:String) {
        if(section!=value) sectionStack=ArrayList(sectionStack+value)
    }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    val focusManager=LocalFocusManager.current
    val keyboard=LocalSoftwareKeyboardController.current
    val density=LocalDensity.current
    val imeBottom=WindowInsets.ime.getBottom(density)
    val imeSource=WindowInsets.imeAnimationSource.getBottom(density)
    val imeTarget=WindowInsets.imeAnimationTarget.getBottom(density)
    var imePeak by remember { mutableIntStateOf(0) }
    var searchHadFocus by remember { mutableStateOf(false) }
    var closeRequested by remember { mutableStateOf(false) }
    var hadSoftIme by remember { mutableStateOf(false) }
    val keyboardExtent=maxOf(imePeak,imeBottom,imeSource,imeTarget)
    fun finishSearchClose() {
        if(!searching) return
        searching=false
        closeRequested=false
        searchHadFocus=false
        imePeak=0
        // Keyboard dismissal preserves the active filter.
        focusManager.clearFocus(force=true)
    }
    // Both paths wait for the same native IME inset timeline. X is only a hide request.
    fun closeSearch() {
        if(!searching || closeRequested) return
        if(keyboardExtent>0) {
            closeRequested=true
            keyboard?.hide()
        } else finishSearchClose()
    }
    LaunchedEffect(searching,imeBottom,imeSource,imeTarget) {
        if(searching) {
            imePeak=maxOf(imePeak,imeBottom,imeSource,imeTarget)
            if(imeBottom>0 || imeTarget>0) hadSoftIme=true
            if(hadSoftIme && imeBottom==0 && imeTarget==0) finishSearchClose()
        }
    }
    LaunchedEffect(closeRequested) {
        if(closeRequested) {
            kotlinx.coroutines.delay(900)
            // Retry is available if the OS rejected the hide, not an early independent close.
            if(closeRequested) closeRequested=false
        }
    }
    LaunchedEffect(section) {
        if(section.isNotEmpty() && searching) {
            keyboard?.hide()
            finishSearchClose()
        }
    }
    val dark=MaterialTheme.colorScheme.background!=Color.White
    val bg=if(dark) Color.Black else Color.White
    val panel=if(dark) CampusPalette.darkControl else Color(0xFFF3F3F3)
    val outline=if(dark) CampusPalette.darkOutline else Color(0xFFE0E0E0)
    val ink=if(dark) CampusPalette.darkInk else Color(0xFF202020)
    val muted=if(dark) CampusPalette.darkMuted else Color(0xFF6F6F6F)
    val modeLabel=when(mode) {"dark"->"深色";"light"->"浅色";else->"跟随系统"}
    val campusLabel=if(campus=="xitucheng") "西土城路校区" else "沙河校区"
    fun back(){ if(sectionStack.size>1) sectionStack=ArrayList(sectionStack.dropLast(1)) else if(searching) closeSearch() else onBack() }
    BackHandler(enabled=section.isNotEmpty() || searching){back()}
    val identity by vm.schoolIdentity.collectAsStateWithLifecycle()
    val schoolBusy by vm.schoolBusy.collectAsStateWithLifecycle()
    val schoolStatus by vm.schoolStatus.collectAsStateWithLifecycle()
    val auth={openSection("学校统一身份认证")}
    val groups=listOf(
        listOf(
            SettingEntry("账户",Icons.Default.AccountCircle,trailing=identity?.name?:"未认证"){openSection("账户")},
            SettingEntry("学校统一身份认证",Icons.Default.Refresh,trailing=if(identity!=null) "身份已记录" else "未认证"){auth()}
        ),
        listOf(
            SettingEntry("触觉反馈",Icons.Default.Notifications,keywords="震动 振动 haptic",checked=hapticsEnabled){vm.haptics(!hapticsEnabled)},
            SettingEntry("外观",Icons.Default.Face,trailing=modeLabel){openSection("外观")},
            SettingEntry("应用图标",appIconVector,trailing=appIcon.label,keywords="桌面图标 图标 App Icon 切换 深色 浅色"){openSection("应用图标")},
            SettingEntry("常用校区",Icons.Default.Home,trailing=campusLabel){openSection("常用校区")},
            SettingEntry("权限管理",Icons.Default.Lock,keywords="相机 摄像头 授权 权限"){openSection("权限管理")}
        ),
        listOf(
            SettingEntry("数据管理",Icons.Default.List,"备份导入与导出"){openSection("数据管理")}
        ),
        listOf(
            SettingEntry("关于",Icons.Default.Info,trailing=BuildConfig.VERSION_NAME){openSection("关于")}
        )
    )
    val displayed=if(query.isBlank()) groups else {
        val found=groups.map { g -> g.filter { (it.title+" "+it.sub+" "+it.trailing+" "+it.keywords).contains(query.trim(),true) } }.filter{it.isNotEmpty()}
        val extra=buildList {
            if("导入旧版备份 数据管理".contains(query.trim(),true)) add(SettingEntry("导入旧版备份",Icons.Default.List,action=importBackup))
            if("导出本机备份 数据管理".contains(query.trim(),true)) add(SettingEntry("导出本机备份",Icons.Default.Share,action=exportBackup))
        }
        found+listOf(extra).filter{it.isNotEmpty()}
    }
    val safeTop=WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val safeBottom=WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // Opening always has one continuous progress source. On native hide both X
    // and system dismissal sample the same IME timeline, without restarting a tween.
    val openProgress by animateFloatAsState(
        targetValue=if(searching) 1f else 0f,
        animationSpec=tween(240,easing=FastOutSlowInEasing),label="search opening"
    )
    val imeClosing=hadSoftIme && (imeTarget==0 && imeSource>0 || imeBottom<imePeak && imeTarget<=imeBottom)
    val searchExpansion=when {
        searching && imeClosing && keyboardExtent>0 -> minOf(openProgress,imeSearchExpansion(imeBottom,keyboardExtent))
        !searching && hadSoftIme -> 0f
        else -> openProgress
    }.coerceIn(0f,1f)
    val infoMenu=remember { MutableTransitionState(false) }
    Box(Modifier.fillMaxSize().background(bg)) {
        AnimatedContent(targetState=sectionStack.toList(),modifier=Modifier.fillMaxSize(),
            transitionSpec={
                val forward=targetState.size>initialState.size
                val incoming=slideInHorizontally(tween(300)){if(forward) it/3 else -it/5}+fadeIn(tween(240))
                val outgoing=slideOutHorizontally(tween(260)){if(forward) -it/5 else it/3}+fadeOut(tween(210))
                (incoming togetherWith outgoing).using(SizeTransform(clip=true))
            },label="settings page") { stack ->
        val pageSection=stack.last()
        Box(Modifier.fillMaxSize().background(bg)) {
        LazyColumn(
            Modifier.fillMaxSize().spatialBlur(1f,top=true),
            state=rememberCampusListState("settings/"+pageSection+if(pageSection.isEmpty() && query.isNotBlank()) "/search" else ""),
            contentPadding=PaddingValues(start=17.dp,end=17.dp,top=safeTop+90.dp,
                bottom=safeBottom+if(pageSection.isEmpty()) 105.dp else 24.dp),
            verticalArrangement=Arrangement.spacedBy(30.dp)
        ) {
            if(pageSection.isEmpty()) {
                items(displayed) { group -> SettingsGroup(group,panel,outline,ink,muted) }
            } else when(pageSection) {
                "账户" -> {
                    item { SettingsGroup(listOf(SettingEntry("学校统一身份认证",Icons.Default.AccountCircle,
                        trailing=if(identity!=null) "身份已记录" else "未认证",action=auth)),panel,outline,ink,muted) }
                    identity?.let { id -> item {
                        Column(Modifier.fillMaxWidth().campusShadow(CampusElevation.Content,28.dp).clip(RoundedCornerShape(28.dp))
                            .background(panel).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                            Text(id.name,fontSize=20.sp,fontWeight=FontWeight.Medium,color=ink)
                            Text("学工号："+id.studentId,color=ink)
                            Text("学校已校验的本机身份记录，不代表当前在线会话有效。",color=muted,fontSize=13.sp)
                        }
                    } }
                    if(identity==null) item { Text("未认证。旧版备份中的昵称不作为学校身份凭据。",color=muted,fontSize=14.sp) }
                }
                "学校统一身份认证" -> {
                    item {
                        Column(Modifier.fillMaxWidth().campusShadow(CampusElevation.Content,28.dp).clip(RoundedCornerShape(28.dp))
                            .background(panel).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                            Text(if(identity==null) "尚未认证" else "已记录学校校验身份",fontSize=20.sp,fontWeight=FontWeight.Medium,color=ink)
                            identity?.let { id ->
                                Text("姓名："+id.name,color=ink)
                                Text("学工号："+id.studentId,color=ink)
                                Text("上次校验："+java.text.DateFormat.getDateTimeInstance().format(java.util.Date(id.verifiedAt)),fontSize=13.sp,color=muted)
                                Text("本机加密保留身份；在线会话是否有效须重新向学校确认。",fontSize=13.sp,color=muted)
                            }
                            if(!SchoolCas.configured) Text("接入尚未启用：需要学校批准的应用回调域名和姓名属性权限。当前可打开官方教学云，但无法将浏览器登录自动绑定到本应用。",color=muted,fontSize=14.sp)
                            if(schoolBusy) CircularProgressIndicator(Modifier.size(24.dp))
                            if(schoolStatus.isNotBlank()) Text(schoolStatus,color=muted,fontSize=14.sp)
                            Button(enabled=SchoolCas.configured && !schoolBusy,onClick={vm.beginSchoolAuth(launchBrowser=open)},interactionSource=rememberCampusPressSource()) {
                                Text(if(identity==null) "学校统一身份认证" else "重新校验身份")
                            }
                            if(identity!=null) OutlinedButton(enabled=!schoolBusy,onClick={vm.beginSchoolAuth(renew=true,launchBrowser=open)},interactionSource=rememberCampusPressSource()) { Text("切换账号") }
                            OutlinedButton(onClick={open("https://ucloud.bupt.edu.cn/")},interactionSource=rememberCampusPressSource()) { Text("打开学校官方教学云") }
                            if(identity!=null) TextButton(enabled=!schoolBusy,onClick={vm.forgetSchoolIdentity()},interactionSource=rememberCampusPressSource()) { Text("清除本机认证记录") }
                        }
                    }
                    item { Text("密码、验证码和多因素认证均由学校官方页面处理。应用不保存密码、浏览器 Cookie 或一次性票据，不将学校身份写入导出备份。",color=muted,fontSize=14.sp) }
                }
                "外观" -> item {
                    Column(Modifier.fillMaxWidth().campusShadow(CampusElevation.Content,28.dp).clip(RoundedCornerShape(28.dp)).background(panel).border(1.dp,outline,RoundedCornerShape(28.dp))) {
                        listOf("system" to "跟随系统","light" to "浅色","dark" to "深色").forEachIndexed { i,(id,label) ->
                            if(i>0) HorizontalDivider(color=outline)
                            Row(Modifier.fillMaxWidth().heightIn(min=60.dp).campusClickable{vm.theme(id)}.padding(horizontal=18.dp),verticalAlignment=Alignment.CenterVertically) {
                                Text(label,Modifier.weight(1f),fontSize=17.sp,color=ink)
                                if(mode==id) Icon(Icons.Default.Check,"已选中",tint=ink)
                            }
                        }
                    }
                }
                "应用图标" -> item {
                    val context=LocalContext.current
                    val activeOnDisk=remember(pageSection) { AppIconSwitcher.currentActive(context) }
                    val pendingApply=appIcon!=activeOnDisk
                    val cardSurface=if(dark) Color(0xFF1C1C1C) else Color.White
                    Column(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().campusShadow(CampusElevation.Content,28.dp).clip(RoundedCornerShape(28.dp)).background(panel).border(1.dp,outline,RoundedCornerShape(28.dp)).padding(16.dp)) {
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                                AppIconOption.entries.forEach { option ->
                                    val selected=appIcon==option
                                    val borderColor by animateColorAsState(if(selected) ink else outline,label="iconOptionBorder")
                                    Column(
                                        Modifier.weight(1f)
                                            .clip(RoundedCornerShape(22.dp))
                                            .background(cardSurface)
                                            .border(if(selected) 2.dp else 1.dp,borderColor,RoundedCornerShape(22.dp))
                                            .campusClickable {
                                                vm.appIcon(option)
                                            }
                                            .padding(vertical=18.dp,horizontal=12.dp),
                                        horizontalAlignment=Alignment.CenterHorizontally
                                    ) {
                                        Image(
                                            painter=painterResource(option.previewRes),
                                            contentDescription="${option.label}应用图标",
                                            contentScale=ContentScale.Crop,
                                            modifier=Modifier.size(84.dp).clip(RoundedCornerShape(22.dp)).border(1.dp,outline.copy(alpha=0.6f),RoundedCornerShape(22.dp))
                                        )
                                        Spacer(Modifier.height(12.dp))
                                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                                            Text(option.label,fontSize=16.sp,fontWeight=if(selected) FontWeight.SemiBold else FontWeight.Normal,color=ink)
                                            if(selected) Icon(Icons.Default.Check,"已选中",tint=ink,modifier=Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            if(pendingApply) "已选择「${appIcon.label}」图标，返回桌面后生效；部分桌面可能需要几秒刷新。"
                            else "选择后将在返回桌面时更新桌面图标；部分桌面可能需要几秒刷新。",
                            color=muted,fontSize=13.sp,modifier=Modifier.padding(horizontal=6.dp)
                        )
                    }
                }
                "常用校区" -> item {
                    Column(Modifier.fillMaxWidth().campusShadow(CampusElevation.Content,28.dp).clip(RoundedCornerShape(28.dp)).background(panel).border(1.dp,outline,RoundedCornerShape(28.dp))) {
                        listOf("shahe" to "沙河校区","xitucheng" to "西土城路校区").forEachIndexed { i,(id,label) ->
                            if(i>0) HorizontalDivider(color=outline)
                            Row(Modifier.fillMaxWidth().heightIn(min=60.dp).campusClickable{vm.campus(id)}.padding(horizontal=18.dp),verticalAlignment=Alignment.CenterVertically) {
                                Text(label,Modifier.weight(1f),fontSize=17.sp,color=ink)
                                if(campus==id) Icon(Icons.Default.Check,"已选中",tint=ink)
                            }
                        }
                    }
                }
                "权限管理" -> item { PermissionManagement() }
                "隐私说明" -> item {
                    Text("扫码仅在设备本地识别，不自动打开链接或上传识别结果。相机仅在扫码页面使用；旧版备份由你主动选择导入和导出。官方网页由系统浏览器独立处理。",color=ink,fontSize=15.sp)
                }
                "开源许可" -> item {
                    SettingsGroup(listOf(
                        SettingEntry("ZXing Android Embedded",Icons.Default.Info,"Apache 2.0"){open("https://github.com/journeyapps/zxing-android-embedded")},
                        SettingEntry("ZXing",Icons.Default.Info,"Apache 2.0"){open("https://github.com/zxing/zxing")},
                        SettingEntry("AndroidX",Icons.Default.Info,"Apache 2.0"){open("https://github.com/androidx/androidx")}
                    ),panel,outline,ink,muted)
                }
                "数据管理" -> item {
                    SettingsGroup(listOf(
                        SettingEntry("导入旧版备份",Icons.Default.List,"支持 schemaVersion 1",action=importBackup),
                        SettingEntry("导出本机备份",Icons.Default.Share,"包含个人数据，请妥善保存",action=exportBackup)
                    ),panel,outline,ink,muted)
                }
                "关于" -> item {
                    Column(Modifier.fillMaxWidth().campusShadow(CampusElevation.Content,28.dp).clip(RoundedCornerShape(28.dp)).background(panel).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        Image(
                            painter=painterResource(appIcon.previewRes),
                            contentDescription="Campus Assistant 图标",
                            contentScale=ContentScale.Crop,
                            modifier=Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)).border(1.dp,outline,RoundedCornerShape(16.dp))
                        )
                        Text("Campus Assistant",fontSize=23.sp,fontWeight=FontWeight.SemiBold,color=ink)
                        Text(BuildConfig.VERSION_NAME,color=muted)
                        Text("原生迁移预览版。学校身份认证接入待回调授权；实时同步、提醒、QQ 登录、下载管理和自动升级数据迁移尚未完成。",color=muted,fontSize=14.sp)
                    }
                }
            }
        }
        if(pageSection.isEmpty() && query.isNotBlank() && displayed.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(top=safeTop+80.dp,bottom=safeBottom+92.dp),
                contentAlignment=Alignment.Center) {
                Column(horizontalAlignment=Alignment.CenterHorizontally,
                    verticalArrangement=Arrangement.spacedBy(18.dp)) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                        .background(if(dark) CampusPalette.darkControl else Color(0xFFE8E8E8)),
                        contentAlignment=Alignment.Center) {
                        Icon(Icons.Default.Search,null,tint=ink,modifier=Modifier.size(27.dp))
                    }
                    Text("无匹配的设置",fontSize=17.sp,fontWeight=FontWeight.Medium,color=ink)
                }
            }
        }
        Box(Modifier.align(Alignment.TopCenter).fillMaxWidth()
            .background(Brush.verticalGradient(listOf(bg,bg,bg.copy(alpha=0f))))
            .statusBarsPadding().height(80.dp).padding(horizontal=16.dp,vertical=10.dp)) {
            Box(Modifier.align(Alignment.TopStart).size(CampusHeaderButtonSize).campusShadow(CampusElevation.Floating,CampusHeaderCorner).clip(CircleShape).background(panel).campusClickable{back()},contentAlignment=Alignment.Center) {
                Icon(Icons.Default.ArrowBack,"返回",tint=ink,modifier=Modifier.size(26.dp))
            }
            Text(pageSection.ifBlank{"设置"},Modifier.align(Alignment.TopCenter).padding(top=13.dp),fontSize=18.sp,fontWeight=FontWeight.SemiBold,color=ink)
            if(pageSection.isEmpty()) Box(Modifier.align(Alignment.TopEnd)) {
                Box(Modifier.size(CampusHeaderButtonSize).campusShadow(CampusElevation.Floating,CampusHeaderCorner).clip(CircleShape).background(panel).campusClickable{infoMenu.targetState=true},contentAlignment=Alignment.Center) {
                    Icon(Icons.Default.Info,"应用菜单",tint=ink,modifier=Modifier.size(25.dp))
                }
                CampusOverflowMenu(infoMenu,belowAnchor=true) {
                    FloatingMenuRow("报告应用问题",Icons.Default.Email,ink) { infoMenu.targetState=false;open("https://github.com/ChenDNDN/campus-assistant/issues") }
                    FloatingMenuRow("帮助中心",Icons.Default.Info,ink) { infoMenu.targetState=false;open("https://github.com/ChenDNDN/campus-assistant/blob/main/README.md") }
                    FloatingMenuRow("隐私说明",Icons.Default.Lock,ink) { infoMenu.targetState=false;openSection("隐私说明") }
                    FloatingMenuRow("开源许可",Icons.Default.List,ink) { infoMenu.targetState=false;openSection("开源许可") }
                    HorizontalDivider(Modifier.padding(horizontal=12.dp,vertical=3.dp),color=outline)
                    FloatingMenuRow("Campus Assistant Android 版",appIconVector,ink,BuildConfig.VERSION_NAME) { infoMenu.targetState=false;openSection("关于") }
                }
            }
        }
        if(pageSection.isEmpty()) Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .background(Brush.verticalGradient(listOf(bg.copy(alpha=0f),bg.copy(alpha=0.78f),bg)))
            .navigationBarsPadding().padding(start=13.dp,end=13.dp,top=24.dp,bottom=12.dp),
            verticalAlignment=Alignment.CenterVertically) {
            Row(Modifier.weight(1f).height(52.dp)
                .campusShadow(CampusElevation.Floating,26.dp).clip(RoundedCornerShape(50)).background(panel)
                .border(1.dp,outline,RoundedCornerShape(50)).padding(horizontal=17.dp),
                verticalAlignment=Alignment.CenterVertically) {
                Icon(Icons.Default.Search,"搜索设置",tint=muted,modifier=Modifier.size(24.dp))
                Spacer(Modifier.width(14.dp))
                BasicTextField(query,{query=it},singleLine=true,
                    modifier=Modifier.weight(1f).onFocusChanged {
                        if(it.isFocused && pageSection==section && !searching) {
                            imePeak=0; hadSoftIme=false; closeRequested=false; searchHadFocus=true; searching=true
                        }
                        else if(searchHadFocus && searching && keyboardExtent==0 && !hadSoftIme) closeSearch()
                    },
                    textStyle=TextStyle(color=ink,fontSize=17.sp),cursorBrush=SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),
                    keyboardActions=KeyboardActions(onSearch={closeSearch()}),
                    decorationBox={inner->Box{if(query.isEmpty()) Text("搜索设置",fontSize=17.sp,color=muted);inner()}})
                if(query.isNotEmpty()) {
                    Box(Modifier.size(36.dp).campusClickable(role=Role.Button){query=""},
                        contentAlignment=Alignment.Center) {
                        Box(Modifier.size(22.dp).clip(CircleShape)
                            .background(if(dark) Color(0xFF777777) else Color(0xFF999999)),
                            contentAlignment=Alignment.Center) {
                            Icon(Icons.Default.Close,"清空搜索文字",tint=Color.White,modifier=Modifier.size(15.dp))
                        }
                    }
                }
            }
            Box(
                Modifier.width(64.dp*searchExpansion).height(52.dp).clip(RoundedCornerShape(50)),
                contentAlignment=Alignment.CenterEnd
            ) {
                Box(Modifier.requiredSize(52.dp).graphicsLayer {
                        alpha=searchExpansion
                        scaleX=0.85f+0.15f*searchExpansion
                        scaleY=0.85f+0.15f*searchExpansion
                    }.clip(CircleShape).background(panel).border(1.dp,outline,CircleShape)
                    .clickable(enabled=searching && searchExpansion>0.8f && !closeRequested && pageSection==section,interactionSource=rememberCampusPressSource(),indication=null,role=Role.Button,onClick={closeSearch()}),contentAlignment=Alignment.Center) {
                    Icon(Icons.Default.Close,"收起键盘",tint=ink,modifier=Modifier.size(28.dp))
                }
            }
        }
        }
        }
    }
}

@Composable private fun SettingsGroup(entries:List<SettingEntry>,panel:Color,outline:Color,ink:Color,muted:Color) {
    Column(Modifier.fillMaxWidth().campusShadow(CampusElevation.Content,29.dp).clip(RoundedCornerShape(29.dp)).background(panel).border(1.dp,outline,RoundedCornerShape(29.dp))) {
        entries.forEachIndexed { i,e ->
            if(i>0) HorizontalDivider(color=outline)
            val actionModifier=if(e.checked!=null) Modifier.toggleable(
                value=e.checked,role=Role.Switch,interactionSource=rememberCampusPressSource(),
                indication=LocalIndication.current,onValueChange={e.action()}
            ) else Modifier.campusClickable(onClick=e.action)
            Row(Modifier.fillMaxWidth().heightIn(min=59.dp).then(actionModifier).padding(horizontal=17.dp,vertical=14.dp),verticalAlignment=Alignment.CenterVertically) {
                Icon(e.icon,null,tint=ink,modifier=Modifier.size(25.dp))
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(e.title,fontSize=17.sp,color=ink)
                    if(e.sub.isNotEmpty()) Text(e.sub,fontSize=13.sp,color=muted,modifier=Modifier.padding(top=3.dp))
                }
                if(e.trailing.isNotEmpty()) Text(e.trailing,fontSize=14.sp,color=muted,modifier=Modifier.padding(start=6.dp))
                Spacer(Modifier.width(7.dp))
                if(e.checked!=null) CampusToggle(e.checked)
                else Icon(Icons.Default.KeyboardArrowRight,"进入",tint=muted,modifier=Modifier.size(20.dp))
            }
        }
    }
}
