package cn.campora.app.feature.scanner

import android.Manifest
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import android.view.TextureView
import android.os.SystemClock
import kotlinx.coroutines.flow.first
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.journeyapps.barcodescanner.BarcodeCallback
import com.journeyapps.barcodescanner.BarcodeResult
import com.journeyapps.barcodescanner.BarcodeView
import com.google.zxing.ResultPoint
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ResultMetadataType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import cn.campora.app.R
import cn.campora.app.data.*
import cn.campora.app.design.*
import cn.campora.app.motion.*

private fun Context.cameraGranted()=ContextCompat.checkSelfPermission(this,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED
private fun Context.appPermissionSettings() {
    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+packageName)))
}

@Composable private fun rememberCameraPermission():Boolean {
    val context=LocalContext.current
    val owner=LocalLifecycleOwner.current
    var granted by remember { mutableStateOf(context.cameraGranted()) }
    DisposableEffect(owner,context) {
        val observer=LifecycleEventObserver { _,event -> if(event==Lifecycle.Event.ON_RESUME) granted=context.cameraGranted() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    return granted
}
@Composable internal fun PermissionManagement() {
    val context=LocalContext.current
    val current=rememberCameraPermission()
    var revision by remember { mutableIntStateOf(0) }
    val launcher=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { revision++ }
    val granted=remember(current,revision) { context.cameraGranted() }
    val dark=MaterialTheme.colorScheme.background==CampusPalette.darkBackground
    val panel=if(dark) CampusPalette.darkControl else Color(0xFFF3F3F3)
    val outline=if(dark) CampusPalette.darkOutline else Color(0xFFE0E0E0)
    val ink=MaterialTheme.colorScheme.onSurface
    val muted=MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(32.dp)) {
        Column(Modifier.fillMaxWidth().settingsCapsule(panel,outline)) {
            PermissionRow("相机","仅用于扫一扫",if(granted) "已授权" else "未授权",ink,muted) {
                if(granted) context.appPermissionSettings() else launcher.launch(Manifest.permission.CAMERA)
            }
            HorizontalDivider(color=outline)
            PermissionRow("网络","普通权限，无需手动授权","已启用",ink,muted)
            HorizontalDivider(color=outline)
            PermissionRow("文件","通过系统文件选择器访问","按需授权",ink,muted)
        }
        Column(Modifier.fillMaxWidth().settingsCapsule(panel,outline)) {
            PermissionRow("系统应用权限设置","管理或撤销授权","",ink,muted) { context.appPermissionSettings() }
        }
    }
}

@Composable private fun PermissionRow(title:String,subtitle:String,status:String,ink:Color,muted:Color,onClick:(()->Unit)?=null) {
    Row(Modifier.fillMaxWidth().settingsRowHeight(large=true)
        .then(if(onClick!=null) Modifier.campusClickable(onClick=onClick) else Modifier)
        .padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),
        verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title,fontSize=16.sp,color=ink)
            Text(subtitle,fontSize=13.sp,color=muted)
        }
        if(status.isNotBlank()) Text(status,fontSize=14.sp,color=muted)
        if(onClick!=null) { Spacer(Modifier.width(7.dp)); Text("›",fontSize=22.sp,color=muted) }
    }
}

/** Bounded local image decoding: no uploads, no broad storage permission. */
internal fun decodeImageBarcode(context:Context,uri:Uri):List<String>? {
    val image = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val ratio = minOf(1f, 2560f / maxOf(info.size.width, info.size.height))
        decoder.setTargetSize((info.size.width * ratio).toInt().coerceAtLeast(1),
            (info.size.height * ratio).toInt().coerceAtLeast(1))
    }
    try {
        val reader = NativeScanReader.create()
        if (image.config == Bitmap.Config.ARGB_8888 && !image.hasAlpha()) {
            reader?.scanImage { read(image, detailed = true) }?.let { return it }
        }
        val width = image.width
        val height = image.height
        val pixels = IntArray(width)
        val luma = ByteArray(width * height)
        for (row in 0 until height) {
            image.getPixels(pixels, 0, width, 0, row, width, 1)
            for (x in 0 until width) luma[row * width + x] = ScanCodes.onWhite(pixels[x])
        }
        val source = PlanarYUVLuminanceSource(luma, width, height, 0, 0, width, height, false)
        val enhanced = ScanCodes.enhance(source)
        if (image.hasAlpha() || image.config != Bitmap.Config.ARGB_8888 || enhanced !== source) {
            reader?.scanImage { read(enhanced, detailed = true) }?.let { return it }
        }
        val found = ScanCodes.photo(enhanced)
        if (found.isNotEmpty()) return found
        // One perpendicular pass also covers vertical bars. No rotated ARGB bitmap.
        val rotated = ByteArray(luma.size)
        for (y in 0 until height) for (x in 0 until width) {
            rotated[x * height + height - 1 - y] = luma[y * width + x]
        }
        return ScanCodes.photo(PlanarYUVLuminanceSource(rotated, height, width, 0, 0, height, width, false))
            .ifEmpty { null }
    } finally {
        image.recycle()
    }
}

private inline fun NativeScanReader.scanImage(block: NativeScanReader.() -> List<com.google.zxing.Result>): List<String>? =
    try {
        block().map { it.text }.ifEmpty { null }
    } catch (_: RuntimeException) {
        null
    } catch (_: LinkageError) {
        null
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun CampusScanner(active:Boolean,onBack:()->Unit,onOpen:(String)->Unit,onHeaderCameraVisible:(Boolean)->Unit) {
    val context=LocalContext.current
    val activity=LocalActivity.current
    val owner=LocalLifecycleOwner.current
    val current=rememberCameraPermission()
    val scope=rememberCoroutineScope()
    val activeNow by rememberUpdatedState(active)
    var revision by remember { mutableIntStateOf(0) }
    val launcher=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { revision++ }
    val granted=remember(current,revision) { context.cameraGranted() }
    val hasCamera=remember(context) { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }
    var choices by remember { mutableStateOf(emptyList<String>()) }
    var result by remember { mutableStateOf<String?>(null) }
    var displayedResult by remember { mutableStateOf<String?>(null) }
    var rescanning by remember { mutableStateOf(false) }
    var scanSession by remember { mutableIntStateOf(0) }
    val resultReveal = remember { Animatable(0f) }
    var torch by remember { mutableStateOf(false) }
    var processing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var copiedNotice by remember { mutableStateOf(false) }
    val hasFlash=remember(context) { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH) }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if(uri!=null && activeNow) {
            result=null;displayedResult=null;rescanning=false;torch=false;processing=true;error=null
            scope.launch {
                try {
                    val decoded=withContext(Dispatchers.IO) { decodeImageBarcode(context,uri) }
                    if(activeNow) {
                        choices=decoded.orEmpty()
                        result=choices.firstOrNull()
                        if(decoded==null) error="未识别到二维码或条形码，请尝试清晰的图片。"
                    }
                } catch(e:CancellationException) { throw e }
                catch(_:Exception) { if(activeNow) error="无法读取此图片，请重新选择。" }
                finally { processing=false }
            }
        }
    }
    LaunchedEffect(result, rescanning) {
        if (rescanning) {
            resultReveal.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
            result = null
            displayedResult = null
            torch = false
            error = null
            copiedNotice = false
            rescanning = false
            scanSession++
        } else if (result != null) {
            displayedResult = result
            resultReveal.animateTo(1f, tween(300, easing = FastOutSlowInEasing))
        } else {
            displayedResult = null
            resultReveal.snapTo(0f)
        }
    }
    LaunchedEffect(copiedNotice) {
        if (copiedNotice) {
            delay(1_800L)
            copiedNotice = false
        }
    }
    // Restore the previous system-bar state after the closing transition completes.
    DisposableEffect(activity) {
        val window=activity?.window
        val decor=window?.decorView
        val controller=if(window!=null && decor!=null) WindowCompat.getInsetsController(window,decor) else null
        val insets=decor?.let { androidx.core.view.ViewCompat.getRootWindowInsets(it) }
        val statusVisible=insets?.isVisible(WindowInsetsCompat.Type.statusBars())?:true
        val navVisible=insets?.isVisible(WindowInsetsCompat.Type.navigationBars())?:true
        val behavior=controller?.systemBarsBehavior
        controller?.systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            if(statusVisible) controller?.show(WindowInsetsCompat.Type.statusBars())
            else controller?.hide(WindowInsetsCompat.Type.statusBars())
            if(navVisible) controller?.show(WindowInsetsCompat.Type.navigationBars())
            else controller?.hide(WindowInsetsCompat.Type.navigationBars())
            if(behavior!=null) controller?.systemBarsBehavior=behavior
        }
    }
    val hasCameraLayer = hasCamera && granted && !processing
    val cameraVisible = hasCameraLayer && (displayedResult == null || resultReveal.value < 0.15f)
    val cameraLive = hasCameraLayer && result == null && !rescanning
    SideEffect { if(active) onHeaderCameraVisible(cameraVisible) }
    DisposableEffect(Unit) { onDispose { onHeaderCameraVisible(false) } }
    Surface(Modifier.fillMaxSize().pointerInput(Unit){detectTapGestures { }},
        color=if(cameraVisible) Color.Black else CampusPalette.background(LocalCampusDark.current)) {
        Box(Modifier.fillMaxSize()) {
            if(hasCameraLayer) {
                val view=remember(context) { BarcodeView(context).apply {
                    setUseTextureView(true)
                    cameraSettings.setContinuousFocusEnabled(true)
                    decoderFactory=com.journeyapps.barcodescanner.DecoderFactory { ScanCodes.Camera() }
                } }
                var resumed by remember(view) { mutableStateOf(false) }
                var previewReady by remember(view) { mutableStateOf(false) }
                var earlyResult by remember(view) { mutableStateOf<String?>(null) }
                var revealFinished by remember(view) { mutableStateOf(false) }
                var lifecycleResumed by remember(owner) { mutableStateOf(true) }
                DisposableEffect(view,owner,active) {
                    val observer=LifecycleEventObserver { _,event ->
                        if(event==Lifecycle.Event.ON_RESUME) lifecycleResumed=true
                        if(event==Lifecycle.Event.ON_PAUSE) {
                            lifecycleResumed=false
                            resumed=false;previewReady=false;revealFinished=false
                            view.stopDecoding();view.pause()
                        }
                    }
                    owner.lifecycle.addObserver(observer)
                    onDispose { owner.lifecycle.removeObserver(observer);view.stopDecoding();view.pause() }
                }
                LaunchedEffect(view, cameraLive, scanSession, active, lifecycleResumed) {
                    if (active && cameraLive && lifecycleResumed) {
                        earlyResult = null
                        if (!resumed) {
                            previewReady = false
                            revealFinished = false
                        }
                        view.decodeSingle(object:BarcodeCallback {
                            override fun barcodeResult(value:BarcodeResult) {
                                if(activeNow && earlyResult==null) {
                                    val batch = value.result.resultMetadata?.get(ResultMetadataType.OTHER) as? ScanCodes.Batch
                                    choices = batch?.texts ?: listOf(value.text)
                                    earlyResult=value.text
                                }
                            }
                            override fun possibleResultPoints(points:MutableList<ResultPoint>?) {}
                        })
                        resumed = true
                        view.resume()
                    } else {
                        view.stopDecoding()
                        view.pause()
                        if (!active) {
                            resumed = false
                            previewReady = false
                            revealFinished = false
                        }
                    }
                }
                LaunchedEffect(view,resumed,active,cameraLive) {
                    if(resumed && active && cameraLive && !previewReady) {
                        // Sample after decoder startup with faster 3-frame threshold.
                        val stability=PreviewReveal.fastScanner()
                        while(!previewReady) {
                            val texture=(0 until view.childCount).asSequence()
                                .map { view.getChildAt(it) }.filterIsInstance<TextureView>().firstOrNull()
                            val timestamp=texture?.takeIf { it.isAvailable }?.surfaceTexture?.timestamp ?: 0L
                            previewReady=stability.observe(timestamp,SystemClock.uptimeMillis(),
                                view.isPreviewActive && texture?.isAvailable==true)
                            if(!previewReady) androidx.compose.runtime.withFrameNanos { }
                        }
                    }
                }
                val blackAlpha by animateFloatAsState(
                    if(previewReady && resumed) 0f else 1f,
                    animationSpec=tween(if(previewReady) 80 else 0,easing=FastOutSlowInEasing),label="camera reveal")
                LaunchedEffect(view,previewReady,resumed,active) {
                    if(previewReady && resumed && active) {
                        snapshotFlow { blackAlpha }.first { it<=0.001f }
                        revealFinished=true
                    }
                }
                LaunchedEffect(view,earlyResult,revealFinished,resumed,active) {
                    val value=earlyResult
                    if(value!=null && revealFinished && resumed && active) {
                        view.stopDecoding()
                        result=value
                        view.pause()
                    }
                }
                AndroidView(factory={view},modifier=Modifier.fillMaxSize())
                if(blackAlpha>0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=blackAlpha)))
                Canvas(Modifier.fillMaxSize()) {
                    val edge=minOf(size.width*.70f,size.height*.43f)
                    val left=(size.width-edge)/2;val top=(size.height-edge)/2
                    val right=left+edge;val bottom=top+edge
                    val shade=Color.Black.copy(alpha=.47f)
                    drawRect(shade,size=Size(size.width,top))
                    drawRect(shade,topLeft=Offset(0f,bottom),size=Size(size.width,size.height-bottom))
                    drawRect(shade,topLeft=Offset(0f,top),size=Size(left,edge))
                    drawRect(shade,topLeft=Offset(right,top),size=Size(size.width-right,edge))
                    val length=edge*.12f
                    for(x in listOf(left,right)) for(y in listOf(top,bottom)) {
                        drawLine(Color.White,Offset(x,y),Offset(x+if(x==left) length else -length,y),3.dp.toPx(),StrokeCap.Round)
                        drawLine(Color.White,Offset(x,y),Offset(x,y+if(y==top) length else -length),3.dp.toPx(),StrokeCap.Round)
                    }
                }
                if(hasFlash && active && cameraLive) LaunchedEffect(view,torch) { view.setTorch(torch) }
                Text("将二维码或条形码放入取景框",color=Color.White,
                    modifier=Modifier.align(Alignment.Center).offset(y=168.dp))
            }

            if (displayedResult != null && (result != null || rescanning || resultReveal.value > 0.001f)) {
                val value = displayedResult.orEmpty()
                val dark = LocalCampusDark.current
                val bg = CampusPalette.background(dark)
                val panel = CampusPalette.panel(dark)
                val outline = CampusPalette.divider(dark)
                val ink = CampusPalette.ink(dark)
                val muted = CampusPalette.muted(dark)
                val controlBg = CampusPalette.control(dark)
                val accent = CampusPalette.accent(dark)
                val onAccent = CampusPalette.onAccent(dark)
                val safeTop = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
                val safeBottom = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
                val headerHeight = 78.dp
                val topSpace = maxOf(safeTop + headerHeight, MainChromeMetrics.topBlurDp.dp)
                val uri = Uri.parse(value)
                val isWebUrl = uri.scheme?.lowercase() in setOf("http", "https") && !uri.host.isNullOrBlank()

                Box(
                    Modifier.fillMaxSize()
                        .zIndex(2f)
                        .graphicsLayer {
                            clip = true
                            shape = VerticalCurtainShape(resultReveal.value)
                        }
                        .background(bg)
                        .pointerInput(Unit) { detectTapGestures { } }
                ) {
                    Box(
                        Modifier.fillMaxSize()
                            .spatialBlur(1f, top = true, bottomEnabled = false, topHeight = topSpace)
                            .background(bg)
                    ) {
                        Column(
                            Modifier.fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(
                                    start = 20.dp,
                                    end = 20.dp,
                                    top = topSpace + 12.dp,
                                    bottom = safeBottom + 28.dp
                                ),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // Main decoded content capsule card
                            Column(
                                Modifier.fillMaxWidth()
                                    .then(if (!dark) Modifier.campusShadow(CampusElevation.Content, SettingsCapsule.corner) else Modifier)
                                    .settingsCapsule(panel, outline)
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        Modifier.clip(RoundedCornerShape(50))
                                            .background(controlBg)
                                            .padding(horizontal = 12.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            ScanCodes.label(value),
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = muted
                                        )
                                    }
                                    if (copiedNotice) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = null,
                                                tint = if (dark) Color(0xFF7DD7A0) else Color(0xFF187449),
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                "已复制",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = if (dark) Color(0xFF7DD7A0) else Color(0xFF187449)
                                            )
                                        }
                                    }
                                }

                                if (choices.size > 1) {
                                    Row(
                                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        choices.forEachIndexed { i, item ->
                                            val selected = item == value
                                            Box(
                                                Modifier.height(34.dp)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(if (selected) accent else controlBg)
                                                    .campusClickable(role = Role.Button) {
                                                        result = item
                                                        displayedResult = item
                                                        copiedNotice = false
                                                    }
                                                    .padding(horizontal = 14.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    "码 ${i + 1}",
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = if (selected) onAccent else ink
                                                )
                                            }
                                        }
                                    }
                                }

                                SelectionContainer(
                                    Modifier.fillMaxWidth()
                                        .heightIn(min = 72.dp, max = 260.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    Text(
                                        value,
                                        fontSize = 16.sp,
                                        lineHeight = 24.sp,
                                        color = ink
                                    )
                                }
                            }

                            Spacer(Modifier.height(4.dp))

                            if (isWebUrl) {
                                Box(
                                    Modifier.schoolAuthButtonSize()
                                        .clip(RoundedCornerShape(50))
                                        .background(accent)
                                        .campusClickable(role = Role.Button) { onOpen(value) }
                                        .padding(horizontal = 20.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CampusCenteredButtonText("在浏览器中打开链接", color = onAccent)
                                }
                            }

                            Box(
                                Modifier.schoolAuthButtonSize()
                                    .clip(RoundedCornerShape(50))
                                    .background(if (isWebUrl) controlBg else accent)
                                    .then(
                                        if (isWebUrl && CampusPalette.cardBorder(dark).alpha > 0f) {
                                            Modifier.border(.5.dp, CampusPalette.cardBorder(dark), RoundedCornerShape(50))
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .campusClickable(role = Role.Button) {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("扫码结果", value))
                                        copiedNotice = true
                                    }
                                    .padding(horizontal = 20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CampusCenteredButtonText("复制结果", color = if (isWebUrl) ink else onAccent)
                            }

                            Box(
                                Modifier.schoolAuthButtonSize()
                                    .clip(RoundedCornerShape(50))
                                    .background(controlBg)
                                    .then(
                                        if (CampusPalette.cardBorder(dark).alpha > 0f) {
                                            Modifier.border(.5.dp, CampusPalette.cardBorder(dark), RoundedCornerShape(50))
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .campusClickable(enabled = !rescanning, role = Role.Button) {
                                        if (hasCameraLayer) rescanning = true
                                        else {
                                            result = null
                                            displayedResult = null
                                            torch = false
                                            error = null
                                        }
                                    }
                                    .padding(horizontal = 20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CampusCenteredButtonText("重新扫描", color = ink)
                            }

                            Box(
                                Modifier.schoolAuthButtonSize()
                                    .clip(RoundedCornerShape(50))
                                    .background(if (dark) CampusPalette.darkBackground else Color.White)
                                    .border(.5.dp, outline, RoundedCornerShape(50))
                                    .campusClickable(role = Role.Button) { picker.launch("image/*") }
                                    .padding(horizontal = 20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CampusCenteredButtonText("选择图片", color = muted)
                            }
                        }
                    }

                    CampusPageHeaderBackdrop(headerHeight) {
                        Box(Modifier.height(CampusHeaderButtonSize), contentAlignment = Alignment.Center) {
                            Text(
                                "识别结果",
                                color = ink,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            if (!hasCameraLayer && displayedResult == null) {
                val dark = LocalCampusDark.current
                val cardBg = CampusPalette.card(dark)
                val border = CampusPalette.cardBorder(dark)
                val ink = CampusPalette.ink(dark)
                val muted = CampusPalette.muted(dark)
                val controlBg = CampusPalette.control(dark)
                val accent = CampusPalette.accent(dark)
                val onAccent = CampusPalette.onAccent(dark)
                Column(
                    Modifier.align(Alignment.Center)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .widthIn(max = 360.dp)
                        .then(if (!dark) Modifier.campusShadow(CampusElevation.Content, 24.dp) else Modifier)
                        .clip(RoundedCornerShape(24.dp))
                        .background(cardBg)
                        .then(if (border.alpha > 0f) Modifier.border(.5.dp, border, RoundedCornerShape(24.dp)) else Modifier)
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (processing) {
                        CircularProgressIndicator(Modifier.size(28.dp), color = accent, strokeWidth = 2.5.dp)
                        Text("正在本地识别图片", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ink)
                        Text("图片仅在设备本地解码，不会上传", fontSize = 13.sp, color = muted, textAlign = TextAlign.Center)
                    } else {
                        Box(
                            Modifier.size(56.dp)
                                .clip(CircleShape)
                                .background(controlBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                ScannerGlyphs.frame,
                                contentDescription = null,
                                tint = ink,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Text(
                            if (hasCamera) "需要相机权限" else "无可用相机",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ink,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            if (hasCamera) "开启相机以扫描校园二维码或条形码，也可以直接从下方相册选图识别。"
                            else "当前设备没有可用相机，你可以直接从下方相册选择图片进行本地识别。",
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp,
                            color = muted,
                            textAlign = TextAlign.Center
                        )
                        if (hasCamera) {
                            Spacer(Modifier.height(4.dp))
                            Box(
                                Modifier.fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(accent)
                                    .campusClickable(role = Role.Button) { launcher.launch(Manifest.permission.CAMERA) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("允许相机", fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, color = onAccent)
                            }
                            Box(
                                Modifier.fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(controlBg)
                                    .campusClickable(role = Role.Button) { context.appPermissionSettings() },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("系统权限设置", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = ink)
                            }
                        }
                    }
                }
            }
            val dark = LocalCampusDark.current
            val controls = if (cameraVisible) Color(0xFF303030) else CampusPalette.card(dark)
            val border = if (cameraVisible) Color.Transparent else CampusPalette.cardBorder(dark)
            val ink = if (cameraVisible) Color.White else CampusPalette.ink(dark)
            Box(
                Modifier.align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .height(CampusHeaderButtonSize),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "扫一扫",
                    color = ink,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            if (displayedResult == null || rescanning) Column(
                Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                error?.let {
                    Text(
                        it,
                        color = if (cameraVisible) Color.White else MaterialTheme.colorScheme.error,
                        fontSize = 13.5.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(controls)
                            .then(if (border.alpha > 0f) Modifier.border(.5.dp, border, RoundedCornerShape(14.dp)) else Modifier)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
                if (cameraVisible) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(36.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = controls,
                            modifier = Modifier.size(54.dp).campusShadow(CampusElevation.Floating, 27.dp)
                        ) {
                            IconButton(
                                enabled = active && !processing,
                                onClick = { picker.launch("image/*") },
                                modifier = Modifier.fillMaxSize(),
                                interactionSource = rememberCampusPressSource()
                            ) {
                                Icon(ScannerGlyphs.image, "选择图片", tint = ink, modifier = Modifier.size(25.dp))
                            }
                        }
                        if (hasFlash) {
                            Surface(
                                shape = CircleShape,
                                color = if (torch) Color.White else controls,
                                modifier = Modifier.size(54.dp).campusShadow(CampusElevation.Floating, 27.dp)
                            ) {
                                IconButton(
                                    enabled = active,
                                    onClick = { torch = !torch },
                                    modifier = Modifier.fillMaxSize(),
                                    interactionSource = rememberCampusPressSource()
                                ) {
                                    Icon(
                                        if (torch) ScannerGlyphs.torchOn else ScannerGlyphs.torchOff,
                                        if (torch) "关闭手电筒" else "打开手电筒",
                                        tint = if (torch) Color.Black else ink,
                                        modifier = Modifier.size(25.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        Modifier.height(48.dp)
                            .then(if (!dark) Modifier.campusShadow(CampusElevation.Content, 24.dp) else Modifier)
                            .clip(RoundedCornerShape(50))
                            .background(controls)
                            .then(if (border.alpha > 0f) Modifier.border(.5.dp, border, RoundedCornerShape(50)) else Modifier)
                            .campusClickable(enabled = active && !processing, role = Role.Button) {
                                picker.launch("image/*")
                            }
                            .padding(horizontal = 22.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(ScannerGlyphs.image, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
                        Text("从相册选图", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = ink)
                    }
                }
            }
        }
    }
}

internal object ScannerGlyphs {
    val frame: ImageVector @Composable get() = UiGlyphLoader.get(R.xml.ui_ic_scan_frame)
    val image: ImageVector @Composable get() = UiGlyphLoader.get(R.xml.ui_ic_scan_image)
    val torchOff: ImageVector @Composable get() = UiGlyphLoader.get(R.xml.ui_ic_scan_torch_off)
    val torchOn: ImageVector @Composable get() = UiGlyphLoader.get(R.xml.ui_ic_scan_torch_on)
}

private class VerticalCurtainShape(private val fraction: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val h = (size.height * fraction.coerceIn(0f, 1f))
        return Outline.Rectangle(Rect(0f, 0f, size.width, h))
    }
}
