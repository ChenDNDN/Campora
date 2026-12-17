package cn.campora.app

import cn.campora.app.school.bupt.*
import android.app.Activity
import android.app.UiModeManager
import android.os.Build
import android.view.ViewTreeObserver
import android.graphics.drawable.ColorDrawable
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.core.view.WindowCompat
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.drawscope.scale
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
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import kotlinx.coroutines.Job
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import coil3.request.ImageRequest
import coil3.request.CachePolicy
import coil3.size.Size
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import cn.campora.app.data.*
import cn.campora.app.design.*
import cn.campora.app.feature.academic.*
import cn.campora.app.feature.account.*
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
private val routes = BusinessNavigation.titles
private val weekdays = listOf("一","二","三","四","五","六","日")
private fun campusName(value:String) = if(value == "xitucheng") "西土城路校区" else "沙河校区"
private fun today() = LocalDate.now(ZoneId.of("Asia/Shanghai"))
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
    LaunchedEffect(onboardingSeen,qqState.profile) {
        if(onboardingSeen==false && qqState.profile!=null) vm.markAccountOnboardingSeen()
    }
    val showOnboarding=onboardingSeen==false && qqState.ready && qqState.profile==null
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
        val managementSection=PersonalManagementNavigation.section(key,school.id)
        if(managementSection!=null) {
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
            val target=CampusNavigationPolicy.detailRoute(key)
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
    LaunchedEffect(message) { if(message.isNotBlank()) { snackbar.showSnackbar(message); vm.clearMessage() } }
    CompositionLocalProvider(LocalCampusHaptics provides hapticsEnabled,LocalScrollMemory provides vm.pageScrollMemory) { CampusTheme(mode,design) {
        val menuProgress=drawerProgress
        val drawerVisible=drawerOpen || menuProgress>0f
        val settleLatest by rememberUpdatedState<(Boolean)->Unit>({ settleDrawer(it) })
        val tapFeedback=rememberCampusTapFeedback()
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
                        alpha=motion.planeAlpha(CampusPagePlane.Main)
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
                    campusPage("home") { CampusHome(data,reference,business,archive,{ goLatest(it) },cloudMeta.visibleNotices,vm.cloud::dismissNotice) }
                    campusPage("schedule") {
                        key(dailyVisit,dailyChannelKey) {
                            DailyPager(dailyPager,dailyChannels) { dailyRoute ->
                                GatedBusiness(business,dailyRoute,archive,{goLatest(it)}) {
                                    when(dailyRoute) {
                                        "schedule" -> Schedule(data,::open,{goLatest(it)})
                                        "rooms" -> Rooms(data,campus,::open)
                                        "bus" -> Bus(reference,campus,::open)
                                        "assignments" -> Snapshot(
                                            data,"assignmentSnapshot","assignments",::open,
                                            ucloud=if(archive) null else ucloud,
                                            onSyncUcloud={vm.syncBuptUcloud()},
                                            onLoadDetail={vm.loadBuptAssignmentDetail(it)},
                                            onOpenUcloudWeb=if(business.school.id=="bupt" && !archive) ({goLatest("bupt_web/ucloud")}) else null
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
                            Snapshot(
                                data,"assignmentSnapshot","assignments",::open,
                                ucloud=if(archive) null else ucloud,
                                onSyncUcloud={vm.syncBuptUcloud()},
                                onLoadDetail={vm.loadBuptAssignmentDetail(it)},
                                onOpenUcloudWeb=if(business.school.id=="bupt" && !archive) ({goLatest("bupt_web/ucloud")}) else null
                            )
                        }
                    }
                    campusPage("bupt_web/ucloud") {
                        GatedBusiness(business,"bupt_web/ucloud",archive,{goLatest(it)}) {
                            BuptWebViewerPage("教学云作业",BuptWebSessionBridge.UCLOUD_ASSIGNMENTS_URL,schoolSsoCookies,::open) { nav.popBackStack() }
                        }
                    }
                    campusPage("bupt_web/ucloud_home") {
                        GatedBusiness(business,"bupt_web/ucloud_home",archive,{goLatest(it)}) {
                            BuptWebViewerPage("北邮教学云",BuptWebSessionBridge.UCLOUD_HOME_URL,schoolSsoCookies,::open) { nav.popBackStack() }
                        }
                    }
                    campusPage("bupt_web/notices") {
                        GatedBusiness(business,"bupt_web/notices",archive,{goLatest(it)}) {
                            BuptWebViewerPage("北邮校园通知",BuptWebSessionBridge.OFFICIAL_NOTICES_URL,schoolSsoCookies,::open) { nav.popBackStack() }
                        }
                    }
                    campusPage("rooms") { GatedBusiness(business,"rooms",archive,{goLatest(it)}) { Rooms(data,campus,::open) } }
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
                            alpha=motion.contentVisibility { it.bottom }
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
                    alpha=motion.planeAlpha(CampusPagePlane.Settings)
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
                        onOpenUcloudWeb={ exitSettings(); goLatest("bupt_web/ucloud") })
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
            // The real previous page is visible but cannot receive touches during a preview.
            if(motion.busy || motion.settled!=scene) Box(Modifier.fillMaxSize().blockChromeTouches().clearAndSetSemantics { })
            CampusFixedHeader(scene=scene.header,motion=motion,settings=settingsHeader,
                cameraVisible=scannerCameraVisible,
                drawerProgress={drawerProgress},drawerVisible=drawerVisible && !settingsOpen && !scannerOpen,
                onLeft={
                    if(!motion.gesturing) {
                        if(!settingsOpen && !scannerOpen && mainChrome) { if(!motion.busy) settleDrawer(true) }
                        else commitBack()
                    }
                },onGo=goLatest)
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
        if(showOnboarding) {
            BackHandler(enabled=true) { vm.markAccountOnboardingSeen() }
            CampusAccountOnboardingScreen(
                repo=vm.qqAccount,
                appIcon=appIcon,
                open=::open,
                onSkip=vm::markAccountOnboardingSeen,
                onAuthenticated=vm::markAccountOnboardingSeen
            )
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
private val LocalSchoolProvider=staticCompositionLocalOf<SchoolProvider> { SchoolProviders.resolve("none") }
private val LocalArchiveViewing=staticCompositionLocalOf { false }
private val LocalArchiveExit=staticCompositionLocalOf<()->Unit> { {} }
@Composable internal fun Page(content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    val archive=LocalArchiveViewing.current
    val exit=LocalArchiveExit.current
    val state=rememberCampusListState()
    val padding=PaddingValues(start=20.dp,end=20.dp,top=LocalPageTop.current,bottom=LocalPageBottom.current)
    LazyColumn(Modifier.fillMaxSize(),state=state,contentPadding=padding,verticalArrangement=Arrangement.spacedBy(12.dp)) {
        if(archive) item(key="archive-scope-notice") { Panel { Line("离线备份","未验证所属账号 · 退出查看",{exit()}) } }
        content()
    }
}
@Composable private fun Heading(title:String,subtitle:String="") {
    val daily=LocalDailyPage.current
    Column(verticalArrangement=Arrangement.spacedBy(5.dp)) {
        if(!daily) Text(title,fontSize=26.sp,fontWeight=FontWeight.SemiBold)
        if(subtitle.isNotBlank()) Text(subtitle,color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=13.sp)
    }
}
@Composable private fun Panel(content:@Composable ColumnScope.()->Unit) {
    val dark=LocalCampusDark.current
    val shape=RoundedCornerShape(24.dp)
    val stroke=CampusPalette.cardBorder(dark)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(CampusPalette.card(dark))
            .then(if(stroke.alpha>0f) Modifier.border(.5.dp,stroke,shape) else Modifier)
            .padding(16.dp),
        verticalArrangement=Arrangement.spacedBy(8.dp),
        content=content
    )
}
@Composable private fun PanelDivider() {
    HorizontalDivider(thickness=.5.dp,color=CampusPalette.divider(LocalCampusDark.current))
}
@Composable internal fun CampusPillChip(
    selected:Boolean,
    label:String,
    enabled:Boolean=true,
    onClick:()->Unit
) {
    val dark=LocalCampusDark.current
    val shape=RoundedCornerShape(50)
    val bg=if(selected) CampusPalette.accent(dark) else CampusPalette.card(dark)
    val fg=if(selected) CampusPalette.onAccent(dark) else CampusPalette.ink(dark)
    val stroke=if(selected) Color.Transparent else CampusPalette.cardBorder(dark)
    Box(
        Modifier.heightIn(min=36.dp).clip(shape).background(bg)
            .then(if(stroke.alpha>0f) Modifier.border(.5.dp,stroke,shape) else Modifier)
            .campusClickable(enabled=enabled,role=Role.Tab,onClick=onClick)
            .padding(horizontal=15.dp,vertical=8.dp),
        contentAlignment=Alignment.Center
    ) {
        Text(label,fontSize=13.sp,fontWeight=if(selected) FontWeight.SemiBold else FontWeight.Medium,
            color=if(enabled) fg else fg.copy(alpha=.45f),maxLines=1)
    }
}
@Composable private fun Line(title:String,subtitle:String="",action:(()->Unit)?=null) {
    val mod=if(action!=null) Modifier.campusClickable(role=Role.Button,onClick=action) else Modifier
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).then(mod).padding(vertical=11.dp,horizontal=4.dp),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) { Text(title,fontWeight=FontWeight.Medium,fontSize=16.sp); if(subtitle.isNotBlank()) Text(subtitle,color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=13.sp) }
        if(action!=null) Icon(Icons.Default.KeyboardArrowRight,null,tint=MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha=.65f),modifier=Modifier.size(20.dp))
    }
}
@Composable private fun External(url:String, label:String="前往学校官方系统",open:(String)->Unit) {
    val dark=LocalCampusDark.current
    Row(
        Modifier.fillMaxWidth().heightIn(min=46.dp).clip(RoundedCornerShape(50))
            .background(CampusPalette.control(dark))
            .campusClickable(role=Role.Button) { open(url) }
            .padding(horizontal=18.dp,vertical=11.dp),
        horizontalArrangement=Arrangement.Center,
        verticalAlignment=Alignment.CenterVertically
    ) {
        Text(label,fontSize=14.sp,fontWeight=FontWeight.Medium,color=CampusPalette.ink(dark))
        Spacer(Modifier.width(5.dp))
        Text("↗",fontSize=15.sp,fontWeight=FontWeight.Medium,color=CampusPalette.muted(dark))
    }
}
@Composable private fun CacheNotice(s:JSONObject?,route:String,open:(String)->Unit) { Panel {
    val live=s?.optBoolean("mobileLive")==true
    Text(if(live) "学校移动教务 · 已查询" else if(s==null) "尚未获取数据" else "离线备份 · 未认证",fontWeight=FontWeight.SemiBold)
    Text(if(s==null) "北邮用户可在我的 › 学校 › 教务查询连接并同步，或导入本人离线备份。" else "获取时间："+s.text("fetchedAt").ifBlank { "未提供" }+"。请以学校官方系统为准。",fontSize=13.sp)
    if(!live) LocalSchoolProvider.current.academicPortals[route]?.let { External(it,open=open) }
} }
internal fun visibleCourses(data:JSONObject,week:Int):Pair<List<JSONObject>,Int> {
    val s=data.optJSONObject("academicSchedule")
    val deleted=data.optJSONArray("academicDeletions").objects()
    val owner=s?.text("accountKey").orEmpty().ifBlank { "legacy:${s?.text("accountLabel")}|${s?.text("fetchedAt")}" }
    fun arrayEquals(raw:String, expected:List<String>):Boolean = runCatching { val a=org.json.JSONArray(raw); a.length()==expected.size && expected.indices.all { a.getString(it)==expected[it] } }.getOrDefault(false)
    val rules=deleted.filter { arrayEquals(it.text("scope"),listOf(owner,s?.text("termId").orEmpty(),s?.text("termStart").orEmpty())) }
    val courses=s?.optJSONArray("courses").objects().filter { c ->
        val meeting="${c.optInt("day")}|${c.optInt("startSlot")}|${c.optInt("endSlot")}"
        week in c.optJSONArray("weeks").ints() && rules.none { r ->
            val group=c.text("courseKey"); val same=if(group.isNotBlank()) r.text("course")==group else arrayEquals(r.text("course"),listOf(c.text("name"),c.text("teacher")))
            same && (r.optInt("week",-1)==0 || r.optInt("week",-1)==week && r.text("meeting")==meeting)
        }
    }.sortedWith(compareBy({it.optInt("day")},{it.optInt("startSlot")}))
    return courses to rules.size
}

@Composable private fun Schedule(data:JSONObject,open:(String)->Unit,go:(String)->Unit) {
    val s=data.optJSONObject("academicSchedule")
    val start=runCatching { LocalDate.parse(s?.text("termStart")) }.getOrNull()
    val total=s?.optInt("weeks",1)?.coerceIn(1,32)?:1
    val now by produceState(java.time.ZonedDateTime.now(ZoneId.of("Asia/Shanghai"))) {
        while(true) { value=java.time.ZonedDateTime.now(ZoneId.of("Asia/Shanghai")); kotlinx.coroutines.delay(15_000L) }
    }
    var week by rememberSaveable(s?.text("termId"),s?.text("termStart")) { mutableIntStateOf(start?.let { AcademicLogic.week(it,now.toLocalDate(),total) } ?: 1) }
    val activeWeek=week.coerceIn(1,total)
    var daily by rememberSaveable { mutableStateOf(false) }
    var day by rememberSaveable { mutableIntStateOf(now.dayOfWeek.value) }
    val (courses,ruleCount)=visibleCourses(data,activeWeek)
    Page {
        if(s==null) item { Heading("课程表"); CacheNotice(null,"schedule",open) }
        else {
            item {
                val dark=LocalCampusDark.current
                val cardFill=CampusPalette.card(dark)
                val cardStroke=CampusPalette.cardBorder(dark)
                val controlFill=CampusPalette.control(dark)
                val ink=CampusPalette.ink(dark)
                val muted=CampusPalette.muted(dark)
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(8.dp)
                ) {
                    // Apple Calendar-style floating capsule week switcher
                    Row(
                        Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(50))
                            .background(cardFill)
                            .then(if(cardStroke.alpha>0f) Modifier.border(.5.dp,cardStroke,RoundedCornerShape(50)) else Modifier)
                            .padding(horizontal=4.dp),
                        verticalAlignment=Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(36.dp).clip(CircleShape)
                                .campusClickable(enabled=activeWeek>1,role=Role.Button) { week=activeWeek-1 },
                            contentAlignment=Alignment.Center
                        ) {
                            Icon(Icons.Default.KeyboardArrowLeft,"上一周",
                                tint=if(activeWeek>1) ink else muted.copy(alpha=.35f),modifier=Modifier.size(20.dp))
                        }
                        Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally) {
                            Text("第 ${activeWeek} 周",fontWeight=FontWeight.SemiBold,fontSize=14.sp,lineHeight=17.sp,color=ink,maxLines=1)
                            start?.let {
                                val monday=AcademicLogic.courseDate(it,activeWeek,1)
                                val sunday=monday.plusDays(6)
                                Text("${monday.monthValue}/${monday.dayOfMonth} – ${sunday.monthValue}/${sunday.dayOfMonth}",
                                    fontSize=10.sp,lineHeight=12.sp,color=muted,maxLines=1)
                            }
                        }
                        Box(
                            Modifier.size(36.dp).clip(CircleShape)
                                .campusClickable(enabled=activeWeek<total,role=Role.Button) { week=activeWeek+1 },
                            contentAlignment=Alignment.Center
                        ) {
                            Icon(Icons.Default.KeyboardArrowRight,"下一周",
                                tint=if(activeWeek<total) ink else muted.copy(alpha=.35f),modifier=Modifier.size(20.dp))
                        }
                    }
                    // Segmented Week / Day capsule
                    Row(
                        Modifier.height(44.dp).clip(RoundedCornerShape(50))
                            .background(controlFill).padding(3.dp),
                        verticalAlignment=Alignment.CenterVertically
                    ) {
                        listOf(false to "周",true to "日").forEach { (isDay,lbl) ->
                            val on=daily==isDay
                            Box(
                                Modifier.fillMaxHeight().clip(RoundedCornerShape(50))
                                    .background(if(on) cardFill else Color.Transparent)
                                    .campusClickable(role=Role.Tab) { daily=isDay }
                                    .padding(horizontal=13.dp),
                                contentAlignment=Alignment.Center
                            ) {
                                Text(lbl,fontSize=13.sp,fontWeight=if(on) FontWeight.SemiBold else FontWeight.Medium,
                                    color=if(on) ink else muted)
                            }
                        }
                    }
                    // Compact Today pill
                    Box(
                        Modifier.height(44.dp).clip(RoundedCornerShape(50))
                            .background(cardFill)
                            .then(if(cardStroke.alpha>0f) Modifier.border(.5.dp,cardStroke,RoundedCornerShape(50)) else Modifier)
                            .campusClickable(role=Role.Button) {
                                start?.let { AcademicLogic.week(it,now.toLocalDate(),total) }?.let { week=it }
                                day=now.dayOfWeek.value
                            }.padding(horizontal=14.dp),
                        contentAlignment=Alignment.Center
                    ) {
                        Text("今天",fontSize=13.sp,fontWeight=FontWeight.Medium,color=ink)
                    }
                }
                if(daily) {
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                        weekdays.forEachIndexed { i,n ->
                            CampusPillChip(selected=day==i+1,label="周$n") { day=i+1 }
                        }
                    }
                }
            }
            item {
                AcademicTimetable(courses,start,activeWeek,daily,day,now,onCourse={ go("course/"+Uri.encode(it)) })
            }
            item {
                val live=s.optBoolean("mobileLive")
                val fetched=s.text("fetchedAt").ifBlank { "未提供" }
                val meta=buildList {
                    add(if(live) "学校移动教务 · 已查询" else "离线备份课表")
                    if(s.text("termId").isNotBlank()) add(s.text("termId"))
                    add("获取时间：$fetched")
                    if(ruleCount>0) add("含 ${ruleCount} 条隐藏规则")
                }.joinToString(" · ")
                CampusHintNote(
                    text="$meta\n课程信息仅供参考，请以学校官方教务系统为准。",
                    fontSize=12.sp,
                    lineHeight=18.sp,
                    color=MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier=Modifier.fillMaxWidth().padding(horizontal=6.dp,vertical=2.dp)
                )
            }
        }
    }
}

@Composable private fun AcademicTermPicker(terms:List<String>,selected:String,busy:Boolean,onSelect:(String)->Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        (listOf("")+terms.filter { it.isNotBlank() }.distinct()).forEach { term ->
            CampusPillChip(selected=selected==term,label=term.ifBlank { "当前学期" },enabled=!busy) { onSelect(term) }
        }
    }
}
@Composable private fun AcademicRefreshStatus(state:MobileAcademicState,kind:MobileQuery,onRefresh:()->Unit) {
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        val active=kind in state.activeQueries
        Text(when {
            active->"刷新中"
            kind in state.failedQueries->"刷新失败"
            kind in state.completedQueries->"刷新完成"
            else->""
        },Modifier.weight(1f),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        IconButton(interactionSource=rememberCampusPressSource(),enabled=!state.busy,onClick=onRefresh) {
            if(active) CircularProgressIndicator(Modifier.size(18.dp),strokeWidth=2.dp)
            else Icon(Icons.Default.Refresh,"刷新")
        }
    }
}
@Composable private fun Grades(data:JSONObject,mobile:MobileAcademicState,repo:MobileAcademicRepository,campus:String,open:(String)->Unit) {
    val s=data.optJSONObject("gradeSnapshot")
    val terms=s?.optJSONArray("terms").objects()
    val online=mobile.connected && mobile.account!=null
    var offlineSelected by rememberSaveable(s?.text("fetchedAt")) { mutableStateOf(s?.text("currentTerm").orEmpty()) }
    val selected=if(online) mobile.gradeTerm else offlineSelected
    val report=if(online) {
        val live=mobile.grades
        val current=if(selected.isBlank()) mobile.currentGradeTerm.ifBlank { live?.text("currentTerm").orEmpty() } else selected
        live?.optJSONArray("terms").objects().firstOrNull { it.text("id")==current }
            ?: if(selected.isBlank() && live==null) terms.firstOrNull { it.text("id")==s?.text("currentTerm") } else null
    } else terms.firstOrNull { it.text("id")==offlineSelected } ?: terms.firstOrNull()
    Page {
        item {
            Heading("成绩查询")
            if(online) {
                AcademicTermPicker(mobile.terms+terms.map { it.text("id") },selected,mobile.busy) { repo.query(MobileQuery.GRADES,it,campus) }
                AcademicRefreshStatus(mobile,MobileQuery.GRADES) { repo.query(MobileQuery.GRADES,selected,campus) }
            } else if(terms.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    terms.forEach { t -> CampusPillChip(selected=t==report,label=t.text("id")) { offlineSelected=t.text("id") } }
                }
            }
            CacheNotice(if(report==null) null else s,"grades",open)
            report?.let {
                Spacer(Modifier.height(6.dp))
                Panel {
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                            Text("学期 GPA",fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(it.text("id").ifBlank { "当前学期" },fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(it.text("gpa").ifBlank { "未提供" },fontSize=26.sp,fontWeight=FontWeight.SemiBold)
                    }
                }
            }
            if(report==null) Text("尚未获取所选学期成绩",fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(report?.optJSONArray("items").objects()) { c -> Panel {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    Text(c.text("name"),fontSize=16.sp,fontWeight=FontWeight.Medium)
                    Text("学分 ${c.text("credit")} · 绩点 ${c.text("gpa")}" +
                        c.text("nature").takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty(),
                        fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(c.text("score"),fontSize=18.sp,fontWeight=FontWeight.SemiBold)
            }
        } }
    }
}
@Composable private fun Snapshot(data:JSONObject,key:String,route:String,open:(String)->Unit,
    mobile:MobileAcademicState?=null,repo:MobileAcademicRepository?=null,campus:String="",
    ucloud:BuptUcloudState?=null,onSyncUcloud:()->Unit={},onLoadDetail:(String)->Unit={},onOpenUcloudWeb:(()->Unit)?=null) {
    val online=route=="exams" && mobile?.connected==true && repo!=null
    val selected=mobile?.examTerm.orEmpty()
    val s=if(online && selected.isNotBlank()) mobile?.examReports?.get(selected) else data.optJSONObject(key)
    val all=s?.optJSONArray("items").objects()
    var filter by rememberSaveable { mutableStateOf("all") }
    var selectedCourse by rememberSaveable { mutableStateOf("") }
    val courseNames=remember(all,ucloud?.courses) {
        val fromUcloud=ucloud?.courses.orEmpty().map { it.name }.filter { it.isNotBlank() }
        val fromItems=all.map { it.text("course") }.filter { it.isNotBlank() }
        (fromUcloud+fromItems).distinct()
    }
    val rows=if(route=="assignments") {
        all.filter { row ->
            AcademicLogic.assignmentMatches(row.text("status"),filter) &&
                (selectedCourse.isBlank() || row.text("course")==selectedCourse)
        }
    } else all
    Page {
        item {
            Heading(routes.getValue(route))
            if(online && mobile!=null && repo!=null) {
                AcademicTermPicker(mobile.terms,selected,mobile.busy) { repo.query(MobileQuery.EXAMS,it,campus) }
                AcademicRefreshStatus(mobile,MobileQuery.EXAMS) { repo.query(MobileQuery.EXAMS,selected,campus) }
            }
            if(route=="assignments" && ucloud!=null) {
                val dark=LocalCampusDark.current
                Spacer(Modifier.height(8.dp))
                Panel {
                    Text(
                        if(ucloud.configured) "北邮教学云 · 课程与关联作业" else "北邮教学云作业",
                        fontWeight=FontWeight.SemiBold,fontSize=15.sp
                    )
                    Text(
                        when {
                            ucloud.busy -> "正在同步当前学期课程与作业…"
                            ucloud.configured && ucloud.fetchedAt.isNotBlank() ->
                                "已同步 ${ucloud.courses.size} 门课程 · ${ucloud.assignments.size} 项作业"
                            ucloud.configured && ucloud.status.isNotBlank() -> ucloud.status
                            ucloud.configured -> "点击右侧按钮同步教学云课程与作业"
                            else -> "可直接免密前往北邮教学云查看完整作业与附件"
                        },
                        fontSize=13.sp,lineHeight=19.sp,color=MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
                        if(onOpenUcloudWeb!=null) {
                            Box(
                                Modifier.weight(1f).heightIn(min=44.dp).clip(RoundedCornerShape(50))
                                    .background(CampusPalette.accent(dark))
                                    .campusClickable(role=Role.Button,onClick=onOpenUcloudWeb)
                                    .padding(horizontal=16.dp,vertical=10.dp),
                                contentAlignment=Alignment.Center
                            ) {
                                Text("免密查看教学云作业",fontSize=14.sp,fontWeight=FontWeight.SemiBold,color=CampusPalette.onAccent(dark))
                            }
                        }
                        if(ucloud.configured) {
                            Box(
                                Modifier.size(44.dp).clip(CircleShape).background(CampusPalette.control(dark))
                                    .campusClickable(enabled=!ucloud.busy,role=Role.Button,onClick=onSyncUcloud),
                                contentAlignment=Alignment.Center
                            ) {
                                if(ucloud.busy) CircularProgressIndicator(Modifier.size(18.dp),strokeWidth=2.dp)
                                else Icon(Icons.Default.Refresh,"刷新教学云作业",modifier=Modifier.size(20.dp))
                            }
                        }
                    }
                }
            } else {
                CacheNotice(s,route,open)
            }
        }
        if(route=="assignments" && courseNames.isNotEmpty()) item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                CampusPillChip(selected=selectedCourse.isBlank(),label="全部课程") { selectedCourse="" }
                courseNames.forEach { name ->
                    CampusPillChip(selected=selectedCourse==name,label=name) { selectedCourse=name }
                }
            }
        }
        if(route=="assignments" && (all.isNotEmpty() || ucloud==null)) item { Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            listOf("all" to "全部","pending" to "未完成","done" to "已完成").forEach { (id,label) ->
                CampusPillChip(selected=filter==id,label=label) { filter=id }
            }
        } }
        if(s!=null && rows.isEmpty()) item { Text("当前筛选没有记录",fontSize=14.sp,color=MaterialTheme.colorScheme.onSurfaceVariant) }
        items(rows) { c -> Panel {
            if(route=="exams") {
                Text(c.text("name"),fontSize=16.sp,fontWeight=FontWeight.SemiBold)
                Text(c.text("time"),fontSize=14.sp)
                val placeTeacher=listOf(c.text("place"),c.text("teacher")).filter { it.isNotBlank() }.joinToString(" · ")
                if(placeTeacher.isNotBlank()) Text(placeTeacher,fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                val dark=LocalCampusDark.current
                val itemId=c.text("id")
                val statusCode=c.text("status")
                val statusLabel=mapOf("99" to "未提交","0" to "已提交","1" to "已批改","2" to "已驳回")[statusCode]?:"状态未提供"
                val statusColor=when(statusCode) {
                    "99","2" -> CampusDanger
                    "0","1" -> if(dark) Color(0xFF7DD7A0) else Color(0xFF187449)
                    else -> CampusPalette.muted(dark)
                }
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    Text(c.text("course"),Modifier.weight(1f),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    Box(Modifier.clip(RoundedCornerShape(50)).background(statusColor.copy(alpha=if(dark) .18f else .12f))
                        .padding(horizontal=10.dp,vertical=4.dp)) {
                        Text(statusLabel,fontSize=12.sp,fontWeight=FontWeight.Medium,color=statusColor)
                    }
                }
                Text(c.text("title"),fontSize=16.sp,fontWeight=FontWeight.SemiBold)
                Text("截止：${c.text("due").ifBlank { "未公布" }}",fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                var show by remember(itemId) { mutableStateOf(false) }
                val liveDetail=if(itemId.isNotBlank()) ucloud?.details?.get(itemId) else null
                val loadingDetail=itemId.isNotBlank() && ucloud?.loadingDetailIds?.contains(itemId)==true
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(CampusPalette.control(dark))
                        .campusClickable(role=Role.Button) {
                            show=!show
                            if(show && itemId.isNotBlank() && ucloud!=null) onLoadDetail(itemId)
                        }
                        .padding(horizontal=14.dp,vertical=7.dp),
                    verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(6.dp)
                ) {
                    Text(if(show) "收起详情" else "查看详情",fontSize=13.sp,fontWeight=FontWeight.Medium)
                    if(loadingDetail) CircularProgressIndicator(Modifier.size(13.dp),strokeWidth=1.8.dp)
                }
                AnimatedVisibility(show) {
                    Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        val bodyText=liveDetail?.content?.takeIf { it.isNotBlank() }
                            ?: c.text("content").ifBlank { if(ucloud!=null) "暂无文字详情，可点击上方免密打开教学云查看原页" else "备份中未提供文字详情" }
                        SelectionContainer {
                            Text(bodyText,fontSize=14.sp,lineHeight=21.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val resources=liveDetail?.resources?.takeIf { it.isNotEmpty() }
                            ?: c.optJSONArray("resources")?.let { arr -> (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } } }.orEmpty()
                        if(resources.isNotEmpty()) {
                            Text("附件："+resources.joinToString("、"),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if(!liveDetail?.score.isNullOrBlank()) {
                            Text("得分：${liveDetail?.score}",fontSize=12.sp,fontWeight=FontWeight.Medium)
                        }
                        if(!liveDetail?.comment.isNullOrBlank()) {
                            Text("评语：${liveDetail?.comment}",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        } }
    }
}
@Composable private fun Rooms(data:JSONObject,campus:String,open:(String)->Unit) {
    val s=data.optJSONArray("classroomSnapshots").objects().find{it.text("campus")==campus}
    var query by rememberSaveable { mutableStateOf("") }
    val periods=s?.optJSONArray("periods").objects()
    Page {
        item {
            Heading("空闲教室",campusName(campus))
            Spacer(Modifier.height(8.dp))
            CacheNotice(s,"rooms",open)
            s?.let {
                Spacer(Modifier.height(8.dp))
                Text("查询日期 "+it.text("date")+if(it.optBoolean("mobileLive") && it.text("date")==today().toString()) " · 今日查询" else " · 历史参考",
                    fontSize=13.sp,color=MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value=query,onValueChange={query=it},placeholder={Text("搜索教室")},singleLine=true,
                shape=RoundedCornerShape(28.dp),modifier=Modifier.fillMaxWidth(),
                colors=OutlinedTextFieldDefaults.colors(
                    focusedContainerColor=CampusPalette.card(LocalCampusDark.current),
                    unfocusedContainerColor=CampusPalette.card(LocalCampusDark.current),
                    focusedBorderColor=CampusPalette.outlineStrong(LocalCampusDark.current),
                    unfocusedBorderColor=CampusPalette.outline(LocalCampusDark.current)
                )
            )
        }
        periods.forEach { p ->
            val a=p.optJSONArray("rooms")
            val names=if(a==null) emptyList() else (0 until a.length()).map{a.optString(it)}.filter{it.contains(query,true)}
            if(names.isNotEmpty()) {
                item {
                    Panel {
                        Text("${p.text("name")} ${p.text("time")}",fontSize=15.sp,fontWeight=FontWeight.SemiBold)
                        names.forEachIndexed { idx,room ->
                            if(idx>0) PanelDivider()
                            Text(room,fontSize=15.sp,modifier=Modifier.padding(vertical=4.dp))
                        }
                    }
                }
            }
        }
    }
}
@Composable private fun CampusMap(ref:JSONObject,campus:String) {
    var viewing by rememberSaveable(campus) { mutableStateOf(false) }
    val asset=if(campus=="xitucheng") "school/bupt/map_xitucheng.jpg" else "school/bupt/map_shahe.png"
    val title=campusName(campus)+"地图"
    Page {
        item { Heading("校园地图",campusName(campus)+" · 点击查看原图") }
        item {
            AsyncImage(model="file:///android_asset/$asset",contentDescription="放大查看$title",
                contentScale=ContentScale.Fit,modifier=Modifier.fillMaxWidth().height(360.dp)
                    .clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                    .campusClickable(role=Role.Button) { viewing=true })
        }
        val places=ref.optJSONArray("places").objects().filter{it.text("campus")==campus}
        if(places.isNotEmpty()) item {
            Panel {
                places.forEachIndexed { idx,place ->
                    if(idx>0) PanelDivider()
                    Line(place.text("name"),place.text("description"))
                }
            }
        }
    }
    if(viewing) MapLightbox(asset,title) { viewing=false }
}

@Composable private fun Bus(ref:JSONObject,campus:String,open:(String)->Unit) {
    var from by rememberSaveable(campus) { mutableStateOf(if(campus=="shahe") "shahe" else "xitucheng") }
    val schedule=ref.optJSONObject("busSchedule")
    val dark=LocalCampusDark.current
    val ink=CampusPalette.ink(dark)
    val muted=CampusPalette.muted(dark)
    val divider=CampusPalette.divider(dark)
    val nextBg=if(dark) Color(0xFF22362B) else Color(0xFFE7F6EE)
    val nextInk=if(dark) Color(0xFF7DD7A0) else Color(0xFF187449)

    var nowBeijing by remember { mutableStateOf(ZonedDateTime.now(ZoneId.of("Asia/Shanghai"))) }
    LaunchedEffect(Unit) {
        while(true) {
            delay(30_000L)
            nowBeijing=ZonedDateTime.now(ZoneId.of("Asia/Shanghai"))
        }
    }

    val todayDow=nowBeijing.dayOfWeek.value
    val nowMinutes=nowBeijing.hour*60+nowBeijing.minute
    val fromArray=schedule?.optJSONArray(from)
    val trips=remember(fromArray) { noticeRows(fromArray) }
    val todayTrips=remember(fromArray,todayDow) { busTrips(fromArray,todayDow) }
    val nextBus=remember(fromArray,todayDow,nowMinutes) { nextBusTrip(fromArray,todayDow,nowMinutes) }
    val tomorrowDow=if(todayDow==7) 1 else todayDow+1
    val tomorrowFirst=remember(fromArray,tomorrowDow) { busTrips(fromArray,tomorrowDow).firstOrNull() }
    val boardingPoint=if(from=="shahe") "学生活动中心南侧" else "教三楼西侧"

    Page {
        item(key="bus-header") {
            Row(
                Modifier.fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(50))
                    .background(CampusPalette.control(dark))
                    .padding(3.dp),
                horizontalArrangement=Arrangement.spacedBy(2.dp)
            ) {
                listOf("xitucheng" to "西土城 → 沙河","shahe" to "沙河 → 西土城").forEach { (key,label) ->
                    val selected=from==key
                    Box(
                        Modifier.weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                            .background(if(selected) CampusPalette.card(dark) else Color.Transparent)
                            .campusClickable(role=Role.Tab) { from=key },
                        contentAlignment=Alignment.Center
                    ) {
                        Text(
                            label,
                            fontSize=13.5.sp,
                            fontWeight=if(selected) FontWeight.SemiBold else FontWeight.Medium,
                            color=if(selected) ink else muted
                        )
                    }
                }
            }
        }
        item(key="bus-next-overview") {
            Panel {
                Row(
                    Modifier.fillMaxWidth().height(24.dp),
                    verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.SpaceBetween
                ) {
                    Text(
                        "发车地点 · $boardingPoint",
                        fontSize=13.5.sp,
                        fontWeight=FontWeight.Medium,
                        color=muted
                    )
                    if(from==campus) {
                        Box(
                            Modifier.clip(RoundedCornerShape(50))
                                .background(CampusPalette.control(dark))
                                .padding(horizontal=8.dp,vertical=2.dp),
                            contentAlignment=Alignment.Center
                        ) {
                            Text("常用校区",fontSize=11.sp,lineHeight=14.sp,fontWeight=FontWeight.Medium,color=muted)
                        }
                    }
                }
                HorizontalDivider(thickness=.5.dp,color=divider)
                if(nextBus!=null) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment=Alignment.CenterVertically,
                        horizontalArrangement=Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement=Arrangement.spacedBy(2.dp)) {
                            Text("今日下一班",fontSize=12.5.sp,color=muted)
                            Row(
                                verticalAlignment=Alignment.Bottom,
                                horizontalArrangement=Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    nextBus.time,
                                    fontSize=30.sp,
                                    lineHeight=34.sp,
                                    fontWeight=FontWeight.Bold,
                                    color=ink,
                                    style=LocalTextStyle.current.copy(fontFeatureSettings="tnum")
                                )
                                Text(
                                    "大巴 ${nextBus.count} 辆",
                                    fontSize=13.sp,
                                    color=muted,
                                    modifier=Modifier.padding(bottom=4.dp)
                                )
                            }
                        }
                        Box(
                            Modifier.clip(RoundedCornerShape(50))
                                .background(nextBg)
                                .padding(horizontal=12.dp,vertical=6.dp)
                        ) {
                            Text(
                                formatBusCountdown(nextBus.minutesRemaining),
                                fontSize=13.sp,
                                fontWeight=FontWeight.SemiBold,
                                color=nextInk
                            )
                        }
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment=Alignment.CenterVertically,
                        horizontalArrangement=Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement=Arrangement.spacedBy(3.dp)) {
                            Text("今日班次已结束",fontSize=16.sp,fontWeight=FontWeight.SemiBold,color=ink)
                            tomorrowFirst?.let { (time,count) ->
                                Text(
                                    "明日首班 $time · 大巴 $count 辆",
                                    fontSize=13.sp,
                                    color=muted,
                                    style=LocalTextStyle.current.copy(fontFeatureSettings="tnum")
                                )
                            }
                        }
                    }
                }
                if(todayTrips.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement=Arrangement.spacedBy(6.dp)
                    ) {
                        todayTrips.forEach { (time,count) ->
                            val dep=parseBusMinutes(time) ?: 0
                            val isNext=nextBus?.time==time
                            val passed=dep<nowMinutes
                            Box(
                                Modifier.clip(RoundedCornerShape(50))
                                    .background(if(isNext) nextBg else CampusPalette.control(dark))
                                    .padding(horizontal=10.dp,vertical=4.dp)
                            ) {
                                Text(
                                    if(count>1) "$time×$count" else time,
                                    fontSize=12.sp,
                                    fontWeight=if(isNext) FontWeight.SemiBold else FontWeight.Normal,
                                    color=when {
                                        isNext -> nextInk
                                        passed -> muted.copy(alpha=.5f)
                                        else -> ink
                                    },
                                    style=LocalTextStyle.current.copy(fontFeatureSettings="tnum")
                                )
                            }
                        }
                    }
                }
            }
        }
        item(key="bus-week-table-$from") {
            Row(
                Modifier.fillMaxWidth().padding(horizontal=4.dp),
                verticalAlignment=Alignment.CenterVertically,
                horizontalArrangement=Arrangement.SpaceBetween
            ) {
                Text("一周时刻表",fontWeight=FontWeight.SemiBold,fontSize=16.sp,color=ink)
                Text("共 ${trips.size} 个发车时段",fontSize=12.5.sp,color=muted)
            }
            Spacer(Modifier.height(8.dp))
            BusWeekTable(trips,todayDow,nextBus?.time)
        }
        item(key="bus-notice") {
            Panel {
                Text("乘车提醒",fontWeight=FontWeight.SemiBold,color=ink)
                CampusHintNote("教学用车优先，建议提前 5 分钟候车。寒暑假及法定节假日安排请以学校通知为准。",
                    color=MaterialTheme.colorScheme.onSurface,fontSize=14.sp,lineHeight=20.sp)
                CampusHintNote("班车时刻仅供参考，临时调整请留意学校通知；校园服务热线 62281234。",
                    color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=13.sp,lineHeight=19.sp)
                External("https://hq.bupt.edu.cn/info/1010/1541.htm","查看后勤部原通知",open)
            }
        }
    }
}
/** Personal center: one unframed identity header, aligned grouped rows, no decorative badges. */
@Composable private fun MyPage(profile:QqProfile?,business:CampusBusinessContext,archive:Boolean,go:(String)->Unit) {
    val school=business.school
    val identity=business.identity
    val campus=business.campus
    val academicConnected=business.mobile.connected
    val scheme=MaterialTheme.colorScheme
    val dark=LocalCampusDark.current
    val context=LocalContext.current
    val selected=CampusSchools.isSelected(school.id)
    val verified=selected && identity?.schoolId==school.id
    val campusName=school.campuses.firstOrNull { it.first==campus }?.second.orEmpty()
    val success=if(dark) Color(0xFF7DD7A0) else Color(0xFF187449)
    val muted=scheme.onSurfaceVariant
    val avatarModel=remember(context,profile?.avatar) {
        profile?.avatar?.let { url ->
            ImageRequest.Builder(context).data(url).size(Size.ORIGINAL)
                .diskCachePolicy(CachePolicy.DISABLED).memoryCachePolicy(CachePolicy.DISABLED).build()
        }
    }
    Page {
        item(key="my-account-header") {
            Row(Modifier.fillMaxWidth().campusProfileClickable { go(if(profile!=null) "my/profile" else "settings/account") }
                .padding(start=4.dp,end=4.dp,top=10.dp,bottom=18.dp),
                verticalAlignment=Alignment.CenterVertically) {
                Box(Modifier.size(64.dp).clip(RoundedCornerShape(50))
                    .background(CampusPalette.control(dark)),
                    contentAlignment=Alignment.Center) {
                    Icon(SettingsGlyphs.account,null,Modifier.size(32.dp),tint=muted)
                    if(avatarModel!=null) AsyncImage(model=avatarModel,contentDescription="账户头像",
                        modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                    Text(profile?.nickname?.ifBlank { "Campora 用户" } ?: "登录 / 注册账户",
                        fontSize=24.sp,lineHeight=29.sp,fontWeight=FontWeight.SemiBold,color=scheme.onSurface,
                        maxLines=2,overflow=TextOverflow.Ellipsis)
                    Text(when {
                        profile==null -> "使用邮箱或 QQ 生成 Campora ID"
                        profile.accountUid.isNotBlank() -> "Campora ID · ${profile.accountUid}"
                        profile.email.isNotBlank() -> profile.email
                        else -> "QQ 账户"
                    },
                        fontSize=14.sp,lineHeight=19.sp,color=muted,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
            }
        }
        item(key="my-school-group") {
            MyGroup {
                MyRow(SettingsGlyphs.campus,if(!business.ready) "正在恢复学校信息" else if(selected) school.name else "选择学校",
                    subtitle=if(selected) campusName.ifBlank { "未选择常用校区" } else "管理校园身份与教务服务",
                    large=true,onClick={go("my/school")})
                if(business.ready && selected) {
                    MyRowDivider()
                    MyRow(SettingsGlyphs.shield,"统一身份认证",
                        status=when {
                            !verified -> "未认证"
                            business.schoolSessionLabel=="会话已过期" -> "会话已过期"
                            business.schoolSessionLabel=="在线状态待确认" -> "状态待确认"
                            business.schoolSessionLabel=="身份已记录" -> "身份已记录"
                            else -> "已认证"
                        },statusColor=if(verified && business.schoolSessionLabel !in setOf("会话已过期","在线状态待确认","身份已记录")) success else muted,
                        chevron=false,onClick={go("my/auth")})
                    if(business.provider.supportsMobileAcademic) {
                        MyRowDivider()
                        MyRow(SettingsGlyphs.academic,"教务查询",
                            status=if(academicConnected) "已连接" else "未连接",
                            statusColor=if(academicConnected) success else muted,
                            chevron=false,onClick={go("my/academic")})
                    }
                }
            }
        }
        if(archive) item(key="my-tools-group") {
            Column(verticalArrangement=Arrangement.spacedBy(9.dp)) {
                Text("个人功能",Modifier.padding(start=16.dp,top=10.dp),fontSize=13.sp,
                    fontWeight=FontWeight.Medium,color=muted)
                MyGroup {
                    MyRow(SettingsGlyphs.exchange,"失物招领与二手旧记录",onClick={go("posts")})
                }
            }
        }
        item(key="my-settings") {
            Box(Modifier.padding(top=8.dp,bottom=6.dp)) {
                MyGroup { MyRow(Icons.Outlined.Settings,"设置",onClick={go("settings")}) }
            }
        }
    }
}

/** A common shape and shared icon/text guides for every group; no inset press dead zones. */
@Composable private fun MyGroup(content:@Composable ColumnScope.()->Unit) {
    val dark=LocalCampusDark.current
    val shape=RoundedCornerShape(SettingsCapsule.corner)
    val fill=CampusPalette.card(dark)
    val stroke=CampusPalette.cardBorder(dark)
    Column(Modifier.fillMaxWidth().clip(shape).background(fill)
        .then(if(stroke.alpha>0f) Modifier.border(.5.dp,stroke,shape) else Modifier),content=content)
}

@Composable private fun MyRowDivider() {
    val dark=LocalCampusDark.current
    HorizontalDivider(Modifier.padding(start=54.dp,end=16.dp),thickness=.5.dp,
        color=CampusPalette.divider(dark))
}

@Composable private fun MyRow(icon:ImageVector,label:String,subtitle:String="",status:String="",
    statusColor:Color=MaterialTheme.colorScheme.onSurfaceVariant,large:Boolean=false,chevron:Boolean=true,onClick:()->Unit) {
    val dark=LocalCampusDark.current
    val scheme=MaterialTheme.colorScheme
    val source=rememberCampusPressSource()
    val pressed by source.collectIsPressedAsState()
    val shade=if(dark) Color.White.copy(alpha=.09f) else Color.Black.copy(alpha=.065f)
    Row(Modifier.fillMaxWidth().heightIn(min=if(large) 74.dp else 56.dp)
        .background(if(pressed) shade else Color.Transparent)
        .clickable(interactionSource=source,indication=null,role=Role.Button,onClick=onClick)
        .padding(horizontal=16.dp,vertical=if(large) 14.dp else 12.dp),
        verticalAlignment=Alignment.CenterVertically) {
        Box(Modifier.size(26.dp),contentAlignment=Alignment.Center) {
            Icon(icon,null,tint=scheme.onSurface,modifier=Modifier.size(23.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Text(label,fontSize=16.sp,lineHeight=21.sp,
                fontWeight=if(large) FontWeight.SemiBold else FontWeight.Normal,color=scheme.onSurface)
            if(subtitle.isNotBlank()) Text(subtitle,fontSize=13.sp,lineHeight=17.sp,color=scheme.onSurfaceVariant)
        }
        if(status.isNotBlank()) {
            Spacer(Modifier.width(10.dp))
            Text(status,fontSize=13.sp,color=statusColor)
        }
        if(chevron) {
            Spacer(Modifier.width(10.dp))
            Icon(Icons.Default.KeyboardArrowRight,null,tint=scheme.onSurfaceVariant.copy(alpha=.65f),modifier=Modifier.size(20.dp))
        }
    }
}

@Composable private fun MorePage(context:CampusBusinessContext,archive:Boolean,hasArchive:Boolean,go:(String)->Unit)=Page {
    item { Heading("功能",if(context.stage==CampusStage.NO_SCHOOL) "选择学校后查看可用服务" else context.school.name) }
    val groups=CampusBusinessPolicy.visibleGroups(context,archive)
    if(!context.ready) item { Panel { Text("正在恢复学校状态") } }
    else if(context.stage==CampusStage.NO_SCHOOL) item { Panel { Line("选择学校","根据学校显示可用功能",{go("my/school")}) } }
    else if(groups.isEmpty()) item { Panel {
        Text("本校校园服务尚未接入")
        Line("学校统一身份认证",action={go("my/auth")})
    } }
    if(archive) item { Panel { Line("正在查看离线备份","与在线数据独立",{go("archive/exit")}) } }
    items(groups,key={it.route}) { group ->
        Panel {
            Text(group.title,fontSize=18.sp,fontWeight=FontWeight.SemiBold)
            group.entries.forEachIndexed { index,entry ->
                if(index>0) PanelDivider()
                Line(entry.title,when {
                    entry.url!=null -> "学校官方网页"
                    context.provider.capabilities[entry.route]==ServiceKind.OFFLINE_BACKUP -> "离线备份记录"
                    else -> ""
                },{go(entry.route)})
            }
        }
    }
    if(context.ready && context.provider.supportsMobileAcademic && !archive) item {
        Panel { Line(if(hasArchive) "查看离线备份" else "导入离线备份","不与在线教务混合",{go("archive")}) }
    }
}
@Composable private fun GatedBusiness(context:CampusBusinessContext,route:String,archive:Boolean,go:(String)->Unit,
    content:@Composable ()->Unit) {
    val gate=CampusBusinessPolicy.gate(context,route,archive)
    if(gate==AccessGate.OPEN) {
        CompositionLocalProvider(LocalSchoolProvider provides context.provider,LocalArchiveViewing provides archive,
            LocalArchiveExit provides {go("archive/exit")}) { content() }
    } else Page {
        item { Heading(if(route=="schedule") "课程表" else routes[route]?:"校园服务") }
        item { Panel {
            val label=when(gate) {
                AccessGate.LOADING -> "正在恢复学校状态"
                AccessGate.SELECT_SCHOOL -> "请先选择学校"
                AccessGate.VERIFY_IDENTITY -> "请先完成学校统一身份认证"
                AccessGate.CONNECT_ACADEMIC -> "请连接学校教务"
                AccessGate.SELECT_CAMPUS -> "请先选择常用校区"
                AccessGate.OFFLINE_BACKUP_ONLY -> "该功能目前仅支持离线备份"
                else -> "当前学校尚未接入此服务"
            }
            Text(label,fontWeight=FontWeight.SemiBold)
            CampusBusinessPolicy.recoveryRoute(gate)?.let { target ->
                Line(when(gate) {
                    AccessGate.SELECT_SCHOOL->"选择学校"
                    AccessGate.VERIFY_IDENTITY->"统一身份认证"
                    AccessGate.CONNECT_ACADEMIC->"教务查询"
                    AccessGate.SELECT_CAMPUS->"选择常用校区"
                    else->"查看或导入离线备份"
                },action={go(target)})
            }
            if(gate==AccessGate.OFFLINE_BACKUP_ONLY && route=="assignments")
                Line("前往官方教学云",action={go("official_cloud")})
        } }
    }
}
@Composable private fun BusinessCategory(group:BusinessGroup,go:(String)->Unit)=Page {
    item { Heading(group.title,"功能 / ${group.title}") }
    item { Panel { group.entries.forEachIndexed { i,d ->
        if(i>0) PanelDivider()
        Line(d.title,if(d.url!=null) "官方网页 · 浏览器打开" else "",{go(d.route)})
    } } }
}
@Composable private fun Notices(ref:JSONObject,open:(String)->Unit,go:(String)->Unit={},buptAuthenticated:Boolean=false)=Page {
    item {
        Heading("校园通知","内置参考通知，不是实时通知列表")
        Spacer(Modifier.height(10.dp))
        if(buptAuthenticated) {
            val dark=LocalCampusDark.current
            Box(
                Modifier.fillMaxWidth().heightIn(min=46.dp).clip(RoundedCornerShape(50))
                    .background(CampusPalette.accent(dark))
                    .campusClickable(role=Role.Button) { go("bupt_web/notices") }
                    .padding(horizontal=18.dp,vertical=11.dp),
                contentAlignment=Alignment.Center
            ) {
                Text("免密查看北邮官方通知",fontSize=14.sp,fontWeight=FontWeight.SemiBold,color=CampusPalette.onAccent(dark))
            }
            Spacer(Modifier.height(8.dp))
        }
        External("https://my.bupt.edu.cn/list.jsp?urltype=tree.TreeTempUrl&wbtreeid=1154","浏览器打开官方通知",open)
    }
    val notices=ref.optJSONArray("notices").objects()
    if(notices.isEmpty()) item { Text("没有内置参考通知",color=MaterialTheme.colorScheme.onSurfaceVariant) }
    else item {
        Panel {
            notices.forEachIndexed { idx,n ->
                if(idx>0) PanelDivider()
                Line(n.text("title"),n.text("department")+" · "+n.text("date"),action={open(n.text("url"))})
            }
        }
    }
}
@Composable private fun Weather(data:JSONObject,campus:String) { val s=data.optJSONArray("weatherSnapshots").objects().find{it.text("campus")==campus}; Page { item { Heading("天气缓存",campusName(campus)); Panel { if(s==null) Text("备份未提供天气记录") else { Text("${s.text("temperature")} ℃",fontSize=32.sp); Text("湿度 ${s.text("humidity")}% · ${s.text("windText")}"); Text("观测时间：${s.text("observedAt")}") }; Text("仅展示历史备份，不提供实时天气。") } } } }
@Composable private fun PersonalRecords(data:JSONObject,record:String)=Page {
    item { Heading(routes.getValue(record),"个人中心 · 离线记录，仅可阅读和备份") }
    val rows=data.optJSONArray(record).objects()
    if(rows.isEmpty()) item { Text("暂无记录",color=MaterialTheme.colorScheme.onSurfaceVariant) }
    items(rows) { r -> Panel {
        Text(r.text("title").ifBlank { "未命名记录" },fontWeight=FontWeight.Medium)
        listOf("course","due","date","place","description","note","url").forEach { k ->
            r.text(k).takeIf { it.isNotBlank() }?.let { Text(it,fontSize=13.sp) }
        }
    } }
}
