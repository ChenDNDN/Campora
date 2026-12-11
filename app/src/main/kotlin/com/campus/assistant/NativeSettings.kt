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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.LocalBlurBackdrop
import io.github.neoruaa.glasmio.glass.progressiveBlurBackdrop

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
    importBackup:()->Unit,exportBackup:()->Unit,open:(String)->Unit,onBack:()->Unit,active:Boolean=true
) {
    var sectionStack by rememberSaveable { mutableStateOf(arrayListOf("")) }
    // Older saved navigation state may still refer to the removed campus subpage.
    LaunchedEffect(Unit) {
        if(sectionStack.any { it=="隐私说明" }) sectionStack=ArrayList(sectionStack.map { if(it=="隐私说明") "隐私政策" else it })
        if(sectionStack.lastOrNull()=="常用校区") sectionStack=ArrayList(sectionStack.dropLast(1).ifEmpty { listOf("","学校") })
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
    val design=LocalCampusDesign.current
    val glass=design==CampusDesignTheme.LIQUID_GLASS
    val stableSettingsBackdrop=if(glass) LocalGlassBackdrop.current else null
    val dark=LocalCampusDark.current
    val bg=if(glass) MaterialTheme.colorScheme.background else if(dark) Color.Black else Color.White
    val panel=if(glass) MaterialTheme.colorScheme.surface else if(dark) CampusPalette.darkControl else Color(0xFFF3F3F3)
    val outline=if(glass) MaterialTheme.colorScheme.outlineVariant else if(dark) CampusPalette.darkOutline else Color(0xFFE0E0E0)
    val ink=if(glass) MaterialTheme.colorScheme.onSurface else if(dark) CampusPalette.darkInk else Color(0xFF202020)
    val muted=if(glass) MaterialTheme.colorScheme.onSurfaceVariant else if(dark) CampusPalette.darkMuted else Color(0xFF6F6F6F)
    var themeConfirmation by remember { mutableStateOf<CampusDesignTheme?>(null) }
    var applyingTheme by remember { mutableStateOf(false) }
    fun back() {
        pendingInfoMenu=false
        pendingStack=null
        if(infoMenu.targetState) { infoMenu.targetState=false; return }
        if(glass && searching) { closeSearch();return }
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
    val auth={openSection("学校统一身份认证")}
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
            if(sectionStack.toList()==originStack) {
                val returnStack=originStack.dropLast(1)
                requestStack(when {
                    returnStack.lastOrNull()=="学校统一身份认证" -> returnStack
                    CampusSchools.isSelected(target) -> listOf("","学校")
                    else -> listOf("")
                })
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
            SettingEntry("学校",SettingsGlyphs.campus,trailing=selectedSchool.name,keywords="切换学校 选择学校 常用校区 北京邮电大学 天津科技大学"+if(selectedSchool.id=="bupt") " 实时教务查询 移动教务 课表 成绩 考试 空闲教室" else ""){if(hasSchool) openSection("学校") else openSchoolPicker()},
            SettingEntry("学校统一身份认证",SettingsGlyphs.identity,trailing=if(verifiedForSchool) "已认证" else "未认证",keywords="学工号 学号 姓名"){auth()}
        ),
        listOf(
            SettingEntry("常规",Icons.Default.Settings,keywords="触觉反馈 震动 振动 haptic 外观 主题 系统 深色 浅色 Liquid Glass Glasmio 液态玻璃 主题切换 应用图标 桌面图标 App Icon"){openSection("常规")},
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
        confirmInk=if(dark) Color(0xFFFF6969) else Color(0xFFCC3434),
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
        animationSpec=if(glass) androidx.compose.animation.core.spring(dampingRatio=.83f,stiffness=460f) else tween(240,easing=FastOutSlowInEasing),label="search opening"
    )
    val imeClosing=hadSoftIme && (imeTarget==0 && imeSource>0 || imeBottom<imePeak && imeTarget<=imeBottom)
    val searchExpansion=when {
        searching && imeClosing && keyboardExtent>0 -> minOf(openProgress,imeSearchExpansion(imeBottom,keyboardExtent))
        !searching && hadSoftIme -> 0f
        else -> openProgress
    }.coerceIn(0f,1f)
    CampusSettingsNavigation(sectionStack.toList(),::back,active) {
    Box(Modifier.fillMaxSize().background(bg)) {
        AnimatedContent(targetState=sectionStack.toList(),modifier=Modifier.fillMaxSize(),
            transitionSpec={
                val forward=targetState.size>initialState.size ||
                    (initialState.last()=="选择学校" && targetState.last()=="学校")
                val incoming=slideInHorizontally(tween(300)){if(forward) it/3 else -it/5}+fadeIn(tween(240))
                val outgoing=slideOutHorizontally(tween(260)){if(forward) -it/5 else it/3}+fadeOut(tween(210))
                (incoming togetherWith outgoing).using(SizeTransform(clip=true))
            },label="settings page") { stack ->
        val pageSection=stack.last()
        val schoolPicker=pageSection=="选择学校" || pageSection=="切换学校"
        Box(Modifier.fillMaxSize().background(bg)) {
        val pageListState=rememberCampusListState("settings/"+pageSection+if(pageSection.isEmpty() && query.isNotBlank()) "/search" else "")
        val indexScope=rememberCoroutineScope()
        CampusPageLayers(Modifier.fillMaxSize().then(if(glass) Modifier else Modifier.imePadding()),sampled={
        LazyColumn(
            Modifier.fillMaxSize().then(if(glass) Modifier.imePadding() else Modifier.spatialBlur(1f,top=true,bottomEnabled=keepSettingsBottomBlur(hasSearchBar=pageSection.isEmpty()))),
            state=pageListState,
            contentPadding=PaddingValues(start=16.dp,end=if(schoolPicker) 40.dp else 16.dp,top=safeTop+80.dp,
                bottom=safeBottom+if(pageSection.isEmpty() || schoolPicker || (pageSection=="学校统一身份认证" && hasSchool)) 105.dp else 24.dp),
            verticalArrangement=Arrangement.spacedBy(32.dp)
        ) {
            if(pageSection.isEmpty()) {
                items(displayed) { group -> SettingsGroup(group,panel,outline,ink,muted) }
            } else when(pageSection) {
                "账户" -> item { CampusAppAccountPage(vm.qqAccount,panel,outline,ink,muted,open,{openSection("隐私政策")}) }
                "学校统一身份认证" -> item {
                    if(!hasSchool) {
                        Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,
                            verticalArrangement=Arrangement.spacedBy(14.dp)) {
                            Text("请先选择学校",color=muted,fontSize=15.sp)
                            if(glass) CampusProminentButton(onClick={openSchoolPicker()},enabled=!schoolBusy) { Text("选择学校") }
                            else Button(onClick={openSchoolPicker()},modifier=Modifier.schoolAuthButtonSize(),shape=RoundedCornerShape(50),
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
                "认证错误码说明" -> {
                    schoolErrorGroups.forEach { (prefix,entries) ->
                        item(key="auth-error-group-"+prefix) {
                            Column(Modifier.fillMaxWidth().settingsCapsule(panel,outline)) {
                                entries.forEachIndexed { index,entry ->
                                    if(index>0) HorizontalDivider(Modifier.padding(horizontal=SettingsCapsule.horizontal),color=outline)
                                    Column(Modifier.fillMaxWidth().settingsRowHeight(large=true)
                                        .padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical)) {
                                        Text(entry.key,fontSize=16.sp,fontWeight=FontWeight.Medium,color=ink)
                                        Spacer(Modifier.height(5.dp))
                                        Text(entry.value,fontSize=14.sp,color=muted)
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
                        AccountCard(panel,outline) { SchoolListRow(selectedSchool,ink,showCheck=false) }
                    }
                    item(key="school-campus") {
                        key(selectedSchool.id) {
                            GeneralChoiceCapsule("常用校区",schoolCampus,availableCampuses,
                                panel,outline,ink,muted,enabled=hasSchool && !schoolBusy,
                                emptyLabel=campusLabel,onSelect={vm.campus(it)})
                        }
                    }
                    if(selectedSchool.id=="bupt") {
                        item(key="school-academic") {
                            AccountCard(panel,outline) {
                                Row(Modifier.fillMaxWidth().settingsRowHeight()
                                    .campusClickable(enabled=!schoolBusy) { openSection("实时教务查询") }
                                    .padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),
                                    verticalAlignment=Alignment.CenterVertically) {
                                    Text("实时教务查询",Modifier.weight(1f),fontSize=16.sp,color=ink)
                                    Icon(Icons.Default.KeyboardArrowRight,null,tint=muted,modifier=Modifier.size(22.dp))
                                }
                            }
                        }
                    }
                    item(key="change-school") {
                        if(glass) CampusProminentButton(onClick={openSchoolPicker()},enabled=!schoolBusy) { Text("切换学校") }
                        else Box(Modifier.fillMaxWidth().settingsCapsule(panel,outline).settingsRowHeight()
                            .campusClickable(enabled=!schoolBusy,role=Role.Button) { openSchoolPicker() },
                            contentAlignment=Alignment.Center) {
                            Text("切换学校",fontSize=16.sp,color=ink)
                        }
                    }
                }
                "常规" -> {
                    item(key="general-haptics") {
                        if(glass) CampusGlasmioHaptics(hapticsEnabled,vm::haptics)
                        else Row(Modifier.fillMaxWidth().settingsCapsule(panel,outline).settingsRowHeight()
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
                        GeneralChoiceCapsule("主题",design.id,
                            CampusDesignTheme.entries.map { it.id to it.label },
                            panel,outline,ink,muted,onSelect={ id ->
                                val next=CampusDesignTheme.fromId(id)
                                if(!applyingTheme && next!=design) themeConfirmation=next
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
                    val cardSurface=if(dark) Color(0xFF1C1C1C) else Color.White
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
                "实时教务查询" -> item {
                    val verified=identity
                    if(selectedSchool.id!="bupt") {
                        Text("当前移动教务接口仅适用于北京邮电大学。",color=muted)
                    } else if(verified==null || verified.schoolId!=selectedSchool.id) {
                        Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,
                            verticalArrangement=Arrangement.spacedBy(14.dp)) {
                            Text("请先完成学校统一身份认证",color=muted)
                            if(glass) CampusProminentButton(onClick=auth) { Text("前往学校统一身份认证") }
                            else Button(onClick=auth,modifier=Modifier.schoolAuthButtonSize(),
                                shape=RoundedCornerShape(50),
                                colors=ButtonDefaults.buttonColors(containerColor=ink,contentColor=bg)) {
                                Text("前往学校统一身份认证",fontSize=SchoolAuthButtonTextSize)
                            }
                        }
                    } else key(verified.studentId) {
                        MobileAcademicPage(verified.studentId,campus,panel,outline,ink,muted,open)
                    }
                }
                "隐私政策" -> item {
                    Column(verticalArrangement=Arrangement.spacedBy(14.dp)) {
                        Text("扫码仅在设备本地识别，不自动打开链接或上传识别结果。相机仅在扫码页面使用；旧版备份由你主动选择导入和导出。官方网页由系统浏览器独立处理。",color=ink,fontSize=15.sp)
                        Text("QQ 登录与第三方 SDK",fontSize=18.sp,fontWeight=FontWeight.SemiBold,color=ink)
                        Text(QQ_PRIVACY_SUMMARY,color=ink,fontSize=15.sp)
                        Text("QQ互联SDK隐私保护声明",color=ink,modifier=Modifier.campusClickable { open(QQ_PRIVACY_URL) },textDecoration=androidx.compose.ui.text.style.TextDecoration.Underline)
                        Text("登录信息仅保存在本机；可在账户页面退出登录或撤回 QQ SDK 授权。学校身份凭据不与 QQ 账户合并。当前不提供云同步。",color=muted,fontSize=14.sp)
                    }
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
                            AboutMenuRow("Campus Assistant Android 版",ink,muted,subtitle=BuildConfig.VERSION_NAME) {
                                openSection("Campus Assistant Android 版")
                            }
                        }
                    }
                }
                "使用条款" -> item {
                    Text("当前为原生迁移预览版。请仅使用本人学校账户及本人数据；学校服务的使用以学校官方规定为准。应用的部分功能尚未完成，请以学校官方系统公布的信息为准。",color=ink,fontSize=15.sp)
                }
                "Campus Assistant Android 版" -> item {
                    Column(Modifier.fillMaxWidth().settingsCapsule(panel,outline).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        Icon(painterResource(R.mipmap.ic_launcher_monochrome),
                            contentDescription="Campus Assistant 品牌标识",tint=if(dark) Color.White else Color.Black,
                            modifier=Modifier.size(64.dp))
                        Text("Campus Assistant",fontSize=23.sp,fontWeight=FontWeight.SemiBold,color=ink)
                        Text(BuildConfig.VERSION_NAME,color=muted)
                        Text("原生迁移预览版。学校身份认证实验接入；QQ 登录已接入客户端；实时同步、提醒、下载管理和自动升级数据迁移尚未完成。",color=muted,fontSize=14.sp)
                    }
                }
            }
        }
        },overlay={
        if(schoolPicker) {
            var pressedLetter by remember { mutableStateOf<Char?>(null) }
            val jump:(Char)->Unit={ letter ->
                val index=CampusSchools.groups.keys.indexOf(letter)
                if(index>=0) indexScope.launch { pageListState.scrollToItem(index+1) }
            }
            val latestJump by rememberUpdatedState(jump)
            Column(Modifier.align(Alignment.CenterEnd).padding(end=5.dp,top=safeTop+80.dp,bottom=safeBottom+100.dp)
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
                    val available=letter in CampusSchools.groups
                    val selected=pressedLetter==letter
                    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).semantics {
                        if(available) onClick(label="跳转到 "+letter) { jump(letter);true }
                    },contentAlignment=Alignment.Center) {
                        Box(Modifier.size(minOf(maxHeight,maxWidth,21.dp)).clip(CircleShape)
                            .background(if(selected) ink.copy(alpha=.16f) else Color.Transparent),
                            contentAlignment=Alignment.Center) {
                            Text(letter.toString(),fontSize=10.sp,color=if(selected || available) ink else muted.copy(alpha=.4f))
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
        if(glass && stableSettingsBackdrop!=null) Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding()) {
            CompositionLocalProvider(LocalGlassBackdrop provides stableSettingsBackdrop) {
                CampusGlasmioSettingsHeader(pageSection,{openSection("认证错误码说明")},
                    infoMenu.targetState && pageSection==section && active,
                    { expanded -> if(expanded) openInfoMenu() else infoMenu.targetState=false },
                    open,::openSection,active && pageSection==section)
            }
        } else Box(Modifier.align(Alignment.TopCenter).fillMaxWidth()
            .background(Brush.verticalGradient(listOf(bg,bg,bg.copy(alpha=0f))))
            .statusBarsPadding().height(80.dp).padding(horizontal=16.dp,vertical=10.dp)) {
            Box(Modifier.align(Alignment.TopStart).size(CampusHeaderButtonSize).campusShadow(CampusElevation.Floating,CampusHeaderCorner).clip(CircleShape).background(panel).campusClickable{back()},contentAlignment=Alignment.Center) {
                Icon(Icons.Default.ArrowBack,"返回",tint=ink,modifier=Modifier.size(26.dp))
            }
            if(pageSection!="Campus Assistant Android 版")
                Text(pageSection.ifBlank{"设置"},Modifier.align(Alignment.TopCenter).padding(top=13.dp),fontSize=18.sp,fontWeight=FontWeight.SemiBold,color=ink)
            if(pageSection=="学校统一身份认证") {
                Box(Modifier.align(Alignment.TopEnd).size(CampusHeaderButtonSize)
                    .campusShadow(CampusElevation.Floating,CampusHeaderCorner).clip(CircleShape)
                    .background(panel).campusClickable { openSection("认证错误码说明") },contentAlignment=Alignment.Center) {
                    Icon(Icons.Default.Info,"认证错误码说明",tint=ink,modifier=Modifier.size(25.dp))
                }
            }
            if(pageSection.isEmpty()) Box(Modifier.align(Alignment.TopEnd)) {
                Box(Modifier.size(CampusHeaderButtonSize).campusShadow(CampusElevation.Floating,CampusHeaderCorner).clip(CircleShape).background(panel).campusClickable{openInfoMenu()},contentAlignment=Alignment.Center) {
                    Icon(Icons.Default.Info,"应用菜单",tint=ink,modifier=Modifier.size(25.dp))
                }
                CampusOverflowMenu(infoMenu,belowTrigger=true,menuWidth=campusOverflowWidth(listOf("报告应用问题","帮助中心","使用条款","隐私政策","开源许可","Campus Assistant"),BuildConfig.VERSION_NAME)) {
                    FloatingMenuRow("报告应用问题",SettingsGlyphs.report,ink,first=true) { infoMenu.targetState=false;open("https://github.com/ChenDNDN/campus-assistant/issues") }
                    FloatingMenuRow("帮助中心",SettingsGlyphs.help,ink) { infoMenu.targetState=false;open("https://github.com/ChenDNDN/campus-assistant/blob/main/README.md") }
                    FloatingMenuRow("使用条款",SettingsGlyphs.terms,ink) { infoMenu.targetState=false;openSection("使用条款") }
                    FloatingMenuRow("隐私政策",SettingsGlyphs.shield,ink) { infoMenu.targetState=false;openSection("隐私政策") }
                    FloatingMenuRow("开源许可",SettingsGlyphs.code,ink) { infoMenu.targetState=false;openSection("开源许可") }
                    FloatingMenuRow("Campus Assistant",appIconVector,ink,BuildConfig.VERSION_NAME,brandLogo=true,last=true) { infoMenu.targetState=false;openSection("关于") }
                }
            }
        }
        if(schoolPicker) {
            val canConfirm=!schoolBusy && (pageSection=="切换学校" || CampusSchools.isSelected(schoolCandidate))
            val confirmFill=if(dark) Color(0xFF55C985) else Color(0xFF16834A)
            val confirmInk=if(dark) Color(0xFF102B1A) else Color.White
            val confirmActive=canConfirm || schoolBusy
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
                .padding(start=if(glass) 16.dp else 20.dp,end=if(glass) 16.dp else 20.dp,bottom=16.dp)) {
                if(glass) CampusProminentButton(onClick={confirmSchoolSelection()},enabled=canConfirm && pageSection==section,
                    tint=confirmFill) {
                    if(schoolBusy) CircularProgressIndicator(Modifier.size(20.dp),color=LocalContentColor.current,strokeWidth=2.dp)
                    else Text("确认")
                } else Box(Modifier.fillMaxWidth().height(48.dp).campusShadow(CampusElevation.Floating,24.dp)
                    .clip(RoundedCornerShape(50)).background(if(confirmActive) confirmFill else panel)
                    .campusClickable(enabled=canConfirm && pageSection==section,role=Role.Button) { confirmSchoolSelection() },
                    contentAlignment=Alignment.Center) {
                    if(schoolBusy) CircularProgressIndicator(Modifier.size(20.dp),color=confirmInk,strokeWidth=2.dp)
                    else Text("确认",fontSize=17.sp,color=if(canConfirm) confirmInk else muted.copy(alpha=.5f))
                }
            }
        }
        if(pageSection=="学校统一身份认证" && hasSchool && !imeMovingOrVisible) {
            Row(Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                .padding(bottom=24.dp),verticalAlignment=Alignment.CenterVertically) {
                Text("点击此处",Modifier.campusClickable(enabled=!schoolBusy,role=Role.Button) { openSchoolPicker() },
                    color=if(schoolBusy) muted else ink,fontSize=13.sp,
                    textDecoration=androidx.compose.ui.text.style.TextDecoration.Underline)
                Text("切换学校",fontSize=13.sp,color=muted)
            }
        }
        if(pageSection.isEmpty() && glass) {
            // Sample only the actual page layer; do not record the floating controls or keyboard.
            val pageBackdrop=LocalBlurBackdrop.current
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().imePadding()) {
                Box(Modifier.fillMaxWidth().height(112.dp+safeBottom)
                    .progressiveBlurBackdrop(pageBackdrop,active=true,alpha={1f},maxRadius=15.dp,bottomEdge=true))
            }
        }
        if(pageSection.isEmpty() && glass && stableSettingsBackdrop!=null) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal=16.dp,vertical=12.dp)) {
            CompositionLocalProvider(LocalGlassBackdrop provides stableSettingsBackdrop) {
                CampusGlasmioSearch(query,{query=it},searching,searchExpansion,{ next -> if(next) { searching=true;searchHadFocus=true;closeRequested=false;hadSoftIme=false;imePeak=0 } else closeSearch() },::closeSearch)
            }
        } else if(pageSection.isEmpty()) Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .background(Brush.verticalGradient(listOf(bg.copy(alpha=0f),bg.copy(alpha=0.78f),bg)))
            .navigationBarsPadding().padding(start=20.dp,end=20.dp,top=24.dp,bottom=16.dp),
            verticalAlignment=Alignment.CenterVertically) {
            Row(Modifier.weight(1f).height(48.dp)
                .campusShadow(CampusElevation.Floating,24.dp).clip(RoundedCornerShape(50)).background(panel)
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
                    }.clip(CircleShape).background(panel).border(1.dp,outline,CircleShape)
                    .clickable(enabled=searching && searchExpansion>0.8f && !closeRequested && pageSection==section,interactionSource=rememberCampusPressSource(),indication=null,role=Role.Button,onClick={closeSearch()}),contentAlignment=Alignment.Center) {
                    Icon(Icons.Default.Close,"收起键盘",tint=ink,modifier=Modifier.size(28.dp))
                }
            }
        }
        })
        }
        }
    }
    }
    themeConfirmation?.let { next ->
        SchoolConfirmationCard(title="切换主题？",message="确认后将切换为「"+next.label+"」主题，应用会自动重新启动。现有账户和数据不受影响。",
            confirmLabel="确认并重启",panel=panel,ink=ink,muted=muted,confirmInk=ink,
            onDismiss={if(!applyingTheme) themeConfirmation=null},onConfirm={
                if(!applyingTheme && activity!=null) {
                    applyingTheme=true
                    vm.setDesignTheme(next,onSaved={
                        themeConfirmation=null
                        restartCampusActivity(activity)
                    },onFailure={applyingTheme=false;themeConfirmation=null})
                }
            })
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

@Composable private fun SettingsGroup(entries:List<SettingEntry>,panel:Color,outline:Color,ink:Color,muted:Color) {
    if(LocalCampusDesign.current==CampusDesignTheme.LIQUID_GLASS) {
        io.github.neoruaa.glasmio.ui.GlasmioGroupedList {
            entries.forEachIndexed { i,e ->
                val tap=rememberCampusGlassHaptic()
                io.github.neoruaa.glasmio.ui.GlasmioListRow(title=e.title,subtitle=e.sub.ifBlank { null },detail=e.trailing.ifBlank { null },
                    leading={Icon(e.icon,null)},onClick={tap();e.action()},showTopSeparator=i>0,
                    trailing=if(e.checked!=null) { { io.github.neoruaa.glasmio.ui.GlasmioSwitch(e.checked,{tap();e.action()}) } } else null)
            }
        }
        return
    }
    Column(Modifier.fillMaxWidth().settingsCapsule(panel,outline)) {
        entries.forEachIndexed { i,e ->
            if(i>0) HorizontalDivider(color=outline)
            val actionModifier=if(e.checked!=null) Modifier.toggleable(
                value=e.checked,role=Role.Switch,interactionSource=rememberCampusPressSource(),
                indication=LocalIndication.current,onValueChange={e.action()}
            ) else Modifier.campusClickable(onClick=e.action)
            Row(Modifier.fillMaxWidth().settingsRowHeight(large=e.sub.isNotEmpty()).then(actionModifier).padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),verticalAlignment=Alignment.CenterVertically) {
                Icon(e.icon,null,tint=ink,modifier=Modifier.size(24.dp))
                Spacer(Modifier.width(16.dp))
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


/** Shared single-choice control for appearance, theme and school campus. */
@Composable private fun GeneralChoiceCapsule(label:String,selected:String,options:List<Pair<String,String>>,
    panel:Color,outline:Color,ink:Color,muted:Color,enabled:Boolean=true,emptyLabel:String="未选择",onSelect:(String)->Unit) {
    val selectable=enabled && options.isNotEmpty()
    if(LocalCampusDesign.current==CampusDesignTheme.LIQUID_GLASS) {
        CampusGlasmioChoice(label,selected,options,selectable,emptyLabel,onSelect)
        return
    }
    val menu=remember { MutableTransitionState(false) }
    LaunchedEffect(selectable) { if(!selectable) menu.targetState=false }
    val angle by animateFloatAsState(if(menu.targetState) 180f else 0f,
        animationSpec=tween(180,easing=FastOutSlowInEasing),label="choice chevron")
    Box(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().settingsCapsule(panel,outline).settingsRowHeight()
            .campusClickable(enabled=selectable,role=Role.Button) { menu.targetState=!menu.targetState }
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
            Column(Modifier.fillMaxWidth().padding(vertical=6.dp)) {
                options.forEach { (id,title) ->
                    Row(Modifier.fillMaxWidth().heightIn(min=46.dp)
                        .campusClickable(enabled=selectable,role=Role.Button) {
                            menu.targetState=false
                            if(id!=selected) onSelect(id)
                        }.padding(horizontal=20.dp,vertical=10.dp),
                        verticalAlignment=Alignment.CenterVertically) {
                        Text(title,Modifier.weight(1f),fontSize=16.sp,color=ink)
                        if(id==selected) Icon(Icons.Default.Check,"已选中",tint=ink,modifier=Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}
