package cn.campora.app.feature.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import cn.campora.app.design.CampusDivider
import cn.campora.app.design.CampusListGroup
import cn.campora.app.design.CampusListRow
import cn.campora.app.design.CampusRowTrailing
import cn.campora.app.design.CampusSpacing

internal fun Context.cameraGranted(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

internal fun Context.appPermissionSettings() {
    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
}

@Composable internal fun rememberCameraPermission(): Boolean {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var granted by remember { mutableStateOf(context.cameraGranted()) }
    DisposableEffect(owner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) granted = context.cameraGranted()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    return granted
}

/** Unified Permission management screen using CampusPalette and CampusListGroup/CampusListRow. */
@Composable internal fun PermissionManagement() {
    val context = LocalContext.current
    val current = rememberCameraPermission()
    var revision by remember { mutableIntStateOf(0) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { revision++ }
    val granted = remember(current, revision) { context.cameraGranted() }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(CampusSpacing.groupGap)) {
        CampusListGroup {
            CampusListRow(
                title = "相机",
                subtitle = "仅用于扫一扫",
                status = if (granted) "已授权" else "未授权",
                large = true,
                trailing = CampusRowTrailing.CHEVRON,
                onClick = {
                    if (granted) context.appPermissionSettings()
                    else launcher.launch(Manifest.permission.CAMERA)
                }
            )
            CampusDivider(startIndent = CampusSpacing.rowHorizontal)
            CampusListRow(
                title = "网络",
                subtitle = "普通权限，无需手动授权",
                status = "已启用",
                large = true,
                trailing = CampusRowTrailing.NONE,
                onClick = null
            )
            CampusDivider(startIndent = CampusSpacing.rowHorizontal)
            CampusListRow(
                title = "文件",
                subtitle = "通过系统文件选择器访问",
                status = "按需授权",
                large = true,
                trailing = CampusRowTrailing.NONE,
                onClick = null
            )
        }
        CampusListGroup {
            CampusListRow(
                title = "系统应用权限设置",
                subtitle = "管理或撤销授权",
                large = true,
                trailing = CampusRowTrailing.CHEVRON,
                onClick = { context.appPermissionSettings() }
            )
        }
    }
}
