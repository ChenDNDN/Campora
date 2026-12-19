package cn.campora.app.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.campora.app.data.CamporaCloudNotice
import cn.campora.app.design.*
import java.time.Instant

private fun formatNoticeDate(publishedAtSec: Long): String {
    if (publishedAtSec <= 0L) return ""
    return runCatching {
        val dt = Instant.ofEpochSecond(publishedAtSec).atZone(CampusClock.zone).toLocalDate()
        "${dt.monthValue}月${dt.dayOfMonth}日"
    }.getOrDefault("")
}

@Composable private fun NoticePinGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(12.dp)) {
        val s = size.minDimension
        val head = Path().apply {
            moveTo(s * 0.42f, s * 0.14f)
            lineTo(s * 0.86f, s * 0.58f)
            lineTo(s * 0.69f, s * 0.66f)
            lineTo(s * 0.52f, s * 0.83f)
            lineTo(s * 0.17f, s * 0.48f)
            lineTo(s * 0.34f, s * 0.31f)
            close()
        }
        drawPath(
            path = head,
            color = tint,
            style = Stroke(width = s * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawLine(
            color = tint,
            start = Offset(s * 0.34f, s * 0.66f),
            end = Offset(s * 0.13f, s * 0.87f),
            strokeWidth = s * 0.14f,
            cap = StrokeCap.Round
        )
    }
}

private fun isPriorityNotice(notice: CamporaCloudNotice): Boolean {
    val level = notice.level.lowercase()
    return notice.pinned || level == "warn" || level == "error"
}

/** Restores 1.3.26 pinned/normal notice visuals while preserving 1.3.27 inline normal notice collapse. */
@Composable internal fun HomeCloudNoticesSection(
    cloudNotices: List<CamporaCloudNotice>,
    onDismissNotice: (String) -> Unit
) {
    var normalExpanded by rememberSaveable { mutableStateOf(false) }
    val priorityNotices = remember(cloudNotices) { cloudNotices.filter(::isPriorityNotice) }
    val normalNotices = remember(cloudNotices) { cloudNotices.filterNot(::isPriorityNotice) }
    val visibleNormals = if (normalExpanded) normalNotices else normalNotices.take(1)
    val collapsedExtra = (normalNotices.size - 1).coerceAtLeast(0)

    LaunchedEffect(normalNotices.size) {
        if (normalNotices.size <= 1) normalExpanded = false
    }

    AnimatedVisibility(
        visible = cloudNotices.isNotEmpty(),
        enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) + expandVertically(
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
            expandFrom = Alignment.Top
        ),
        exit = fadeOut(tween(180, easing = FastOutSlowInEasing)) + shrinkVertically(
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
            shrinkTowards = Alignment.Top
        )
    ) {
        Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
            val allVisible = priorityNotices + visibleNormals
            allVisible.forEachIndexed { idx, notice ->
                val isFirstNormal = normalNotices.isNotEmpty() && notice.id == normalNotices.first().id
                val inlineCollapseLabel = when {
                    isFirstNormal && collapsedExtra > 0 && !normalExpanded -> "还有 $collapsedExtra 条公告"
                    isFirstNormal && collapsedExtra > 0 && normalExpanded -> "收起"
                    else -> null
                }
                key(notice.id) {
                    HomeNoticeBanner(
                        notice = notice,
                        bottomGap = if (idx < allVisible.lastIndex) 12.dp else 0.dp,
                        inlineActionLabel = inlineCollapseLabel,
                        onInlineAction = if (inlineCollapseLabel != null) {
                            { normalExpanded = !normalExpanded }
                        } else null,
                        onDismiss = { onDismissNotice(notice.id) }
                    )
                }
            }
        }
    }
}

@Composable private fun HomeNoticeBanner(
    notice: CamporaCloudNotice,
    bottomGap: Dp,
    inlineActionLabel: String? = null,
    onInlineAction: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val dark = LocalCampusDark.current
    val scheme = MaterialTheme.colorScheme
    val muted = scheme.onSurfaceVariant
    val visibleState = remember(notice.id) { MutableTransitionState(true) }
    var expanded by remember(notice.id) { mutableStateOf(false) }
    var hasOverflow by remember(notice.id) { mutableStateOf(false) }

    LaunchedEffect(visibleState.currentState, visibleState.isIdle, notice.pinned) {
        if (!notice.pinned && !visibleState.currentState && visibleState.isIdle) {
            onDismiss()
        }
    }

    val (accent, pinnedLabel, normalLabel) = when (notice.level.lowercase()) {
        "warn" -> Triple(
            if (dark) Color(0xFFF6C667) else Color(0xFFB7790A),
            "置顶提醒",
            "提醒"
        )
        "error" -> Triple(
            if (dark) Color(0xFFFF8379) else Color(0xFFC93428),
            "紧急置顶",
            "重要"
        )
        else -> Triple(
            if (dark) Color(0xFF34D399) else Color(0xFF0E6B58),
            "置顶公告",
            "公告"
        )
    }

    AnimatedVisibility(
        visibleState = visibleState,
        enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) + expandVertically(
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
            expandFrom = Alignment.Top
        ),
        exit = fadeOut(tween(160, easing = FastOutSlowInEasing)) +
            scaleOut(targetScale = 0.97f, animationSpec = tween(220, easing = FastOutSlowInEasing)) +
            shrinkVertically(
                animationSpec = tween(250, easing = FastOutSlowInEasing),
                shrinkTowards = Alignment.Top
            )
    ) {
        Box(Modifier.fillMaxWidth().padding(bottom = bottomGap)) {
            if (notice.pinned) {
                val shape = RoundedCornerShape(24.dp)
                val baseColor = CampusPalette.card(dark)
                val wash = Brush.verticalGradient(
                    colors = listOf(
                        accent.copy(alpha = if (dark) 0.13f else 0.075f),
                        accent.copy(alpha = if (dark) 0.025f else 0.012f)
                    )
                )
                val borderColor = accent.copy(alpha = if (dark) 0.28f else 0.18f)
                val dateLabel = remember(notice.publishedAtSec) { formatNoticeDate(notice.publishedAtSec) }

                Box(
                    Modifier
                        .fillMaxWidth()
                        .then(
                            if (!dark) Modifier.campusShadow(CampusElevation.Content, 24.dp, strength = .46f)
                            else Modifier
                        )
                        .clip(shape)
                        .background(baseColor)
                        .background(wash)
                        .border(0.75.dp, borderColor, shape)
                        .then(
                            if (hasOverflow || expanded) Modifier.campusClickable(role = Role.Button) { expanded = !expanded }
                            else Modifier
                        )
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(accent.copy(alpha = if (dark) 0.18f else 0.10f))
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                NoticePinGlyph(accent)
                                Text(
                                    pinnedLabel,
                                    fontSize = 11.5.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.2.sp,
                                    color = accent
                                )
                            }
                            if (dateLabel.isNotBlank()) {
                                Text(
                                    dateLabel,
                                    fontSize = 11.5.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = muted.copy(alpha = 0.85f)
                                )
                            }
                        }
                        if (notice.title.isNotBlank()) {
                            Text(
                                notice.title,
                                fontSize = 16.5.sp,
                                lineHeight = 22.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.2).sp,
                                color = scheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (notice.content.isNotBlank()) {
                            Text(
                                notice.content,
                                fontSize = 14.sp,
                                lineHeight = 21.sp,
                                color = if (dark) scheme.onSurface.copy(alpha = 0.78f) else muted,
                                maxLines = if (expanded) Int.MAX_VALUE else 4,
                                overflow = TextOverflow.Ellipsis,
                                onTextLayout = { res ->
                                    if (!expanded) hasOverflow = res.hasVisualOverflow
                                }
                            )
                            if (hasOverflow) {
                                Text(
                                    if (expanded) "收起" else "展开全文",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = accent
                                )
                            }
                        }
                    }
                }
            } else {
                val shape = RoundedCornerShape(22.dp)
                val border = CampusPalette.cardBorder(dark)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (!dark) Modifier.campusShadow(CampusElevation.Content, 22.dp, strength = .40f)
                            else Modifier
                        )
                        .then(
                            if (hasOverflow || expanded) Modifier.campusClickable(role = Role.Button) { expanded = !expanded }
                            else Modifier
                        ),
                    shape = shape,
                    color = CampusPalette.card(dark),
                    border = if (border.alpha > 0f) BorderStroke(0.5.dp, border) else null,
                    tonalElevation = 0.dp
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 13.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(accent))
                            if (notice.title.isNotBlank()) {
                                Text(
                                    notice.title,
                                    Modifier.weight(1f),
                                    fontSize = 15.sp,
                                    lineHeight = 20.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = scheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Text(
                                    normalLabel,
                                    Modifier.weight(1f),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accent
                                )
                            }
                            if (inlineActionLabel != null && onInlineAction != null) {
                                Text(
                                    text = inlineActionLabel,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = accent,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .campusClickable(role = Role.Button, onClick = onInlineAction)
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                            }
                            Box(
                                Modifier.size(26.dp).clip(CircleShape)
                                    .background(CampusPalette.control(dark))
                                    .campusClickable(role = Role.Button) { visibleState.targetState = false },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Close, "关闭公告", tint = muted, modifier = Modifier.size(13.dp))
                            }
                        }
                        if (notice.content.isNotBlank()) {
                            Text(
                                notice.content,
                                Modifier.padding(end = 6.dp),
                                fontSize = 13.5.sp,
                                lineHeight = 19.5.sp,
                                color = muted,
                                maxLines = if (expanded) Int.MAX_VALUE else 3,
                                overflow = TextOverflow.Ellipsis,
                                onTextLayout = { res ->
                                    if (!expanded) hasOverflow = res.hasVisualOverflow
                                }
                            )
                            if (hasOverflow) {
                                Text(
                                    if (expanded) "收起" else "展开全文",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = accent
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
