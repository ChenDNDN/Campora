package cn.campora.app.feature.settings

import cn.campora.app.school.bupt.*
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.foundation.lazy.rememberLazyListState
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
import cn.campora.app.BuildConfig
import cn.campora.app.data.*
import cn.campora.app.design.*
import cn.campora.app.feature.account.*
import cn.campora.app.feature.home.*
import cn.campora.app.feature.scanner.*
import cn.campora.app.motion.*
import cn.campora.app.navigation.*
import cn.campora.app.reminder.*
import cn.campora.app.school.*

internal data class SettingEntry(val title:String,val icon:ImageVector?=null,val sub:String="",val trailing:String="",val keywords:String="",val checked:Boolean?=null,val action:()->Unit)

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun NativeSettings(
    data:JSONObject,mode:String,campus:String,appIcon:AppIconOption,hapticsEnabled:Boolean,vm:CampusViewModel,
    importBackup:()->Unit,exportBackup:()->Unit,open:(String)->Unit,onBack:()->Unit,active:Boolean=true,initialSection:String="",sectionStack:List<String>,onSectionStackChange:(List<String>)->Unit,
    motion:CampusMotionController,onSchoolRemoved:()->Unit,onHeaderBinding:(SettingsHeaderBinding?)->Unit,
    onOpenAuthFlow:()->Unit={},onAccountLoggedOut:()->Unit={}
) {
    // School management is now a separate personal-tab flow, not a child of Settings.
    val schoolFlow=PersonalManagementNavigation.isSchoolPage(initialSection)
    val currentlyActive by rememberUpdatedState(active)
    val latestSchoolRemoved by rememberUpdatedState(onSchoolRemoved)
    val changeStack by rememberUpdatedState(onSectionStackChange)
    // Older saved navigation state may still refer to the removed campus subpage.
    LaunchedEffect(Unit) {
        if(sectionStack.any { it=="学校统一身份认证" || it=="实时教务查询" }) {
            val migrated=sectionStack.map { when(it) { "学校统一身份认证"->"统一身份认证"; "实时教务查询"->"教务查询";else->it } }
            changeStack(if(migrated.getOrNull(1)=="统一身份认证") listOf("","学校")+migrated.drop(1) else migrated)
        }
        if(sectionStack.any { it=="隐私说明" }) changeStack(sectionStack.map { if(it=="隐私说明") "隐私政策" else it })
        if(sectionStack.any { it=="账户" }) changeStack(sectionStack.map { if(it=="账户") "账户与安全" else it })
        if(sectionStack.lastOrNull()=="常用校区") changeStack(sectionStack.dropLast(1).ifEmpty { listOf("学校") })
        if(schoolFlow) {
            val restored=sectionStack.filter(PersonalManagementNavigation::isSchoolPage)
            changeStack(restored.ifEmpty { PersonalManagementNavigation.initialStack(initialSection) })
        } else if(initialSection=="账户与安全" || initialSection=="账户") {
            // The personal header opens a standalone account flow and returns to My.
            changeStack(sectionStack.map { if(it=="账户") "账户与安全" else it }.filter { it=="账户与安全" || it=="隐私政策" }.ifEmpty { listOf("账户与安全") })
        } else if(initialSection=="编辑资料") {
            changeStack(sectionStack.filter { it=="编辑资料" }.ifEmpty { listOf("编辑资料") })
        } else if(sectionStack.any(PersonalManagementNavigation::isSchoolPage)) {
            // A restored legacy Settings stack must not expose the removed school entry.
            changeStack(listOf(""))
        }
    }
    val section=sectionStack.last()
    var pendingStack by remember { mutableStateOf<List<String>?>(null) }
    var pendingInfoMenu by remember { mutableStateOf(false) }
    val infoEligible=active && section.isEmpty() && !motion.busy
    val infoMenu=remember(infoEligible) { CampusOverflowSelection() }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    val activity=androidx.activity.compose.LocalActivity.current
    val scrollAtTop=remember { mutableStateMapOf<String,Boolean>() }
    val dailyChannels by vm.dailyChannels.collectAsStateWithLifecycle()
    val cloudMeta by vm.cloud.state.collectAsStateWithLifecycle()
    var updateDialog by remember { mutableStateOf<CamporaAppVersionInfo?>(null) }
    var updateCheckNote by remember { mutableStateOf("") }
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
        if(waitForIme) pendingStack=value else changeStack(value)
    }
    fun openSection(value:String) {
        if((value=="账户与安全" || value=="账户") && vm.qqAccount.state.value.profile==null) {
            focusManager.clearFocus(force=true)
            keyboard?.hide()
            onOpenAuthFlow()
            return
        }
        if(section!=value) {
            scrollAtTop[value]=true
            requestStack(sectionStack+value)
        }
    }
    fun openInfoMenu() {
        if(!infoEligible || pendingStack!=null || infoMenu.awaitingAction) return
        val waitForIme=imeMovingOrVisible || searching
        focusManager.clearFocus(force=true)
        keyboard?.hide()
        if(waitForIme) pendingInfoMenu=true else infoMenu.state.targetState=true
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
            pendingStack?.let { changeStack(it) }
            pendingStack=null
            if(pendingInfoMenu && infoEligible) infoMenu.state.targetState=true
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
    val bg=CampusPalette.background(dark)
    val panel=CampusPalette.panel(dark)
    val outline=CampusPalette.divider(dark)
    val ink=CampusPalette.ink(dark)
    val muted=CampusPalette.muted(dark)
    var applyingTheme by remember { mutableStateOf(false) }
    fun back() {
        pendingInfoMenu=false
        pendingStack=null
        if(infoMenu.isOpenOrClosing) { infoMenu.state.targetState=false; return }
        if(sectionStack.size>1) {
            // Pop exactly one actual page per event. The opaque IME backing
            // already protects the outgoing transition.
            focusManager.clearFocus(force=true)
            keyboard?.hide()
            if(searching) finishSearchClose()
            changeStack(sectionStack.dropLast(1))
        } else {
            focusManager.clearFocus(force=true)
            keyboard?.hide()
            if(searching) finishSearchClose()
            onBack()
        }
    }
    val canPreviewBack=!searching && !infoMenu.isOpenOrClosing && !imeMovingOrVisible && pendingStack==null && !pendingInfoMenu
    BackHandler(enabled=active && !canPreviewBack && !motion.gesturing) { back() }
    // The root owns the actual button slots. Keep their callbacks current without
    // publishing a fresh lambda object on every recomposition.
    val latestHeaderBack by rememberUpdatedState<()->Unit>({back()})
    val latestHeaderInfo by rememberUpdatedState<()->Unit>({openInfoMenu()})
    val latestHeaderSection by rememberUpdatedState<(String)->Unit>({openSection(it)})
    val latestHeaderOpen by rememberUpdatedState(open)
    val headerBinding=remember(section,infoMenu,canPreviewBack) {
        SettingsHeaderBinding(section,infoMenu,canPreviewBack,{latestHeaderBack()},{latestHeaderInfo()},
            {latestHeaderSection(it)},{latestHeaderOpen(it)})
    }
    SideEffect { if(active) onHeaderBinding(headerBinding) }
    DisposableEffect(infoMenu) { onDispose { onHeaderBinding(null) } }
    LaunchedEffect(infoEligible) {
        if(!infoEligible) pendingInfoMenu=false
    }
    val identity by vm.schoolIdentity.collectAsStateWithLifecycle()
    val schoolBusy by vm.schoolBusy.collectAsStateWithLifecycle()
    val schoolLoginSucceeded by vm.schoolLoginSucceeded.collectAsStateWithLifecycle()
    val tustSms by vm.tustSms.collectAsStateWithLifecycle()
    val tustMethod by vm.tustMethod.collectAsStateWithLifecycle()
    val schoolStatus by vm.schoolStatus.collectAsStateWithLifecycle()
    val schoolSessionState by vm.schoolSessionState.collectAsStateWithLifecycle()
    val schoolSsoCookies by vm.schoolSsoCookies.collectAsStateWithLifecycle()
    val schoolSavedPassword by vm.schoolSavedPassword.collectAsStateWithLifecycle()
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
    // Keep drafts above the shared motion layers, only in this settings composition.
    // Each school's credentials are isolated; never use rememberSaveable for passwords.
    val loginDrafts=remember { mutableMapOf<String,SchoolLoginDraft>() }
    val loginDraft=remember(selectedSchool.id) { loginDrafts.getOrPut(selectedSchool.id) { SchoolLoginDraft() } }
    val qqState by vm.qqAccount.state.collectAsStateWithLifecycle()
    val groups=listOf(
        listOf(SettingEntry("账户与安全",SettingsGlyphs.account,trailing=qqState.profile?.let { it.nickname.ifBlank { it.accountUid.ifBlank { "已登录" } } } ?: "未登录",keywords="账户 账户与安全 Campora ID 邮箱 注册 登录 QQ 绑定 解绑 安全 密码 昵称"){openSection("账户与安全")}),
        listOf(
            SettingEntry("常规",Icons.Default.Settings,keywords="触觉反馈 震动 振动 haptic 日常频道 频道 排序 课程表 空教室 班车 作业 考试"){openSection("常规")},
            SettingEntry("通知",Icons.Default.Notifications,keywords="课程 上课 提醒 原子通知 实时通知 作业 考试 班车"){openSection("通知")},
            SettingEntry("个性化",SettingsGlyphs.appearance,keywords="外观 主题 系统 深色 浅色 标签栏 Liquid Glass Glasmio 液态玻璃 经典 导航栏 应用图标 桌面图标 App Icon"){openSection("个性化")},
            SettingEntry("权限管理",SettingsGlyphs.shield,keywords="相机 摄像头 授权 权限"){openSection("权限管理")}
        ),
        listOf(
            SettingEntry("数据管理",SettingsGlyphs.database,"备份导入与导出"){openSection("数据管理")}
        ),
        listOf(
            SettingEntry("关于",SettingsGlyphs.info,keywords="版本 检查更新 官网 隐私政策 使用条款 开源许可 帮助"){openSection("关于")}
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
            if("导入备份 数据管理".contains(query.trim(),true)) add(SettingEntry("导入备份",SettingsGlyphs.download,action=importBackup))
            if("导出本机备份 数据管理".contains(query.trim(),true)) add(SettingEntry("导出本机备份",SettingsGlyphs.upload,action=exportBackup))
        }
        found+listOf(extra).filter{it.isNotEmpty()}
    }
    val safeTop=WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val safeBottom=WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
    val settingsHeaderHeight=78.dp
    val settingsTopSpace=maxOf(safeTop+settingsHeaderHeight,MainChromeMetrics.topBlurDp.dp)
    val settingsTopGuard=safeTop+MainChromeMetrics.topSolidExtraDp.dp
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
    val schoolHeaderPages=setOf("学校","统一身份认证","教务查询")
    val fromSection=motion.from.settings?.lastOrNull()
    val toSection=motion.to.settings?.lastOrNull()
    val sharedSchoolHeader=hasSchool && motion.leg!=null &&
        motion.from.plane==CampusPagePlane.Settings && motion.to.plane==CampusPagePlane.Settings &&
        fromSection in schoolHeaderPages && toSection in schoolHeaderPages &&
        (scrollAtTop[fromSection] ?: true) && (scrollAtTop[toSection] ?: true)
    Box(Modifier.fillMaxSize().background(bg)) {
        CampusMotionLayers(motion,sectionStack.toList(),motion.from.settings,motion.to.settings) { stack ->
        val pageSection=stack.last()
        val schoolPicker=pageSection=="选择学校" || pageSection=="切换学校"
        val errorPicker=pageSection=="认证错误码说明"
        val letterIndex=when {
            schoolPicker -> CampusSchools.groups.keys.withIndex().associate { it.value to it.index+1 }
            errorPicker -> schoolErrorIndex
            else -> emptyMap()
        }
        Box(Modifier.fillMaxSize().background(bg)) {
        // Settings, School, and all subpages start fresh at top upon re-entry (never persist exit scroll).
        val pageListState=key(pageSection,pageSection.isEmpty() && query.isNotBlank()) { rememberLazyListState() }
        LaunchedEffect(pageSection,pageListState) {
            snapshotFlow { pageListState.firstVisibleItemIndex==0 && pageListState.firstVisibleItemScrollOffset==0 }
                .collect { scrollAtTop[pageSection]=it }
        }
        val indexScope=rememberCoroutineScope()
        CampusPageLayers(Modifier.fillMaxSize().imePadding(),sampled={
        val legalAsset=when(pageSection) {
            "隐私政策" -> "privacy.html"
            "使用条款" -> "terms.html"
            "开源许可" -> "licenses.html"
            else -> null
        }
        Box(
            Modifier.fillMaxSize()
                .spatialBlur(
                    1f,
                    top=true,
                    bottomEnabled=if(legalAsset!=null) false else keepSettingsBottomBlur(hasSearchBar=pageSection.isEmpty()),
                    topHeight=settingsTopSpace
                )
                .background(bg)
        ) {
        if(legalAsset!=null) {
            LegalWebPage(
                asset=legalAsset,
                dark=dark,
                open=open,
                onOpenDoc={ targetAsset ->
                    val targetSection=when(targetAsset) {
                        "privacy.html" -> "隐私政策"
                        "terms.html" -> "使用条款"
                        "licenses.html" -> "开源许可"
                        else -> null
                    }
                    if(targetSection!=null) openSection(targetSection)
                },
                topInset=settingsTopSpace,
                bottomInset=safeBottom+28.dp,
                modifier=Modifier.fillMaxSize()
            )
        } else LazyColumn(
            Modifier.fillMaxSize(),
            state=pageListState,
            contentPadding=PaddingValues(start=16.dp,end=if(schoolPicker || errorPicker) 22.dp else 16.dp,top=settingsTopSpace,
                bottom=safeBottom+if(pageSection.isEmpty() || schoolPicker) 105.dp else 24.dp),
            verticalArrangement=Arrangement.spacedBy(18.dp)
        ) {
            if(pageSection.isEmpty()) {
                items(displayed) { group -> SettingsGroup(group,panel,outline,ink,muted) }
            } else when(pageSection) {
                "账户与安全","账户" -> item { CampusAppAccountPage(vm.qqAccount,panel,outline,ink,muted,open,{openSection("隐私政策")},onLoggedOut=onAccountLoggedOut) }
                "编辑资料" -> item { CampusEditProfilePage(vm.qqAccount,panel,outline,ink,muted) }
                "统一身份认证" -> item(key="school-auth-form") {
                    // Fixed content spacing: never measure the footer against the IME viewport.
                    Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,
                        verticalArrangement=Arrangement.spacedBy(24.dp)) {
                    Column(Modifier.fillMaxWidth()) {
                    if(!hasSchool) {
                        Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,
                            verticalArrangement=Arrangement.spacedBy(14.dp)) {
                            Text("请先选择学校",color=muted,fontSize=15.sp)
                            Button(
                                interactionSource=rememberCampusPressSource(),
                                onClick={openSchoolPicker()},
                                enabled=!schoolBusy,
                                modifier=Modifier.schoolAuthButtonSize(),
                                shape=RoundedCornerShape(50),
                                contentPadding=SchoolAuthButtonContentPadding,
                                colors=ButtonDefaults.buttonColors(containerColor=ink,contentColor=bg)
                            ) {
                                CampusCenteredButtonText("选择学校")
                            }
                        }
                    } else if(!verifiedForSchool || schoolLoginSucceeded) {
                        SchoolLoginPanel(vm,selectedSchool,schoolBusy,schoolLoginSucceeded,schoolStatus,bg,outline,ink,muted,tustSms,tustMethod,loginDraft,hideHeader=sharedSchoolHeader)
                    } else {
                        SchoolIdentityPage(
                            school=selectedSchool,identity=identity,sessionState=schoolSessionState,
                            busy=schoolBusy,status=schoolStatus,panel=panel,outline=outline,ink=ink,muted=muted,
                            hideHeader=sharedSchoolHeader,
                            hasSsoCookies=schoolSsoCookies.isNotEmpty(),
                            savedPassword=schoolSavedPassword,
                            onSavePassword={vm.saveSchoolAuthPassword(it)},
                            onForgetPassword={vm.forgetSchoolAuthPassword()},
                            onForget={vm.forgetSchoolIdentity()}
                        )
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
                            CampusHintNote("反馈时只需提供错误码、学校和发生步骤。请勿发送学工号、密码、验证码、票据或完整登录链接。",color=muted)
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
                                        if(index>0) SettingsCapsuleDivider()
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
                        SchoolIdentityHeader(selectedSchool,panel,ink,schoolBusy,invisible=sharedSchoolHeader)
                    }
                    item(key="school-core-group") {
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
                            if(selectedSchool.id=="bupt") {
                                SettingsCapsuleDivider()
                                Row(Modifier.fillMaxWidth().settingsRowHeight()
                                    .campusClickable(enabled=!schoolBusy) { openSection("教务查询") }
                                    .padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),
                                    verticalAlignment=Alignment.CenterVertically) {
                                    Text("教务查询",Modifier.weight(1f),fontSize=16.sp,color=ink)
                                    Icon(Icons.Default.KeyboardArrowRight,null,tint=muted,modifier=Modifier.size(22.dp))
                                }
                            }
                            SettingsCapsuleDivider()
                            key(selectedSchool.id) {
                                GeneralChoiceRow("常用校区",schoolCampus,availableCampuses,
                                    ink,muted,enabled=hasSchool && !schoolBusy,
                                    emptyLabel=campusLabel,onSelect={vm.campus(it)})
                            }
                        }
                    }
                    item(key="change-school") {
                        Box(Modifier.fillMaxWidth().settingsCapsule(panel,outline).settingsRowHeight()
                            .campusClickable(enabled=!schoolBusy,role=Role.Button) { openSchoolPicker() },
                            contentAlignment=Alignment.Center) {
                            Text("切换学校",fontSize=16.sp,fontWeight=FontWeight.Medium,color=ink)
                        }
                    }
                }
                "常规" -> {
                    item(key="general-group") {
                        AccountCard(panel,outline) {
                            Row(Modifier.fillMaxWidth().settingsRowHeight()
                                .toggleable(value=hapticsEnabled,role=Role.Switch,interactionSource=rememberCampusPressSource(),
                                    indication=LocalIndication.current,onValueChange={vm.haptics(it)})
                                .padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),
                                verticalAlignment=Alignment.CenterVertically) {
                                Text("触觉反馈",Modifier.weight(1f),fontSize=16.sp,color=ink)
                                CampusToggle(hapticsEnabled)
                            }
                            SettingsCapsuleDivider()
                            Row(Modifier.fillMaxWidth().settingsRowHeight().campusClickable { openSection("日常频道") }
                                .padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),
                                verticalAlignment=Alignment.CenterVertically) {
                                Text("日常频道",Modifier.weight(1f),fontSize=16.sp,color=ink)
                                Text("${dailyChannels.size} 个频道",fontSize=14.sp,color=muted)
                                Spacer(Modifier.width(7.dp))
                                Icon(Icons.Default.KeyboardArrowRight,"进入",tint=muted,modifier=Modifier.size(20.dp))
                            }
                        }
                    }
                }
                "个性化" -> {
                    item(key="personalization-group") {
                        AccountCard(panel,outline) {
                            GeneralChoiceRow("外观",mode,
                                listOf("system" to "系统","light" to "浅色","dark" to "深色"),
                                ink,muted,onSelect={vm.theme(it)})
                            SettingsCapsuleDivider()
                            GeneralChoiceRow("标签栏",design.id,
                                CampusDesignTheme.entries.map { it.id to it.label },
                                ink,muted,onSelect={ id ->
                                    val next=CampusDesignTheme.fromId(id)
                                    if(!applyingTheme && next!=design) {
                                        applyingTheme=true
                                        vm.setDesignTheme(next,onSaved={applyingTheme=false},onFailure={applyingTheme=false})
                                    }
                                })
                            SettingsCapsuleDivider()
                            Row(Modifier.fillMaxWidth().settingsRowHeight().campusClickable { openSection("应用图标") }
                                .padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),
                                verticalAlignment=Alignment.CenterVertically) {
                                Text("应用图标",Modifier.weight(1f),fontSize=16.sp,color=ink)
                                Text(androidx.compose.ui.res.stringResource(appIcon.labelRes),fontSize=14.sp,color=muted)
                                Spacer(Modifier.width(7.dp))
                                Icon(Icons.Default.KeyboardArrowRight,"进入",tint=muted,modifier=Modifier.size(20.dp))
                            }
                        }
                    }
                }
                "日常频道" -> item(key="daily-channel-manager") {
                    DailyChannelManagerContent(dailyChannels,panel,outline,ink,muted,vm::setDailyChannels)
                }
                "应用图标" -> item {
                    val cardSurface=CampusPalette.card(dark)
                    val unselectedStroke=CampusPalette.cardBorder(dark)
                    Column(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                            AppIconOption.entries.forEach { option ->
                                val selected=appIcon==option
                                val borderColor by animateColorAsState(if(selected) ink else unselectedStroke,label="iconOptionBorder")
                                Column(
                                    Modifier.weight(1f)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(cardSurface)
                                        .then(
                                            if(selected) Modifier.border(2.dp,borderColor,RoundedCornerShape(24.dp))
                                            else if(borderColor.alpha>0f) Modifier.border(.5.dp,borderColor,RoundedCornerShape(24.dp))
                                            else Modifier
                                        )
                                        .campusClickable(enabled=!applyingIcon) {
                                            if(option!=appIcon) iconConfirmation=option
                                        }
                                        .padding(vertical=22.dp,horizontal=12.dp),
                                    horizontalAlignment=Alignment.CenterHorizontally
                                ) {
                                    val optionLabel=androidx.compose.ui.res.stringResource(option.labelRes)
                                    Image(
                                        painter=painterResource(option.artworkRes),
                                        contentDescription="${optionLabel}应用图标",
                                        contentScale=ContentScale.Crop,
                                        modifier=Modifier.size(84.dp).clip(RoundedCornerShape(22.dp)).border(.5.dp,outline,RoundedCornerShape(22.dp))
                                    )
                                    Spacer(Modifier.height(14.dp))
                                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                                        Text(optionLabel,fontSize=16.sp,fontWeight=if(selected) FontWeight.SemiBold else FontWeight.Normal,color=ink)
                                        if(selected) Icon(Icons.Default.Check,"已选中",tint=ink,modifier=Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        CampusHintNote(
                            "切换图标需要退出应用。确认后将关闭 Campora，请从桌面重新打开。",
                            color=muted,modifier=Modifier.padding(horizontal=6.dp)
                        )
                    }
                }
                "权限管理" -> item { PermissionManagement() }
                "通知" -> item { ReminderSettings(vm,panel,outline,ink,muted) }
                "教务查询" -> item(key="mobile-academic") {
                    val verified=identity
                    if(selectedSchool.id!="bupt") {
                        Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                            if(hasSchool) SchoolIdentityHeader(selectedSchool,panel,ink,schoolBusy,invisible=sharedSchoolHeader)
                            Text("当前移动教务接口仅适用于北京邮电大学。",color=muted)
                        }
                    } else if(verified==null || verified.schoolId!=selectedSchool.id) {
                        Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,
                            verticalArrangement=Arrangement.spacedBy(16.dp)) {
                            if(hasSchool) SchoolIdentityHeader(selectedSchool,panel,ink,schoolBusy,invisible=sharedSchoolHeader)
                            Text("请先完成统一身份认证",color=muted)
                            Button(
                                interactionSource=rememberCampusPressSource(),
                                onClick=auth,
                                modifier=Modifier.schoolAuthButtonSize(),
                                shape=RoundedCornerShape(50),
                                contentPadding=SchoolAuthButtonContentPadding,
                                colors=ButtonDefaults.buttonColors(containerColor=ink,contentColor=bg)
                            ) {
                                CampusCenteredButtonText("前往统一身份认证")
                            }
                        }
                    } else key(verified.studentId) {
                        MobileAcademicPage(vm.mobileAcademic,verified.studentId,campus,bg,panel,outline,ink,muted,
                            school=selectedSchool,hideHeader=sharedSchoolHeader)
                    }
                }
                "数据管理" -> item {
                    SettingsGroup(listOf(
                        SettingEntry("导入备份",SettingsGlyphs.download,"支持 schemaVersion 1",action=importBackup),
                        SettingEntry("导出本机备份",SettingsGlyphs.upload,"包含个人数据，请妥善保存",action=exportBackup)
                    ),panel,outline,ink,muted)
                }
                "关于" -> {
                    item(key="about-hero") {
                        Column(Modifier.fillMaxWidth().padding(top=14.dp,bottom=4.dp),
                            horizontalAlignment=Alignment.CenterHorizontally) {
                            Image(
                                painter=painterResource(appIcon.artworkRes),
                                contentDescription="Campora 应用图标",
                                contentScale=ContentScale.Crop,
                                modifier=Modifier.size(88.dp)
                                    .campusShadow(CampusElevation.Content,22.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .border(.5.dp,outline,RoundedCornerShape(22.dp))
                            )
                            Spacer(Modifier.height(16.dp))
                            Text("Campora",fontSize=26.sp,lineHeight=32.sp,fontWeight=FontWeight.Bold,
                                color=ink,textAlign=TextAlign.Center)
                            Spacer(Modifier.height(8.dp))
                            Box(Modifier.clip(RoundedCornerShape(50))
                                .background(CampusPalette.control(dark))
                                .border(.5.dp,outline,RoundedCornerShape(50))
                                .padding(horizontal=12.dp,vertical=4.dp)) {
                                Text("v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                    fontSize=12.sp,fontWeight=FontWeight.Medium,color=muted)
                            }
                        }
                    }
                    item(key="about-intro") {
                        Column(Modifier.fillMaxWidth().settingsCapsule(panel,outline)
                            .padding(horizontal=20.dp,vertical=18.dp),
                            verticalArrangement=Arrangement.spacedBy(8.dp)) {
                            Text("让校园生活更简单。",fontSize=17.sp,lineHeight=24.sp,fontWeight=FontWeight.SemiBold,color=ink)
                            Text("Campora 是一款独立开发的原生 Android 校园助手，集学校统一身份认证、课程表、教务查询与日常校园服务于一体。基于多学校业务架构，按学校提供已接入的真实服务。",
                                color=muted,fontSize=14.sp,lineHeight=21.sp)
                        }
                    }
                    item(key="about-links") {
                        val versionInfo=cloudMeta.versionInfo
                        val hasUpdate=versionInfo?.hasUpdate(BuildConfig.VERSION_CODE)==true
                        val updateAccent=if(dark) Color(0xFF7DD7A0) else Color(0xFF187449)
                        val updateTrailing=when {
                            cloudMeta.checkingVersion -> "检查中..."
                            hasUpdate -> "发现 v${versionInfo!!.latestVersionName}"
                            updateCheckNote.isNotBlank() -> updateCheckNote
                            versionInfo!=null -> "已是最新"
                            else -> "点击检查"
                        }
                        Column(Modifier.fillMaxWidth().settingsCapsule(panel,outline)) {
                            Row(Modifier.fillMaxWidth().settingsRowHeight().campusClickable(enabled=!cloudMeta.checkingVersion,role=Role.Button) {
                                if(hasUpdate && versionInfo!=null) {
                                    updateDialog=versionInfo
                                } else {
                                    updateCheckNote=""
                                    vm.cloud.checkVersionManually { info,err ->
                                        if(info!=null && info.hasUpdate(BuildConfig.VERSION_CODE)) {
                                            updateDialog=info
                                        } else if(info!=null) {
                                            updateCheckNote="已是最新"
                                        } else {
                                            updateCheckNote=err.ifBlank { "检查失败" }
                                        }
                                    }
                                }
                            }.padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),
                                verticalAlignment=Alignment.CenterVertically) {
                                Text("检查更新",Modifier.weight(1f),fontSize=16.sp,color=ink)
                                if(cloudMeta.checkingVersion) {
                                    CircularProgressIndicator(Modifier.size(16.dp),color=ink,strokeWidth=2.dp)
                                } else {
                                    Text(updateTrailing,fontSize=14.sp,fontWeight=if(hasUpdate) FontWeight.Medium else FontWeight.Normal,
                                        color=if(hasUpdate) updateAccent else muted)
                                    Spacer(Modifier.width(7.dp))
                                    Icon(Icons.Default.KeyboardArrowRight,"检查更新",tint=muted,modifier=Modifier.size(22.dp))
                                }
                            }
                            SettingsCapsuleDivider()
                            AboutMenuRow("官方网站",ink,muted,external=true) { open("https://campora.cn") }
                            SettingsCapsuleDivider()
                            AboutMenuRow("帮助中心",ink,muted,external=true) { open("https://github.com/ChenDNDN/Campora-Android/blob/main/README.md") }
                            SettingsCapsuleDivider()
                            AboutMenuRow("使用条款",ink,muted) { openSection("使用条款") }
                            SettingsCapsuleDivider()
                            AboutMenuRow("隐私政策",ink,muted) { openSection("隐私政策") }
                            SettingsCapsuleDivider()
                            AboutMenuRow("开源许可",ink,muted) { openSection("开源许可") }
                        }
                    }
                    item(key="about-footer") {
                        Text("Campora · 独立原生 Android 校园助手",
                            modifier=Modifier.fillMaxWidth().padding(top=2.dp,bottom=6.dp),
                            fontSize=12.sp,color=muted.copy(alpha=.7f),textAlign=TextAlign.Center)
                    }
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
            val indexTop=settingsTopSpace
            val indexBottom=safeBottom+if(schoolPicker) 96.dp else 24.dp
            val currentLetter=pressedLetter
            val bubbleFill=if(dark) CampusPalette.darkPopup else CampusPalette.lightCard
            val bubbleStroke=CampusPalette.outlineStrong(dark)
            val railActiveBg=CampusPalette.accent(dark)
            val railActiveInk=CampusPalette.onAccent(dark)
            BoxWithConstraints(Modifier.align(Alignment.CenterEnd)
                .padding(top=indexTop,bottom=indexBottom).width(92.dp).fillMaxHeight()) {
                val railHeight=minOf(maxHeight,415.dp)
                val railTop=(maxHeight-railHeight)/2f
                val slotStep=railHeight/26f
                if(currentLetter!=null) {
                    val center=railTop+slotStep*((currentLetter-'A')+.5f)
                    Box(Modifier.align(Alignment.TopStart).offset(y=center-27.5.dp).size(66.dp,55.dp)) {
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
                            drawPath(path,bubbleFill)
                            drawPath(path,bubbleStroke,style=androidx.compose.ui.graphics.drawscope.Stroke(width=.75.dp.toPx()))
                        }
                        Box(Modifier.size(55.dp),contentAlignment=Alignment.Center) {
                            Text(currentLetter.toString(),fontSize=26.sp,lineHeight=30.sp,maxLines=1,
                                fontWeight=FontWeight.Bold,color=ink)
                        }
                    }
                }
                Column(Modifier.align(Alignment.CenterEnd).width(18.dp).height(railHeight)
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
                    },horizontalAlignment=Alignment.CenterHorizontally,
                    verticalArrangement=Arrangement.SpaceBetween) {
                    ('A'..'Z').forEach { letter ->
                        val available=letter in letterIndex
                        val selected=pressedLetter==letter
                        Box(Modifier.fillMaxWidth().height(15.dp).semantics {
                            if(available) onClick(label="跳转到 "+letter) { jump(letter);true }
                        },contentAlignment=Alignment.Center) {
                            Box(Modifier.size(15.dp).clip(CircleShape)
                                .background(if(selected) railActiveBg else Color.Transparent),
                                contentAlignment=Alignment.Center) {
                                Text(letter.toString(),fontSize=9.5.sp,lineHeight=11.sp,
                                    fontWeight=if(selected) FontWeight.Bold else if(available) FontWeight.Medium else FontWeight.Normal,
                                    color=if(selected) railActiveInk else if(available) ink.copy(alpha=.78f) else muted.copy(alpha=.30f))
                            }
                        }
                    }
                }
            }
        }
        if(pageSection.isEmpty() && query.isNotBlank() && displayed.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(top=settingsTopSpace,bottom=safeBottom+92.dp),
                contentAlignment=Alignment.Center) {
                Column(horizontalAlignment=Alignment.CenterHorizontally,
                    verticalArrangement=Arrangement.spacedBy(18.dp)) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                        .background(CampusPalette.control(dark)),
                        contentAlignment=Alignment.Center) {
                        Icon(Icons.Default.Search,null,tint=ink,modifier=Modifier.size(27.dp))
                    }
                    Text("无匹配的设置",fontSize=17.sp,fontWeight=FontWeight.Medium,color=ink)
                }
            }
        }
        Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(settingsTopGuard).blockChromeTouches())
        Box(Modifier.align(Alignment.TopCenter).fillMaxWidth()
            .background(mainHeaderBrush(settingsHeaderHeight))
            .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility).height(settingsHeaderHeight)
            .padding(horizontal=16.dp,vertical=10.dp)) {
            Text(pageSection.ifBlank{"设置"},Modifier.align(Alignment.TopCenter).padding(horizontal=56.dp).padding(top=13.dp),fontSize=18.sp,fontWeight=FontWeight.SemiBold,color=ink)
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
        if(pageSection.isEmpty()) {
            val searchSurface=CampusPalette.card(dark)
            val searchBorder=CampusPalette.cardBorder(dark)
            val searchElevated=!dark
            Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(bg.copy(alpha=0f),bg.copy(alpha=0.78f),bg)))
                .navigationBarsPadding().padding(start=20.dp,end=20.dp,top=24.dp,bottom=16.dp),
                verticalAlignment=Alignment.CenterVertically) {
                Row(Modifier.weight(1f).height(48.dp)
                    .then(if(searchElevated) Modifier.campusShadow(CampusElevation.Content,24.dp,strength=.85f) else Modifier)
                    .clip(RoundedCornerShape(50)).background(searchSurface)
                    .then(if(searchBorder.alpha>0f) Modifier.border(.5.dp,searchBorder,RoundedCornerShape(50)) else Modifier)
                    .padding(horizontal=17.dp),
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
                    Modifier.width(60.dp*searchExpansion).height(48.dp),
                    contentAlignment=Alignment.CenterEnd
                ) {
                    if(searchExpansion>0.01f) {
                        Box(Modifier.requiredSize(48.dp).graphicsLayer {
                                alpha=searchExpansion
                                scaleX=0.85f+0.15f*searchExpansion
                                scaleY=0.85f+0.15f*searchExpansion
                            }
                            .then(if(searchElevated) Modifier.campusShadow(CampusElevation.Content,24.dp,strength=.85f) else Modifier)
                            .clip(CircleShape).background(searchSurface)
                            .then(if(searchBorder.alpha>0f) Modifier.border(.5.dp,searchBorder,CircleShape) else Modifier)
                            .clickable(enabled=searching && searchExpansion>0.8f && !closeRequested && pageSection==section,interactionSource=rememberCampusPressSource(),indication=null,role=Role.Button,onClick={closeSearch()}),contentAlignment=Alignment.Center) {
                            CampusMorphIcon(CampusMorphPair.SearchClose,{1f},ink,Modifier.size(28.dp),"收起键盘")
                        }
                    }
                }
            }
        }
        })
        }
        }
        if(sharedSchoolHeader) {
            Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(top=settingsTopSpace,start=16.dp,end=16.dp)) {
                SchoolIdentityHeader(selectedSchool,panel,ink,schoolBusy)
            }
        }
    }
    updateDialog?.let { info ->
        SchoolConfirmationCard(
            title="发现新版本 Campora ${info.latestVersionName}",
            message=info.releaseNotes.ifBlank { "最新版本 v${info.latestVersionName} (${info.latestVersionCode}) 已发布，建议更新以获得最新体验。" },
            confirmLabel="前往下载",panel=panel,ink=ink,muted=muted,confirmInk=ink,
            onDismiss={ updateDialog=null },
            onConfirm={ updateDialog=null; open(info.downloadUrl) })
    }
    iconConfirmation?.let { option ->
        val confirmOptionLabel=androidx.compose.ui.res.stringResource(option.labelRes)
        SchoolConfirmationCard(
            title="切换应用图标？",
            message="将切换为「"+confirmOptionLabel+"」图标，并关闭 Campora。请从桌面重新打开应用。",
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
            if(i>0) SettingsCapsuleDivider(startIndent=if(e.icon!=null) 56.dp else SettingsCapsule.horizontal)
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


/** Shared single-choice row for grouped Settings/School cards (without outer capsule). */
@Composable internal fun GeneralChoiceRow(label:String,selected:String,options:List<Pair<String,String>>,
    ink:Color,muted:Color,enabled:Boolean=true,emptyLabel:String="未选择",onSelect:(String)->Unit) {
    val selectable=enabled && options.isNotEmpty()
    val menu=remember { MutableTransitionState(false) }
    LaunchedEffect(selectable) { if(!selectable) menu.targetState=false }
    val triggerSource=rememberCampusPressSource()
    val triggerPressed by triggerSource.collectIsPressedAsState()
    val shade=(if(LocalCampusDark.current) Color.White else Color.Black).copy(alpha=.10f)
    Box(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().settingsRowHeight()
            .background(if(triggerPressed && selectable) shade else Color.Transparent)
            .clickable(enabled=selectable,role=Role.Button,interactionSource=triggerSource,indication=null) { menu.targetState=!menu.targetState }
            .padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),
            verticalAlignment=Alignment.CenterVertically) {
            Text(label,Modifier.weight(1f),fontSize=16.sp,color=ink)
            Text(options.firstOrNull { it.first==selected }?.second ?: emptyLabel,
                fontSize=14.sp,color=muted)
            Spacer(Modifier.width(7.dp))
            CampusAnimatedMorphIcon(CampusMorphPair.ChevronFlip,menu.targetState,muted,Modifier.size(20.dp),
                if(menu.targetState) "收起" else "展开")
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

/** Shared single-choice control wrapped in a standalone 27dp small capsule. */
@Composable internal fun GeneralChoiceCapsule(label:String,selected:String,options:List<Pair<String,String>>,
    panel:Color,outline:Color,ink:Color,muted:Color,enabled:Boolean=true,emptyLabel:String="未选择",onSelect:(String)->Unit) {
    Box(Modifier.fillMaxWidth().settingsCapsule(panel,outline)) {
        GeneralChoiceRow(label,selected,options,ink,muted,enabled,emptyLabel,onSelect)
    }
}
