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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

internal data class SettingEntry(val title:String,val icon:ImageVector?=null,val sub:String="",val trailing:String="",val keywords:String="",val checked:Boolean?=null,val action:()->Unit)

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun NativeSettings(
    data:JSONObject,mode:String,campus:String,appIcon:AppIconOption,hapticsEnabled:Boolean,vm:CampusViewModel,
    importBackup:()->Unit,exportBackup:()->Unit,open:(String)->Unit,onBack:()->Unit,active:Boolean=true,initialSection:String="",onSchoolRemoved:()->Unit
) {
    // School management is now a separate personal-tab flow, not a child of Settings.
    val schoolFlow=PersonalManagementNavigation.isSchoolPage(initialSection)
    val currentlyActive by rememberUpdatedState(active)
    val latestSchoolRemoved by rememberUpdatedState(onSchoolRemoved)
    var sectionStack by rememberSaveable(initialSection) { mutableStateOf(ArrayList(PersonalManagementNavigation.initialStack(initialSection))) }
    // Older saved navigation state may still refer to the removed campus subpage.
    LaunchedEffect(Unit) {
        if(sectionStack.any { it=="学校统一身份认证" || it=="实时教务查询" }) {
            val migrated=sectionStack.map { when(it) { "学校统一身份认证"->"统一身份认证"; "实时教务查询"->"教务查询";else->it } }
            sectionStack=ArrayList(if(migrated.getOrNull(1)=="统一身份认证") listOf("","学校")+migrated.drop(1) else migrated)
        }
        if(sectionStack.any { it=="隐私说明" }) sectionStack=ArrayList(sectionStack.map { if(it=="隐私说明") "隐私政策" else it })
        if(sectionStack.lastOrNull()=="常用校区") sectionStack=ArrayList(sectionStack.dropLast(1).ifEmpty { listOf("学校") })
        if(schoolFlow) {
            val restored=sectionStack.filter(PersonalManagementNavigation::isSchoolPage)
            sectionStack=ArrayList(restored.ifEmpty { PersonalManagementNavigation.initialStack(initialSection) })
        } else if(initialSection=="账户") {
            // The personal header opens a standalone account flow and returns to My.
            sectionStack=ArrayList(sectionStack.filter { it=="账户" || it=="隐私政策" }.ifEmpty { listOf("账户") })
        } else if(sectionStack.any(PersonalManagementNavigation::isSchoolPage)) {
            // A restored legacy Settings stack must not expose the removed school entry.
            sectionStack=arrayListOf("")
        }
    }
    val section=sectionStack.last()
    var pendingStack by remember { mutableStateOf<List<String>?>(null) }
    var pendingInfoMenu by remember { mutableStateOf(false) }
    val infoMenu=remember { MutableTransitionState(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    val activity=androidx.activity.compose.LocalActivity.current
    var iconConfirmation by remember { mutableStateOf<AppIconOption?>(null) }
    var applyingIcon by remember { mutableStateOf(false) }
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
    // Source can retain its pre-animation value after the keyboard has closed.
    // Current/target are the authoritative visible and destination insets.
    val imeMovingOrVisible=imeBottom>0 || imeTarget>0
    fun requestStack(value:List<String>) {
        if(value==sectionStack || pendingStack!=null) return
        pendingInfoMenu=false
        val waitForIme=imeMovingOrVisible || searching
        focusManager.clearFocus(force=true)
        keyboard?.hide()
        if(waitForIme) pendingStack=value else sectionStack=ArrayList(value)
    }
    fun openSection(value:String) {
        if(section!=value) requestStack(sectionStack+value)
    }
    fun openInfoMenu() {
        if(pendingStack!=null) return
        val waitForIme=imeMovingOrVisible || searching
        focusManager.clearFocus(force=true)
        keyboard?.hide()
        if(waitForIme) pendingInfoMenu=true else infoMenu.targetState=true
    }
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
    LaunchedEffect(pendingStack,pendingInfoMenu,imeBottom,imeSource,imeTarget) {
        if((pendingStack!=null || pendingInfoMenu) && imeBottom==0 && imeTarget==0) {
            // Wait through a settled frame so the outgoing page is not resized mid-transition.
            withFrameNanos { }
            if(searching) finishSearchClose()
            pendingStack?.let { sectionStack=ArrayList(it) }
            pendingStack=null
            if(pendingInfoMenu) infoMenu.targetState=true
            pendingInfoMenu=false
        }
    }
    LaunchedEffect(section) {
        if(section.isNotEmpty() && searching) {
            keyboard?.hide()
            finishSearchClose()
        }
    }
    val savedTabStyle by vm.designTheme.collectAsStateWithLifecycle()
    val design=savedTabStyle ?: CampusDesignTheme.CLASSIC
    val dark=LocalCampusDark.current
    val bg=if(dark) CampusPalette.darkBackground else Color.White
    val panel=if(dark) CampusPalette.darkCard else Color(0xFFF3F3F3)
    val floatingPanel=if(dark) CampusPalette.darkControl else panel
    val outline=if(dark) CampusPalette.darkOutline else Color(0xFFE0E0E0)
    val ink=if(dark) CampusPalette.darkInk else Color(0xFF202020)
    val muted=if(dark) CampusPalette.darkMuted else Color(0xFF6F6F6F)
    var applyingTheme by remember { mutableStateOf(false) }
    fun back() {
        pendingInfoMenu=false
        pendingStack=null
        if(infoMenu.targetState) { infoMenu.targetState=false; return }
        if(sectionStack.size>1) {
            // Pop exactly one actual page per event. The opaque IME backing
            // already protects the outgoing transition.
            focusManager.clearFocus(force=true)
            keyboard?.hide()
            if(searching) finishSearchClose()
            sectionStack=ArrayList(sectionStack.dropLast(1))
        } else {
            focusManager.clearFocus(force=true)
            keyboard?.hide()
            if(searching) finishSearchClose()
            onBack()
        }
    }
    BackHandler(enabled=active) { back() }
    val identity by vm.schoolIdentity.collectAsStateWithLifecycle()
    val schoolBusy by vm.schoolBusy.collectAsStateWithLifecycle()
    val schoolLoginSucceeded by vm.schoolLoginSucceeded.collectAsStateWithLifecycle()
    val tustSms by vm.tustSms.collectAsStateWithLifecycle()
    val tustMethod by vm.tustMethod.collectAsStateWithLifecycle()
    val schoolStatus by vm.schoolStatus.collectAsStateWithLifecycle()
    val schoolSessionState by vm.schoolSessionState.collectAsStateWithLifecycle()
    val selectedSchool by vm.selectedSchool.collectAsStateWithLifecycle()
    val auth={openSection("统一身份认证")}
    val schoolCampus by vm.schoolCampus.collectAsStateWithLifecycle()
    val verifiedForSchool=identity?.schoolId==selectedSchool.id
    val availableCampuses=CampusSchools.availableCampuses(selectedSchool.id)
    val hasSchool=CampusSchools.isSelected(selectedSchool.id)
    var schoolCandidate by rememberSaveable { mutableStateOf("none") }
    var confirmSchoolLogout by remember { mutableStateOf(false) }
    fun openSchoolPicker() {
        schoolCandidate=selectedSchool.id
        openSection(if(hasSchool) "切换学校" else "选择学校")
    }
    fun confirmSchoolSelection(confirmed:Boolean=false) {
        if(schoolBusy || section !in setOf("选择学校","切换学校")) return
        val target=schoolCandidate
        if(section=="选择学校" && !CampusSchools.isSelected(target)) return
        if(verifiedForSchool && target!=selectedSchool.id && !confirmed) {
            confirmSchoolLogout=true
            return
        }
        val originStack=sectionStack.toList()
        vm.selectSchool(target,confirmed,onDone={
            // Back cancels the picker UI; a late write must not reopen it.
            if(currentlyActive && sectionStack.toList()==originStack) {
                when(val destination=PersonalManagementNavigation.afterSchoolSelection(originStack,target)) {
                    is SchoolSelectionDestination.Home -> {
                        pendingStack=null
                        pendingInfoMenu=false
                        focusManager.clearFocus(force=true)
                        keyboard?.hide()
                        latestSchoolRemoved()
                    }
                    is SchoolSelectionDestination.Management -> requestStack(destination.stack)
                }
            }
        })
    }
    val campusLabel=if(!hasSchool) "请先选择学校" else availableCampuses.firstOrNull { it.first==schoolCampus }?.second ?: "未选择"
    // Keep drafts above AnimatedContent, only in this settings composition.
    // Each school's credentials are isolated; never use rememberSaveable for passwords.
    val loginDrafts=remember { mutableMapOf<String,SchoolLoginDraft>() }
    val loginDraft=remember(selectedSchool.id) { loginDrafts.getOrPut(selectedSchool.id) { SchoolLoginDraft() } }
    val qqState by vm.qqAccount.state.collectAsStateWithLifecycle()
    val groups=listOf(
        listOf(SettingEntry("账户",SettingsGlyphs.account,trailing=qqState.profile?.nickname?.ifBlank { "已登录" } ?: "未登录",keywords="QQ 登录 独立账户"){openSection("账户")}),
        listOf(
            SettingEntry("常规",Icons.Default.Settings,keywords="触觉反馈 震动 振动 haptic 外观 标签栏 系统 深色 浅色 Liquid Glass Glasmio 液态玻璃 经典 导航栏 应用图标 桌面图标 App Icon"){openSection("常规")},
            SettingEntry("通知",Icons.Default.Notifications,keywords="课程 上课 提醒 原子通知 实时通知 作业 考试 班车"){openSection("通知")},
            SettingEntry("权限管理",SettingsGlyphs.shield,keywords="相机 摄像头 授权 权限"){openSection("权限管理")}
        ),
        listOf(
            SettingEntry("数据管理",SettingsGlyphs.database,"备份导入与导出"){openSection("数据管理")}
        ),
        listOf(
            SettingEntry("关于",SettingsGlyphs.info){openSection("关于")}
        )
    )
    if(confirmSchoolLogout) SchoolConfirmationCard(
        title="退出认证并切换学校？",
        message=if(schoolCandidate=="none") "取消学校选择将退出当前学校认证。是否继续？" else "切换至"+CampusSchools.resolve(schoolCandidate).name+"将退出当前学校认证。是否继续？",
        confirmLabel="退出并切换",panel=panel,ink=ink,muted=muted,
        confirmInk=CampusDanger,
        onDismiss={confirmSchoolLogout=false},
        onConfirm={confirmSchoolLogout=false;confirmSchoolSelection(true)})
    val displayed=if(query.isBlank()) groups else {
        val found=groups.map { g -> g.filter { (it.title+" "+it.sub+" "+it.trailing+" "+it.keywords).contains(query.trim(),true) } }.filter{it.isNotEmpty()}
        val extra=buildList {
            if("导入旧版备份 数据管理".contains(query.trim(),true)) add(SettingEntry("导入旧版备份",SettingsGlyphs.download,action=importBackup))
            if("导出本机备份 数据管理".contains(query.trim(),true)) add(SettingEntry("导出本机备份",SettingsGlyphs.upload,action=exportBackup))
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
    Box(Modifier.fillMaxSize().background(bg)) {
        AnimatedContent(targetState=sectionStack.toList(),modifier=Modifier.fillMaxSize(),
            transitionSpec={
                val forward=targetState.size>initialState.size ||
                    (initialState.last()=="选择学校" && targetState.last()=="学校")
                val incoming=PageMotion.enter(forward)
                val outgoing=PageMotion.exit(forward)
                (incoming togetherWith outgoing).using(SizeTransform(clip=true))
            },label="settings page") { stack ->
        val pageSection=stack.last()
        val schoolPicker=pageSection=="选择学校" || pageSection=="切换学校"
        val errorPicker=pageSection=="认证错误码说明"
        val letterIndex=when {
            schoolPicker -> CampusSchools.groups.keys.withIndex().associate { it.value to it.index+1 }
            errorPicker -> schoolErrorIndex
            else -> emptyMap()
        }
        Box(Modifier.fillMaxSize().background(bg)) {
        val pageListState=rememberCampusListState("settings/"+pageSection+if(pageSection.isEmpty() && query.isNotBlank()) "/search" else "")
        val indexScope=rememberCoroutineScope()
        CampusPageLayers(Modifier.fillMaxSize().imePadding(),sampled={
        val legalAsset=when(pageSection) {
            "隐私政策" -> "privacy.html"
            "使用条款" -> "terms.html"
            "开源许可" -> "licenses.html"
            else -> null
        }
        if(legalAsset!=null) {
            LegalWebPage(legalAsset,dark,open,Modifier.fillMaxSize().padding(top=safeTop+80.dp,bottom=safeBottom))
        } else LazyColumn(
            Modifier.fillMaxSize().spatialBlur(1f,top=true,bottomEnabled=keepSettingsBottomBlur(hasSearchBar=pageSection.isEmpty())),
            state=pageListState,
            contentPadding=PaddingValues(start=16.dp,end=if(schoolPicker || errorPicker) 35.dp else 16.dp,top=safeTop+80.dp,
                bottom=safeBottom+if(pageSection.isEmpty() || schoolPicker) 105.dp else 24.dp),
            verticalArrangement=Arrangement.spacedBy(32.dp)
        ) {
            if(pageSection.isEmpty()) {
                items(displayed) { group -> SettingsGroup(group,panel,outline,ink,muted) }
            } else when(pageSection) {
                "账户" -> item { CampusAppAccountPage(vm.qqAccount,panel,outline,ink,muted,open,{openSection("隐私政策")}) }
                "统一身份认证" -> item(key="school-auth-form") {
                    // Fixed content spacing: never measure the footer against the IME viewport.
                    Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,
                        verticalArrangement=Arrangement.spacedBy(24.dp)) {
                    Column(Modifier.fillMaxWidth()) {
                    if(!hasSchool) {
                        Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,
                            verticalArrangement=Arrangement.spacedBy(14.dp)) {
                            Text("请先选择学校",color=muted,fontSize=15.sp)
                            Button(interactionSource=rememberCampusPressSource(),onClick={openSchoolPicker()},enabled=!schoolBusy,modifier=Modifier.schoolAuthButtonSize(),shape=RoundedCornerShape(50),
                                colors=ButtonDefaults.buttonColors(containerColor=ink,contentColor=bg)) {
                                Text("选择学校",fontSize=SchoolAuthButtonTextSize)
                            }
                        }
                    } else if(!verifiedForSchool || schoolLoginSucceeded) {
                        SchoolLoginPanel(vm,selectedSchool,schoolBusy,schoolLoginSucceeded,schoolStatus,bg,outline,ink,muted,tustSms,tustMethod,loginDraft)
                    } else {
                        SchoolIdentityPage(selectedSchool,identity,schoolSessionState,schoolBusy,schoolStatus,panel,outline,ink,muted,
                            onForget={vm.forgetSchoolIdentity()})
                    }
                    }
                    if(hasSchool) Box(
                        Modifier.heightIn(min=48.dp).clip(RoundedCornerShape(50))
                            .campusClickable(enabled=!schoolBusy && pageSection==section,role=Role.Button) { openSchoolPicker() }
                            .padding(horizontal=20.dp,vertical=12.dp),contentAlignment=Alignment.Center) {
                        Text("点击此处切换学校",color=if(schoolBusy) muted else ink,fontSize=13.sp)
                    }
                    }
                }
                "认证错误码说明" -> {
                    item(key="auth-error-intro") {
                        Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(9.dp)) {
                            Text("认证遇到问题？",fontSize=23.sp,fontWeight=FontWeight.SemiBold,color=ink)
                            Text("按右侧字母索引查找错误码，B 对应 BUPT，T 对应 TUST，A 对应通用错误。错误码用于定位认证阶段，不代表一定是密码错误。",fontSize=14.sp,color=muted)
                            val currentCode=schoolErrorCode(schoolStatus)
                            if(currentCode!=null) {
                                Column(Modifier.fillMaxWidth().settingsCapsule(panel,outline).padding(16.dp),
                                    verticalArrangement=Arrangement.spacedBy(7.dp)) {
                                    Text("当前错误",fontSize=13.sp,color=muted)
                                    Text(currentCode,fontSize=19.sp,fontWeight=FontWeight.SemiBold,color=ink)
                                    Text(schoolErrorCatalog.getValue(currentCode),fontSize=15.sp,color=ink)
                                    Text("处理建议："+schoolErrorAdvice(currentCode),fontSize=14.sp,color=muted)
                                }
                            }
                            Text("反馈时只需提供错误码、学校和发生步骤。请勿发送学工号、密码、验证码、票据或完整登录链接。",fontSize=13.sp,color=muted)
                        }
                    }
                    schoolErrorSections.forEach { group ->
                        item(key="auth-error-group-"+group.id) {
                            Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(9.dp)) {
                                val letter=group.codes.first().first()
                                if(schoolErrorIndex[letter]==schoolErrorSections.indexOf(group)+1)
                                    Text(letter.toString(),fontSize=14.sp,color=muted,modifier=Modifier.padding(horizontal=SettingsCapsule.horizontal))
                                Text(group.title,fontSize=17.sp,fontWeight=FontWeight.SemiBold,color=ink,
                                    modifier=Modifier.padding(horizontal=SettingsCapsule.horizontal))
                                Text(group.summary,fontSize=13.sp,color=muted,
                                    modifier=Modifier.padding(horizontal=SettingsCapsule.horizontal))
                                Column(Modifier.fillMaxWidth().settingsCapsule(panel,outline)) {
                                    group.codes.forEachIndexed { index,code ->
                                        if(index>0) HorizontalDivider(Modifier.padding(horizontal=SettingsCapsule.horizontal),color=outline)
                                        Column(Modifier.fillMaxWidth().padding(horizontal=SettingsCapsule.horizontal,vertical=14.dp),
                                            verticalArrangement=Arrangement.spacedBy(5.dp)) {
                                            Text(code,fontSize=16.sp,fontWeight=FontWeight.SemiBold,color=ink)
                                            Text(schoolErrorCatalog.getValue(code),fontSize=14.sp,color=ink)
                                            Text("处理建议："+schoolErrorAdvice(code),fontSize=13.sp,color=muted)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                "选择学校","切换学校" -> {
                    item(key="school-none") {
                        SchoolSelectionPage(null,listOf(CampusSchools.none),schoolCandidate,schoolBusy,panel,outline,ink,muted,
                            onSelect={ schoolCandidate=it })
                    }
                    CampusSchools.groups.entries.forEach { (letter,schools) ->
                        item(key="school-"+letter) {
                            SchoolSelectionPage(letter,schools,schoolCandidate,schoolBusy,panel,outline,ink,muted,
                                onSelect={ schoolCandidate=it })
                        }
                    }
                }
                "学校" -> {
                    item(key="selected-school") {
                        SchoolHorizontalIdentity(selectedSchool,ink,muted)
                    }
                    item(key="school-identity") {
                        AccountCard(panel,outline) {
                            Row(Modifier.fillMaxWidth().settingsRowHeight()
                                .campusClickable(enabled=hasSchool && !schoolBusy,role=Role.Button) { auth() }
                                .padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),
                                verticalAlignment=Alignment.CenterVertically) {
                                Text("统一身份认证",Modifier.weight(1f),fontSize=16.sp,color=ink)
                                Text(if(verifiedForSchool) "已认证" else "未认证",fontSize=14.sp,color=muted)
                                Spacer(Modifier.width(7.dp))
                                Icon(Icons.Default.KeyboardArrowRight,null,tint=muted,modifier=Modifier.size(22.dp))
                            }
                        }
                    }
                    if(selectedSchool.id=="bupt") {
                        item(key="school-academic") {
                            AccountCard(panel,outline) {
                                Row(Modifier.fillMaxWidth().settingsRowHeight()
                                    .campusClickable(enabled=!schoolBusy) { openSection("教务查询") }
                                    .padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),
                                    verticalAlignment=Alignment.CenterVertically) {
                                    Text("教务查询",Modifier.weight(1f),fontSize=16.sp,color=ink)
                                    Icon(Icons.Default.KeyboardArrowRight,null,tint=muted,modifier=Modifier.size(22.dp))
                                }
                            }
                        }
                    }
                    item(key="school-campus") {
                        key(selectedSchool.id) {
                            GeneralChoiceCapsule("常用校区",schoolCampus,availableCampuses,
                                panel,outline,ink,muted,enabled=hasSchool && !schoolBusy,
                                emptyLabel=campusLabel,onSelect={vm.campus(it)})
                        }
                    }
                    item(key="change-school") {
                        Box(Modifier.fillMaxWidth().settingsCapsule(panel,outline).settingsRowHeight()
                            .campusClickable(enabled=!schoolBusy,role=Role.Button) { openSchoolPicker() },
                            contentAlignment=Alignment.Center) {
                            Text("切换学校",fontSize=16.sp,color=ink)
                        }
                    }
                }
                "常规" -> {
                    item(key="general-haptics") {
                        Row(Modifier.fillMaxWidth().settingsCapsule(panel,outline).settingsRowHeight()
                            .toggleable(value=hapticsEnabled,role=Role.Switch,interactionSource=rememberCampusPressSource(),
                                indication=LocalIndication.current,onValueChange={vm.haptics(it)})
                            .padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),
                            verticalAlignment=Alignment.CenterVertically) {
                            Text("触觉反馈",Modifier.weight(1f),fontSize=16.sp,color=ink)
                            CampusToggle(hapticsEnabled)
                        }
                    }
                    item(key="general-appearance") {
                        GeneralChoiceCapsule("外观",mode,
                            listOf("system" to "系统","light" to "浅色","dark" to "深色"),
                            panel,outline,ink,muted,onSelect={vm.theme(it)})
                    }
                    item(key="general-navigation") {
                        GeneralChoiceCapsule("标签栏",design.id,
                            CampusDesignTheme.entries.map { it.id to it.label },
                            panel,outline,ink,muted,onSelect={ id ->
                                val next=CampusDesignTheme.fromId(id)
                                if(!applyingTheme && next!=design) {
                                    applyingTheme=true
                                    vm.setDesignTheme(next,onSaved={applyingTheme=false},onFailure={applyingTheme=false})
                                }
                            })
                    }
                    item(key="general-icon") {
                        AccountCard(panel,outline) {
                            Row(Modifier.fillMaxWidth().settingsRowHeight().campusClickable { openSection("应用图标") }
                                .padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),
                                verticalAlignment=Alignment.CenterVertically) {
                                Text("应用图标",Modifier.weight(1f),fontSize=16.sp,color=ink)
                                Text(appIcon.label,fontSize=14.sp,color=muted)
                                Spacer(Modifier.width(7.dp))
                                Icon(Icons.Default.KeyboardArrowRight,"进入",tint=muted,modifier=Modifier.size(20.dp))
                            }
                        }
                    }
                }
                "应用图标" -> item {
                    val cardSurface=if(dark) CampusPalette.darkCard else Color.White
                    Column(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().settingsCapsule(panel,outline).padding(16.dp)) {
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                                AppIconOption.entries.forEach { option ->
                                    val selected=appIcon==option
                                    val borderColor by animateColorAsState(if(selected) ink else outline,label="iconOptionBorder")
                                    Column(
                                        Modifier.weight(1f)
                                            .clip(RoundedCornerShape(22.dp))
                                            .background(cardSurface)
                                            .border(if(selected) 2.dp else 1.dp,borderColor,RoundedCornerShape(22.dp))
                                            .campusClickable(enabled=!applyingIcon) {
                                                if(option!=appIcon) iconConfirmation=option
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
                            "切换图标需要退出应用。确认后将关闭 Campus Assistant，请从桌面重新打开。",
                            color=muted,fontSize=13.sp,modifier=Modifier.padding(horizontal=6.dp)
                        )
                    }
                }
                "权限管理" -> item { PermissionManagement() }
                "通知" -> item { ReminderSettings(vm,panel,outline,ink,muted) }
                "教务查询" -> item {
                    val verified=identity
                    if(selectedSchool.id!="bupt") {
                        Text("当前移动教务接口仅适用于北京邮电大学。",color=muted)
                    } else if(verified==null || verified.schoolId!=selectedSchool.id) {
                        Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,
                            verticalArrangement=Arrangement.spacedBy(14.dp)) {
                            Text("请先完成统一身份认证",color=muted)
                            Button(interactionSource=rememberCampusPressSource(),onClick=auth,modifier=Modifier.schoolAuthButtonSize(),
                                shape=RoundedCornerShape(50),
                                colors=ButtonDefaults.buttonColors(containerColor=ink,contentColor=bg)) {
                                Text("前往统一身份认证",fontSize=SchoolAuthButtonTextSize)
                            }
                        }
                    } else key(verified.studentId) {
                        MobileAcademicPage(vm.mobileAcademic,verified.studentId,campus,bg,panel,outline,ink,muted)
                    }
                }
                "数据管理" -> item {
                    SettingsGroup(listOf(
                        SettingEntry("导入旧版备份",SettingsGlyphs.download,"支持 schemaVersion 1",action=importBackup),
                        SettingEntry("导出本机备份",SettingsGlyphs.upload,"包含个人数据，请妥善保存",action=exportBackup)
                    ),panel,outline,ink,muted)
                }
                "关于" -> {
                    item {
                        Column(Modifier.fillMaxWidth().settingsCapsule(panel,outline)) {
                            AboutMenuRow("帮助中心",ink,muted,external=true) { open("https://github.com/ChenDNDN/campus-assistant/blob/main/README.md") }
                            HorizontalDivider(color=outline)
                            AboutMenuRow("使用条款",ink,muted) { openSection("使用条款") }
                            HorizontalDivider(color=outline)
                            AboutMenuRow("隐私政策",ink,muted) { openSection("隐私政策") }
                            HorizontalDivider(color=outline)
                            AboutMenuRow("开源许可",ink,muted) { openSection("开源许可") }
                        }
                    }
                    item {
                        Column(Modifier.fillMaxWidth().settingsCapsule(panel,outline)) {
                            AboutMenuRow("Campus Assistant Android 版",ink,muted,subtitle="Version "+BuildConfig.VERSION_NAME) {
                                openSection("Campus Assistant Android 版")
                            }
                        }
                    }
                }
                "Campus Assistant Android 版" -> item {
                    Column(Modifier.fillMaxWidth().padding(horizontal=20.dp).padding(top=52.dp,bottom=28.dp),
                        horizontalAlignment=Alignment.CenterHorizontally) {
                        Icon(painterResource(R.mipmap.ic_launcher_monochrome),
                            contentDescription="Campus Assistant 品牌标识",tint=ink,
                            modifier=Modifier.size(96.dp))
                        Spacer(Modifier.height(22.dp))
                        Text("Campus Assistant",fontSize=26.sp,lineHeight=32.sp,fontWeight=FontWeight.SemiBold,
                            color=ink,textAlign=TextAlign.Center)
                        Spacer(Modifier.height(7.dp))
                        Text("Version "+BuildConfig.VERSION_NAME,fontSize=14.sp,color=muted,textAlign=TextAlign.Center)
                        Spacer(Modifier.height(25.dp))
                        Text("让校园生活更简单。",fontSize=17.sp,lineHeight=24.sp,fontWeight=FontWeight.Medium,
                            color=ink,textAlign=TextAlign.Center)
                        Spacer(Modifier.height(10.dp))
                        Text("Campus Assistant 是一款独立开发的校园助手，集学校身份认证、课程表、教务查询与校园服务于一体。支持多学校业务框架，按学校提供已接入的功能，让日常学习与校园生活更加便捷。",
                            color=muted,fontSize=14.sp,lineHeight=23.sp,textAlign=TextAlign.Center)
                    }
                }
            }
        }
        },overlay={
        if(schoolPicker || errorPicker) {
            var pressedLetter by remember { mutableStateOf<Char?>(null) }
            val jump:(Char)->Unit={ letter ->
                letterIndex[letter]?.let { index -> indexScope.launch { pageListState.scrollToItem(index) } }
            }
            val latestJump by rememberUpdatedState(jump)
            val indexTop=safeTop+80.dp
            val indexBottom=safeBottom+if(schoolPicker) 100.dp else 24.dp
            val currentLetter=pressedLetter
            if(currentLetter!=null) BoxWithConstraints(Modifier.align(Alignment.CenterEnd)
                .padding(end=37.dp,top=indexTop,bottom=indexBottom).width(66.dp).fillMaxHeight()) {
                // Allow the bubble to extend into the padding at A/Z so its tip stays on the letter.
                val center=maxHeight*((currentLetter-'A'+.5f)/26f)
                Box(Modifier.offset(y=center-27.5.dp).size(66.dp,55.dp)) {
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        val unit=size.height/55f
                        val path=androidx.compose.ui.graphics.Path().apply {
                            moveTo(27.5f*unit,0f)
                            cubicTo(43f*unit,0f,49f*unit,13f*unit,57f*unit,21f*unit)
                            quadraticTo(60f*unit,24f*unit,65f*unit,26.4f*unit)
                            quadraticTo(67f*unit,27.5f*unit,65f*unit,28.6f*unit)
                            quadraticTo(60f*unit,31f*unit,57f*unit,34f*unit)
                            cubicTo(49f*unit,42f*unit,43f*unit,55f*unit,27.5f*unit,55f*unit)
                            cubicTo(-9.2f*unit,55f*unit,-9.2f*unit,0f,27.5f*unit,0f)
                            close()
                        }
                        drawPath(path,if(dark) Color(0xFF525252) else Color(0xFF8B8B8B))
                    }
                    Box(Modifier.size(55.dp),contentAlignment=Alignment.Center) {
                        Text(currentLetter.toString(),fontSize=28.sp,lineHeight=32.sp,maxLines=1,
                            fontWeight=FontWeight.Medium,color=Color.White)
                    }
                }
            }
            Column(Modifier.align(Alignment.CenterEnd).padding(end=1.dp,top=indexTop,bottom=indexBottom)
                .width(29.dp).fillMaxHeight()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down=awaitFirstDown(requireUnconsumed=false,pass=PointerEventPass.Initial)
                        fun choose(y:Float) {
                            if(size.height<=0) return
                            val letter='A'+(y/size.height*26f).toInt().coerceIn(0,25)
                            if(pressedLetter!=letter) {
                                pressedLetter=letter
                                latestJump(letter)
                            }
                        }
                        down.consume();choose(down.position.y)
                        try {
                            while(true) {
                                val event=awaitPointerEvent(PointerEventPass.Initial)
                                val change=event.changes.firstOrNull { it.id==down.id }?:break
                                change.consume()
                                if(!change.pressed) break
                                choose(change.position.y)
                            }
                        } finally { pressedLetter=null }
                    }
                },horizontalAlignment=Alignment.CenterHorizontally) {
                ('A'..'Z').forEach { letter ->
                    val available=letter in letterIndex
                    val selected=pressedLetter==letter
                    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).semantics {
                        if(available) onClick(label="跳转到 "+letter) { jump(letter);true }
                    },contentAlignment=Alignment.Center) {
                        Box(Modifier.size(minOf(maxHeight,maxWidth,21.dp)).clip(CircleShape)
                            .background(if(selected) Color(0xFF07C160) else Color.Transparent),
                            contentAlignment=Alignment.Center) {
                            Text(letter.toString(),fontSize=10.sp,color=if(selected) Color.White else if(available) ink else muted.copy(alpha=.4f))
                        }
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
            Box(Modifier.align(Alignment.TopStart).headerDisc(floatingPanel){back()},contentAlignment=Alignment.Center) {
                Icon(Icons.Default.ArrowBack,"返回",tint=ink,modifier=Modifier.size(26.dp))
            }
            if(pageSection!="Campus Assistant Android 版")
                Text(pageSection.ifBlank{"设置"},Modifier.align(Alignment.TopCenter).padding(top=13.dp),fontSize=18.sp,fontWeight=FontWeight.SemiBold,color=ink)
            if(pageSection=="统一身份认证") {
                Box(Modifier.align(Alignment.TopEnd).headerDisc(floatingPanel) { openSection("认证错误码说明") },contentAlignment=Alignment.Center) {
                    Icon(Icons.Default.Info,"认证错误码说明",tint=ink,modifier=Modifier.size(25.dp))
                }
            }
            if(pageSection.isEmpty()) Box(Modifier.align(Alignment.TopEnd)) {
                Box(Modifier.headerDisc(floatingPanel){openInfoMenu()},contentAlignment=Alignment.Center) {
                    Icon(Icons.Default.Info,"应用菜单",tint=ink,modifier=Modifier.size(25.dp))
                }
                CampusOverflowMenu(infoMenu,belowTrigger=true,menuWidth=campusOverflowWidth(listOf("报告应用问题","帮助中心","使用条款","隐私政策","开源许可"))) {
                    FloatingMenuRow("报告应用问题",SettingsGlyphs.report,ink,first=true) { infoMenu.targetState=false;open("https://github.com/ChenDNDN/campus-assistant/issues") }
                    FloatingMenuRow("帮助中心",SettingsGlyphs.help,ink) { infoMenu.targetState=false;open("https://github.com/ChenDNDN/campus-assistant/blob/main/README.md") }
                    FloatingMenuRow("使用条款",SettingsGlyphs.terms,ink) { infoMenu.targetState=false;openSection("使用条款") }
                    FloatingMenuRow("隐私政策",SettingsGlyphs.shield,ink) { infoMenu.targetState=false;openSection("隐私政策") }
                    FloatingMenuRow("开源许可",SettingsGlyphs.code,ink,last=true) { infoMenu.targetState=false;openSection("开源许可") }
                }
            }
        }
        if(schoolPicker) {
            val canConfirm=!schoolBusy && (pageSection=="切换学校" || CampusSchools.isSelected(schoolCandidate))
            val confirmFill=if(dark) Color(0xFF55C985) else Color(0xFF16834A)
            val confirmInk=if(dark) Color(0xFF102B1A) else Color.White
            val confirmActive=canConfirm || schoolBusy
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
                .padding(start=20.dp,end=20.dp,bottom=16.dp)) {
                Box(Modifier.fillMaxWidth().height(48.dp).campusShadow(CampusElevation.Floating,24.dp)
                    .clip(RoundedCornerShape(50)).background(if(confirmActive) confirmFill else panel)
                    .campusClickable(enabled=canConfirm && pageSection==section,role=Role.Button) { confirmSchoolSelection() },
                    contentAlignment=Alignment.Center) {
                    if(schoolBusy) CircularProgressIndicator(Modifier.size(20.dp),color=confirmInk,strokeWidth=2.dp)
                    else Text("确认",fontSize=17.sp,color=if(canConfirm) confirmInk else muted.copy(alpha=.5f))
                }
            }
        }
        if(pageSection.isEmpty()) Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .background(Brush.verticalGradient(listOf(bg.copy(alpha=0f),bg.copy(alpha=0.78f),bg)))
            .navigationBarsPadding().padding(start=20.dp,end=20.dp,top=24.dp,bottom=16.dp),
            verticalAlignment=Alignment.CenterVertically) {
            Row(Modifier.weight(1f).height(48.dp)
                .campusShadow(CampusElevation.Floating,24.dp).clip(RoundedCornerShape(50)).background(floatingPanel)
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
                Modifier.width(60.dp*searchExpansion).height(48.dp).clip(RoundedCornerShape(50)),
                contentAlignment=Alignment.CenterEnd
            ) {
                Box(Modifier.requiredSize(48.dp).graphicsLayer {
                        alpha=searchExpansion
                        scaleX=0.85f+0.15f*searchExpansion
                        scaleY=0.85f+0.15f*searchExpansion
                    }.clip(CircleShape).background(floatingPanel).border(1.dp,outline,CircleShape)
                    .clickable(enabled=searching && searchExpansion>0.8f && !closeRequested && pageSection==section,interactionSource=rememberCampusPressSource(),indication=null,role=Role.Button,onClick={closeSearch()}),contentAlignment=Alignment.Center) {
                    Icon(Icons.Default.Close,"收起键盘",tint=ink,modifier=Modifier.size(28.dp))
                }
            }
        }
        })
        }
        }
    }
    iconConfirmation?.let { option ->
        SchoolConfirmationCard(
            title="切换应用图标？",
            message="将切换为「"+option.label+"」图标，并关闭 Campus Assistant。请从桌面重新打开应用。",
            confirmLabel="确认并退出",panel=panel,ink=ink,muted=muted,confirmInk=ink,
            onDismiss={iconConfirmation=null},
            onConfirm={
                iconConfirmation=null
                applyingIcon=true
                vm.appIcon(option,onSaved={
                    applyingIcon=false
                    activity?.finishAndRemoveTask()
                },onFailure={applyingIcon=false})
            })
    }
}

@Composable private fun AboutMenuRow(label:String,ink:Color,muted:Color,external:Boolean=false,subtitle:String="",onClick:()->Unit) {
    Row(Modifier.fillMaxWidth().settingsRowHeight(large=subtitle.isNotEmpty()).campusClickable(onClick=onClick)
        .padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label,fontSize=16.sp,color=ink)
            if(subtitle.isNotEmpty()) Text(subtitle,fontSize=13.sp,color=muted,modifier=Modifier.padding(top=3.dp))
        }
        Spacer(Modifier.width(8.dp))
        if(external) Text("↗",fontSize=22.sp,color=muted,fontWeight=FontWeight.Medium)
        else Icon(Icons.Default.KeyboardArrowRight,"进入",tint=muted,modifier=Modifier.size(22.dp))
    }
}

@Composable internal fun SettingsGroup(entries:List<SettingEntry>,panel:Color,outline:Color,ink:Color,muted:Color) {
    Column(Modifier.fillMaxWidth().settingsCapsule(panel,outline)) {
        entries.forEachIndexed { i,e ->
            if(i>0) HorizontalDivider(color=outline)
            val actionModifier=if(e.checked!=null) Modifier.toggleable(
                value=e.checked,role=Role.Switch,interactionSource=rememberCampusPressSource(),
                indication=LocalIndication.current,onValueChange={e.action()}
            ) else Modifier.campusClickable(onClick=e.action)
            Row(Modifier.fillMaxWidth().settingsRowHeight(large=e.sub.isNotEmpty()).then(actionModifier).padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),verticalAlignment=Alignment.CenterVertically) {
                if(e.icon!=null) {
                    Icon(e.icon,null,tint=ink,modifier=Modifier.size(24.dp))
                    Spacer(Modifier.width(16.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(e.title,fontSize=16.sp,color=ink)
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


/** Shared single-choice control for appearance, tab bar and school campus. */
@Composable internal fun GeneralChoiceCapsule(label:String,selected:String,options:List<Pair<String,String>>,
    panel:Color,outline:Color,ink:Color,muted:Color,enabled:Boolean=true,emptyLabel:String="未选择",onSelect:(String)->Unit) {
    val selectable=enabled && options.isNotEmpty()
    val menu=remember { MutableTransitionState(false) }
    LaunchedEffect(selectable) { if(!selectable) menu.targetState=false }
    val angle by animateFloatAsState(if(menu.targetState) 180f else 0f,
        animationSpec=tween(180,easing=FastOutSlowInEasing),label="choice chevron")
    val triggerSource=rememberCampusPressSource()
    val triggerPressed by triggerSource.collectIsPressedAsState()
    val shade=(if(LocalCampusDark.current) Color.White else Color.Black).copy(alpha=.10f)
    Box(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().settingsCapsule(panel,outline).settingsRowHeight()
            .background(if(triggerPressed && selectable) shade else Color.Transparent)
            .clickable(enabled=selectable,role=Role.Button,interactionSource=triggerSource,indication=null) { menu.targetState=!menu.targetState }
            .padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),
            verticalAlignment=Alignment.CenterVertically) {
            Text(label,Modifier.weight(1f),fontSize=16.sp,color=ink)
            Text(options.firstOrNull { it.first==selected }?.second ?: emptyLabel,
                fontSize=14.sp,color=muted)
            Spacer(Modifier.width(7.dp))
            Icon(Icons.Default.KeyboardArrowDown,if(menu.targetState) "收起" else "展开",
                tint=muted,modifier=Modifier.size(20.dp).graphicsLayer { rotationZ=angle })
        }
        CampusOverflowMenu(menu,belowTrigger=true,menuWidth=196.dp) {
            Column(Modifier.fillMaxWidth()) {
                options.forEachIndexed { index,(id,title) ->
                    val source=rememberCampusPressSource()
                    val pressed by source.collectIsPressedAsState()
                    val top=if(index==0) 6.dp else 0.dp
                    val bottom=if(index==options.lastIndex) 6.dp else 0.dp
                    val interactive=selectable && menu.targetState && menu.isIdle
                    Row(Modifier.fillMaxWidth().heightIn(min=46.dp+top+bottom)
                        .background(if(pressed && interactive) shade else Color.Transparent)
                        .clickable(enabled=interactive,role=Role.Button,interactionSource=source,indication=null) {
                            menu.targetState=false
                            if(id!=selected) onSelect(id)
                        }.padding(top=top,bottom=bottom).padding(horizontal=20.dp,vertical=10.dp),
                        verticalAlignment=Alignment.CenterVertically) {
                        Text(title,Modifier.weight(1f),fontSize=16.sp,color=ink)
                        if(id==selected) Icon(Icons.Default.Check,"已选中",tint=ink,modifier=Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}
