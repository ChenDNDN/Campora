package cn.campora.app.feature.account

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cn.campora.app.data.CamporaCloudCodec
import cn.campora.app.data.QQ_PRIVACY_SUMMARY
import cn.campora.app.design.CampusElevation
import cn.campora.app.design.CampusPalette
import cn.campora.app.design.LocalCampusDark
import cn.campora.app.design.SettingsCapsule
import cn.campora.app.design.campusClickable
import cn.campora.app.design.campusShadow
import cn.campora.app.design.rememberCampusPressSource
import cn.campora.app.design.settingsRowHeight

internal val CampusDanger = Color(0xFFDF3232)

@Composable internal fun AccountSectionGroup(
    title: String,
    muted: Color,
    content: @Composable () -> Unit
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            title,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.2.sp,
            color = muted.copy(alpha = 0.85f),
            modifier = Modifier.padding(start = 16.dp)
        )
        content()
    }
}

@Composable internal fun ChangePasswordDialog(
    panel: Color,
    outline: Color,
    ink: Color,
    muted: Color,
    busy: Boolean,
    hasCurrentPassword: Boolean = true,
    emailHint: String = "",
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    val dark = LocalCampusDark.current
    val fill = if (dark) CampusPalette.darkControl else Color.White
    var currentPw by remember { mutableStateOf("") }
    var newPw by remember { mutableStateOf("") }
    var confirmPw by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    fun submit() {
        if (hasCurrentPassword && currentPw.isEmpty()) { error = "请输入当前密码"; return }
        val policy = CamporaCloudCodec.evaluatePassword(newPw, emailHint)
        if (!policy.ok) {
            error = when {
                !policy.validLength -> "新密码长度需为 8 至 64 位"
                !policy.hasTwoCategories -> "新密码需包含字母、数字、符号中的至少两类"
                else -> "新密码过于简单或与邮箱相同"
            }
            return
        }
        if (hasCurrentPassword && newPw == currentPw) { error = "新密码不能与当前密码相同"; return }
        if (newPw != confirmPw) { error = "两次输入的新密码不一致"; return }
        error = ""
        onConfirm(if (hasCurrentPassword) currentPw else "", newPw)
    }

    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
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
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(if (hasCurrentPassword) "修改登录密码" else "设置登录密码", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = ink)
            Text(
                if (hasCurrentPassword) "修改密码后将自动退出其他设备上的登录会话。" else "设置密码后可使用邮箱 + 密码直接登录，并将在设置后同步刷新其他设备会话。",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = muted
            )
            if (hasCurrentPassword) {
                AccountInputField(currentPw, { currentPw = it; error = "" }, "当前密码", "请输入当前密码", !busy, true, KeyboardType.Password, ImeAction.Next, fill, outline, ink, muted) {}
            }
            AccountInputField(newPw, { newPw = it; error = "" }, "新密码（8–64 位，含两类字符）", "请输入新密码", !busy, true, KeyboardType.Password, ImeAction.Next, fill, outline, ink, muted) {}
            AccountInputField(confirmPw, { confirmPw = it; error = "" }, "确认新密码", "请再次输入新密码", !busy, true, KeyboardType.Password, ImeAction.Done, fill, outline, ink, muted) { submit() }
            if (error.isNotBlank()) Text(error, fontSize = 13.sp, color = CampusDanger)
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(50))
                        .background(CampusPalette.control(dark))
                        .campusClickable(enabled = !busy, role = Role.Button, onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) { Text("取消", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = ink) }
                Box(
                    Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(50))
                        .background(CampusPalette.accent(dark))
                        .campusClickable(enabled = !busy, role = Role.Button, onClick = ::submit),
                    contentAlignment = Alignment.Center
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = CampusPalette.onAccent(dark), strokeWidth = 2.dp)
                    else Text(if (hasCurrentPassword) "确认修改" else "确认设置", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = CampusPalette.onAccent(dark))
                }
            }
        }
    }
}

@Composable internal fun QqConsentDialog(
    panel: Color,
    ink: Color,
    muted: Color,
    onOpenPolicy: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val dark = LocalCampusDark.current
    Dialog(
        onDismissRequest = onDismiss,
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
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("QQ 授权说明", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = ink)
            Text(QQ_PRIVACY_SUMMARY, fontSize = 13.5.sp, lineHeight = 20.sp, color = muted)
            TextButton(
                interactionSource = rememberCampusPressSource(),
                onClick = onOpenPolicy,
                contentPadding = PaddingValues(0.dp)
            ) {
                Text("阅读 QQ互联SDK隐私保护声明", color = CampusPalette.glassNavigationAccent(dark))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).height(46.dp)
                        .clip(RoundedCornerShape(50))
                        .background(CampusPalette.control(dark))
                        .campusClickable(role = Role.Button, onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Text("暂不同意", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = ink)
                }
                Box(
                    Modifier.weight(1f).height(46.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF12B7F5))
                        .campusClickable(role = Role.Button, onClick = onConfirm),
                    contentAlignment = Alignment.Center
                ) {
                    Text("同意并继续", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            }
        }
    }
}

@Composable internal fun BindEmailDialog(
    panel: Color,
    outline: Color,
    ink: Color,
    muted: Color,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    val dark = LocalCampusDark.current
    val fill = if (dark) CampusPalette.darkControl else Color.White
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    fun submit() {
        val clean = email.trim()
        if (!CamporaCloudCodec.isValidEmail(clean)) { error = "请输入有效的邮箱地址"; return }
        if (password.length !in 8..128) { error = "密码长度需为 8 至 128 位"; return }
        if (password != confirm) { error = "两次输入的密码不一致"; return }
        error = ""
        onConfirm(clean, password)
    }

    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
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
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("绑定邮箱并设置密码", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = ink)
            Text("绑定后可使用「邮箱或 Campora ID + 密码」登录当前账户。", fontSize = 13.sp, lineHeight = 19.sp, color = muted)
            AccountInputField(email, { email = it; error = "" }, "邮箱地址", "name@example.com", !busy, false, KeyboardType.Email, ImeAction.Next, fill, outline, ink, muted) {}
            AccountInputField(password, { password = it; error = "" }, "设置密码（至少 8 位）", "请输入密码", !busy, true, KeyboardType.Password, ImeAction.Next, fill, outline, ink, muted) {}
            AccountInputField(confirm, { confirm = it; error = "" }, "确认密码", "请再次输入密码", !busy, true, KeyboardType.Password, ImeAction.Done, fill, outline, ink, muted) { submit() }
            if (error.isNotBlank()) Text(error, fontSize = 13.sp, color = CampusDanger)
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(50))
                        .background(CampusPalette.control(dark))
                        .campusClickable(enabled = !busy, role = Role.Button, onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) { Text("取消", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = ink) }
                Box(
                    Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(50))
                        .background(CampusPalette.accent(dark))
                        .campusClickable(enabled = !busy, role = Role.Button, onClick = ::submit),
                    contentAlignment = Alignment.Center
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = CampusPalette.onAccent(dark), strokeWidth = 2.dp)
                    else Text("确认绑定", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = CampusPalette.onAccent(dark))
                }
            }
        }
    }
}

@Composable internal fun EditNicknameDialog(
    initial: String,
    panel: Color,
    outline: Color,
    ink: Color,
    muted: Color,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val dark = LocalCampusDark.current
    val fill = if (dark) CampusPalette.darkControl else Color.White
    var nickname by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf("") }

    fun submit() {
        val clean = nickname.trim()
        if (clean.isEmpty() || clean.length > 64) { error = "昵称不能为空且不超过 64 个字符"; return }
        error = ""
        onConfirm(clean)
    }

    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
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
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("修改昵称", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = ink)
            AccountInputField(nickname, { nickname = it; error = "" }, "新昵称", "请输入昵称", !busy, false, KeyboardType.Text, ImeAction.Done, fill, outline, ink, muted) { submit() }
            if (error.isNotBlank()) Text(error, fontSize = 13.sp, color = CampusDanger)
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(50))
                        .background(CampusPalette.control(dark))
                        .campusClickable(enabled = !busy, role = Role.Button, onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) { Text("取消", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = ink) }
                Box(
                    Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(50))
                        .background(CampusPalette.accent(dark))
                        .campusClickable(enabled = !busy, role = Role.Button, onClick = ::submit),
                    contentAlignment = Alignment.Center
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = CampusPalette.onAccent(dark), strokeWidth = 2.dp)
                    else Text("保存", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = CampusPalette.onAccent(dark))
                }
            }
        }
    }
}

@Composable internal fun AccountInputField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    placeholder: String,
    enabled: Boolean,
    password: Boolean,
    keyboardType: KeyboardType,
    imeAction: ImeAction,
    fill: Color,
    outline: Color,
    ink: Color,
    muted: Color,
    compact: Boolean = false,
    onAction: () -> Unit
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 6.dp)) {
        if (!compact) {
            Text(label, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = muted, modifier = Modifier.padding(start = 6.dp))
        }
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            enabled = enabled,
            placeholder = {
                Text(
                    if (compact) "$label · $placeholder" else placeholder,
                    fontSize = if (compact) 14.sp else 15.sp,
                    color = muted.copy(alpha = .7f)
                )
            },
            modifier = Modifier.fillMaxWidth().then(if (compact) Modifier.heightIn(min = 46.dp) else Modifier),
            textStyle = LocalTextStyle.current.copy(fontSize = if (compact) 14.5.sp else 15.5.sp),
            shape = RoundedCornerShape(if (compact) 14.dp else 18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = fill,
                unfocusedContainerColor = fill,
                disabledContainerColor = fill,
                focusedBorderColor = ink.copy(alpha = .55f),
                unfocusedBorderColor = outline,
                disabledBorderColor = outline,
                focusedTextColor = ink,
                unfocusedTextColor = ink,
                disabledTextColor = muted,
                cursorColor = ink
            ),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
            keyboardActions = KeyboardActions(onDone = { onAction() }, onNext = { onAction() })
        )
    }
}

@Composable internal fun AccountActionButton(
    label: String,
    enabled: Boolean,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val fill = if (destructive) CampusDanger else Color(0xFF12B7F5)
    Box(
        Modifier.fillMaxWidth()
            .settingsRowHeight()
            .clip(RoundedCornerShape(50))
            .background(if (enabled) fill else fill.copy(alpha = .45f))
            .campusClickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White
        )
    }
}

@Composable internal fun AccountInfoRow(
    label: String,
    value: String,
    ink: Color,
    muted: Color,
    mutedTitle: Boolean = false
) {
    Row(
        Modifier.fillMaxWidth()
            .settingsRowHeight()
            .padding(horizontal = SettingsCapsule.horizontal, vertical = SettingsCapsule.vertical),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f), fontSize = 16.sp, color = if (mutedTitle) muted else ink)
        Text(value, fontSize = 14.sp, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable internal fun AccountActionValueRow(
    label: String,
    value: String,
    valueColor: Color,
    ink: Color,
    muted: Color,
    enabled: Boolean = true,
    showChevron: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .settingsRowHeight()
            .campusClickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = SettingsCapsule.horizontal, vertical = SettingsCapsule.vertical),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 16.sp, color = if (enabled) ink else ink.copy(alpha = .65f))
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            Modifier.weight(1f),
            fontSize = 14.sp,
            color = valueColor,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (showChevron) {
            Spacer(Modifier.width(6.dp))
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                "操作",
                tint = muted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable internal fun AccountActionRow(
    label: String,
    ink: Color,
    muted: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .settingsRowHeight()
            .campusClickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = SettingsCapsule.horizontal, vertical = SettingsCapsule.vertical),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f), fontSize = 16.sp, color = if (enabled) ink else muted)
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            "进入",
            tint = muted,
            modifier = Modifier.size(20.dp)
        )
    }
}
