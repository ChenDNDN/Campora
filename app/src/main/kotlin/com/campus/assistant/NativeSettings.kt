package com.campus.assistant

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

private data class SettingEntry(val title:String,val icon:ImageVector,val sub:String="",val trailing:String="",val action:()->Unit)

@Composable internal fun NativeSettings(
    data:JSONObject,mode:String,campus:String,vm:CampusViewModel,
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
    val imeBottom=WindowInsets.ime.getBottom(LocalDensity.current)
    val imeVisible=imeBottom>0
    var imePeak by remember { mutableIntStateOf(0) }
    var closingSearch by remember { mutableStateOf(false) }
    var imeDrivenCloseComplete by remember { mutableStateOf(false) }
    var searchHadFocus by remember { mutableStateOf(false) }
    // Both X and system keyboard dismissal converge on the same IME-driven progress.
    fun finishSearch() {
        imeDrivenCloseComplete=imePeak>0
        searching=false
        closingSearch=false
        searchHadFocus=false
        imePeak=0
        query=""
        focusManager.clearFocus(force=true)
    }
    fun closeSearch() {
        if(!searching) return
        if(imeVisible || imePeak>0) {
            if(!closingSearch) {
                closingSearch=true
                keyboard?.hide()
            }
            // Insets, not the button click, drive the collapse.
            if(!imeVisible) finishSearch()
        } else {
            keyboard?.hide()
            finishSearch()
        }
    }
    LaunchedEffect(searching,imeBottom) {
        if(searching) {
            if(imeBottom>imePeak) imePeak=imeBottom
            if(imePeak>0 && imeBottom<imePeak) closingSearch=true
            if(imePeak>0 && imeBottom==0) finishSearch()
            else if(imeBottom>=imePeak && imeBottom>0) closingSearch=false
        }
    }
    LaunchedEffect(section) {
        if(section.isNotEmpty() && searching) closeSearch()
    }
    val dark=MaterialTheme.colorScheme.background!=Color.White
    val bg=if(dark) Color.Black else Color.White
    val panel=if(dark) Color(0xFF2E2E2E) else Color(0xFFF3F3F3)
    val outline=if(dark) Color(0xFF484848) else Color(0xFFE0E0E0)
    val ink=if(dark) Color(0xFFF5F5F5) else Color(0xFF202020)
    val muted=if(dark) Color(0xFFB5B5B5) else Color(0xFF6F6F6F)
    val modeLabel=when(mode) {"dark"->"深色";"light"->"浅色";else->"跟随系统"}
    val campusLabel=if(campus=="xitucheng") "西土城路校区" else "沙河校区"
    fun back(){ if(sectionStack.size>1) sectionStack=ArrayList(sectionStack.dropLast(1)) else if(searching) closeSearch() else onBack() }
    BackHandler(enabled=section.isNotEmpty() || searching){back()}
    val auth={open("https://auth.bupt.edu.cn/authserver/login?service=https%3A%2F%2Fucloud.bupt.edu.cn")}
    val groups=listOf(
        listOf(
            SettingEntry("账户",Icons.Default.AccountCircle,trailing=data.optString("nickname").ifBlank{"未登录"}){openSection("账户")},
            SettingEntry("学校统一身份认证",Icons.Default.Refresh){auth()}
        ),
        listOf(SettingEntry("常规",Icons.Default.Settings,"界面、显示与常用校区"){openSection("常规")}),
        listOf(
            SettingEntry("外观",Icons.Default.Face,trailing=modeLabel){openSection("外观")},
            SettingEntry("常用校区",Icons.Default.Home,trailing=campusLabel){openSection("常用校区")},
            SettingEntry("数据管理",Icons.Default.List,"备份导入与导出"){openSection("数据管理")},
            SettingEntry("关于",Icons.Default.Info,trailing=BuildConfig.VERSION_NAME){openSection("关于")}
        )
    )
    val displayed=if(query.isBlank()) groups else {
        val found=groups.map { g -> g.filter { (it.title+" "+it.sub+" "+it.trailing).contains(query.trim(),true) } }.filter{it.isNotEmpty()}
        val extra=buildList {
            if("导入旧版备份 数据管理".contains(query.trim(),true)) add(SettingEntry("导入旧版备份",Icons.Default.List,action=importBackup))
            if("导出本机备份 数据管理".contains(query.trim(),true)) add(SettingEntry("导出本机备份",Icons.Default.Share,action=exportBackup))
        }
        found+listOf(extra).filter{it.isNotEmpty()}
    }
    val safeTop=WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val safeBottom=WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val fallbackExpansion by animateFloatAsState(if(searching) 1f else 0f,tween(260),label="search expansion")
    // Use actual IME height during either closing path, with a fallback for hardware keyboards.
    val searchExpansion=if(imePeak>0 && searching) (imeBottom.toFloat()/imePeak).coerceIn(0f,1f)
        else if(imeDrivenCloseComplete && !searching) 0f else fallbackExpansion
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
            contentPadding=PaddingValues(start=17.dp,end=17.dp,top=safeTop+90.dp,
                bottom=safeBottom+if(pageSection.isEmpty()) 105.dp else 24.dp),
            verticalArrangement=Arrangement.spacedBy(30.dp)
        ) {
            if(pageSection.isEmpty()) {
                items(displayed) { group -> SettingsGroup(group,panel,outline,ink,muted) }
                if(displayed.isEmpty()) item { Text("没有匹配的设置",color=muted,modifier=Modifier.padding(16.dp)) }
            } else when(pageSection) {
                "账户" -> {
                    item { SettingsGroup(listOf(SettingEntry("学校统一身份认证",Icons.Default.AccountCircle,"通过浏览器完成登录",action=auth)),panel,outline,ink,muted) }
                    item { Text("已导入昵称：${data.optString("nickname").ifBlank{"未提供"}}\nQQ 登录与原生账户同步尚未迁移。",color=muted,fontSize=14.sp) }
                }
                "常规" -> item { SettingsGroup(listOf(
                    SettingEntry("外观",Icons.Default.Face,trailing=modeLabel){openSection("外观")},
                    SettingEntry("常用校区",Icons.Default.Home,trailing=campusLabel){openSection("常用校区")}
                ),panel,outline,ink,muted) }
                "外观" -> item {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(panel).border(1.dp,outline,RoundedCornerShape(28.dp))) {
                        listOf("system" to "跟随系统","light" to "浅色","dark" to "深色").forEachIndexed { i,(id,label) ->
                            if(i>0) HorizontalDivider(color=outline)
                            Row(Modifier.fillMaxWidth().heightIn(min=60.dp).clickable{vm.theme(id)}.padding(horizontal=18.dp),verticalAlignment=Alignment.CenterVertically) {
                                Text(label,Modifier.weight(1f),fontSize=17.sp,color=ink)
                                if(mode==id) Icon(Icons.Default.Check,"已选中",tint=ink)
                            }
                        }
                    }
                }
                "常用校区" -> item {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(panel).border(1.dp,outline,RoundedCornerShape(28.dp))) {
                        listOf("shahe" to "沙河校区","xitucheng" to "西土城路校区").forEachIndexed { i,(id,label) ->
                            if(i>0) HorizontalDivider(color=outline)
                            Row(Modifier.fillMaxWidth().heightIn(min=60.dp).clickable{vm.campus(id)}.padding(horizontal=18.dp),verticalAlignment=Alignment.CenterVertically) {
                                Text(label,Modifier.weight(1f),fontSize=17.sp,color=ink)
                                if(campus==id) Icon(Icons.Default.Check,"已选中",tint=ink)
                            }
                        }
                    }
                }
                "数据管理" -> item {
                    SettingsGroup(listOf(
                        SettingEntry("导入旧版备份",Icons.Default.List,"支持 schemaVersion 1",action=importBackup),
                        SettingEntry("导出本机备份",Icons.Default.Share,"包含个人数据，请妥善保存",action=exportBackup)
                    ),panel,outline,ink,muted)
                }
                "关于" -> item {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(panel).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        Text("Campus Assistant",fontSize=23.sp,fontWeight=FontWeight.SemiBold,color=ink)
                        Text(BuildConfig.VERSION_NAME,color=muted)
                        Text("原生迁移预览版。实时同步、提醒、QQ 登录、扫码、下载管理和自动升级数据迁移尚未完成。",color=muted,fontSize=14.sp)
                    }
                }
            }
        }
        Box(Modifier.align(Alignment.TopCenter).fillMaxWidth()
            .background(Brush.verticalGradient(listOf(bg,bg,bg.copy(alpha=0f))))
            .statusBarsPadding().height(80.dp).padding(horizontal=16.dp,vertical=10.dp)) {
            Box(Modifier.align(Alignment.TopStart).size(48.dp).clip(CircleShape).background(panel).clickable{back()},contentAlignment=Alignment.Center) {
                Icon(Icons.Default.ArrowBack,"返回",tint=ink,modifier=Modifier.size(26.dp))
            }
            Text(pageSection.ifBlank{"设置"},Modifier.align(Alignment.TopCenter).padding(top=13.dp),fontSize=18.sp,fontWeight=FontWeight.SemiBold,color=ink)
            if(pageSection.isEmpty()) Box(Modifier.align(Alignment.TopEnd).size(48.dp).clip(CircleShape).background(panel).clickable{openSection("关于")},contentAlignment=Alignment.Center) {
                Icon(Icons.Default.Info,"关于",tint=ink,modifier=Modifier.size(25.dp))
            }
        }
        if(pageSection.isEmpty()) Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .background(Brush.verticalGradient(listOf(bg.copy(alpha=0f),bg.copy(alpha=0.78f),bg)))
            .navigationBarsPadding().padding(start=13.dp,end=13.dp,top=24.dp,bottom=12.dp),
            verticalAlignment=Alignment.CenterVertically) {
            Row(Modifier.weight(1f).height(52.dp)
                .clip(RoundedCornerShape(50)).background(panel)
                .border(1.dp,outline,RoundedCornerShape(50)).padding(horizontal=17.dp),
                verticalAlignment=Alignment.CenterVertically) {
                Icon(Icons.Default.Search,"搜索设置",tint=muted,modifier=Modifier.size(24.dp))
                Spacer(Modifier.width(14.dp))
                BasicTextField(query,{query=it},singleLine=true,
                    modifier=Modifier.weight(1f).onFocusChanged {
                        if(it.isFocused && pageSection==section && !searching) {
                            imeDrivenCloseComplete=false; searchHadFocus=true; searching=true
                        }
                        else if(searchHadFocus && searching) closeSearch()
                    },
                    textStyle=TextStyle(color=ink,fontSize=17.sp),cursorBrush=SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),
                    keyboardActions=KeyboardActions(onSearch={closeSearch()}),
                    decorationBox={inner->Box{if(query.isEmpty()) Text("搜索设置",fontSize=17.sp,color=muted);inner()}})
            }
            if(searchExpansion>0f) Box(
                Modifier.width(64.dp*searchExpansion).height(52.dp).clip(RoundedCornerShape(50)),
                contentAlignment=Alignment.CenterEnd
            ) {
                Box(Modifier.requiredSize(52.dp).graphicsLayer {
                        alpha=searchExpansion
                        scaleX=0.7f+0.3f*searchExpansion
                        scaleY=0.7f+0.3f*searchExpansion
                        translationX=size.width*(1f-searchExpansion)*0.35f
                    }.clip(CircleShape).background(panel).border(1.dp,outline,CircleShape)
                    .clickable(enabled=searching && !closingSearch && pageSection==section){closeSearch()},contentAlignment=Alignment.Center) {
                    Icon(Icons.Default.Close,"关闭搜索",tint=ink,modifier=Modifier.size(28.dp))
                }
            }
        }
        }
        }
    }
}

@Composable private fun SettingsGroup(entries:List<SettingEntry>,panel:Color,outline:Color,ink:Color,muted:Color) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(29.dp)).background(panel).border(1.dp,outline,RoundedCornerShape(29.dp))) {
        entries.forEachIndexed { i,e ->
            if(i>0) HorizontalDivider(color=outline)
            Row(Modifier.fillMaxWidth().heightIn(min=59.dp).clickable(onClick=e.action).padding(horizontal=17.dp,vertical=14.dp),verticalAlignment=Alignment.CenterVertically) {
                Icon(e.icon,null,tint=ink,modifier=Modifier.size(25.dp))
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(e.title,fontSize=17.sp,color=ink)
                    if(e.sub.isNotEmpty()) Text(e.sub,fontSize=13.sp,color=muted,modifier=Modifier.padding(top=3.dp))
                }
                if(e.trailing.isNotEmpty()) Text(e.trailing,fontSize=14.sp,color=muted,modifier=Modifier.padding(start=6.dp))
                Spacer(Modifier.width(7.dp))
                Icon(Icons.Default.KeyboardArrowRight,"进入",tint=muted,modifier=Modifier.size(20.dp))
            }
        }
    }
}
