package cn.campora.app.feature.account

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.size.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import cn.campora.app.data.*
import cn.campora.app.design.*
import cn.campora.app.school.*

/** Edit Profile page (编辑资料): cloud-synced custom avatar crop/upload, QQ HD avatar restore, clear avatar, and nickname. */
@Composable internal fun CampusEditProfilePage(
    repo: QqAccountRepository,
    panel: Color,
    outline: Color,
    ink: Color,
    muted: Color
) {
    val state by repo.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dark = LocalCampusDark.current
    val divider = CampusPalette.divider(dark)
    val badgeBg = CampusPalette.control(dark)
    val profile = state.profile
    val busy = state.busy || state.cloudBusy

    var editNicknameDialog by remember { mutableStateOf(false) }
    var confirmClearAvatar by remember { mutableStateOf(false) }
    var cropBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var decodingImage by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        localError = ""
        decodingImage = true
        scope.launch {
            val decoded = withContext(Dispatchers.IO) { decodePickerBitmap(context, uri) }
            decodingImage = false
            if (decoded != null) {
                cropBitmap = decoded
            } else {
                localError = "无法读取所选图片，请换一张重试"
            }
        }
    }

    fun openPhotoPicker() {
        if (busy || decodingImage) return
        localError = ""
        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    if (profile == null) {
        Column(
            Modifier.fillMaxWidth().padding(top = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("请先登录 Campora 账户", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = ink)
            Text("登录后即可编辑头像与昵称并同步至云端。", fontSize = 14.sp, color = muted)
        }
        return
    }

    val avatarSizePx = with(androidx.compose.ui.platform.LocalDensity.current) { 96.dp.roundToPx() }.coerceAtLeast(96)
    val avatarModel = remember(context, profile.avatar, avatarSizePx) {
        profile.avatar?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(avatarSizePx, avatarSizePx)
                .memoryCacheKey("campora-avatar:$url@$avatarSizePx")
                .diskCachePolicy(CachePolicy.DISABLED)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .build()
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        // Centered interactive avatar preview
        Column(
            Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.fillMaxSize()
                        .clip(CircleShape)
                        .background(badgeBg)
                        .border(.5.dp, divider, CircleShape)
                        .campusClickable(enabled = !busy && !decodingImage, role = Role.Button, onClick = ::openPhotoPicker),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(SettingsGlyphs.account, null, tint = muted, modifier = Modifier.size(44.dp))
                    if (avatarModel != null) {
                        AsyncImage(
                            model = avatarModel,
                            contentDescription = "当前头像",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
                Box(
                    Modifier.align(Alignment.BottomEnd)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(CampusPalette.accent(dark))
                        .border(2.dp, CampusPalette.background(dark), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "更换头像",
                        tint = CampusPalette.onAccent(dark),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Text(
                "点击头像从相册选择并裁剪",
                fontSize = 13.sp,
                color = muted,
                textAlign = TextAlign.Center
            )
        }

        // Section: Basic Info
        AccountSectionGroup("个人资料", muted) {
            AccountCard(panel, outline) {
                AccountActionValueRow(
                    label = "昵称",
                    value = profile.nickname.ifBlank { "点击设置" },
                    valueColor = ink,
                    ink = ink,
                    muted = muted,
                    enabled = !busy,
                    onClick = { editNicknameDialog = true }
                )
                if (state.accountUid.isNotBlank()) {
                    HorizontalDivider(Modifier.padding(horizontal = SettingsCapsule.horizontal), thickness = .5.dp, color = divider)
                    AccountInfoRow("Campora ID", state.accountUid, ink, muted)
                }
            }
        }

        // Section: Avatar Actions
        AccountSectionGroup("头像设置", muted) {
            AccountCard(panel, outline) {
                AccountActionRow(
                    label = "从相册选择新头像",
                    ink = ink,
                    muted = muted,
                    enabled = !busy && !decodingImage,
                    onClick = ::openPhotoPicker
                )
                val canRestoreQq = profile.qqBound && !profile.qqAvatarUrl.isNullOrBlank() &&
                    (profile.customAvatar || profile.avatar.isNullOrBlank() || profile.avatar != profile.qqAvatarUrl)
                if (canRestoreQq) {
                    HorizontalDivider(Modifier.padding(horizontal = SettingsCapsule.horizontal), thickness = .5.dp, color = divider)
                    AccountActionRow(
                        label = "恢复 QQ 高清头像",
                        ink = ink,
                        muted = muted,
                        enabled = !busy,
                        onClick = {
                            localError = ""
                            repo.restoreQqAvatar()
                        }
                    )
                }
                if (!profile.avatar.isNullOrBlank()) {
                    HorizontalDivider(Modifier.padding(horizontal = SettingsCapsule.horizontal), thickness = .5.dp, color = divider)
                    Box(
                        Modifier.fillMaxWidth()
                            .settingsRowHeight()
                            .campusClickable(enabled = !busy, role = Role.Button) { confirmClearAvatar = true }
                            .padding(horizontal = SettingsCapsule.horizontal),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            "清除当前头像",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (busy) CampusDanger.copy(alpha = .5f) else CampusDanger
                        )
                    }
                }
            }
        }

        if (busy || decodingImage) {
            CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).size(24.dp), strokeWidth = 2.dp)
        }
        val feedback = localError.ifBlank { state.message }
        if (feedback.isNotBlank()) {
            Text(
                feedback,
                color = if (localError.isNotBlank()) CampusDanger else muted,
                fontSize = 13.5.sp,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        CampusHintNote(
            "头像和昵称会自动同步到你的 Campora 账户，换机登录后自动恢复。",
            color = muted,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }

    if (editNicknameDialog) {
        EditNicknameDialog(
            initial = profile.nickname,
            panel = panel,
            outline = outline,
            ink = ink,
            muted = muted,
            busy = state.cloudBusy,
            onDismiss = { editNicknameDialog = false },
            onConfirm = { next ->
                localError = ""
                repo.updateNickname(next) { ok ->
                    if (ok) editNicknameDialog = false
                }
            }
        )
    }

    if (confirmClearAvatar) {
        SchoolConfirmationCard(
            title = "清除当前头像？",
            message = "清除后将恢复默认占位头像，并删除云端保存的自定义头像文件。",
            confirmLabel = "确认清除",
            panel = panel,
            ink = ink,
            muted = muted,
            confirmInk = CampusDanger,
            onDismiss = { confirmClearAvatar = false },
            onConfirm = {
                confirmClearAvatar = false
                localError = ""
                repo.clearAvatar()
            }
        )
    }

    cropBitmap?.let { bmp ->
        AvatarCropDialog(
            bitmap = bmp,
            panel = panel,
            ink = ink,
            muted = muted,
            onDismiss = { cropBitmap = null },
            onConfirm = { base64 ->
                cropBitmap = null
                localError = ""
                repo.uploadAvatar(base64)
            }
        )
    }
}

@Composable private fun AvatarCropDialog(
    bitmap: Bitmap,
    panel: Color,
    ink: Color,
    muted: Color,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val dark = LocalCampusDark.current
    val scope = rememberCoroutineScope()
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember(bitmap) { mutableFloatStateOf(1f) }
    var offset by remember(bitmap) { mutableStateOf(Offset.Zero) }
    var encoding by remember { mutableStateOf(false) }

    val vw = viewport.width.toFloat().coerceAtLeast(1f)
    val vh = viewport.height.toFloat().coerceAtLeast(1f)
    val bw = bitmap.width.toFloat().coerceAtLeast(1f)
    val bh = bitmap.height.toFloat().coerceAtLeast(1f)
    // Base displayed size under ContentScale.Crop at scale == 1f
    val baseRatio = max(vw / bw, vh / bh)
    val baseW = bw * baseRatio
    val baseH = bh * baseRatio

    fun clampOffset(raw: Offset, s: Float): Offset {
        val maxX = ((baseW * s) - vw).coerceAtLeast(0f) / 2f
        val maxY = ((baseH * s) - vh).coerceAtLeast(0f) / 2f
        return Offset(
            x = raw.x.coerceIn(-maxX, maxX),
            y = raw.y.coerceIn(-maxY, maxY)
        )
    }

    Dialog(
        onDismissRequest = { if (!encoding) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            Modifier.fillMaxWidth()
                .padding(horizontal = 24.dp)
                .campusShadow(CampusElevation.Modal, 28.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(panel)
                .then(
                    CampusPalette.cardBorder(dark).let { stroke ->
                        if (stroke.alpha > 0f) Modifier.border(.5.dp, stroke, RoundedCornerShape(28.dp)) else Modifier
                    }
                )
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("裁剪头像", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = ink)
            Text("双指缩放或拖动调整位置", fontSize = 13.sp, color = muted)

            Box(
                Modifier.fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black)
                    .clipToBounds()
                    .onSizeChanged { viewport = it }
                    .pointerInput(bitmap, viewport) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (scale * zoom).coerceIn(1f, 4f)
                            scale = nextScale
                            offset = clampOffset(offset + pan, nextScale)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = "裁剪预览",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
                )
                Canvas(Modifier.fillMaxSize()) {
                    val circlePath = Path().apply {
                        addOval(Rect(0f, 0f, size.width, size.height))
                    }
                    clipPath(circlePath, clipOp = ClipOp.Difference) {
                        drawRect(Color.Black.copy(alpha = 0.52f))
                    }
                    drawCircle(
                        color = Color.White.copy(alpha = 0.85f),
                        radius = min(size.width, size.height) / 2f - 1.dp.toPx(),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(50))
                        .background(CampusPalette.control(dark))
                        .campusClickable(enabled = !encoding, role = Role.Button, onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) { Text("取消", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = ink) }
                Box(
                    Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(50))
                        .background(CampusPalette.accent(dark))
                        .campusClickable(enabled = !encoding && viewport.width > 0, role = Role.Button) {
                            encoding = true
                            val capturedScale = scale
                            val capturedOffset = offset
                            val capturedVw = vw
                            val capturedVh = vh
                            scope.launch {
                                val encoded = withContext(Dispatchers.IO) {
                                    renderCroppedAvatarBase64(
                                        source = bitmap,
                                        viewportW = capturedVw,
                                        viewportH = capturedVh,
                                        scale = capturedScale,
                                        offset = capturedOffset
                                    )
                                }
                                encoding = false
                                if (encoded != null) onConfirm(encoded) else onDismiss()
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (encoding) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = CampusPalette.onAccent(dark), strokeWidth = 2.dp)
                    } else {
                        Text("使用头像", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = CampusPalette.onAccent(dark))
                    }
                }
            }
        }
    }
}

private fun decodePickerBitmap(context: Context, uri: Uri): Bitmap? = runCatching {
    val source = ImageDecoder.createSource(context.contentResolver, uri)
    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val maxDim = max(info.size.width, info.size.height)
        if (maxDim > 2048) {
            val sample = ceil(maxDim / 2048.0).toInt().coerceAtLeast(2)
            decoder.setTargetSampleSize(sample)
        }
    }
}.getOrNull()

private fun renderCroppedAvatarBase64(
    source: Bitmap,
    viewportW: Float,
    viewportH: Float,
    scale: Float,
    offset: Offset
): String? = runCatching {
    val targetSize = 512
    val out = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(out)
    val bw = source.width.toFloat().coerceAtLeast(1f)
    val bh = source.height.toFloat().coerceAtLeast(1f)
    val baseRatio = max(viewportW / bw, viewportH / bh)
    val totalScale = baseRatio * scale * (targetSize.toFloat() / viewportW.coerceAtLeast(1f))
    val tx = targetSize / 2f + offset.x * (targetSize.toFloat() / viewportW.coerceAtLeast(1f))
    val ty = targetSize / 2f + offset.y * (targetSize.toFloat() / viewportH.coerceAtLeast(1f))

    val matrix = Matrix().apply {
        postTranslate(-bw / 2f, -bh / 2f)
        postScale(totalScale, totalScale)
        postTranslate(tx, ty)
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.drawBitmap(source, matrix, paint)

    val maxBytes = 460 * 1024
    val buffer = ByteArrayOutputStream()
    var quality = 88
    while (quality >= 48) {
        buffer.reset()
        out.compress(Bitmap.CompressFormat.WEBP_LOSSY, quality, buffer)
        if (buffer.size() <= maxBytes) break
        quality -= 10
    }
    out.recycle()
    Base64.encodeToString(buffer.toByteArray(), Base64.NO_WRAP)
}.getOrNull()
