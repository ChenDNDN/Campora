package cn.campora.app.feature.downloads

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.campora.app.data.CampusDownloadItem
import cn.campora.app.data.CampusDownloadRules
import cn.campora.app.data.CampusDownloadsRepository
import cn.campora.app.data.DownloadStatus
import cn.campora.app.design.*
import cn.campora.app.school.SchoolConfirmationCard

/** Full-screen in-app downloads manager aligned with Settings / Scanner blur header & 27dp grouped capsules. */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun CampusDownloadsTopRightOverflow(
    visible: Boolean,
    alpha: () -> Float,
    onClearAll: () -> Unit
) {
    if (!visible) return
    val dark = LocalCampusDark.current
    val ink = CampusPalette.ink(dark)
    val muted = CampusPalette.muted(dark)
    val danger = CampusPalette.danger(dark)
    val headerMenu = remember { MutableTransitionState(false) }
    var confirmClearAll by remember { mutableStateOf(false) }

    Box(
        Modifier.fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
            .height(68.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Box(Modifier.align(Alignment.TopEnd).graphicsLayer { this.alpha = alpha() }) {
            val discFill = CampusPalette.card(dark)
            val discBorder = CampusPalette.cardBorder(dark)
            Box(
                Modifier.size(CampusHeaderButtonSize)
                    .then(if (!dark) Modifier.campusShadow(CampusElevation.Content, CampusHeaderButtonSize / 2, strength = 0.85f) else Modifier)
                    .clip(CircleShape)
                    .background(discFill)
                    .then(if (discBorder.alpha > 0f) Modifier.border(CampusSpacing.dividerThickness, discBorder, CircleShape) else Modifier)
                    .campusClickable(enabled = alpha() > 0.85f, role = Role.Button) { headerMenu.targetState = !headerMenu.targetState }
                    .semantics { contentDescription = "下载菜单" },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.MoreVert, contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
            }
            CampusOverflowMenu(
                state = headerMenu,
                belowTrigger = true,
                menuWidth = campusOverflowWidth(listOf("清空记录"))
            ) {
                FloatingMenuRow("清空记录", Icons.Default.Delete, danger, first = true, last = true) {
                    headerMenu.targetState = false
                    confirmClearAll = true
                }
            }
        }
    }

    if (confirmClearAll) {
        SchoolConfirmationCard(
            title = "清空全部下载记录？",
            message = "将同时移除列表记录与「下载 / Campora」中的对应文件，此操作无法撤销。",
            confirmLabel = "确认清空",
            panel = CampusPalette.panel(dark),
            ink = ink,
            muted = muted,
            confirmInk = danger,
            onDismiss = { confirmClearAll = false },
            onConfirm = {
                confirmClearAll = false
                onClearAll()
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun CampusDownloadsPage(
    repo: CampusDownloadsRepository,
    active: Boolean,
    showHeaderButtons: Boolean = true,
    onRequestClearAll: (() -> Unit)? = null,
    onBack: () -> Unit
) {
    val items by repo.items.collectAsStateWithLifecycle()
    val notice by repo.notice.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val dark = LocalCampusDark.current
    val bg = CampusPalette.background(dark)
    val ink = CampusPalette.ink(dark)
    val muted = CampusPalette.muted(dark)
    val danger = CampusPalette.danger(dark)
    val headerMenu = remember { MutableTransitionState(false) }
    var confirmClearAll by remember { mutableStateOf(false) }

    LaunchedEffect(notice, active) {
        if (active && notice.isNotBlank()) {
            val text = notice
            repo.clearNotice()
            snackbar.showSnackbar(text, duration = SnackbarDuration.Short)
        }
    }

    val headerHeight = 78.dp
    val safeTop = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val safeBottom = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
    val topSpace = maxOf(safeTop + headerHeight, MainChromeMetrics.topBlurDp.dp)

    BackHandler(enabled = active) { onBack() }

    Box(Modifier.fillMaxSize().background(bg)) {
        Box(Modifier.fillMaxSize().blockChromeTouches())
        Box(
            Modifier.fillMaxSize()
                .spatialBlur(1f, top = true, bottomEnabled = false, topHeight = topSpace)
                .background(bg)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = CampusSpacing.pageHorizontal,
                    end = CampusSpacing.pageHorizontal,
                    top = topSpace + 8.dp,
                    bottom = safeBottom + 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.cardGap)
            ) {
                if (items.isEmpty()) {
                    item(key = "downloads-empty") {
                        CampusEmptyState(
                            title = "暂无下载内容",
                            subtitle = "在教学云、校园通知或作业中点击附件即可直接下载",
                            icon = SettingsGlyphs.download,
                            modifier = Modifier.padding(top = 64.dp)
                        )
                    }
                } else {
                    item(key = "downloads-list") {
                        CampusListGroup {
                            items.forEachIndexed { idx, item ->
                                if (idx > 0) CampusDivider(startIndent = CampusSpacing.listTextStart)
                                DownloadItemRow(
                                    item = item,
                                    onOpen = { repo.openItem(context, item) },
                                    onShare = { repo.shareItem(context, item) },
                                    onCancel = { repo.cancel(item.id) },
                                    onRetry = { repo.retry(item.id) },
                                    onDelete = { repo.delete(item.id) }
                                )
                            }
                        }
                    }
                    item(key = "downloads-hint") {
                        CampusHintNote(
                            text = "文件保存在系统「下载 / Campora」目录，退出登录不会自动删除。",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        CampusPageHeaderBackdrop(headerHeight) {
            Box(Modifier.fillMaxWidth().height(CampusHeaderButtonSize)) {
                Text(
                    text = "下载内容",
                    style = CampusTypography.topBarTitle,
                    color = ink,
                    maxLines = 1,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        if (showHeaderButtons) {
            // Pinned top-left 48dp back disc + optional top-right overflow button
            Row(
                Modifier.fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                    .height(68.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(Modifier.size(CampusHeaderButtonSize))
                if (items.isNotEmpty()) {
                    Box {
                        val discFill = CampusPalette.card(dark)
                        val discBorder = CampusPalette.cardBorder(dark)
                        Box(
                            Modifier.size(CampusHeaderButtonSize)
                                .then(if (!dark) Modifier.campusShadow(CampusElevation.Content, CampusHeaderButtonSize, strength = 0.85f) else Modifier)
                                .clip(CircleShape)
                                .background(discFill)
                                .then(if (discBorder.alpha > 0f) Modifier.border(CampusSpacing.dividerThickness, discBorder, CircleShape) else Modifier)
                                .campusClickable(role = Role.Button) { headerMenu.targetState = !headerMenu.targetState }
                                .semantics { contentDescription = "下载菜单" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.MoreVert, contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
                        }
                        CampusOverflowMenu(
                            state = headerMenu,
                            belowTrigger = true,
                            menuWidth = campusOverflowWidth(listOf("清空记录"))
                        ) {
                            FloatingMenuRow("清空记录", Icons.Default.Delete, danger, first = true, last = true) {
                                headerMenu.targetState = false
                                onRequestClearAll?.invoke() ?: run { confirmClearAll = true }
                            }
                        }
                    }
                }
            }
            CampusHeaderBackDisc(dark = dark, ink = ink, onClick = onBack)
        }
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = safeBottom + 16.dp)
        )
    }

    if (confirmClearAll) {
        SchoolConfirmationCard(
            title = "清空全部下载记录？",
            message = "将同时移除列表记录与「下载 / Campora」中的对应文件，此操作无法撤销。",
            confirmLabel = "确认清空",
            panel = CampusPalette.panel(dark),
            ink = ink,
            muted = muted,
            confirmInk = danger,
            onDismiss = { confirmClearAll = false },
            onConfirm = {
                confirmClearAll = false
                repo.clearAll()
            }
        )
    }
}

@Composable private fun DownloadItemRow(
    item: CampusDownloadItem,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit
) {
    val dark = LocalCampusDark.current
    val ink = CampusPalette.ink(dark)
    val muted = CampusPalette.muted(dark)
    val danger = CampusPalette.danger(dark)
    val success = CampusPalette.success(dark)
    val control = CampusPalette.control(dark)
    val menuState = remember { MutableTransitionState(false) }

    val rowClickable = item.status == DownloadStatus.COMPLETED
    val subtitle = when (item.status) {
        DownloadStatus.DOWNLOADING -> {
            val progressText = if (item.totalBytes > 0L) {
                "${CampusDownloadRules.formatBytes(item.bytesRead)} / ${CampusDownloadRules.formatBytes(item.totalBytes)}"
            } else {
                CampusDownloadRules.formatBytes(item.bytesRead)
            }
            "${item.sourceLabel} · $progressText"
        }
        DownloadStatus.COMPLETED -> "${item.sourceLabel} · ${CampusDownloadRules.formatBytes(item.totalBytes.takeIf { it > 0L } ?: item.bytesRead)} · ${CampusDownloadRules.formatTimestamp(item.createdAtMs)}"
        DownloadStatus.FAILED -> item.error.ifBlank { "下载失败" }
        DownloadStatus.CANCELLED -> "${item.sourceLabel} · 已取消"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = CampusSpacing.doubleRowMinHeight)
            .then(if (rowClickable) Modifier.campusClickable(role = Role.Button, onClick = onOpen) else Modifier)
            .padding(horizontal = CampusSpacing.rowHorizontal, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(36.dp)
                .clip(CircleShape)
                .background(control),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = SettingsGlyphs.download,
                contentDescription = null,
                tint = when (item.status) {
                    DownloadStatus.FAILED -> danger
                    DownloadStatus.COMPLETED -> success
                    else -> ink
                },
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = item.fileName,
                style = CampusTypography.listTitleMedium,
                color = ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = CampusTypography.caption,
                color = if (item.status == DownloadStatus.FAILED) danger else muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (item.status == DownloadStatus.DOWNLOADING) {
                val fraction = if (item.totalBytes > 0L) {
                    (item.bytesRead.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f)
                } else 0.15f
                Box(
                    Modifier.fillMaxWidth()
                        .padding(top = 2.dp)
                        .height(3.dp)
                        .clip(CampusShapes.pill)
                        .background(control)
                ) {
                    Box(
                        Modifier.fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .clip(CampusShapes.pill)
                            .background(CampusPalette.link(dark))
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        when (item.status) {
            DownloadStatus.DOWNLOADING -> {
                Box(
                    Modifier.size(36.dp)
                        .clip(CircleShape)
                        .campusClickable(role = Role.Button, onClick = onCancel)
                        .semantics { contentDescription = "取消下载" },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, tint = muted, modifier = Modifier.size(18.dp))
                }
            }
            DownloadStatus.FAILED, DownloadStatus.CANCELLED -> {
                Box(
                    Modifier.size(36.dp)
                        .clip(CircleShape)
                        .campusClickable(role = Role.Button, onClick = onRetry)
                        .semantics { contentDescription = "重新下载" },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
                }
            }
            DownloadStatus.COMPLETED -> {
                Box {
                    Box(
                        Modifier.size(36.dp)
                            .clip(CircleShape)
                            .campusClickable(role = Role.Button) { menuState.targetState = !menuState.targetState }
                            .semantics { contentDescription = "文件操作" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.MoreVert, contentDescription = null, tint = muted, modifier = Modifier.size(18.dp))
                    }
                    CampusOverflowMenu(
                        state = menuState,
                        belowTrigger = true,
                        menuWidth = campusOverflowWidth(listOf("重新下载", "分享", "打开", "删除"))
                    ) {
                        FloatingMenuRow("打开", SettingsGlyphs.download, ink, first = true) {
                            menuState.targetState = false
                            onOpen()
                        }
                        FloatingMenuRow("分享", Icons.Default.Share, ink) {
                            menuState.targetState = false
                            onShare()
                        }
                        FloatingMenuRow("重新下载", Icons.Default.Refresh, ink) {
                            menuState.targetState = false
                            onRetry()
                        }
                        FloatingMenuRow("删除", Icons.Default.Delete, danger, last = true) {
                            menuState.targetState = false
                            onDelete()
                        }
                    }
                }
            }
        }
    }
}
