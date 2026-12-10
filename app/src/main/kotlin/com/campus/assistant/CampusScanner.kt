package com.campus.assistant

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.journeyapps.barcodescanner.BarcodeCallback
import com.journeyapps.barcodescanner.BarcodeResult
import com.journeyapps.barcodescanner.BarcodeView
import com.google.zxing.ResultPoint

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
    Column(verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Text("按需授权；你可在系统设置中撤销权限。")
        Text("相机 · "+if(granted) "已授权" else "未授权",style=MaterialTheme.typography.titleMedium)
        Text("仅用于扫一扫，离开扫码页面后释放相机。")
        OutlinedButton(onClick={if(granted) context.appPermissionSettings() else launcher.launch(Manifest.permission.CAMERA)},
            interactionSource=rememberCampusPressSource()) { Text(if(granted) "管理相机权限" else "申请相机权限") }
        Text("网络 · 普通权限，无需手动授权")
        Text("文件 · 通过系统文件选择器访问，无需全盘存储权限")
        OutlinedButton(onClick={context.appPermissionSettings()},interactionSource=rememberCampusPressSource()) { Text("打开系统应用权限设置") }
    }
}
@Composable internal fun CampusScanner(onBack:()->Unit,onOpen:(String)->Unit) {
    val context=LocalContext.current
    val owner=LocalLifecycleOwner.current
    val current=rememberCameraPermission()
    var revision by remember { mutableIntStateOf(0) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val launcher=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { revision++ }
    val granted=remember(current,revision) { context.cameraGranted() }
    val hasCamera=remember(context) { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }
    var result by rememberSaveable { mutableStateOf<String?>(null) }
    var torch by remember { mutableStateOf(false) }
    val hasFlash=remember(context) { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH) }
    LaunchedEffect(granted,hasCamera) {
        if(hasCamera && !granted && !asked) { asked=true;launcher.launch(Manifest.permission.CAMERA) }
    }
    Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp),
            verticalArrangement=Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                IconButton(onClick=onBack,interactionSource=rememberCampusPressSource()) { Icon(Icons.Default.ArrowBack,"返回") }
                Text("扫一扫",style=MaterialTheme.typography.titleLarge)
            }
            if(!hasCamera) Text("当前设备没有可用相机。")
            else if(!granted) {
                Text("允许相机权限后即可识别二维码和条形码。")
                Button(onClick={launcher.launch(Manifest.permission.CAMERA)},interactionSource=rememberCampusPressSource()) { Text("允许相机") }
                OutlinedButton(onClick={context.appPermissionSettings()},interactionSource=rememberCampusPressSource()) { Text("打开系统权限设置") }
            } else if(result==null) {
                val view=remember(context) { BarcodeView(context) }
                DisposableEffect(view,owner) {
                    view.decodeSingle(object:BarcodeCallback {
                        override fun barcodeResult(value:BarcodeResult) { result=value.text;view.pause() }
                        override fun possibleResultPoints(points:MutableList<ResultPoint>?) {}
                    })
                    val observer=LifecycleEventObserver { _,event ->
                        if(event==Lifecycle.Event.ON_RESUME) view.resume()
                        if(event==Lifecycle.Event.ON_PAUSE) view.pause()
                    }
                    owner.lifecycle.addObserver(observer)
                    onDispose { owner.lifecycle.removeObserver(observer);view.pause() }
                }
                Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment=Alignment.Center) {
                    AndroidView(factory={view},modifier=Modifier.fillMaxSize())
                    Box(Modifier.size(230.dp).border(2.dp,androidx.compose.ui.graphics.Color.White,RoundedCornerShape(16.dp)))
                }
                Text("将二维码或条形码放入取景框",color=MaterialTheme.colorScheme.onSurfaceVariant)
                if(hasFlash) OutlinedButton(onClick={torch=!torch;view.setTorch(torch)},interactionSource=rememberCampusPressSource()) { Text(if(torch) "关闭手电筒" else "打开手电筒") }
            } else {
                val value=result.orEmpty()
                Text("识别结果",style=MaterialTheme.typography.titleLarge)
                SelectionContainer(Modifier.weight(1f,fill=false).verticalScroll(rememberScrollState())) { Text(value) }
                OutlinedButton(onClick={
                    val clipboard=context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("扫码结果",value))
                },interactionSource=rememberCampusPressSource()) { Text("复制结果") }
                val uri=Uri.parse(value)
                if(uri.scheme?.lowercase() in setOf("http","https") && !uri.host.isNullOrBlank()) {
                    OutlinedButton(onClick={onOpen(value)},interactionSource=rememberCampusPressSource()) { Text("在浏览器中打开链接") }
                }
                Button(onClick={result=null;torch=false},interactionSource=rememberCampusPressSource()) { Text("重新扫描") }
            }
        }
    }
}
