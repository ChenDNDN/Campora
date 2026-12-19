package cn.campora.app

import cn.campora.app.school.bupt.*
import android.app.UiModeManager
import android.os.Build
import android.view.ViewTreeObserver
import android.graphics.drawable.ColorDrawable
import androidx.core.view.ViewCompat
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.LocalView
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import cn.campora.app.motion.PageMotion
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import kotlinx.coroutines.Job
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import cn.campora.app.data.*
import cn.campora.app.design.*
import cn.campora.app.feature.academic.*
import cn.campora.app.feature.account.*
import cn.campora.app.feature.downloads.*
import cn.campora.app.feature.home.*
import cn.campora.app.feature.scanner.*
import cn.campora.app.feature.settings.*
import cn.campora.app.motion.*
import cn.campora.app.navigation.*
import cn.campora.app.reminder.*
import cn.campora.app.school.*

class MainActivity : ComponentActivity() {
    private val campusVm:CampusViewModel by viewModels()
    private var frameMonitor:androidx.metrics.performance.JankStats?=null
    private fun handleSchoolLink(value:Intent?) {
        value?.data?.let { campusVm.acceptSchoolCallback(it) }
        if(value?.action==reminderAction) {
            val route=value.getStringExtra("destination").orEmpty()
            if(route in setOf("bus","assignments","exams","schedule") || route.startsWith("course/")) {
                campusVm.reminders.target.value=ReminderTarget(route,value.getBooleanExtra("fromArchive",false))
            }
            setIntent(Intent(this,MainActivity::class.java))
        }
        if(value?.data!=null) setIntent(Intent(this,MainActivity::class.java))
    }
    override fun onNewIntent(intent:Intent) {
        super.onNewIntent(intent)
        handleSchoolLink(intent)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Local debug-only aggregate; no frame telemetry or user data leaves the device.
        if(BuildConfig.DEBUG) {
            var frames=0
            var janky=0
            var maxUiNanos=0L
            frameMonitor=androidx.metrics.performance.JankStats.createAndTrack(window) { frame ->
                frames++
                if(frame.isJank) janky++
                maxUiNanos=maxOf(maxUiNanos,frame.frameDurationUiNanos)
                if(frames==120) {
                    android.util.Log.d("CampusMotion","frames=$frames janky=$janky maxUiMs="+(maxUiNanos/1_000_000.0))
                    frames=0;janky=0;maxUiNanos=0L
                }
            }
        }
        handleSchoolLink(intent)
        // Hold the first real frame until the saved theme and initial system insets
        // have both arrived. Do not draw a transient default theme/layout.
        val decor=window.decorView
        var themeReady=false
        var insetsPass=false
        val started=android.os.SystemClock.uptimeMillis()
        decor.viewTreeObserver.addOnPreDrawListener(object:ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw():Boolean {
                val insets=ViewCompat.getRootWindowInsets(decor)
                val timedOut=android.os.SystemClock.uptimeMillis()-started>1500L
                if(!themeReady || (insets==null && !timedOut)) {
                    decor.postInvalidateOnAnimation()
                    return false
                }
                if(!insetsPass) {
                    insetsPass=true
                    decor.postInvalidateOnAnimation()
                    return false
                }
                if(decor.viewTreeObserver.isAlive) decor.viewTreeObserver.removeOnPreDrawListener(this)
                return true
            }
        })
        setContent {
            val vm=campusVm
            val savedMode by vm.theme.collectAsStateWithLifecycle()
            val savedDesign by vm.designTheme.collectAsStateWithLifecycle()
            val mode=savedMode
            if(mode!=null && savedDesign!=null) {
                val design=requireNotNull(savedDesign)
                val dark=mode=="dark" || mode=="system" && isSystemInDarkTheme()
                SideEffect {
                    window.setBackgroundDrawable(ColorDrawable(CampusPalette.background(dark).toArgb()))
                    themeReady=true
                }
                LaunchedEffect(mode) {
                    if(Build.VERSION.SDK_INT>=31) {
                        val manager=getSystemService(UiModeManager::class.java)
                        manager?.setApplicationNightMode(when(mode) {
                            "dark" -> UiModeManager.MODE_NIGHT_YES
                            "light" -> UiModeManager.MODE_NIGHT_NO
                            else -> UiModeManager.MODE_NIGHT_AUTO
                        })
                    }
                }
                CampusApp(vm,mode,design)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        frameMonitor?.isTrackingEnabled=true
        campusVm.schoolForeground(true)
        campusVm.reminders.refresh()
        campusVm.qqAccount.foreground()
    }
    @Deprecated("QQ SDK requires the legacy activity result callback")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        campusVm.qqAccount.onActivityResult(requestCode,resultCode,data)
    }
    override fun onPause() {
        frameMonitor?.isTrackingEnabled=false
        campusVm.schoolForeground(false)
        super.onPause()
    }
    override fun onStop() {
        super.onStop()
        AppIconSwitcher.applyStagedIfNeeded(applicationContext)
    }
}
@Composable private fun CampusTheme(
    mode:String,
    design:CampusDesignTheme,
    content:@Composable () -> Unit
) {
    val dark = mode == "dark" || mode == "system" && isSystemInDarkTheme()
    val view = LocalView.current
    val activity = LocalActivity.current
    SideEffect {
        activity?.window?.let { window ->
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                window.isNavigationBarContrastEnforced = false
                window.isStatusBarContrastEnforced = false
            }
        }
    }
    val accent=CampusPalette.accent(dark)
    val onAccent=CampusPalette.onAccent(dark)
    val accentContainer=CampusPalette.accentContainer(dark)
    val onAccentContainer=CampusPalette.onAccentContainer(dark)
    val colors = if(dark) darkColorScheme(
        primary=accent,onPrimary=onAccent,primaryContainer=accentContainer,onPrimaryContainer=onAccentContainer,
        secondary=accent,onSecondary=onAccent,secondaryContainer=accentContainer,onSecondaryContainer=onAccentContainer,
        tertiary=accent,onTertiary=onAccent,tertiaryContainer=accentContainer,onTertiaryContainer=onAccentContainer,
        background=CampusPalette.darkBackground,surface=CampusPalette.darkBackground,surfaceVariant=CampusPalette.darkCard,
        surfaceContainerLowest=CampusPalette.darkBackground,surfaceContainerLow=CampusPalette.darkCard,
        surfaceContainer=CampusPalette.darkCard,surfaceContainerHigh=CampusPalette.darkPopup,
        surfaceContainerHighest=CampusPalette.darkControl,onSurface=CampusPalette.darkInk,
        onBackground=CampusPalette.darkInk,onSurfaceVariant=CampusPalette.darkMuted,
        outline=CampusPalette.darkOutlineStrong,outlineVariant=CampusPalette.darkOutline,surfaceTint=accent
    ) else lightColorScheme(
        primary=accent,onPrimary=onAccent,primaryContainer=accentContainer,onPrimaryContainer=onAccentContainer,
        secondary=accent,onSecondary=onAccent,secondaryContainer=accentContainer,onSecondaryContainer=onAccentContainer,
        tertiary=accent,onTertiary=onAccent,tertiaryContainer=accentContainer,onTertiaryContainer=onAccentContainer,
        background=CampusPalette.lightBackground,surface=CampusPalette.lightCard,surfaceVariant=CampusPalette.lightPanel,
        surfaceContainerLowest=CampusPalette.lightBackground,surfaceContainerLow=CampusPalette.lightPanel,
        surfaceContainer=CampusPalette.lightPanel,surfaceContainerHigh=CampusPalette.lightControl,
        surfaceContainerHighest=CampusPalette.lightControl,onSurface=CampusPalette.lightInk,
        onBackground=CampusPalette.lightInk,onSurfaceVariant=CampusPalette.lightMuted,
        outline=CampusPalette.lightOutlineStrong,outlineVariant=CampusPalette.lightOutline,surfaceTint=accent
    )
    CompositionLocalProvider(
        LocalCampusDesign provides design,
        LocalCampusDark provides dark
    ) {
        MaterialTheme(colorScheme=colors,shapes=Shapes(small=RoundedCornerShape(12.dp),medium=RoundedCornerShape(18.dp),large=RoundedCornerShape(26.dp)),content=content)
    }
}
@OptIn(ExperimentalMaterial3Api::class,ExperimentalLayoutApi::class)
@Composable internal fun CampusApp(vm:CampusViewModel,mode:String,design:CampusDesignTheme) {
    val business by vm.businessContext.collectAsStateWithLifecycle()
    val school=business.school
    val schoolCampus=business.campus
    val backupData by vm.data.collectAsStateWithLifecycle()
    val rawReference by vm.reference.collectAsStateWithLifecycle()
    val hasArchive=remember(backupData) { CampusBusinessPolicy.hasArchive(backupData) }
    // Never restore an archive grant across a process, school/account change or a replaced backup.
    var archiveGranted by remember(business.scopeKey,backupData) { mutableStateOf(false) }
    var archivePrompt by remember(business.scopeKey,backupData) { mutableStateOf(false) }
    val archive=business.ready && archiveGranted && business.provider.supportsMobileAcademic && hasArchive
    val mobile=CampusBusinessPolicy.visibleMobile(business,archive)
    val ucloud by vm.buptUcloud.state.collectAsStateWithLifecycle()
    val schoolSsoCookies by vm.schoolSsoCookies.collectAsStateWithLifecycle()
    val campus=schoolCampus
    val data=remember(business,backupData,archive) { CampusBusinessPolicy.data(business,backupData,archive) }
    val opt by vm.reminders.options.collectAsStateWithLifecycle()
    val revision by vm.reminders.revision.collectAsStateWithLifecycle()
    LaunchedEffect(opt,revision,business.ready,business.scopeKey,business.mobile.connected,business.mobile.busy,campus,archive,data) {
        val options=opt ?: return@LaunchedEffect
        if(!business.ready) return@LaunchedEffect
        if(!archive && options.useArchive) {
            vm.reminders.options.value=options.copy(useArchive=false)
        } else vm.reminders.sync(options,business,data,archive)
    }
    val reference=remember(business.school.id,rawReference) { CampusBusinessPolicy.reference(business,rawReference) }
    LaunchedEffect(business.ready,business.scopeKey,business.mobile.connected,business.mobile.busy,campus) {
        if(business.ready && business.provider.supportsMobileAcademic && business.identity!=null)
            vm.mobileAcademic.ensureCampus(campus)
    }
    val appIcon by vm.appIcon.collectAsStateWithLifecycle()
    val hapticsEnabled by vm.haptics.collectAsStateWithLifecycle()
    val dailyChannels by vm.dailyChannels.collectAsStateWithLifecycle()
    var dailyChannelSheetOpen by rememberSaveable { mutableStateOf(false) }
    val glassMode=design==CampusDesignTheme.LIQUID_GLASS
    val qqState by vm.qqAccount.state.collectAsStateWithLifecycle()
    val onboardingSeen by vm.accountOnboardingSeen.collectAsStateWithLifecycle()
    val cloudMeta by vm.cloud.state.collectAsStateWithLifecycle()
    var onboardingDismissed by rememberSaveable { mutableStateOf(false) }
    var onboardingQqSuccessHold by remember { mutableStateOf(false) }
    LaunchedEffect(onboardingSeen,qqState.profile,onboardingQqSuccessHold) {
        if(!onboardingQqSuccessHold && !onboardingDismissed && onboardingSeen==false && qqState.profile!=null) {
            vm.markAccountOnboardingSeen()
        }
    }
    val showOnboarding=!onboardingDismissed && qqState.ready && ((onboardingSeen==false && qqState.profile==null) || onboardingQqSuccessHold)
    var authOverlayOpen by rememberSaveable { mutableStateOf(false) }
    val message by vm.message.collectAsStateWithLifecycle(); val pending by vm.pending.collectAsStateWithLifecycle()
    var activeTab by rememberSaveable { mutableStateOf("home") }
    val homeNav=rememberCampusRouteStack("home")
    val scheduleNav=rememberCampusRouteStack("schedule")
    val moreNav=rememberCampusRouteStack("services")
    val myNav=rememberCampusRouteStack("my")
    val nav=when(activeTab) { "schedule"->scheduleNav; "services"->moreNav; "my"->myNav; else->homeNav }
    val route=nav.page.route
    val mainChrome=CampusNavigationPolicy.showsMainChrome(activeTab,route)
    var dailyVisit by rememberSaveable { mutableIntStateOf(0) }
    val dailyChannelKey=dailyChannels.joinToString(",") { it.route }
    val dailyPager=key(dailyVisit,dailyChannelKey) { rememberPagerState(initialPage=0,pageCount={dailyChannels.size.coerceAtLeast(1)}) }
    val activity=LocalActivity.current
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    var drawerOpen by rememberSaveable { mutableStateOf(false) }
    var drawerProgress by remember { mutableFloatStateOf(if(drawerOpen) 1f else 0f) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var settingsTarget by rememberSaveable { mutableStateOf("") }
    var settingsStack by rememberSaveable { mutableStateOf(ArrayList(PersonalManagementNavigation.initialStack(settingsTarget))) }
    var scannerOpen by rememberSaveable { mutableStateOf(false) }
    var downloadsOpen by rememberSaveable { mutableStateOf(false) }
    var settingsHeader by remember { mutableStateOf<SettingsHeaderBinding?>(null) }
    var scannerCameraVisible by remember { mutableStateOf(false) }
    val scene=CampusMotionScene(activeTab,nav.page,settingsStack.toList().takeIf { settingsOpen },scannerOpen)
    val motion=remember { CampusMotionController(scene) }
    LaunchedEffect(scene) { motion.moveTo(scene) }
    val settingsShowing=motion.from.settings!=null || motion.to.settings!=null
    val scannerShowing=motion.from.scanner || motion.to.scanner
    var drawerAnimation by remember { mutableStateOf<Job?>(null) }
    fun settleDrawer(open:Boolean) {
        if(!open && !drawerOpen && drawerProgress==0f) return
        drawerAnimation?.cancel()
        drawerOpen=open
        if(open) { focusManager.clearFocus(); keyboard?.hide() }
        drawerAnimation=scope.launch {
            animate(initialValue=drawerProgress,targetValue=if(open) 1f else 0f,
                animationSpec=tween(270,easing=FastOutSlowInEasing)) { value,_ ->
                drawerProgress=value.coerceIn(0f,1f)
            }
            drawerProgress=if(open) 1f else 0f
        }
    }
    val snackbar = remember { SnackbarHostState() }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::import) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let { vm.export(it, archive) } }
    fun open(url:String) { runCatching { CustomTabsIntent.Builder().build().launchUrl(context,Uri.parse(url)) }.recoverCatching { context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url))) }.onFailure { scope.launch { snackbar.showSnackbar("无法打开外部链接") } } }
    // Keep the underlying stack and all pager/scroll positions while viewing a lesson.
    val canViewCourse=CampusBusinessPolicy.gate(business,"schedule",archive)==AccessGate.OPEN
    var sheetCourseId by remember(business.scopeKey,archive,canViewCourse) { mutableStateOf<String?>(null) }
    var webAssignmentId by rememberSaveable { mutableStateOf("") }
    fun go(key:String) {
        if(key.startsWith("course/")) {
            val id=Uri.decode(key.removePrefix("course/"))
            if(canViewCourse && id.isNotBlank()) {
                focusManager.clearFocus(force=true)
                keyboard?.hide()
                settleDrawer(false)
                sheetCourseId=id
            } else go("schedule")
            return
        }
        if(!business.ready && (key.startsWith("my/") || key=="archive")) {
            scope.launch { snackbar.showSnackbar("正在恢复学校状态，请稍后") }
            return
        }
        if(key=="archive") {
            if(!business.provider.supportsMobileAcademic) {
                scope.launch { snackbar.showSnackbar("离线备份仅适用于北京邮电大学，请先选择对应学校") }
            } else if(!hasArchive) {
                go("settings/data")
            } else archivePrompt=true
            return
        }
        if(key=="archive/exit") {
            archiveGranted=false
            return
        }
        if(key=="scanner") {
            settleDrawer(false)
            focusManager.clearFocus(force=true)
            keyboard?.hide()
            scannerOpen=true
            return
        }
        if(key=="downloads") {
            settleDrawer(false)
            focusManager.clearFocus(force=true)
            keyboard?.hide()
            downloadsOpen=true
            return
        }
        val managementSection=PersonalManagementNavigation.section(key,school.id)
        if(managementSection!=null) {
            if((managementSection=="账户与安全" || managementSection=="账户") && qqState.profile==null) {
                settleDrawer(false)
                focusManager.clearFocus()
                keyboard?.hide()
                authOverlayOpen=true
                return
            }
            settleDrawer(false)
            settingsTarget=managementSection
            settingsStack=ArrayList(PersonalManagementNavigation.initialStack(managementSection))
            focusManager.clearFocus()
            keyboard?.hide()
            settingsOpen=true
            return
        }
        val external=BusinessNavigation.external(key)
        if(external!=null) {
            if(CampusBusinessPolicy.gate(business,key,archive)==AccessGate.OPEN) {
                if(key=="official_cloud" && business.school.id=="bupt" && business.identity!=null) {
                    val target="bupt_web/ucloud_home"
                    if(CampusNavigationPolicy.shouldPush(route,target)) {
                        focusManager.clearFocus(force=true)
                        keyboard?.hide()
                        nav.navigate(target)
                    }
                } else open(external)
            }
            else scope.launch { snackbar.showSnackbar("当前学校不支持该服务") }
        } else {
            val target=if(key.startsWith("bupt_web/ucloud_assignment/")) {
                webAssignmentId=Uri.decode(key.removePrefix("bupt_web/ucloud_assignment/"))
                "bupt_web/ucloud_assignment"
            } else CampusNavigationPolicy.detailRoute(key)
            if(CampusNavigationPolicy.shouldPush(route,target)) {
                focusManager.clearFocus(force=true)
                keyboard?.hide()
                nav.navigate(target)
            }
        }
        settleDrawer(false)
    }
    val goLatest by rememberUpdatedState<(String)->Unit>({ go(it) })
    fun switchTab(key:String) {
        if(key==activeTab) return
        focusManager.clearFocus(force=true)
        keyboard?.hide()
        if(key=="schedule") {
            scheduleNav.reset("schedule")
            dailyPager.requestScrollToPage(0)
        }
        activeTab=key
    }
    fun exitSettings() {
        focusManager.clearFocus()
        keyboard?.hide()
        settingsOpen=false
    }
    var scopeGeneration by remember { mutableIntStateOf(0) }
    fun resetBusinessStacks() {
        homeNav.reset("home")
        scheduleNav.reset("schedule")
        moreNav.reset("services")
        myNav.reset("my")
        vm.pageScrollMemory.clear()
        scopeGeneration++
        dailyVisit++
    }
    fun returnHomeAfterSchoolRemoval() {
        resetBusinessStacks()
        activeTab="home"
        settleDrawer(false)
        exitSettings()
    }
    var previousScope by remember { mutableStateOf<Pair<Pair<String,String?>,Boolean>?>(null) }
    LaunchedEffect(business.ready,business.scopeKey,archive) {
        if(!business.ready) return@LaunchedEffect
        val next=business.scopeKey to archive
        val previous=previousScope
        previousScope=next
        if(previous==null) {
            // A new process must never restore a detail stack from a different prior account.
            resetBusinessStacks()
            if(business.school.id=="none") activeTab="home"
        } else if(previous!=next) {
            if(CampusNavigationPolicy.requiresReset(previous.first,next.first,previous.second,next.second)) resetBusinessStacks()
            else { vm.pageScrollMemory.clear();scopeGeneration++ }
            if(previous.first.first!="none" && business.school.id=="none") {
                activeTab="home"
                exitSettings()
            }
        }
    }
    val target by vm.reminders.target.collectAsStateWithLifecycle()
    LaunchedEffect(target,business.ready,previousScope,hasArchive,archive) {
        val request=target ?: return@LaunchedEffect
        if(!business.ready || previousScope==null) return@LaunchedEffect
        sheetCourseId=null
        if(request.archive && !archive) {
            if(hasArchive && business.provider.supportsMobileAcademic) archivePrompt=true
            else vm.reminders.target.value=null
            return@LaunchedEffect
        }
        vm.reminders.target.value=null
        settingsOpen=false
        scannerOpen=false
        val destination=if(request.route.startsWith("course/")) {
            val id=Uri.decode(request.route.removePrefix("course/"))
            if(data.optJSONObject("academicSchedule")?.optJSONArray("courses").objects().any { it.text("id")==id })
                "course/"+Uri.encode(id) else "schedule"
        } else request.route
        goLatest(destination)
    }
    val downloadNotice by vm.downloads.notice.collectAsStateWithLifecycle()
    LaunchedEffect(message) { if(message.isNotBlank()) { snackbar.showSnackbar(message); vm.clearMessage() } }
    LaunchedEffect(downloadNotice, downloadsOpen) {
        if(!downloadsOpen && downloadNotice.isNotBlank()) {
            val text=downloadNotice
            vm.downloads.clearNotice()
            val result=snackbar.showSnackbar(
                message=text,
                actionLabel=if(text.startsWith("已开始下载") || text.startsWith("下载完成")) "查看" else null,
                duration=SnackbarDuration.Short
            )
            if(result==SnackbarResult.ActionPerformed) {
                focusManager.clearFocus(force=true)
                keyboard?.hide()
                downloadsOpen=true
            }
        }
    }
    fun webDownloadHandler(sourceLabel:String): (String, String, String, String, Long, String, String) -> Unit =
        { url, ua, cd, mime, len, cookie, referer ->
            vm.downloads.enqueue(
                url=url,
                sourceLabel=sourceLabel,
                contentDisposition=cd,
                mimeType=mime,
                cookieHeader=cookie,
                referer=referer,
                userAgent=ua,
                totalBytesHint=len
            )
        }
    val attachmentDownloadHandler: (String, String) -> Unit = { url, name ->
        val cookie=runCatching { android.webkit.CookieManager.getInstance().getCookie(url).orEmpty() }.getOrDefault("")
        vm.downloads.enqueue(
            url=url,
            sourceLabel="作业附件",
            fallbackFileName=name,
            cookieHeader=cookie
        )
    }
    CompositionLocalProvider(LocalCampusHaptics provides hapticsEnabled,LocalScrollMemory provides vm.pageScrollMemory) { CampusTheme(mode,design) {
        val menuProgress=drawerProgress
        val drawerVisible=drawerOpen || menuProgress>0f
        val settleLatest by rememberUpdatedState<(Boolean)->Unit>({ settleDrawer(it) })
        val tapFeedback=rememberCampusTapFeedback()
        val authOverlayShowing = !showOnboarding && authOverlayOpen
        val authOverlayAnim = remember { Animatable(if (authOverlayShowing) 1f else 0f) }
        var authOverlayBackAction by remember { mutableStateOf<(() -> Unit)?>(null) }
        LaunchedEffect(authOverlayShowing) {
            authOverlayAnim.animateTo(
                targetValue = if (authOverlayShowing) 1f else 0f,
                animationSpec = PageMotion.scalar()
            )
        }
        val authOverlayActive = authOverlayShowing || authOverlayAnim.value > 0.001f
        val downloadsAnim = remember { Animatable(if (downloadsOpen) 1f else 0f) }
        LaunchedEffect(downloadsOpen) {
            downloadsAnim.animateTo(
                targetValue = if (downloadsOpen) 1f else 0f,
                animationSpec = PageMotion.scalar()
            )
        }
        val downloadsActive = downloadsOpen || downloadsAnim.value > 0.001f
        var onboardingStep by remember { mutableStateOf(AuthFlowStep.WELCOME) }
        var onboardingBackAction by remember { mutableStateOf<(() -> Unit)?>(null) }
        var onboardingFormProgress by remember { mutableFloatStateOf(0f) }
        var onboardingExitFromWelcome by remember { mutableStateOf(true) }
        SideEffect {
            if (showOnboarding) onboardingExitFromWelcome = (onboardingStep == AuthFlowStep.WELCOME)
        }
        val onboardingAnim = remember { Animatable(if (showOnboarding) 1f else 0f) }
        LaunchedEffect(showOnboarding) {
            if (showOnboarding) {
                onboardingAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(220, easing = FastOutSlowInEasing)
                )
            } else if (onboardingAnim.value > 0.001f) {
                val fromWelcome = (onboardingStep == AuthFlowStep.WELCOME)
                onboardingExitFromWelcome = fromWelcome
                onboardingAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = if (fromWelcome) {
                        tween(PageMotion.scannerDurationMs, easing = FastOutSlowInEasing)
                    } else {
                        PageMotion.scalar()
                    }
                )
                onboardingStep = AuthFlowStep.WELCOME
                onboardingFormProgress = 0f
            } else {
                onboardingStep = AuthFlowStep.WELCOME
                onboardingFormProgress = 0f
            }
        }
        val onboardingActive = showOnboarding || onboardingAnim.value > 0.001f
        val onboardingFormExitProgress = if (!showOnboarding && !onboardingExitFromWelcome && onboardingActive) {
            onboardingAnim.value.coerceIn(0f, 1f)
        } else 0f
        val headerAlpha = when {
            showOnboarding -> PageMotion.incomingAlpha(onboardingFormProgress.coerceIn(0f, 1f))
            onboardingActive && onboardingExitFromWelcome -> (1f - onboardingAnim.value).coerceIn(0f, 1f)
            else -> 1f
        }
        val headerMorphBack = when {
            showOnboarding -> 1f
            onboardingActive && !onboardingExitFromWelcome -> onboardingAnim.value.coerceIn(0f, 1f)
            else -> 0f
        }
        val onboardingHeaderVisible = headerAlpha > 0.001f
        var mainCommitBack by remember { mutableStateOf<(() -> Unit)?>(null) }
        Box(Modifier.fillMaxSize().clipToBounds().background(MaterialTheme.colorScheme.background)) {
            Box(Modifier.fillMaxSize().graphicsLayer {
                translationX=size.width*motion.planeOffset(CampusPagePlane.Main)
            }) {
            // The panel enters from the left at exactly the same speed as the page.
            if(drawerVisible) Box(Modifier.fillMaxHeight().fillMaxWidth(PushDrawerMotion.fraction)
                .graphicsLayer { translationX=-size.width*(1f-menuProgress) }
                .background(MaterialTheme.colorScheme.surface)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal=24.dp),contentAlignment=Alignment.Center) {
                Column(horizontalAlignment=Alignment.CenterHorizontally,
                    verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    Text("恭喜，找到一间空闲侧栏。",fontSize=21.sp,lineHeight=30.sp,
                        fontWeight=FontWeight.SemiBold,textAlign=TextAlign.Center)
                    Text("本侧栏正在认真摸鱼。",fontSize=14.sp,lineHeight=21.sp,
                        color=MaterialTheme.colorScheme.onSurfaceVariant,textAlign=TextAlign.Center)
                    Text("别等了，左滑回去上课吧。",fontSize=13.sp,lineHeight=19.sp,
                        color=MaterialTheme.colorScheme.onSurfaceVariant,textAlign=TextAlign.Center)
                }
            }
            Box(Modifier.fillMaxSize().graphicsLayer { translationX=size.width*PushDrawerMotion.fraction*menuProgress }
                .then(if(drawerVisible) Modifier.clearAndSetSemantics { } else Modifier)) {
            Scaffold(
                modifier=Modifier.fillMaxSize(),
                containerColor=MaterialTheme.colorScheme.background,
                contentWindowInsets=WindowInsets(0,0,0,0),
                snackbarHost={SnackbarHost(snackbar)},
                content={ innerPadding ->
                    val statusTop=WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
                    val topGuard=statusTop+MainChromeMetrics.topSolidExtraDp.dp
                    val navBottom=WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
                    val bottomShowing=motion.from.bottom || motion.to.bottom
                    val classicRoot=bottomShowing && !glassMode
                    val bottomBlur=navBottom+MainChromeMetrics.classicBottomBlurDp.dp
                    val bottomGuard=navBottom+MainChromeMetrics.classicBottomSolidDp.dp
                    CampusPageLayers(Modifier.fillMaxSize().padding(innerPadding).consumeWindowInsets(innerPadding),glassNavigation=glassMode,sampled={
                // All tab hosts stay measured. Place the new root in the same frame, without alpha layers.
                val tabs=listOf("home" to homeNav,"schedule" to scheduleNav,"services" to moreNav,"my" to myNav)
                Layout(
                    modifier=Modifier.fillMaxSize().imePadding().graphicsLayer {
                        val fadeDriver=maxOf(authOverlayAnim.value,onboardingFormExitProgress)
                        val overlayFade=if(authOverlayActive || onboardingFormExitProgress>0.001f) PageMotion.outgoingAlpha(fadeDriver) else 1f
                        alpha=motion.planeAlpha(CampusPagePlane.Main)*overlayFade
                    }.background(MaterialTheme.colorScheme.background),
                    content={
                        tabs.forEach { (tab,controller) ->
                            key(tab,scopeGeneration) {
                                val frame:PageFrame={ destination,body ->
                                    if(destination.startsWith("bupt_web/")) {
                                        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { body() }
                                    } else {
                                    val root=CampusNavigationPolicy.showsMainChrome(tab,destination)
                                    val daily=root && tab=="schedule"
                                    val headerHeight=if(daily) dailyFloatingHeaderHeight() else 78.dp
                                    val topSpace=maxOf(statusTop+headerHeight,MainChromeMetrics.topBlurDp.dp)
                                    Box(Modifier.fillMaxSize()) {
                                        Box(Modifier.fillMaxSize()
                                            .spatialBlur(1f,top=true,bottomEnabled=root && !glassMode,
                                            bottomHeight=bottomBlur,bottomSolid=bottomGuard,topHeight=topSpace)
                                            .background(MaterialTheme.colorScheme.background)) {
                                            CompositionLocalProvider(LocalPageTop provides topSpace,
                                                LocalPageBottom provides (navBottom+if(root) 98.dp else 16.dp)) { body() }
                                        }
                                        Box(Modifier.fillMaxWidth().height(topGuard).blockChromeTouches())
                                        CampusPageHeaderBackdrop(headerHeight) {
                                            if(root && tab=="home" && tab==activeTab) {
                                                HomeFloatingHeaderTitle(data,business,archive)
                                            }
                                            if(daily && tab==activeTab) {
                                                DailyTabStrip(
                                                    channels=dailyChannels,
                                                    selected=dailyPager.currentPage,
                                                    settled=dailyPager.settledPage,
                                                    onSelect={ page -> scope.launch { dailyPager.animateScrollToPage(page) } },
                                                    onLongPressManage={ dailyChannelSheetOpen=true }
                                                )
                                            }
                                        }
                                    }
                                    }
                                }
                                CompositionLocalProvider(LocalScrollScope provides "$tab/$scopeGeneration",LocalPageFrame provides frame) {
                                    CampusRouteHost(tab,controller,motion) {
                    campusPage("home") {
                        CampusHome(
                            data = data,
                            reference = reference,
                            context = business,
                            archive = archive,
                            go = { goLatest(it) },
                            cloudNotices = cloudMeta.visibleNotices,
                            onDismissNotice = vm.cloud::dismissNotice,
                            onRefreshNotices = vm.cloud::refreshNoticesIfStale
                        )
                    }
                    campusPage("schedule") {
                        key(dailyVisit,dailyChannelKey) {
                            DailyPager(dailyPager,dailyChannels) { dailyRoute ->
                                GatedBusiness(business,dailyRoute,archive,{goLatest(it)}) {
                                    when(dailyRoute) {
                                        "schedule" -> Schedule(data,::open,{goLatest(it)})
                                        "rooms" -> Rooms(data,campus,::open,mobile=if(archive) null else mobile,repo=vm.mobileAcademic)
                                        "bus" -> Bus(reference,campus,::open)
                                        "assignments" -> AcademicAssignmentsPage(
                                            data = data,
                                            ucloud = if(archive) null else ucloud,
                                            open = ::open,
                                            onSyncUcloud = { vm.syncBuptUcloud() },
                                            onLoadDetail = { vm.loadBuptAssignmentDetail(it) },
                                            onOpenUcloudWeb = if(business.school.id=="bupt" && !archive) ({ goLatest("bupt_web/ucloud") }) else null,
                                            onOpenAssignmentWeb = if(business.school.id=="bupt" && !archive) ({ id ->
                                                goLatest("bupt_web/ucloud_assignment/" + Uri.encode(id))
                                            }) else null,
                                            onDownloadAttachment = attachmentDownloadHandler
                                        )
                                        "exams" -> AcademicExamsPage(data,mobile,vm.mobileAcademic,campus,::open)
                                        else -> Unit
                                    }
                                }
                            }
                        }
                    }
                    campusPage("schedule/detail") { GatedBusiness(business,"schedule",archive,{goLatest(it)}) { Schedule(data,::open,{goLatest(it)}) } }
                    campusPage("grades") { GatedBusiness(business,"grades",archive,{goLatest(it)}) { Grades(data,mobile,vm.mobileAcademic,campus,::open) } }
                    campusPage("exams") { GatedBusiness(business,"exams",archive,{goLatest(it)}) { AcademicExamsPage(data,mobile,vm.mobileAcademic,campus,::open) } }
                    campusPage("assignments") {
                        GatedBusiness(business,"assignments",archive,{goLatest(it)}) {
                            AcademicAssignmentsPage(
                                data = data,
                                ucloud = if(archive) null else ucloud,
                                open = ::open,
                                onSyncUcloud = { vm.syncBuptUcloud() },
                                onLoadDetail = { vm.loadBuptAssignmentDetail(it) },
                                onOpenUcloudWeb = if(business.school.id=="bupt" && !archive) ({ goLatest("bupt_web/ucloud") }) else null,
                                onOpenAssignmentWeb = if(business.school.id=="bupt" && !archive) ({ id ->
                                    goLatest("bupt_web/ucloud_assignment/" + Uri.encode(id))
                                }) else null,
                                onDownloadAttachment = attachmentDownloadHandler
                            )
                        }
                    }
                    campusPage("bupt_web/ucloud") {
                        GatedBusiness(business,"bupt_web/ucloud",archive,{goLatest(it)}) {
                            BuptWebViewerPage("教学云作业",BuptWebSessionBridge.UCLOUD_ASSIGNMENTS_URL,schoolSsoCookies,vm.currentTeachingSession(),::open,vm::captureBuptUcloudCookies,webDownloadHandler("教学云")) { nav.popBackStack() }
                        }
                    }
                    campusPage("bupt_web/ucloud_assignment") {
                        GatedBusiness(business,"bupt_web/ucloud",archive,{goLatest(it)}) {
                            BuptWebViewerPage("作业详情",BuptWebSessionBridge.assignmentWebUrl(webAssignmentId),schoolSsoCookies,vm.currentTeachingSession(),::open,vm::captureBuptUcloudCookies,webDownloadHandler("教学云")) { nav.popBackStack() }
                        }
                    }
                    campusPage("bupt_web/ucloud_home") {
                        GatedBusiness(business,"bupt_web/ucloud_home",archive,{goLatest(it)}) {
                            BuptWebViewerPage("北邮教学云",BuptWebSessionBridge.UCLOUD_HOME_URL,schoolSsoCookies,vm.currentTeachingSession(),::open,vm::captureBuptUcloudCookies,webDownloadHandler("教学云")) { nav.popBackStack() }
                        }
                    }
                    campusPage("bupt_web/notices") {
                        GatedBusiness(business,"bupt_web/notices",archive,{goLatest(it)}) {
                            BuptWebViewerPage("北邮校园通知",BuptWebSessionBridge.OFFICIAL_NOTICES_URL,schoolSsoCookies,null,::open,onDownload=webDownloadHandler("校园通知")) { nav.popBackStack() }
                        }
                    }
                    campusPage("rooms") { GatedBusiness(business,"rooms",archive,{goLatest(it)}) { Rooms(data,campus,::open,mobile=if(archive) null else mobile,repo=vm.mobileAcademic) } }
                    campusPage("map") { GatedBusiness(business,"map",archive,{goLatest(it)}) { CampusMap(reference,campus) } }
                    campusPage("bus") { GatedBusiness(business,"bus",archive,{goLatest(it)}) { Bus(reference,campus,::open) } }
                    campusPage("services") { MorePage(business,archive,hasArchive,{ goLatest(it) }) }
                    campusPage("services/detail") { MorePage(business,archive,hasArchive,{ goLatest(it) }) }
                    campusPage("my") { MyPage(qqState.profile,business,archive,{ goLatest(it) }) }
                    campusPage("weather") { GatedBusiness(business,"weather",archive,{goLatest(it)}) { Weather(data,campus) } }
                    campusPage("notices") { GatedBusiness(business,"notices",archive,{goLatest(it)}) { Notices(reference,::open,{goLatest(it)},business.school.id=="bupt" && business.identity!=null) } }
                    BusinessNavigation.groups.forEach { group ->
                        campusPage(group.route) {
                            GatedBusiness(business,group.route,archive,{goLatest(it)}) {
                                val available=CampusBusinessPolicy.visibleGroups(business,archive).firstOrNull { it.route==group.route }
                                if(available!=null) BusinessCategory(available,{goLatest(it)})
                            }
                        }
                    }
                    campusPage("posts") { GatedBusiness(business,"posts",archive,{goLatest(it)}) { PersonalRecords(data,"posts") } }
                                    }
                                }
                            }
                        }
                    }
                ) { measurables,constraints ->
                    val pages=measurables.map { it.measure(constraints) }
                    val selected=tabs.indexOfFirst { it.first==activeTab }.coerceAtLeast(0)
                    layout(constraints.maxWidth,constraints.maxHeight) {
                        pages[selected].placeRelative(0,0)
                    }
                }
                    },overlay={
                    if(classicRoot && !motion.busy) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .imePadding().height(bottomGuard).blockChromeTouches())
                    if(bottomShowing) {
                        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().graphicsLayer {
                            val fadeDriver=maxOf(authOverlayAnim.value,onboardingFormExitProgress)
                            val overlayFade=if(authOverlayActive || onboardingFormExitProgress>0.001f) PageMotion.outgoingAlpha(fadeDriver) else 1f
                            alpha=motion.contentVisibility { it.bottom }*overlayFade
                            translationX=-size.width*motion.planeOffset(CampusPagePlane.Main)
                        }.then(if(motion.busy) Modifier.clearAndSetSemantics { } else Modifier)) {
                            CampusBottomNav(activeTab,design) { key ->
                                if(key!=activeTab) switchTab(key)
                                else if(key=="schedule") dailyPager.requestScrollToPage(0)
                            }
                        }
                    }
                    })
                })
                if(drawerVisible) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=PushDrawerMotion.scrimAlpha(LocalCampusDark.current)*menuProgress)))
            }
            // No pointer observer exists when closed: course-table swipes and system gestures
            // never open this drawer. While visible, this overlay owns input instead of the page.
            if(drawerVisible) Box(Modifier.fillMaxSize()
                .pointerInput(drawerOpen) {
                    detectTapGestures { point ->
                        if(point.x>=size.width*PushDrawerMotion.fraction*drawerProgress) {
                            tapFeedback()
                            settleLatest(false)
                        }
                    }
                }
                .pointerInput(drawerOpen) {
                    if(drawerOpen) detectHorizontalDragGestures(
                        onDragStart={ drawerAnimation?.cancel() },
                        onDragCancel={ settleLatest(true) },
                        onDragEnd={ settleLatest(!PushDrawerMotion.shouldClose(drawerProgress)) },
                        onHorizontalDrag={ change,delta ->
                            change.consume()
                            drawerProgress=PushDrawerMotion.drag(drawerProgress,delta,size.width.toFloat())
                        }
                    )
                }.clearAndSetSemantics {
                    contentDescription="侧栏已打开"
                    onClick(label="关闭侧栏") { settleLatest(false);true }
                })
            }
            fun commitBack() {
                when {
                    downloadsOpen -> downloadsOpen=false
                    scannerOpen -> scannerOpen=false
                    settingsOpen -> settingsHeader?.back?.invoke() ?: exitSettings()
                    nav.previous!=null -> nav.popBackStack()
                    else -> CampusNavigationPolicy.backTab(activeTab)?.let { switchTab(it) } ?: activity?.moveTaskToBack(true)
                }
            }
            val previousScene=scene.back(nav.previous)
            val canPreview=previousScene!=null && !drawerVisible && (!motion.busy || motion.gesturing) &&
                (!settingsOpen || scannerOpen || settingsHeader?.canPreviewBack==true)
            BackHandler(enabled=!drawerVisible && !canPreview && !motion.gesturing) { commitBack() }
            BackHandler(enabled=drawerVisible && !settingsOpen && !scannerOpen) { settleDrawer(false) }
            CampusPredictiveBack(canPreview,motion,previousScene) { commitBack() }
            if(settingsShowing) {
                Box(Modifier.fillMaxSize().graphicsLayer {
                    val overlayFade=if(authOverlayActive) PageMotion.outgoingAlpha(authOverlayAnim.value) else 1f
                    alpha=motion.planeAlpha(CampusPagePlane.Settings)*overlayFade
                    translationX=size.width*motion.planeOffset(CampusPagePlane.Settings)
                }.background(MaterialTheme.colorScheme.background).pointerInput(Unit) {
                    awaitPointerEventScope { while(true) { awaitPointerEvent() } }
                }) {
                    NativeSettings(backupData,mode,campus,appIcon,hapticsEnabled,vm,
                        {import.launch(arrayOf("application/json","text/plain","application/octet-stream"))},
                        { if (vm.prepareExport(archive)) export.launch("Campora-备份-${today()}.json") },::open,::exitSettings,
                        active=settingsOpen && !scannerOpen,initialSection=settingsTarget,
                        sectionStack=settingsStack,onSectionStackChange={settingsStack=ArrayList(it)},motion=motion,
                        onSchoolRemoved=::returnHomeAfterSchoolRemoval,onHeaderBinding={settingsHeader=it},
                        onOpenAuthFlow={authOverlayOpen=true},
                        onAccountLoggedOut={activeTab="my";exitSettings()})
                }
            }
            if(scannerShowing) {
                Box(Modifier.fillMaxSize().graphicsLayer {
                    alpha=motion.planeAlpha(CampusPagePlane.Scanner)
                    translationX=size.width*motion.planeOffset(CampusPagePlane.Scanner)
                }) {
                    CampusScanner(active=scannerOpen,onBack={scannerOpen=false},onOpen=::open,
                        onHeaderCameraVisible={scannerCameraVisible=it})
                }
            }
            if(authOverlayActive) {
                Box(
                    Modifier.fillMaxSize()
                        .graphicsLayer {
                            val p = authOverlayAnim.value.coerceIn(0f, 1f)
                            translationX = size.width * PageMotion.distance * (1f - p)
                            alpha = PageMotion.incomingAlpha(p)
                        }
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    Box(Modifier.fillMaxSize().blockChromeTouches())
                    CampusAccountOnboardingScreen(
                        repo=vm.qqAccount,
                        appIcon=appIcon,
                        open=::open,
                        startAtWelcome=false,
                        showTopBackButton=false,
                        active=authOverlayShowing,
                        onRegisterBackHandler={ authOverlayBackAction = it },
                        onSkip={ authOverlayOpen=false },
                        onAuthenticated={ authOverlayOpen=false }
                    )
                }
            }
            // The real previous page is visible but cannot receive touches during a preview.
            SideEffect { mainCommitBack = ::commitBack }
            if(motion.busy || motion.settled!=scene) Box(Modifier.fillMaxSize().blockChromeTouches().clearAndSetSemantics { })
        }
        sheetCourseId?.let { id ->
            key(id) { CourseSheet(data,id,onDismiss={ sheetCourseId=null }) }
        }
        if(dailyChannelSheetOpen) {
            DailyChannelSheet(dailyChannels,vm::setDailyChannels) { dailyChannelSheetOpen=false }
        }
        if(archivePrompt) SchoolConfirmationCard(
            title="浏览备份文件？",
            message="备份文件将单独展示，不会覆盖你当前的课表与成绩；随时可退出返回日常数据。",
            confirmLabel="查看备份",panel=MaterialTheme.colorScheme.surfaceVariant,ink=MaterialTheme.colorScheme.onSurface,
            muted=MaterialTheme.colorScheme.onSurfaceVariant,confirmInk=MaterialTheme.colorScheme.onSurface,
            onDismiss={archivePrompt=false;vm.reminders.target.value=null},onConfirm={archivePrompt=false;archiveGranted=true})
        if(pending!=null) SchoolConfirmationCard(title="导入这份备份？",message="导入后将替换之前保存的备份文件，不会影响你当前的教务数据；请确认这是你本人导出的 Campora 备份。",
            confirmLabel="确认导入",panel=MaterialTheme.colorScheme.surfaceVariant,ink=MaterialTheme.colorScheme.onSurface,
            muted=MaterialTheme.colorScheme.onSurfaceVariant,confirmInk=CampusDanger,
            onDismiss=vm::cancelImport,onConfirm=vm::confirmImport)
        if(onboardingActive) {
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer {
                        val p = onboardingAnim.value.coerceIn(0f, 1f)
                        if (!showOnboarding && !onboardingExitFromWelcome) {
                            translationX = size.width * PageMotion.distance * (1f - p)
                            alpha = PageMotion.incomingAlpha(p)
                        } else {
                            translationX = 0f
                            alpha = p
                        }
                    }
            ) {
                Box(Modifier.fillMaxSize().blockChromeTouches())
                CampusAccountOnboardingScreen(
                    repo=vm.qqAccount,
                    appIcon=appIcon,
                    open=::open,
                    startAtWelcome=true,
                    showTopBackButton=false,
                    active=showOnboarding,
                    onRegisterBackHandler={ onboardingBackAction = it },
                    onStepChange={ onboardingStep = it },
                    onWelcomeFormProgress={ onboardingFormProgress = it },
                    onHoldForSuccess={ onboardingQqSuccessHold = it },
                    onSkip={ onboardingDismissed = true; vm.markAccountOnboardingSeen() },
                    onAuthenticated={ onboardingDismissed = true; onboardingQqSuccessHold = false; vm.markAccountOnboardingSeen() }
                )
            }
        }
        if(downloadsActive) {
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer {
                        val p = downloadsAnim.value.coerceIn(0f, 1f)
                        translationX = size.width * PageMotion.distance * (1f - p)
                        alpha = PageMotion.incomingAlpha(p)
                    }
                    .background(MaterialTheme.colorScheme.background)
            ) {
                CampusDownloadsPage(
                    repo = vm.downloads,
                    active = downloadsOpen,
                    showHeaderButtons = false,
                    onBack = { downloadsOpen = false }
                )
            }
        }
        // Keep one unified 48dp top-left header above onboarding form steps AND downloads so exiting to Home morphs <- to = without sliding or double-disc ghosting.
        if(onboardingHeaderVisible) {
            val downloadItems by vm.downloads.items.collectAsStateWithLifecycle()
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    alpha = headerAlpha
                }
            ) {
                CampusFixedHeader(
                    scene=scene.header,
                    motion=motion,
                    settings=settingsHeader,
                    cameraVisible=scannerCameraVisible,
                    drawerProgress={ drawerProgress },
                    drawerVisible=drawerVisible && !settingsOpen && !scannerOpen && !downloadsActive && !authOverlayShowing && !showOnboarding,
                    authOverlayProgress={ maxOf(authOverlayAnim.value, headerMorphBack, downloadsAnim.value) },
                    onLeft={
                        if(downloadsOpen) {
                            downloadsOpen = false
                        } else if(showOnboarding && onboardingStep != AuthFlowStep.WELCOME) {
                            onboardingBackAction?.invoke()
                        } else if(authOverlayShowing) {
                            authOverlayBackAction?.invoke()
                        } else if(!motion.gesturing) {
                            if(!settingsOpen && !scannerOpen && mainChrome) { if(!motion.busy) settleDrawer(true) }
                            else mainCommitBack?.invoke()
                        }
                    },
                    onGo=goLatest
                )
                if(downloadsActive && downloadItems.isNotEmpty()) {
                    CampusDownloadsTopRightOverflow(
                        visible = true,
                        alpha = { downloadsAnim.value.coerceIn(0f, 1f) },
                        onClearAll = vm.downloads::clearAll
                    )
                }
            }
        }
        val forceUpdateInfo=cloudMeta.versionInfo?.takeIf { it.requiresForceUpdate(BuildConfig.VERSION_CODE) }
        if(forceUpdateInfo!=null) SchoolConfirmationCard(
            title="需要更新至 Campora ${forceUpdateInfo.latestVersionName}",
            message=forceUpdateInfo.releaseNotes.ifBlank { "当前版本已过低，请更新至最新正式版以继续使用。" },
            confirmLabel="前往下载",panel=MaterialTheme.colorScheme.surfaceVariant,ink=MaterialTheme.colorScheme.onSurface,
            muted=MaterialTheme.colorScheme.onSurfaceVariant,confirmInk=MaterialTheme.colorScheme.onSurface,
            onDismiss={},onConfirm={ open(forceUpdateInfo.downloadUrl) })
    } }
}