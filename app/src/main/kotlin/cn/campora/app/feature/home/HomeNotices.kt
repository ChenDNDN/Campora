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
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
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

/** Displays cloud notices cleanly: pinned/warn/error always stay visible; extra normal notices collapse inline. */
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
        enter = fadeIn(tween(200, easing = FastOutSlowInEasing)) + expandVertically(
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
            expandFrom = Alignment.Top
        ),
        exit = fadeOut(tween(160, easing = FastOutSlowInEasing)) + shrinkVertically(
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
            shrinkTowards = Alignment.Top
        )
    ) {
        Column(Modifier.fillMaxWidth().padding(bottom = CampusSpacing.cardGap)) {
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
                        bottomGap = if (idx < allVisible.lastIndex) CampusSpacing.cardGap else 0.dp,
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
    val ink = CampusPalette.ink(dark)
    val muted = CampusPalette.muted(dark)
    val visibleState = remember(notice.id) { MutableTransitionState(true) }
    var expanded by remember(notice.id) { mutableStateOf(false) }
    var hasOverflow by remember(notice.id) { mutableStateOf(false) }

    LaunchedEffect(visibleState.currentState, visibleState.isIdle, notice.pinned) {
        if (!notice.pinned && !visibleState.currentState && visibleState.isIdle) {
            onDismiss()
        }
    }

    val level = notice.level.lowercase()
    val accent = when (level) {
        "warn" -> CampusPalette.warning(dark)
        "error" -> CampusPalette.danger(dark)
        else -> muted
    }
    val label = when {
        notice.pinned && level == "error" -> "紧急置顶"
        notice.pinned && level == "warn" -> "置顶提醒"
        notice.pinned -> "置顶公告"
        level == "error" -> "重要"
        level == "warn" -> "提醒"
        else -> "公告"
    }
    val dateLabel = remember(notice.publishedAtSec) { formatNoticeDate(notice.publishedAtSec) }

    AnimatedVisibility(
        visibleState = visibleState,
        enter = fadeIn(tween(200, easing = FastOutSlowInEasing)) + expandVertically(
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
            expandFrom = Alignment.Top
        ),
        exit = fadeOut(tween(150, easing = FastOutSlowInEasing)) + shrinkVertically(
            animationSpec = tween(220, easing = FastOutSlowInEasing),
            shrinkTowards = Alignment.Top
        )
    ) {
        Box(Modifier.fillMaxWidth().padding(bottom = bottomGap)) {
            HomeSurface(
                onClick = if (hasOverflow || expanded) ({ expanded = !expanded }) else null
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(CampusSpacing.cardInner),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (notice.pinned) {
                            NoticePinGlyph(accent)
                        }
                        if (notice.title.isNotBlank()) {
                            Text(
                                notice.title,
                                Modifier.weight(1f),
                                style = CampusTypography.listTitleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (level == "error" || level == "warn") accent else ink,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                label,
                                Modifier.weight(1f),
                                style = CampusTypography.secondaryBody.copy(fontWeight = FontWeight.SemiBold),
                                color = accent
                            )
                        }
                        if (inlineActionLabel != null && onInlineAction != null) {
                            Text(
                                text = inlineActionLabel,
                                style = CampusTypography.badge,
                                color = CampusPalette.link(dark),
                                modifier = Modifier
                                    .clip(CampusShapes.pill)
                                    .campusClickable(role = Role.Button, onClick = onInlineAction)
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        } else if (notice.pinned && dateLabel.isNotBlank()) {
                            Text(
                                dateLabel,
                                style = CampusTypography.badge,
                                color = muted
                            )
                        }
                        if (!notice.pinned) {
                            Box(
                                Modifier.size(28.dp)
                                    .clip(CircleShape)
                                    .background(CampusPalette.control(dark))
                                    .campusClickable(role = Role.Button) { visibleState.targetState = false },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Close, "关闭公告", tint = muted, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                    if (notice.content.isNotBlank()) {
                        Text(
                            notice.content,
                            style = CampusTypography.secondaryBody,
                            color = if (dark) scheme.onSurface.copy(alpha = 0.78f) else muted,
                            maxLines = if (expanded) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis,
                            onTextLayout = { res ->
                                if (!expanded) hasOverflow = res.hasVisualOverflow
                            }
                        )
                        if (hasOverflow) {
                            Text(
                                if (expanded) "收起" else "展开全文",
                                style = CampusTypography.badge,
                                color = if (level == "error" || level == "warn") accent else CampusPalette.link(dark)
                            )
                        }
                    }
                }
            }
        }
    }
}
