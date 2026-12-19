package cn.campora.app.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.path
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
    Box(
        modifier = modifier
            .campusPrimaryButtonSize()
            .clip(CampusShapes.pill)
            .background(if (enabled || busy) bg else bg.copy(alpha = 0.55f))
            .then(if (borderColor.alpha > 0f) Modifier.border(CampusSpacing.dividerThickness, borderColor, CampusShapes.pill) else Modifier)
            .campusClickable(enabled = enabled && interactive && !busy, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(20.dp), color = fg, strokeWidth = 2.dp)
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
