package com.campus.assistant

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
import androidx.compose.animation.core.MutableTransitionState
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
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import coil3.request.ImageRequest
import coil3.request.CachePolicy
import coil3.size.Size
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId

class MainActivity : ComponentActivity() {
    private val campusVm:CampusViewModel by viewModels()
    private fun handleSchoolLink(value:Intent?) {
        value?.data?.let { campusVm.acceptSchoolCallback(it) }
        if(value?.data!=null) setIntent(Intent(this,MainActivity::class.java))
    }
    override fun onNewIntent(intent:Intent) {
        super.onNewIntent(intent)
        handleSchoolLink(intent)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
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
                    window.setBackgroundDrawable(ColorDrawable(if(dark) 0xFF000000.toInt() else android.graphics.Color.WHITE))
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
        campusVm.schoolForeground(true)
        campusVm.qqAccount.foreground()
    }
    @Deprecated("QQ SDK requires the legacy activity result callback")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        campusVm.qqAccount.onActivityResult(requestCode,resultCode,data)
    }
    override fun onPause() {
        campusVm.schoolForeground(false)
        super.onPause()
    }
    override fun onStop() {
        super.onStop()
        AppIconSwitcher.applyStagedIfNeeded(applicationContext)
    }
}
private val brand = Color(0xFF003399)
private val routes = BusinessNavigation.titles
private val portals = mapOf("schedule" to "https://jwgl.bupt.edu.cn/", "grades" to "https://jwgl.bupt.edu.cn/", "exams" to "https://jwgl.bupt.edu.cn/", "assignments" to "https://ucloud.bupt.edu.cn/", "rooms" to "https://jwglweixin.bupt.edu.cn/sjd/#/restClassroom")
private val weekdays = listOf("一","二","三","四","五","六","日")
private fun campusName(value:String) = if(value == "xitucheng") "西土城路校区" else "沙河校区"
private fun today() = LocalDate.now(ZoneId.of("Asia/Shanghai"))
@Composable private fun CampusTheme(mode:String, design:CampusDesignTheme, content:@Composable () -> Unit) {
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
    val colors = if(dark) darkColorScheme(primary=Color(0xFFB3CAFF),background=CampusPalette.darkBackground,surface=CampusPalette.darkBackground,surfaceVariant=CampusPalette.darkControl,onSurface=CampusPalette.darkInk,onBackground=CampusPalette.darkInk,onSurfaceVariant=CampusPalette.darkMuted,outline=CampusPalette.darkOutline,outlineVariant=CampusPalette.darkOutline) else lightColorScheme(primary=brand,background=Color.White,surface=Color.White,surfaceVariant=Color(0xFFF4F4F4),onSurface=Color(0xFF202020),onBackground=Color(0xFF202020),onSurfaceVariant=Color(0xFF666666),outlineVariant=Color(0xFFE8E8E8))
    CompositionLocalProvider(LocalCampusDesign provides CampusDesignTheme.CLASSIC,LocalCampusDark provides dark) {
        MaterialTheme(colorScheme=colors,shapes=Shapes(small=RoundedCornerShape(12.dp),medium=RoundedCornerShape(18.dp),large=RoundedCornerShape(26.dp)),content=content)
    }
}
@OptIn(ExperimentalMaterial3Api::class,ExperimentalLayoutApi::class)
@Composable internal fun CampusApp(vm:CampusViewModel,mode:String,design:CampusDesignTheme) {
    val schoolIdentity by vm.schoolIdentity.collectAsStateWithLifecycle()
    val backupData by vm.data.collectAsStateWithLifecycle(); val reference by vm.reference.collectAsStateWithLifecycle()
    val campus by vm.campus.collectAsStateWithLifecycle()
    val school by vm.selectedSchool.collectAsStateWithLifecycle()
    val mobile by vm.mobileAcademic.state.collectAsStateWithLifecycle()
    val data=remember(backupData,mobile,school.id,schoolIdentity?.studentId,campus) {
        mergeMobileData(backupData,mobile,school.id,schoolIdentity,campus)
    }
    LaunchedEffect(school.id,schoolIdentity?.studentId,mobile.connected,mobile.busy,campus) {
        if(school.id=="bupt" && mobile.account==schoolIdentity?.studentId)
            vm.mobileAcademic.ensureCampus(campus)
    }
    val appIcon by vm.appIcon.collectAsStateWithLifecycle()
    val hapticsEnabled by vm.haptics.collectAsStateWithLifecycle()
    val glassMode=design==CampusDesignTheme.LIQUID_GLASS
    val qqState by vm.qqAccount.state.collectAsStateWithLifecycle()
    val schoolCampus by vm.schoolCampus.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle(); val pending by vm.pending.collectAsStateWithLifecycle()
    var activeTab by rememberSaveable { mutableStateOf("home") }
    val homeNav=rememberNavController()
    val scheduleNav=rememberNavController()
    val moreNav=rememberNavController()
    val myNav=rememberNavController()
    val nav=when(activeTab) { "schedule"->scheduleNav; "services"->moreNav; "my"->myNav; else->homeNav }
    val entry=key(activeTab) { nav.currentBackStackEntryAsState().value }
    val route=entry?.destination?.route ?: activeTab
    val activity=LocalActivity.current
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    var drawerOpen by rememberSaveable { mutableStateOf(false) }
    var drawerProgress by remember { mutableFloatStateOf(if(drawerOpen) 1f else 0f) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var settingsTarget by rememberSaveable { mutableStateOf("") }
    val settingsVisibility=remember { MutableTransitionState(settingsOpen) }
    settingsVisibility.targetState=settingsOpen
    val settingsShowing=settingsOpen
    var scannerOpen by rememberSaveable { mutableStateOf(false) }
    val scannerVisibility=remember { MutableTransitionState(scannerOpen) }
    scannerVisibility.targetState=scannerOpen
    val scannerShowing=scannerOpen || scannerVisibility.currentState || !scannerVisibility.isIdle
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
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(vm::export) }
    fun open(url:String) { runCatching { CustomTabsIntent.Builder().build().launchUrl(context,Uri.parse(url)) }.recoverCatching { context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url))) }.onFailure { scope.launch { snackbar.showSnackbar("无法打开外部链接") } } }
    fun go(key:String) {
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
            focusManager.clearFocus()
            keyboard?.hide()
            settingsOpen=true
            return
        }
        val external=BusinessNavigation.external(key)
        if(external!=null) open(external)
        else if(BusinessNavigation.isInternal(key) && key!=route) {
            if(!nav.popBackStack(key,inclusive=false)) nav.navigate(key) { launchSingleTop=true }
        }
        settleDrawer(false)
    }
    val goLatest by rememberUpdatedState<(String)->Unit>({ go(it) })
    fun switchTab(key:String) {
        if(key==activeTab) return
        focusManager.clearFocus(force=true)
        keyboard?.hide()
        activeTab=key
    }
    fun exitSettings() {
        focusManager.clearFocus()
        keyboard?.hide()
        settingsOpen=false
    }
    LaunchedEffect(message) { if(message.isNotBlank()) { snackbar.showSnackbar(message); vm.clearMessage() } }
    CompositionLocalProvider(LocalCampusHaptics provides hapticsEnabled,LocalScrollMemory provides vm.pageScrollMemory) { CampusTheme(mode,design) {
        val menuProgress=drawerProgress
        val drawerVisible=drawerOpen || menuProgress>0f
        val settleLatest by rememberUpdatedState<(Boolean)->Unit>({ settleDrawer(it) })
        val tapFeedback=rememberCampusTapFeedback()
        Box(Modifier.fillMaxSize().clipToBounds().background(MaterialTheme.colorScheme.background)) {
            // The empty panel enters from the left at exactly the same speed as the page.
            if(drawerVisible) Box(Modifier.fillMaxHeight().fillMaxWidth(PushDrawerMotion.fraction)
                .graphicsLayer { translationX=-size.width*(1f-menuProgress) }
                .background(MaterialTheme.colorScheme.surface))
            Box(Modifier.fillMaxSize().graphicsLayer { translationX=size.width*PushDrawerMotion.fraction*menuProgress }
                .then(if(drawerVisible) Modifier.clearAndSetSemantics { } else Modifier)) {
            Scaffold(
                modifier=Modifier.fillMaxSize(),
                containerColor=MaterialTheme.colorScheme.background,
                contentWindowInsets=WindowInsets(0,0,0,0),
                snackbarHost={SnackbarHost(snackbar)},
                content={ innerPadding ->
                    val topSpace=WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()+78.dp
                    val navBottom=WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
                    val bottomSpace=navBottom+98.dp // 76dp floating capsule envelope + 22dp breathing room
                    CampusPageLayers(Modifier.fillMaxSize().padding(innerPadding).consumeWindowInsets(innerPadding),glassNavigation=glassMode,sampled={
                    CompositionLocalProvider(LocalPageTop provides topSpace,LocalPageBottom provides bottomSpace) {
                // Keep every tab's NavHost and measured content alive. Switching
                // only changes placement; no empty host or new blur layer is exposed.
                val tabs=listOf("home" to homeNav,"schedule" to scheduleNav,"services" to moreNav,"my" to myNav)
                Layout(
                    modifier=Modifier.fillMaxSize().imePadding()
                        .background(MaterialTheme.colorScheme.background)
                        .spatialBlur(1f,top=true,bottomEnabled=!glassMode,bottomHeight=navBottom+124.dp,bottomSolid=navBottom+62.dp),
                    content={
                        tabs.forEach { (tab,controller) ->
                            key(tab) {
                                CompositionLocalProvider(LocalScrollScope provides tab) {
                                    NavHost(navController=controller,startDestination=tab,
                                        modifier=Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
                                        enterTransition={EnterTransition.None},exitTransition={ExitTransition.None},
                                        popEnterTransition={EnterTransition.None},popExitTransition={ExitTransition.None}) {
                    campusPage("home") { Home(data,reference,campus,schoolIdentity?.name,{ goLatest(it) }) }
                    campusPage("schedule") { Schedule(data,::open,{ goLatest(it) }) }
                    campusPage("grades") { Grades(data,mobile,vm.mobileAcademic,campus,::open) }
                    campusPage("exams") { Snapshot(data,"examSnapshot","exams",::open,mobile,vm.mobileAcademic,campus) }
                    campusPage("assignments") { Snapshot(data,"assignmentSnapshot","assignments",::open) }
                    campusPage("rooms") { Rooms(data,campus,::open) }
                    campusPage("map") { CampusMap(reference,campus) }
                    campusPage("bus") { Bus(reference,campus,::open) }
                    campusPage("services") { MorePage({ goLatest(it) }) }
                    campusPage("my") { MyPage(qqState.profile,school,schoolIdentity,schoolCampus,mobile.connected && mobile.account==schoolIdentity?.studentId,{ goLatest(it) }) }
                    campusPage("weather") { Weather(data,campus) }
                    campusPage("notices") { Notices(reference,::open) }
                    BusinessNavigation.groups.forEach { group ->
                        campusPage(group.route) { BusinessCategory(group,{ goLatest(it) }) }
                    }
                    listOf("tasks","materials","reservations","posts").forEach { record ->
                        campusPage(record) { PersonalRecords(data,record) }
                    }
                    campusPage("course/{courseId}") { backStack ->
                        CourseDetails(data,backStack.arguments?.getString("courseId").orEmpty())
                    }
                                    }
                                }
                            }
                        }
                    }
                ) { measurables,constraints ->
                    val pages=measurables.map { it.measure(constraints) }
                    val selected=tabs.indexOfFirst { it.first==activeTab }.coerceAtLeast(0)
                    layout(constraints.maxWidth,constraints.maxHeight) {
                        pages.getOrNull(selected)?.placeRelative(0,0)
                    }
                }
                    }
                    },overlay={
                    CampusFloatingHeader(onMenu={settleDrawer(true)},onGo=::go)
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                        CampusBottomNav(activeTab,design) { key ->
                            if(key!=activeTab) switchTab(key)
                            else if(route!=key) nav.popBackStack(key,inclusive=false)
                        }
                    }
                    })
                })
                if(drawerVisible) Box(Modifier.fillMaxSize().background(Color.Gray.copy(alpha=.52f*menuProgress)))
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
            // Register after NavHost, so system back closes the drawer before navigation.
            // Inactive hosts stay composed but must never handle system back.
            BackHandler(enabled=!settingsShowing && !scannerShowing && !drawerVisible) {
                if(nav.previousBackStackEntry!=null) nav.popBackStack()
                else if(activeTab!="home") switchTab("home")
                else activity?.moveTaskToBack(true)
            }
            BackHandler(enabled=drawerVisible && !settingsShowing && !scannerShowing) { settleDrawer(false) }
            BackHandler(enabled=scannerShowing) { scannerOpen=false }
            AnimatedVisibility(visibleState=settingsVisibility,modifier=Modifier.fillMaxSize(),
                enter=slideInHorizontally(tween(300)){it/3}+fadeIn(tween(240)),
                exit=slideOutHorizontally(tween(260)){it/3}+fadeOut(tween(210))) {
                // The opaque backing must never be inset by an animating IME.
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).pointerInput(Unit) {
                    awaitPointerEventScope { while(true) { awaitPointerEvent() } }
                }) {
                    NativeSettings(data,mode,campus,appIcon,hapticsEnabled,vm,
                        {import.launch(arrayOf("application/json","text/plain","application/octet-stream"))},
                        {export.launch("Campus-Assistant-备份-${today()}.json")},::open,::exitSettings,active=settingsOpen && !scannerShowing,initialSection=settingsTarget)
                }
            }
                if(scannerShowing) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } })
                AnimatedVisibility(visibleState=scannerVisibility,modifier=Modifier.fillMaxSize(),
                    enter=fadeIn(tween(220,easing=FastOutSlowInEasing)),
                    exit=fadeOut(tween(220,easing=FastOutSlowInEasing))) {
                    CampusScanner(active=scannerOpen,onBack={scannerOpen=false},onOpen=::open)
                }
        }
        if(pending!=null) SchoolConfirmationCard(title="导入旧版备份？",message="将替换本预览版的离线记录。备份中可能含课表、成绩和作业等个人信息。导入不代表完成学校认证；请仅导入自己的备份。",
            confirmLabel="导入",panel=MaterialTheme.colorScheme.surfaceVariant,ink=MaterialTheme.colorScheme.onSurface,
            muted=MaterialTheme.colorScheme.onSurfaceVariant,confirmInk=Color(0xFFCC3434),
            onDismiss=vm::cancelImport,onConfirm=vm::confirmImport)
    } }
}
@Composable private fun Page(content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    val state=rememberCampusListState()
    val padding=PaddingValues(start=20.dp,end=20.dp,top=LocalPageTop.current,bottom=LocalPageBottom.current)
    LazyColumn(Modifier.fillMaxSize(),state=state,contentPadding=padding,verticalArrangement=Arrangement.spacedBy(12.dp),content=content)
}
@Composable private fun Heading(title:String,subtitle:String="") { Column(verticalArrangement=Arrangement.spacedBy(5.dp)) { Text(title,fontSize=26.sp,fontWeight=FontWeight.SemiBold); if(subtitle.isNotBlank()) Text(subtitle,color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=13.sp) } }
@Composable private fun Panel(content:@Composable ColumnScope.()->Unit) {
    Column(Modifier.fillMaxWidth().campusShadow(CampusElevation.Content,18.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp),verticalArrangement=Arrangement.spacedBy(7.dp),content=content) }
@Composable private fun Line(title:String,subtitle:String="",action:(()->Unit)?=null) {
    val mod=if(action!=null) Modifier.campusClickable(role=Role.Button,onClick=action) else Modifier
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).then(mod).padding(vertical=11.dp,horizontal=4.dp),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) { Text(title,fontWeight=FontWeight.Medium,fontSize=16.sp); if(subtitle.isNotBlank()) Text(subtitle,color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=13.sp) }
        if(action!=null) Icon(Icons.Default.KeyboardArrowRight,null,tint=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable private fun External(url:String, label:String="前往学校官方系统",open:(String)->Unit) { OutlinedButton(interactionSource=rememberCampusPressSource(),onClick={open(url)},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(50)) {Text(label)} }
@Composable private fun CacheNotice(s:JSONObject?,route:String,open:(String)->Unit) { Panel {
    val live=s?.optBoolean("mobileLive")==true
    Text(if(live) "学校移动教务 · 已查询" else if(s==null) "尚未获取数据" else "离线备份 · 未认证",fontWeight=FontWeight.SemiBold)
    Text(if(s==null) "北邮用户可在我的 › 学校 › 教务查询连接并同步，或导入本人旧版备份。" else "获取时间："+s.text("fetchedAt").ifBlank { "未提供" }+"。请以学校官方系统为准。",fontSize=13.sp)
    if(!live) portals[route]?.let { External(it,open=open) }
} }
private fun visibleCourses(data:JSONObject,week:Int):Pair<List<JSONObject>,Int> {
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

@Composable private fun Home(data:JSONObject,reference:JSONObject,campus:String,schoolName:String?,go:(String)->Unit) = Page {
    item { Heading("你好，${schoolName?:data.text("nickname").ifBlank { "同学" }}", "${today()} · ${campusName(campus)}") }
    val schedule=data.optJSONObject("academicSchedule")
    val currentWeek=runCatching { AcademicLogic.week(LocalDate.parse(schedule?.text("termStart")),today(),schedule?.optInt("weeks")?:0) }.getOrNull()
    val courses=currentWeek?.let { visibleCourses(data,it).first.filter { c -> c.optInt("day")==today().dayOfWeek.value } }.orEmpty()
    val assignments=data.optJSONObject("assignmentSnapshot")
    val pending=assignments?.optJSONArray("items").objects().filter { AcademicLogic.assignmentMatches(it.text("status"),"pending") }
    val exams=data.optJSONObject("examSnapshot")
    val examRows=exams?.optJSONArray("items").objects()
    val upcoming=examRows.mapNotNull { row ->
        val date=runCatching { LocalDate.parse(row.text("time").take(10)) }.getOrNull()
        if(date!=null && !date.isBefore(today())) date to row else null
    }.sortedBy { it.first }.take(3).map { it.second }
    val live=schedule?.optBoolean("mobileLive")==true || exams?.optBoolean("mobileLive")==true
    item { Panel { Text(if(live) "学校教务 · 最近查询" else "离线数据 · 原生迁移预览",fontWeight=FontWeight.SemiBold)
        Text(if(live) "已查询的教务数据与离线资料分别显示，请以学校官方系统为准。" else "尚未同步的内容来自导入备份或内置参考资料。",fontSize=13.sp)
        Line("前往设置管理教务查询",action={go("settings")}) } }
    item { Panel {
        Line("今日课程",if(currentWeek!=null) "第 ${currentWeek} 周" else "未获取当前学期周次",{go("schedule")})
        if(courses.isEmpty()) Text(if(schedule==null) "尚未获取课表" else if(currentWeek==null) "不在已获取学期范围内" else "今日无课程记录",fontSize=13.sp)
        courses.forEach { c -> Line(c.text("name"),listOf(c.text("start"),c.text("room")).filter { it.isNotBlank() }.joinToString(" · "),{go("course/"+Uri.encode(c.text("id")))}) }
    } }
    item { Panel {
        Line("待办作业",if(assignments==null) "尚未导入" else "备份中 ${pending.size} 项未完成",{go("assignments")})
        pending.take(3).forEach { c -> Text(listOf(c.text("course"),c.text("title"),c.text("due")).filter { it.isNotBlank() }.joinToString(" · "),fontSize=13.sp) }
    } }
    item { Panel {
        Line("近期考试",if(exams==null) "尚未获取" else if(exams.optBoolean("mobileLive")) "最近学校查询" else "仅依据备份中的考试日期",{go("exams")})
        if(exams!=null && upcoming.isEmpty()) Text("未找到可确认日期的近期考试，可查看完整安排",fontSize=13.sp)
        upcoming.forEach { c -> Text(listOf(c.text("name"),c.text("time"),c.text("place")).filter { it.isNotBlank() }.joinToString(" · "),fontSize=13.sp) }
    } }
    item { Panel {
        Line("校园通知","内置参考通知，非实时",{go("notices")})
        reference.optJSONArray("notices").objects().take(3).forEach { n -> Text(n.text("title"),fontSize=13.sp) }
    } }
    item { Heading("常用功能") }
    item { Panel { BusinessNavigation.shortcuts.forEach { id -> Line(routes.getValue(id),action={go(id)}) }; Line("查看全部功能",action={go("services")}) } }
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
        item { Heading("课程表",s?.text("termId").orEmpty()) }
        if(s==null) item { CacheNotice(null,"schedule",open) }
        else {
            item {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    IconButton(interactionSource=rememberCampusPressSource(),onClick={week=activeWeek-1},enabled=activeWeek>1) { Icon(Icons.Default.KeyboardArrowLeft,"上一周") }
                    Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally) {
                        Text("第 $activeWeek 周",fontWeight=FontWeight.SemiBold,fontSize=18.sp)
                        start?.let { Text(AcademicLogic.courseDate(it,activeWeek,1).toString()+" 至 "+AcademicLogic.courseDate(it,activeWeek,7),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    IconButton(interactionSource=rememberCampusPressSource(),onClick={week=activeWeek+1},enabled=activeWeek<total) { Icon(Icons.Default.KeyboardArrowRight,"下一周") }
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically) {
                    FilterChip(selected=!daily,onClick={daily=false},label={Text("按周")},interactionSource=rememberCampusPressSource())
                    Spacer(Modifier.width(8.dp))
                    FilterChip(selected=daily,onClick={daily=true},label={Text("按日")},interactionSource=rememberCampusPressSource())
                    TextButton(interactionSource=rememberCampusPressSource(),onClick={
                        start?.let { AcademicLogic.week(it,now.toLocalDate(),total) }?.let { week=it }
                        day=now.dayOfWeek.value
                    }) { Text("今天") }
                }
                if(daily) Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                    weekdays.forEachIndexed { i,n -> FilterChip(selected=day==i+1,onClick={day=i+1},label={Text("周$n")},interactionSource=rememberCampusPressSource()) }
                }
            }
            item {
                AcademicTimetable(courses,start,activeWeek,daily,day,now,onCourse={ go("course/"+Uri.encode(it)) })
            }
            item {
                if(ruleCount>0) Text("已读取当前学期的 ${ruleCount} 条旧版课程隐藏规则。",fontSize=13.sp)
                CacheNotice(s,"schedule",open)
            }
        }
    }
}

@Composable private fun AcademicTermPicker(terms:List<String>,selected:String,busy:Boolean,onSelect:(String)->Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        (listOf("")+terms.filter { it.isNotBlank() }.distinct()).forEach { term ->
            FilterChip(selected=selected==term,onClick={onSelect(term)},enabled=!busy,
                label={Text(term.ifBlank { "当前学期" })},interactionSource=rememberCampusPressSource())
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
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    terms.forEach { t -> FilterChip(selected=t==report,onClick={offlineSelected=t.text("id")},label={Text(t.text("id"))},interactionSource=rememberCampusPressSource()) }
                }
            }
            CacheNotice(if(report==null) null else s,"grades",open)
            report?.let { Text("学期 GPA："+it.text("gpa").ifBlank { "未提供" }) }
            if(report==null) Text("尚未获取所选学期成绩",fontSize=13.sp)
        }
        items(report?.optJSONArray("items").objects()) { c -> Panel {
            Text(c.text("name"),fontWeight=FontWeight.Medium)
            Text("成绩 ${c.text("score")} · 学分 ${c.text("credit")} · 绩点 ${c.text("gpa")}")
            Text(c.text("nature"),fontSize=13.sp)
        } }
    }
}
@Composable private fun Snapshot(data:JSONObject,key:String,route:String,open:(String)->Unit,
    mobile:MobileAcademicState?=null,repo:MobileAcademicRepository?=null,campus:String="") {
    val online=route=="exams" && mobile?.connected==true && repo!=null
    val selected=mobile?.examTerm.orEmpty()
    val s=if(online && selected.isNotBlank()) mobile?.examReports?.get(selected) else data.optJSONObject(key)
    val all=s?.optJSONArray("items").objects()
    var filter by rememberSaveable { mutableStateOf("all") }
    val rows=if(route=="assignments") all.filter { AcademicLogic.assignmentMatches(it.text("status"),filter) } else all
    Page {
        item {
            Heading(routes.getValue(route))
            if(online && mobile!=null && repo!=null) {
                AcademicTermPicker(mobile.terms,selected,mobile.busy) { repo.query(MobileQuery.EXAMS,it,campus) }
                AcademicRefreshStatus(mobile,MobileQuery.EXAMS) { repo.query(MobileQuery.EXAMS,selected,campus) }
            }
            CacheNotice(s,route,open)
        }
        if(route=="assignments") item { Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            listOf("all" to "全部","pending" to "未完成","done" to "已完成").forEach { (id,label) ->
                FilterChip(filter==id,{filter=id},{Text(label)},interactionSource=rememberCampusPressSource())
            }
        } }
        if(s!=null && rows.isEmpty()) item { Text("当前筛选没有记录") }
        items(rows) { c -> Panel {
            if(route=="exams") {
                Text(c.text("name"),fontWeight=FontWeight.Medium);Text(c.text("time"));Text(c.text("place"));Text(c.text("teacher"))
            } else {
                Text(c.text("course"),fontSize=13.sp);Text(c.text("title"),fontWeight=FontWeight.Medium);Text("截止：${c.text("due")}")
                Text(mapOf("99" to "未提交","0" to "已提交","1" to "已批改","2" to "已驳回")[c.text("status")]?:"状态未提供")
                var show by remember { mutableStateOf(false) }
                TextButton(interactionSource=rememberCampusPressSource(),onClick={show=!show}) { Text(if(show) "收起详情" else "查看详情") }
                AnimatedVisibility(show) { SelectionContainer { Text(c.text("content").ifBlank { "备份中未提供文字详情" }) } }
            }
        } }
    }
}
@Composable private fun Rooms(data:JSONObject,campus:String,open:(String)->Unit) { val s=data.optJSONArray("classroomSnapshots").objects().find{it.text("campus")==campus}; var query by rememberSaveable { mutableStateOf("") }; val periods=s?.optJSONArray("periods").objects(); Page { item { Heading("空闲教室",campusName(campus)); CacheNotice(s,"rooms",open); s?.let{Text("查询日期 "+it.text("date")+if(it.optBoolean("mobileLive") && it.text("date")==today().toString()) " · 今日查询" else " · 历史参考",color=MaterialTheme.colorScheme.error)}; OutlinedTextField(value=query,onValueChange={query=it},placeholder={Text("搜索教室")},singleLine=true,shape=RoundedCornerShape(28.dp),modifier=Modifier.fillMaxWidth()) }; periods.forEach { p -> val a=p.optJSONArray("rooms"); val names=if(a==null) emptyList() else (0 until a.length()).map{a.optString(it)}.filter{it.contains(query,true)}; if(names.isNotEmpty()) { item { Text("${p.text("name")} ${p.text("time")}",fontWeight=FontWeight.SemiBold) }; items(names) { Line(it) } } } } }
@Composable private fun CampusMap(ref:JSONObject,campus:String) { var scale by remember(campus){mutableFloatStateOf(1f)}; var pan by remember(campus){mutableStateOf(Offset.Zero)}; val transform=rememberTransformableState{ zoom,offset,_-> val next=(scale*zoom).coerceIn(1f,5f); scale=next; pan=if(next==1f) Offset.Zero else pan+offset }; Page { item { Heading("校园地图",campusName(campus)+" · 原版离线地图") }; item { Box(Modifier.fillMaxWidth().height(360.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant).transformable(transform)) { AsyncImage(model="file:///android_asset/maps/${if(campus=="xitucheng") "xitucheng.jpg" else "shahe.png"}",contentDescription=campusName(campus)+"地图",contentScale=ContentScale.Fit,modifier=Modifier.fillMaxSize().graphicsLayer(scaleX=scale,scaleY=scale,translationX=pan.x,translationY=pan.y)) }; TextButton(interactionSource=rememberCampusPressSource(),onClick={scale=1f;pan=Offset.Zero}){Text("重置缩放")} }; items(ref.optJSONArray("places").objects().filter{it.text("campus")==campus}) { Line(it.text("name"),it.text("description")) } } }
@Composable private fun Bus(ref:JSONObject,campus:String,open:(String)->Unit) { var day by rememberSaveable{mutableIntStateOf(today().dayOfWeek.value)}; val schedule=ref.optJSONObject("busSchedule"); Page { item { Heading("校际班车","原 APK 内置 2026 年 9 月 7 日起常规班次，未在线核验"); Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){ weekdays.forEachIndexed{i,n->FilterChip(day==i+1,{day=i+1},{Text("周$n")},interactionSource=rememberCampusPressSource())} } }; listOf(campus,if(campus=="shahe") "xitucheng" else "shahe").forEach { c -> item { Panel { Text(campusName(c)+" → "+campusName(if(c=="shahe") "xitucheng" else "shahe"),fontWeight=FontWeight.SemiBold); Text(if(c=="shahe") "学生活动中心南侧" else "教三楼西侧"); val rows=schedule?.optJSONArray(c); if(rows!=null){ for(i in 0 until rows.length()){val r=rows.getJSONArray(i); val count=r.getJSONArray(1).getInt(day-1); if(count>0) Line(r.getString(0),"大巴 $count 辆") } } } } }; item { External("https://hq.bupt.edu.cn/info/1010/1541.htm","查看原通知",open) } } }
/** Personal center: one unframed identity header, aligned grouped rows, no decorative badges. */
@Composable private fun MyPage(profile:QqProfile?,school:CampusSchool,identity:SchoolIdentity?,campus:String,academicConnected:Boolean,go:(String)->Unit) {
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
            Row(Modifier.fillMaxWidth().campusProfileClickable { go("settings/account") }
                .padding(start=4.dp,end=4.dp,top=10.dp,bottom=18.dp),
                verticalAlignment=Alignment.CenterVertically) {
                Box(Modifier.size(64.dp).clip(RoundedCornerShape(50))
                    .background(if(dark) CampusPalette.darkControl else Color(0xFFEDEDEF)),
                    contentAlignment=Alignment.Center) {
                    Icon(SettingsGlyphs.account,null,Modifier.size(32.dp),tint=muted)
                    if(avatarModel!=null) AsyncImage(model=avatarModel,contentDescription="账户头像",
                        modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                    Text(profile?.nickname?.ifBlank { "QQ 账户" } ?: "登录账户",
                        fontSize=24.sp,lineHeight=29.sp,fontWeight=FontWeight.SemiBold,color=scheme.onSurface,
                        maxLines=2,overflow=TextOverflow.Ellipsis)
                    Text(if(profile==null) "登录并管理你的应用账户" else "QQ 账户",
                        fontSize=14.sp,lineHeight=19.sp,color=muted)
                }
            }
        }
        item(key="my-school-group") {
            MyGroup {
                MyRow(SettingsGlyphs.campus,if(selected) school.name else "选择学校",
                    subtitle=if(selected) campusName.ifBlank { "未选择常用校区" } else "管理校园身份与教务服务",
                    large=true,onClick={go("my/school")})
                if(selected) {
                    MyRowDivider()
                    MyRow(SettingsGlyphs.shield,"统一身份认证",
                        status=if(verified) "已认证" else "未认证",statusColor=if(verified) success else muted,
                        chevron=false,onClick={go("my/auth")})
                    if(school.id=="bupt") {
                        MyRowDivider()
                        MyRow(SettingsGlyphs.academic,"教务查询",
                            status=if(academicConnected) "已连接" else "未连接",statusColor=muted,
                            chevron=false,onClick={go("my/academic")})
                    }
                }
            }
        }
        item(key="my-tools-group") {
            Column(verticalArrangement=Arrangement.spacedBy(9.dp)) {
                Text("个人功能",Modifier.padding(start=16.dp,top=10.dp),fontSize=13.sp,
                    fontWeight=FontWeight.Medium,color=muted)
                MyGroup {
                    MyRow(SettingsGlyphs.tasks,"个人任务",onClick={go("tasks")})
                    MyRowDivider()
                    MyRow(SettingsGlyphs.folder,"学习资料",onClick={go("materials")})
                    MyRowDivider()
                    MyRow(SettingsGlyphs.study,"自习计划",onClick={go("reservations")})
                    MyRowDivider()
                    MyRow(SettingsGlyphs.exchange,"失物招领与二手交易",onClick={go("posts")})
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
    val shape=RoundedCornerShape(24.dp)
    val fill=if(dark) Color(0xFF1F1F1) else Color(0xFFF4F4F5)
    val outline=if(dark) Color(0xFF343434) else Color(0xFFEEEEF0)
    Column(Modifier.fillMaxWidth().clip(shape).background(fill).border(.5.dp,outline,shape),content=content)
}

@Composable private fun MyRowDivider() {
    val dark=LocalCampusDark.current
    HorizontalDivider(Modifier.padding(start=54.dp,end=16.dp),thickness=.5.dp,
        color=if(dark) Color(0xFF3C3C3C) else Color(0xFFDDDEE1))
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

@Composable private fun MorePage(go:(String)->Unit)=Page {
    item { Heading("更多","全部校园业务") }
    items(BusinessNavigation.groups,key={it.route}) { group ->
        Panel { Line(group.title,group.entries.joinToString(" · ") { it.title },{go(group.route)}) }
    }
}
@Composable private fun BusinessCategory(group:BusinessGroup,go:(String)->Unit)=Page {
    item { Heading(group.title,"更多 / ${group.title}") }
    item { Panel { group.entries.forEachIndexed { i,d ->
        if(i>0) HorizontalDivider()
        Line(d.title,if(d.url!=null) "官方网页 · 浏览器打开" else "",{go(d.route)})
    } } }
}
@Composable private fun Notices(ref:JSONObject,open:(String)->Unit)=Page {
    item { Heading("校园通知","内置参考通知，不是实时通知列表"); External("http://my.bupt.edu.cn/list.jsp?urltype=tree.TreeTempUrl&wbtreeid=1154","打开官方通知",open) }
    val notices=ref.optJSONArray("notices").objects()
    if(notices.isEmpty()) item { Text("没有内置参考通知") }
    items(notices) { n -> Line(n.text("title"),n.text("department")+" · "+n.text("date"),action={open(n.text("url"))}) }
}
@Composable private fun CourseDetails(data:JSONObject,id:String)=Page {
    val course=data.optJSONObject("academicSchedule")?.optJSONArray("courses").objects().firstOrNull { it.text("id")==id }
    item { Heading("课程详情",if(data.optJSONObject("academicSchedule")?.optBoolean("mobileLive")==true) "课表 · 学校查询" else "课表 · 离线备份") }
    if(course==null) item { Text("未找到该课程") }
    else item { Panel {
        Text(course.text("name"),fontSize=22.sp,fontWeight=FontWeight.SemiBold)
        Line("教师",course.text("teacher").ifBlank { "未提供" })
        Line("教室",course.text("room").ifBlank { "未提供" })
        Line("上课时间","星期${weekdays.getOrNull(course.optInt("day")-1).orEmpty()} · ${course.text("start")}–${course.text("end")}")
        Line("节次","${course.optInt("startSlot")}–${course.optInt("endSlot")}")
        Line("周次",course.optJSONArray("weeks").ints().joinToString("、"))
    } }
}
@Composable private fun Weather(data:JSONObject,campus:String) { val s=data.optJSONArray("weatherSnapshots").objects().find{it.text("campus")==campus}; Page { item { Heading("天气缓存",campusName(campus)); Panel { if(s==null) Text("备份未提供天气记录") else { Text("${s.text("temperature")} ℃",fontSize=32.sp); Text("湿度 ${s.text("humidity")}% · ${s.text("windText")}"); Text("观测时间：${s.text("observedAt")}") }; Text("仅展示历史备份，不提供实时天气。") } } } }
@Composable private fun PersonalRecords(data:JSONObject,record:String)=Page {
    item { Heading(routes.getValue(record),"个人中心 · 旧版离线记录，仅可阅读和备份") }
    val rows=data.optJSONArray(record).objects()
    if(rows.isEmpty()) item { Text("暂无记录",color=MaterialTheme.colorScheme.onSurfaceVariant) }
    items(rows) { r -> Panel {
        Text(r.text("title").ifBlank { "未命名记录" },fontWeight=FontWeight.Medium)
        listOf("course","due","date","place","description","note","url").forEach { k ->
            r.text(k).takeIf { it.isNotBlank() }?.let { Text(it,fontSize=13.sp) }
        }
    } }
}
