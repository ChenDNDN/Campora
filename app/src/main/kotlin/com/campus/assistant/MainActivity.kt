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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.drawscope.scale
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.*
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import kotlinx.coroutines.Job
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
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
            val vm:CampusViewModel=viewModel()
            val savedMode by vm.theme.collectAsStateWithLifecycle()
            val mode=savedMode
            if(mode!=null) {
                val dark=mode=="dark" || mode=="system" && isSystemInDarkTheme()
                SideEffect {
                    window.setBackgroundDrawable(ColorDrawable(if(dark) 0xFF101010.toInt() else android.graphics.Color.WHITE))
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
                CampusApp(vm,mode)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        AppIconSwitcher.applyStagedIfNeeded(applicationContext)
    }
}
private val brand = Color(0xFF003399)
private val routes = linkedMapOf("home" to "Campus Assistant", "schedule" to "课程表", "grades" to "成绩查询", "exams" to "考试安排", "assignments" to "学校作业", "rooms" to "空闲教室", "map" to "校园地图", "bus" to "校际班车", "services" to "校园服务", "weather" to "天气缓存", "personal" to "个人记录", "settings" to "设置")
private val portals = mapOf("schedule" to "https://jwgl.bupt.edu.cn/", "grades" to "https://jwgl.bupt.edu.cn/", "exams" to "https://jwgl.bupt.edu.cn/", "assignments" to "https://ucloud.bupt.edu.cn/", "rooms" to "https://jwglweixin.bupt.edu.cn/sjd/#/restClassroom")
private val weekdays = listOf("一","二","三","四","五","六","日")
private fun campusName(value:String) = if(value == "xitucheng") "西土城路校区" else "沙河校区"
private fun today() = LocalDate.now(ZoneId.of("Asia/Shanghai"))
@Composable private fun CampusTheme(mode:String, content:@Composable () -> Unit) {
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
    val colors = if(dark) darkColorScheme(primary=Color(0xFFB3CAFF),background=Color(0xFF101010),surface=Color(0xFF101010),surfaceVariant=Color(0xFF292929),onSurface=Color(0xFFF1F1F1),onBackground=Color(0xFFF1F1F1),onSurfaceVariant=Color(0xFFBBBBBB),outlineVariant=Color(0xFF353535)) else lightColorScheme(primary=brand,background=Color.White,surface=Color.White,surfaceVariant=Color(0xFFF4F4F4),onSurface=Color(0xFF202020),onBackground=Color(0xFF202020),onSurfaceVariant=Color(0xFF666666),outlineVariant=Color(0xFFE8E8E8))
    MaterialTheme(colorScheme=colors,shapes=Shapes(small=RoundedCornerShape(12.dp),medium=RoundedCornerShape(18.dp),large=RoundedCornerShape(26.dp)),content=content)
}
@OptIn(ExperimentalMaterial3Api::class,ExperimentalLayoutApi::class)
@Composable fun CampusApp(vm:CampusViewModel,mode:String) {
    val data by vm.data.collectAsStateWithLifecycle(); val reference by vm.reference.collectAsStateWithLifecycle()
    val campus by vm.campus.collectAsStateWithLifecycle()
    val appIcon by vm.appIcon.collectAsStateWithLifecycle()
    val hapticsEnabled by vm.haptics.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle(); val pending by vm.pending.collectAsStateWithLifecycle()
    val nav = rememberNavController(); val entry by nav.currentBackStackEntryAsState(); val route = entry?.destination?.route ?: "home"
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val drawerWidthPx = with(LocalDensity.current) { LocalConfiguration.current.screenWidthDp.dp.toPx() }.coerceAtLeast(1f)
    var drawerProgress by rememberSaveable { mutableStateOf(0f) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var drawerAnimation by remember { mutableStateOf<Job?>(null) }
    fun settleDrawer(open:Boolean,velocity:Float=0f) {
        drawerAnimation?.cancel()
        if(open) { focusManager.clearFocus(); keyboard?.hide() }
        drawerAnimation=scope.launch {
            animate(initialValue=drawerProgress,targetValue=if(open) 1f else 0f,
                initialVelocity=velocity/drawerWidthPx,
                animationSpec=spring(dampingRatio=0.85f,stiffness=440f)) { value,_ ->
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
        if(key=="settings") {
            // Keep the drawer underneath the settings overlay. No intermediate home frame.
            drawerAnimation?.cancel()
            if(drawerProgress>0.5f) drawerProgress=1f
            focusManager.clearFocus()
            keyboard?.hide()
            settingsOpen=true
            return
        }
        if(key != route) nav.navigate(key) { launchSingleTop=true }
        settleDrawer(false)
    }
    fun exitSettings() {
        focusManager.clearFocus()
        keyboard?.hide()
        settingsOpen=false
    }
    LaunchedEffect(message) { if(message.isNotBlank()) { snackbar.showSnackbar(message); vm.clearMessage() } }
    CompositionLocalProvider(LocalCampusHaptics provides hapticsEnabled) { CampusTheme(mode) {
        val menuProgress=drawerProgress
        val settleLatest by rememberUpdatedState<(Boolean,Float)->Unit>({ open,velocity -> settleDrawer(open,velocity) })
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .pointerInput(settingsOpen,drawerWidthPx) {
                if(!settingsOpen) awaitEachGesture {
                    val down=awaitFirstDown(requireUnconsumed=false,pass=PointerEventPass.Initial)
                    val tracker=VelocityTracker()
                    tracker.addPosition(down.uptimeMillis,down.position)
                    val startProgress=drawerProgress
                    var totalX=0f
                    var totalY=0f
                    var axis=DrawerGestureAxis.UNDECIDED
                    var previous=down.position
                    while(true) {
                        val event=awaitPointerEvent(PointerEventPass.Initial)
                        val change=event.changes.firstOrNull { it.id==down.id } ?: break
                        if(!change.pressed) {
                            if(axis==DrawerGestureAxis.HORIZONTAL) {
                                change.consume()
                                val velocity=tracker.calculateVelocity().x
                                val open=when {
                                    velocity>600f -> true
                                    velocity < -600f -> false
                                    else -> drawerProgress>=0.5f
                                }
                                settleLatest(open,velocity)
                            }
                            break
                        }
                        if(event.changes.count { it.pressed }>1) {
                            if(axis==DrawerGestureAxis.HORIZONTAL) settleLatest(startProgress>=0.5f,0f)
                            break
                        }
                        val delta=change.position-previous
                        previous=change.position
                        tracker.addPosition(change.uptimeMillis,change.position)
                        totalX+=delta.x
                        totalY+=delta.y
                        if(axis==DrawerGestureAxis.UNDECIDED) {
                            axis=resolveDrawerGesture(totalX,totalY,viewConfiguration.touchSlop,startProgress)
                            if(axis==DrawerGestureAxis.HORIZONTAL) {
                                drawerAnimation?.cancel()
                                focusManager.clearFocus()
                                keyboard?.hide()
                                drawerProgress=(startProgress+totalX/drawerWidthPx).coerceIn(0f,1f)
                                change.consume()
                                continue
                            }
                        }
                        if(axis==DrawerGestureAxis.HORIZONTAL) {
                            drawerProgress=(drawerProgress+delta.x/drawerWidthPx).coerceIn(0f,1f)
                            change.consume()
                        }
                        // Vertical or rejected gestures never become horizontal during this touch.
                    }
                }
            }) {
            Scaffold(
                modifier=Modifier.fillMaxSize().spatialBlur(menuProgress),
                containerColor=MaterialTheme.colorScheme.background,
                contentWindowInsets=WindowInsets(0,0,0,0),
                snackbarHost={SnackbarHost(snackbar)},
                content={ innerPadding ->
                    val topSpace=WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()+78.dp
                    val navBottom=WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
                    val bottomSpace=navBottom+98.dp
                    Box(Modifier.fillMaxSize().padding(innerPadding).consumeWindowInsets(innerPadding)) {
                    CompositionLocalProvider(LocalPageTop provides topSpace,LocalPageBottom provides bottomSpace) {
                NavHost(navController=nav,startDestination="home",modifier=Modifier.fillMaxSize().imePadding().spatialBlur(1f,top=true,bottomHeight=navBottom+124.dp,bottomSolid=navBottom+62.dp),enterTransition={fadeIn(tween(120))},exitTransition={fadeOut(tween(90))},popEnterTransition={fadeIn(tween(120))},popExitTransition={fadeOut(tween(90))}) {
                    composable("home") { Home(data,campus,::go) }
                    composable("schedule") { Schedule(data,::open) }
                    composable("grades") { Grades(data,::open) }
                    composable("exams") { Snapshot(data,"examSnapshot","exams",::open) }
                    composable("assignments") { Snapshot(data,"assignmentSnapshot","assignments",::open) }
                    composable("rooms") { Rooms(data,campus,::open) }
                    composable("map") { CampusMap(reference,campus) }
                    composable("bus") { Bus(reference,campus,::open) }
                    composable("services") { Services(reference,::open) }
                    composable("weather") { Weather(data,campus) }
                    composable("personal") { Personal(data) }
                }
                    }
                    CampusFloatingHeader(
                        onMenu={settleDrawer(true)},
                        onGo=::go
                    )
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                        CampusBottomNav(route) { key ->
                            if (key != route) nav.navigate(key) {
                                popUpTo("home") { saveState=true }
                                launchSingleTop=true
                                restoreState=true
                            }
                        }
                    }
                    }
                })
            if(menuProgress>0f) {
                CampusGlassMenu(routes=routes,progress=menuProgress,
                    onGo=::go,onClose={settleDrawer(false)})
            }
            // Register after NavHost, so system back closes the drawer before navigation.
            BackHandler(enabled=menuProgress>0f && !settingsOpen) { settleDrawer(false) }
            BackHandler(enabled=settingsOpen) { exitSettings() }
            AnimatedVisibility(visible=settingsOpen,modifier=Modifier.fillMaxSize(),
                enter=slideInHorizontally(tween(300)){it/3}+fadeIn(tween(240)),
                exit=slideOutHorizontally(tween(260)){it/3}+fadeOut(tween(210))) {
                Box(Modifier.fillMaxSize().imePadding().pointerInput(Unit) {
                    awaitPointerEventScope { while(true) { awaitPointerEvent() } }
                }) {
                    NativeSettings(data,mode,campus,appIcon,hapticsEnabled,vm,
                        {import.launch(arrayOf("application/json","text/plain","application/octet-stream"))},
                        {export.launch("Campus-Assistant-备份-${today()}.json")},::open,::exitSettings)
                }
            }
        }
        if(pending!=null) AlertDialog(onDismissRequest=vm::cancelImport,title={Text("导入旧版备份？")},text={Text("将替换本预览版的离线记录。备份中可能含课表、成绩和作业等个人信息。导入不代表完成学校认证；请仅导入自己的备份。")},confirmButton={TextButton(interactionSource=rememberCampusPressSource(),onClick=vm::confirmImport){Text("导入")}},dismissButton={TextButton(interactionSource=rememberCampusPressSource(),onClick=vm::cancelImport){Text("取消")}})
    } }
}
@Composable private fun Page(content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) { LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(start=20.dp,end=20.dp,top=LocalPageTop.current,bottom=LocalPageBottom.current),verticalArrangement=Arrangement.spacedBy(12.dp),content=content) }
@Composable private fun Heading(title:String,subtitle:String="") { Column(verticalArrangement=Arrangement.spacedBy(5.dp)) { Text(title,fontSize=26.sp,fontWeight=FontWeight.SemiBold); if(subtitle.isNotBlank()) Text(subtitle,color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=13.sp) } }
@Composable private fun Panel(content:@Composable ColumnScope.()->Unit) { Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp),verticalArrangement=Arrangement.spacedBy(7.dp),content=content) }
@Composable private fun Line(title:String,subtitle:String="",action:(()->Unit)?=null) {
    val mod=if(action!=null) Modifier.campusClickable(role=Role.Button,onClick=action) else Modifier
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).then(mod).padding(vertical=11.dp,horizontal=4.dp),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) { Text(title,fontWeight=FontWeight.Medium,fontSize=16.sp); if(subtitle.isNotBlank()) Text(subtitle,color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=13.sp) }
        if(action!=null) Icon(Icons.Default.KeyboardArrowRight,null,tint=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable private fun External(url:String, label:String="前往学校官方系统",open:(String)->Unit) { OutlinedButton(interactionSource=rememberCampusPressSource(),onClick={open(url)},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(50)) {Text(label)} }
@Composable private fun CacheNotice(s:JSONObject?,route:String,open:(String)->Unit) { Panel { Text(if(s==null) "尚未导入数据" else "离线备份 · 未认证",fontWeight=FontWeight.SemiBold); Text(if(s==null) "请从旧版导出本人备份后在设置中导入。" else "获取时间：${s.text("fetchedAt").ifBlank { "未提供" }}。数据可能过期，不能作为实时查询结果。",fontSize=13.sp); Text("原生同步接口尚未迁移；浏览器登录不会回传会话。",fontSize=13.sp); portals[route]?.let { External(it,open=open) } } }
@Composable private fun Home(data:JSONObject,campus:String,go:(String)->Unit) = Page {
    item { Heading("你好，${data.text("nickname").ifBlank { "同学" }}", "${today()} · ${campusName(campus)}") }
    item { Panel { Row(verticalAlignment=Alignment.CenterVertically) { Canvas(Modifier.size(12.dp)) { drawCircle(brand) }; Spacer(Modifier.width(8.dp)); Text("原生迁移预览",fontWeight=FontWeight.Medium) }; Text("已支持旧版离线备份读取、校园地图和原有班车资料。实时认证和同步未接通。",fontSize=14.sp); Text("请在侧栏右下角设置中导入旧版备份。",fontSize=13.sp) } }
    item { Heading("学习") }
    items(listOf("schedule","grades","exams","assignments","rooms")) { Line(routes.getValue(it),action={go(it)}); HorizontalDivider() }
    item { Heading("校园") }
    items(listOf("map","bus","services","weather","personal")) { Line(routes.getValue(it),action={go(it)}); HorizontalDivider() }
}
@Composable private fun Schedule(data:JSONObject,open:(String)->Unit) {
    val s=data.optJSONObject("academicSchedule"); val start=runCatching{LocalDate.parse(s?.text("termStart"))}.getOrNull(); val total=s?.optInt("weeks",1)?.coerceIn(1,32)?:1
    var week by rememberSaveable(s?.text("termId"),s?.text("termStart")) { mutableIntStateOf(start?.let { AcademicLogic.week(it,today(),total) } ?: 1) }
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
    Page { item { Heading("课程表",s?.text("termId").orEmpty()); CacheNotice(s,"schedule",open) }
        if(s!=null) { item { Row(verticalAlignment=Alignment.CenterVertically) { IconButton(interactionSource=rememberCampusPressSource(),onClick={week--},enabled=week>1){Icon(Icons.Default.KeyboardArrowLeft,"上一周")}; Text("第 $week 周",Modifier.weight(1f),fontWeight=FontWeight.SemiBold); IconButton(interactionSource=rememberCampusPressSource(),onClick={week++},enabled=week<total){Icon(Icons.Default.KeyboardArrowRight,"下一周")} }; if(rules.isNotEmpty()) Text("已读取当前学期的 ${rules.size} 条旧版课程隐藏规则。",fontSize=13.sp) }
            if(courses.isEmpty()) item { Text("该周备份中没有课程记录") }
            (1..7).forEach { day -> val rows=courses.filter { it.optInt("day")==day }; if(rows.isNotEmpty()) { item { Text("星期${weekdays[day-1]} · ${start?.let{AcademicLogic.courseDate(it,week,day)} ?: ""}",fontWeight=FontWeight.SemiBold) }; items(rows) { c -> Panel { Text(c.text("name"),fontWeight=FontWeight.Medium); Text("${c.text("start")} – ${c.text("end")} · 第 ${c.optInt("startSlot")}–${c.optInt("endSlot")} 节"); Text(listOf(c.text("teacher"),c.text("room")).filter{it.isNotBlank()}.joinToString(" · ")) } } } }
        }
    }
}
@Composable private fun Grades(data:JSONObject,open:(String)->Unit) { val s=data.optJSONObject("gradeSnapshot"); val terms=s?.optJSONArray("terms").objects(); var selected by rememberSaveable(s?.text("fetchedAt")) { mutableStateOf(s?.text("currentTerm").orEmpty()) }; val term=terms.find{it.text("id")==selected}?:terms.firstOrNull()
    Page { item { Heading("成绩查询"); CacheNotice(s,"grades",open) }; if(terms.isNotEmpty()) { item { Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) { terms.forEach { FilterChip(interactionSource=rememberCampusPressSource(),selected=it==term,onClick={selected=it.text("id")},label={Text(it.text("id"))}) } }; term?.let { Text("学期 GPA：${it.text("gpa").ifBlank{"未提供"}}") } }; items(term?.optJSONArray("items").objects()) { c -> Panel { Text(c.text("name"),fontWeight=FontWeight.Medium); Text("成绩 ${c.text("score")} · 学分 ${c.text("credit")} · 绩点 ${c.text("gpa")}"); Text(c.text("nature"),fontSize=13.sp) } } } }
}
@Composable private fun Snapshot(data:JSONObject,key:String,route:String,open:(String)->Unit) { val s=data.optJSONObject(key); val all=s?.optJSONArray("items").objects(); var filter by rememberSaveable { mutableStateOf("all") }; val rows=if(route=="assignments") all.filter{AcademicLogic.assignmentMatches(it.text("status"),filter)} else all
    Page { item { Heading(routes.getValue(route)); CacheNotice(s,route,open) }; if(route=="assignments") item { Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) { listOf("all" to "全部","pending" to "未完成","done" to "已完成").forEach { (id,label)->FilterChip(filter==id,{filter=id},{Text(label)},interactionSource=rememberCampusPressSource()) } } }; if(s!=null&&rows.isEmpty()) item { Text("当前筛选没有备份记录") }; items(rows) { c -> Panel { if(route=="exams") { Text(c.text("name"),fontWeight=FontWeight.Medium); Text(c.text("time")); Text(c.text("place")); Text(c.text("teacher")) } else { Text(c.text("course"),fontSize=13.sp); Text(c.text("title"),fontWeight=FontWeight.Medium); Text("截止：${c.text("due")}"); Text(mapOf("99" to "未提交","0" to "已提交","1" to "已批改","2" to "已驳回")[c.text("status")]?:"状态未提供"); var show by remember { mutableStateOf(false) }; TextButton(interactionSource=rememberCampusPressSource(),onClick={show=!show}){Text(if(show) "收起详情" else "查看详情")}; AnimatedVisibility(show) { SelectionContainer { Text(c.text("content").ifBlank { "备份中未提供文字详情" }) } } } } } }
}
@Composable private fun Rooms(data:JSONObject,campus:String,open:(String)->Unit) { val s=data.optJSONArray("classroomSnapshots").objects().find{it.text("campus")==campus}; var query by rememberSaveable { mutableStateOf("") }; val periods=s?.optJSONArray("periods").objects(); Page { item { Heading("空闲教室",campusName(campus)); CacheNotice(s,"rooms",open); s?.let{Text("查询日期 ${it.text("date")} · 仅供历史参考",color=MaterialTheme.colorScheme.error)}; OutlinedTextField(value=query,onValueChange={query=it},placeholder={Text("搜索教室")},singleLine=true,shape=RoundedCornerShape(28.dp),modifier=Modifier.fillMaxWidth()) }; periods.forEach { p -> val a=p.optJSONArray("rooms"); val names=if(a==null) emptyList() else (0 until a.length()).map{a.optString(it)}.filter{it.contains(query,true)}; if(names.isNotEmpty()) { item { Text("${p.text("name")} ${p.text("time")}",fontWeight=FontWeight.SemiBold) }; items(names) { Line(it) } } } } }
@Composable private fun CampusMap(ref:JSONObject,campus:String) { var scale by remember(campus){mutableFloatStateOf(1f)}; var pan by remember(campus){mutableStateOf(Offset.Zero)}; val transform=rememberTransformableState{ zoom,offset,_-> val next=(scale*zoom).coerceIn(1f,5f); scale=next; pan=if(next==1f) Offset.Zero else pan+offset }; Page { item { Heading("校园地图",campusName(campus)+" · 原版离线地图") }; item { Box(Modifier.fillMaxWidth().height(360.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant).transformable(transform)) { AsyncImage(model="file:///android_asset/maps/${if(campus=="xitucheng") "xitucheng.jpg" else "shahe.png"}",contentDescription=campusName(campus)+"地图",contentScale=ContentScale.Fit,modifier=Modifier.fillMaxSize().graphicsLayer(scaleX=scale,scaleY=scale,translationX=pan.x,translationY=pan.y)) }; TextButton(interactionSource=rememberCampusPressSource(),onClick={scale=1f;pan=Offset.Zero}){Text("重置缩放")} }; items(ref.optJSONArray("places").objects().filter{it.text("campus")==campus}) { Line(it.text("name"),it.text("description")) } } }
@Composable private fun Bus(ref:JSONObject,campus:String,open:(String)->Unit) { var day by rememberSaveable{mutableIntStateOf(today().dayOfWeek.value)}; val schedule=ref.optJSONObject("busSchedule"); Page { item { Heading("校际班车","原 APK 内置 2026 年 9 月 7 日起常规班次，未在线核验"); Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){ weekdays.forEachIndexed{i,n->FilterChip(day==i+1,{day=i+1},{Text("周$n")},interactionSource=rememberCampusPressSource())} } }; listOf(campus,if(campus=="shahe") "xitucheng" else "shahe").forEach { c -> item { Panel { Text(campusName(c)+" → "+campusName(if(c=="shahe") "xitucheng" else "shahe"),fontWeight=FontWeight.SemiBold); Text(if(c=="shahe") "学生活动中心南侧" else "教三楼西侧"); val rows=schedule?.optJSONArray(c); if(rows!=null){ for(i in 0 until rows.length()){val r=rows.getJSONArray(i); val count=r.getJSONArray(1).getInt(day-1); if(count>0) Line(r.getString(0),"大巴 $count 辆") } } } } }; item { External("https://hq.bupt.edu.cn/info/1010/1541.htm","查看原通知",open) } } }
@Composable private fun Services(ref:JSONObject,open:(String)->Unit) = Page { item { Heading("校园服务","官方网页通过系统浏览器打开，不嵌入应用") }; items(listOf("图书馆预约" to "https://lib.bupt.edu.cn/","教学云" to "https://ucloud.bupt.edu.cn/","本科教务" to "https://jwgl.bupt.edu.cn/","后勤与餐饮" to "https://hq.bupt.edu.cn/","校园通知" to "http://my.bupt.edu.cn/list.jsp?urltype=tree.TreeTempUrl&wbtreeid=1154")) { (n,u)->Line(n,action={open(u)}); HorizontalDivider() }; item { Heading("原版内置参考通知","不是实时通知列表") }; items(ref.optJSONArray("notices").objects()) { n -> Line(n.text("title"),n.text("department")+" · "+n.text("date"),action={open(n.text("url"))}) } }
@Composable private fun Weather(data:JSONObject,campus:String) { val s=data.optJSONArray("weatherSnapshots").objects().find{it.text("campus")==campus}; Page { item { Heading("天气缓存",campusName(campus)); Panel { if(s==null) Text("备份未提供天气记录") else { Text("${s.text("temperature")} ℃",fontSize=32.sp); Text("湿度 ${s.text("humidity")}% · ${s.text("windText")}"); Text("观测时间：${s.text("observedAt")}") }; Text("仅展示历史备份，不提供实时天气。") } } } }
@Composable private fun Personal(data:JSONObject) = Page { item { Heading("个人记录","保留旧版数据；当前仅可阅读和备份") }; listOf("tasks" to "个人任务","materials" to "资料","reservations" to "自习计划","posts" to "失物与二手").forEach{(key,label)->item{Text(label,fontWeight=FontWeight.SemiBold)}; val rows=data.optJSONArray(key).objects(); if(rows.isEmpty()) item {Text("暂无记录",color=MaterialTheme.colorScheme.onSurfaceVariant)}; items(rows){r->Panel{Text(r.text("title")); listOf("course","due","date","place","description","note","url").forEach { k->r.text(k).takeIf{it.isNotBlank()}?.let{Text(it,fontSize=13.sp)} }}}} }
@Composable private fun Settings(data:JSONObject,mode:String,campus:String,vm:CampusViewModel,import:()->Unit,export:()->Unit,open:(String)->Unit) { var query by rememberSaveable{mutableStateOf("")}; Page { item { Heading("设置"); OutlinedTextField(query,{query=it},placeholder={Text("搜索设置")},singleLine=true,shape=RoundedCornerShape(28.dp),modifier=Modifier.fillMaxWidth()) }; if("界面与显示 深色 浅色".contains(query,true)) item { Panel {Text("界面与显示",fontWeight=FontWeight.Medium); Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("system" to "跟随系统","light" to "浅色","dark" to "深色").forEach{(k,v)->FilterChip(mode==k,{vm.theme(k)},{Text(v)},interactionSource=rememberCampusPressSource())}}} }; if("常用校区".contains(query,true)) item { Panel {Text("常用校区"); listOf("shahe","xitucheng").forEach{ k->Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.fillMaxWidth().campusClickable{vm.campus(k)}){RadioButton(campus==k,{vm.campus(k)},interactionSource=rememberCampusPressSource());Text(campusName(k))}}} }; if("导入备份 导出备份 数据管理".contains(query,true)) item {Line("导入旧版备份","仅支持旧版 schemaVersion 1",import);Line("导出本机备份","包含个人数据，请妥善保存",export)}; if("学校认证 登录 账号".contains(query,true)) item {Line("学校统一身份认证","浏览器独立会话，未接入原生认证"){open("https://auth.bupt.edu.cn/authserver/login?service=https%3A%2F%2Fucloud.bupt.edu.cn")};Line("QQ 登录","未迁移，当前不可用")}; if("关于 版本".contains(query,true)) item {Panel{Text("0.3.7-native-preview");Text("原生迁移阶段版本。没有实现在线同步、提醒、QQ 登录、扫码、下载管理和自动升级数据迁移。",fontSize=13.sp); Text("已导入昵称：${data.text("nickname").ifBlank{"未提供"}}",fontSize=13.sp)}} } }
