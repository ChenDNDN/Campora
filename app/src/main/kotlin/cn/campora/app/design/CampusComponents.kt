package cn.campora.app.design

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Content card matching light borderless #FFFFFF / dark #1C1C1E with 6% specular hairline. */
@Composable internal fun CampusCard(
    modifier: Modifier = Modifier,
    innerPadding: PaddingValues = PaddingValues(CampusSpacing.cardInner),
    content: @Composable ColumnScope.() -> Unit
) {
    val dark = LocalCampusDark.current
    val fill = CampusPalette.card(dark)
    val stroke = CampusPalette.cardBorder(dark)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CampusShapes.contentCard)
            .background(fill)
            .then(if (stroke.alpha > 0f) Modifier.border(CampusSpacing.dividerThickness, stroke, CampusShapes.contentCard) else Modifier)
            .padding(innerPadding),
        content = content
    )
}

/** Grouped list container using 27dp capsule geometry shared across More, My, and Settings pages. */
@Composable internal fun CampusListGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val dark = LocalCampusDark.current
    val fill = CampusPalette.card(dark)
    val stroke = CampusPalette.cardBorder(dark)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CampusShapes.settingsGroup)
            .background(fill)
            .then(if (stroke.alpha > 0f) Modifier.border(CampusSpacing.dividerThickness, stroke, CampusShapes.settingsGroup) else Modifier),
        content = content
    )
}

/** Shared inset divider for grouped rows. Defaults to 56dp indent for icon-leading rows. */
@Composable internal fun CampusDivider(
    startIndent: Dp = CampusSpacing.listTextStart,
    endIndent: Dp = CampusSpacing.rowHorizontal
) {
    HorizontalDivider(
        modifier = Modifier.padding(start = startIndent, end = endIndent),
        thickness = CampusSpacing.dividerThickness,
        color = CampusPalette.divider(LocalCampusDark.current)
    )
}

internal object CampusVectorIcons {
    val externalArrow: ImageVector by lazy {
        ImageVector.Builder(
            name = "ExternalArrow",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(7f, 17f)
            lineTo(17f, 7f)
            moveTo(9f, 7f)
            lineTo(17f, 7f)
            lineTo(17f, 15f)
        }.build()
    }

    val copy: ImageVector by lazy {
        ImageVector.Builder(
            name = "Copy",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(9f, 9f)
            lineTo(18f, 9f)
            lineTo(18f, 18f)
            lineTo(9f, 18f)
            close()
            moveTo(6f, 15f)
            lineTo(5f, 15f)
            lineTo(5f, 5f)
            lineTo(15f, 5f)
            lineTo(15f, 6f)
        }.build()
    }
}

internal enum class CampusRowTrailing { NONE, CHEVRON, EXTERNAL }

/** Unified list row used by More, My, and Settings. Non-clickable rows never show ripple or trailing chevron. */
@Composable internal fun CampusListRow(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    status: String? = null,
    statusColor: Color? = null,
    large: Boolean = !subtitle.isNullOrBlank(),
    trailing: CampusRowTrailing = CampusRowTrailing.CHEVRON,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    val dark = LocalCampusDark.current
    val ink = if (enabled) CampusPalette.ink(dark) else CampusPalette.disabled(dark)
    val muted = CampusPalette.muted(dark)
    val resolvedStatusColor = statusColor ?: muted
    val resolvedTrailing = if (onClick == null || !enabled) CampusRowTrailing.NONE else trailing
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (large) CampusSpacing.doubleRowMinHeight else CampusSpacing.singleRowMinHeight)
            .then(
                if (onClick != null) Modifier.campusClickable(enabled = enabled, role = Role.Button, onClick = onClick)
                else Modifier
            )
            .padding(horizontal = CampusSpacing.rowHorizontal, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Box(Modifier.size(CampusSpacing.listIconSize), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(CampusSpacing.listIconGap))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = CampusTypography.listTitle,
                color = ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = CampusTypography.caption,
                    color = muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!status.isNullOrBlank()) {
            Spacer(Modifier.width(CampusSpacing.elementGap))
            Text(
                text = status,
                style = CampusTypography.secondaryBody,
                color = resolvedStatusColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        when (resolvedTrailing) {
            CampusRowTrailing.CHEVRON -> {
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = muted.copy(alpha = 0.72f),
                    modifier = Modifier.size(CampusSpacing.listChevronSize)
                )
            }
            CampusRowTrailing.EXTERNAL -> {
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = CampusVectorIcons.externalArrow,
                    contentDescription = "外部链接",
                    tint = muted.copy(alpha = 0.72f),
                    modifier = Modifier.size(16.dp)
                )
            }
            CampusRowTrailing.NONE -> Unit
        }
    }
}

internal enum class CampusButtonStyle { PRIMARY, SECONDARY, GHOST_OUTLINED }

/** Unified pill button (54dp min height, 17sp Medium text, optional spinner and non-dimming interactive guard). */
@Composable internal fun CampusButton(
    text: String,
    modifier: Modifier = Modifier,
    style: CampusButtonStyle = CampusButtonStyle.PRIMARY,
    enabled: Boolean = true,
    interactive: Boolean = true,
    busy: Boolean = false,
    succeeded: Boolean = false,
    failed: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val dark = LocalCampusDark.current
    val ink = CampusPalette.ink(dark)
    val bg = when (style) {
        CampusButtonStyle.PRIMARY -> CampusPalette.accent(dark)
        CampusButtonStyle.SECONDARY -> CampusPalette.control(dark)
        CampusButtonStyle.GHOST_OUTLINED -> if (dark) CampusPalette.darkBackground else Color.White
    }
    val fg = when (style) {
        CampusButtonStyle.PRIMARY -> CampusPalette.onAccent(dark)
        CampusButtonStyle.SECONDARY -> ink
        CampusButtonStyle.GHOST_OUTLINED -> CampusPalette.muted(dark)
    }
    val borderColor = when (style) {
        CampusButtonStyle.PRIMARY -> Color.Transparent
        CampusButtonStyle.SECONDARY -> CampusPalette.cardBorder(dark)
        CampusButtonStyle.GHOST_OUTLINED -> CampusPalette.outline(dark)
    }
    val activeOutcome = busy || succeeded || failed
    val outcome = when {
        succeeded -> CampusSpinnerOutcome.SUCCESS
        failed -> CampusSpinnerOutcome.FAILURE
        else -> CampusSpinnerOutcome.LOADING
    }
    Box(
        modifier = modifier
            .campusPrimaryButtonSize()
            .clip(CampusShapes.pill)
            .background(if (enabled || activeOutcome) bg else bg.copy(alpha = 0.55f))
            .then(if (borderColor.alpha > 0f) Modifier.border(CampusSpacing.dividerThickness, borderColor, CampusShapes.pill) else Modifier)
            .campusClickable(enabled = enabled && interactive && !activeOutcome, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = activeOutcome,
            transitionSpec = {
                ((fadeIn(tween(180)) + scaleIn(initialScale = 0.94f, animationSpec = tween(180))) togetherWith fadeOut(tween(110)))
                    .using(SizeTransform(clip = false))
            },
            contentAlignment = Alignment.Center,
            label = "campusButtonState"
        ) { active ->
            if (active) {
                CampusSpinnerToCheck(outcome = outcome, contentColor = fg)
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    leadingIcon?.invoke()
                    CampusCenteredButtonText(
                        text = text,
                        color = if (enabled) fg else fg.copy(alpha = 0.55f)
                    )
                }
            }
        }
    }
}

/** Shared segmented control for Daily channels (schedule, rooms, bus, assignments, exams). */
@Composable internal fun <T> CampusSegmentedControl(
    options: List<Pair<T, String>>,
    selectedOption: T,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onSelect: (T) -> Unit
) {
    val dark = LocalCampusDark.current
    val trackColor = CampusPalette.control(dark)
    val thumbColor = CampusPalette.card(dark)
    val ink = CampusPalette.ink(dark)
    val muted = CampusPalette.muted(dark)
    val stroke = CampusPalette.cardBorder(dark)
    Row(
        modifier = modifier
            .heightIn(min = CampusSpacing.segmentedHeight)
            .clip(CampusShapes.pill)
            .background(trackColor)
            .then(if (stroke.alpha > 0f) Modifier.border(CampusSpacing.dividerThickness, stroke, CampusShapes.pill) else Modifier)
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selectedOption
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = CampusSpacing.segmentedHeight - 6.dp)
                    .clip(CampusShapes.pill)
                    .background(if (isSelected) thumbColor else Color.Transparent)
                    .campusClickable(enabled = enabled, role = Role.Tab) {
                        if (!isSelected) onSelect(value)
                    }
                    .semantics { selected = isSelected }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = CampusTypography.secondaryBody.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = when {
                        !enabled -> CampusPalette.disabled(dark)
                        isSelected -> ink
                        else -> muted
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/** Shared 44dp circular refresh button preventing duplicate requests while busy. */
@Composable internal fun CampusRefreshButton(
    busy: Boolean,
    contentDescription: String = "刷新",
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val dark = LocalCampusDark.current
    val fill = CampusPalette.control(dark)
    val ink = CampusPalette.ink(dark)
    val stroke = CampusPalette.cardBorder(dark)
    Box(
        modifier = modifier
            .size(CampusSpacing.segmentedHeight)
            .clip(CircleShape)
            .background(fill)
            .then(if (stroke.alpha > 0f) Modifier.border(CampusSpacing.dividerThickness, stroke, CircleShape) else Modifier)
            .campusClickable(enabled = enabled && !busy, role = Role.Button) { onClick() }
            .semantics { this.contentDescription = if (busy) "${contentDescription}中" else contentDescription },
        contentAlignment = Alignment.Center
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(18.dp), color = ink, strokeWidth = 2.dp)
        } else {
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = null,
                tint = if (enabled) ink else CampusPalette.disabled(dark),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** Compact neutral or semantic pill badge (12sp Medium). */
@Composable internal fun CampusStatusBadge(
    text: String,
    modifier: Modifier = Modifier,
    tint: Color = CampusPalette.muted(LocalCampusDark.current),
    containerColor: Color = tint.copy(alpha = 0.12f)
) {
    Box(
        modifier = modifier
            .clip(CampusShapes.pill)
            .background(containerColor)
            .padding(horizontal = 9.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = CampusTypography.badge,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

internal enum class CampusSpinnerOutcome { LOADING, SUCCESS, FAILURE }

/** Seamless single-canvas ring spinner that locks into a full circle and draws a checkmark or cross. */
@Composable internal fun CampusSpinnerToCheck(
    outcome: CampusSpinnerOutcome,
    contentColor: Color,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 24.dp,
    durationMs: Int = 360
) {
    val tapFeedback = rememberCampusTapFeedback()
    val morph = remember { Animatable(if (outcome == CampusSpinnerOutcome.LOADING) 0f else 1f) }
    val shakeDp = remember { Animatable(0f) }
    val angle = if (outcome == CampusSpinnerOutcome.LOADING) {
        val transition = rememberInfiniteTransition(label = "spinnerRing")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(860, easing = LinearEasing)),
            label = "spinnerRingAngle"
        )
        value
    } else 0f

    LaunchedEffect(outcome) {
        when (outcome) {
            CampusSpinnerOutcome.LOADING -> {
                shakeDp.snapTo(0f)
                morph.snapTo(0f)
            }
            CampusSpinnerOutcome.SUCCESS -> {
                shakeDp.snapTo(0f)
                tapFeedback()
                morph.animateTo(1f, tween(durationMs, easing = FastOutSlowInEasing))
            }
            CampusSpinnerOutcome.FAILURE -> {
                tapFeedback()
                morph.animateTo(1f, tween(durationMs, easing = FastOutSlowInEasing))
                shakeDp.animateTo(
                    targetValue = 0f,
                    animationSpec = keyframes {
                        durationMillis = 260
                        0f at 0
                        -4.5f at 52
                        4.5f at 104
                        -3f at 156
                        2f at 208
                        0f at 260
                    }
                )
            }
        }
    }

    Canvas(
        modifier
            .requiredSize(sizeDp)
            .graphicsLayer { translationX = shakeDp.value.dp.toPx() }
            .semantics {
                contentDescription = when (outcome) {
                    CampusSpinnerOutcome.LOADING -> "处理中"
                    CampusSpinnerOutcome.SUCCESS -> "操作成功"
                    CampusSpinnerOutcome.FAILURE -> "操作失败"
                }
            }
    ) {
        val w = 2.2.dp.toPx()
        val inset = w / 2f
        val arcSize = Size(size.width - w, size.height - w)
        val p = morph.value
        if (outcome == CampusSpinnerOutcome.LOADING && p < 0.001f) {
            drawCircle(
                color = contentColor.copy(alpha = 0.18f),
                radius = size.minDimension / 2f - inset,
                style = Stroke(w)
            )
            rotate(angle) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0f to contentColor.copy(alpha = 0f),
                        0.25f to contentColor.copy(alpha = 0.35f),
                        0.85f to contentColor,
                        1f to contentColor
                    ),
                    startAngle = 0f,
                    sweepAngle = 275f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(w, cap = StrokeCap.Round)
                )
            }
        } else {
            val circleP = (p / 0.55f).coerceIn(0f, 1f)
            val glyphP = ((p - 0.45f) / 0.55f).coerceIn(0f, 1f)
            drawCircle(
                color = contentColor.copy(alpha = 0.18f * (1f - circleP)),
                radius = size.minDimension / 2f - inset,
                style = Stroke(w)
            )
            drawArc(
                color = contentColor,
                startAngle = -90f,
                sweepAngle = 360f * circleP,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(w, cap = StrokeCap.Round)
            )
            if (glyphP > 0f) {
                if (outcome == CampusSpinnerOutcome.FAILURE) {
                    val c1 = Offset(size.width * 0.34f, size.height * 0.34f)
                    val c2 = Offset(size.width * 0.66f, size.height * 0.66f)
                    val c3 = Offset(size.width * 0.66f, size.height * 0.34f)
                    val c4 = Offset(size.width * 0.34f, size.height * 0.66f)
                    val leg1 = (glyphP / 0.5f).coerceIn(0f, 1f)
                    val leg2 = ((glyphP - 0.5f) / 0.5f).coerceIn(0f, 1f)
                    drawLine(
                        contentColor, c1,
                        Offset(c1.x + (c2.x - c1.x) * leg1, c1.y + (c2.y - c1.y) * leg1),
                        w, StrokeCap.Round
                    )
                    if (leg2 > 0f) {
                        drawLine(
                            contentColor, c3,
                            Offset(c3.x + (c4.x - c3.x) * leg2, c3.y + (c4.y - c3.y) * leg2),
                            w, StrokeCap.Round
                        )
                    }
                } else {
                    val p1 = Offset(size.width * 0.28f, size.height * 0.52f)
                    val p2 = Offset(size.width * 0.44f, size.height * 0.67f)
                    val p3 = Offset(size.width * 0.73f, size.height * 0.36f)
                    val leg1 = (glyphP / 0.45f).coerceIn(0f, 1f)
                    val leg2 = ((glyphP - 0.45f) / 0.55f).coerceIn(0f, 1f)
                    drawLine(
                        contentColor, p1,
                        Offset(p1.x + (p2.x - p1.x) * leg1, p1.y + (p2.y - p1.y) * leg1),
                        w, StrokeCap.Round
                    )
                    if (leg2 > 0f) {
                        drawLine(
                            contentColor, p2,
                            Offset(p2.x + (p3.x - p2.x) * leg2, p2.y + (p3.y - p2.y) * leg2),
                            w, StrokeCap.Round
                        )
                    }
                }
            }
        }
    }
}

/** Shared empty state with concise title, optional hint, and optional action button. */
@Composable internal fun CampusEmptyState(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val dark = LocalCampusDark.current
    val ink = CampusPalette.ink(dark)
    val muted = CampusPalette.muted(dark)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = muted, modifier = Modifier.size(32.dp))
            Spacer(Modifier.height(2.dp))
        }
        Text(title, style = CampusTypography.listTitleMedium, color = ink, textAlign = TextAlign.Center)
        if (!subtitle.isNullOrBlank()) {
            Text(subtitle, style = CampusTypography.caption, color = muted, textAlign = TextAlign.Center)
        }
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(Modifier.height(6.dp))
            CampusButton(text = actionLabel, onClick = onAction)
        }
    }
}
