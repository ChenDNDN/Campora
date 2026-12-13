package com.campus.assistant

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.CircleShape
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal data class DailyDestination(val route:String,val label:String)
internal val dailyDestinations=listOf(
    DailyDestination("schedule","课程表"),DailyDestination("rooms","空教室"),
    DailyDestination("bus","班车"),DailyDestination("assignments","作业"),
    DailyDestination("exams","考试")
)
internal val LocalDailyPage=staticCompositionLocalOf { false }

/** Horizontal gestures are scoped to this pager. No main tab or drawer gesture is installed here.
 * Nested horizontal scrolls (e.g. a wide timetable) retain their own scroll handling. */
@OptIn(ExperimentalFoundationApi::class)
@Composable internal fun DailyPager(pager:PagerState,content:@Composable (String)->Unit) {
    val parentRoute=LocalScrollRoute.current
    // Page list content padding reserves the initial header space, not the pager's viewport.
    // As the list scrolls, content can pass behind the sampled top gradient/blur.
    HorizontalPager(state=pager,modifier=Modifier.fillMaxSize(),
        key={dailyDestinations[it].route}) { index ->
        val route=dailyDestinations[index].route
        CompositionLocalProvider(
            LocalDailyPage provides true,
            LocalScrollRoute provides "$parentRoute/daily/$route"
        ) { content(route) }
    }
}

/** Reserve enough space for the scaled text and underline without shifting the standard header. */
@Composable internal fun dailyFloatingHeaderHeight():androidx.compose.ui.unit.Dp {
    val density=LocalDensity.current
    return maxOf(78.dp,CampusHeaderButtonSize/2+with(density){22.sp.toDp()/2+4.sp.toDp()}+27.dp)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable internal fun DailyTabStrip(selected:Int,settled:Int,onSelect:(Int)->Unit) {
    val scroll=rememberScrollState()
    val dark=LocalCampusDark.current
    val glass=LocalCampusDesign.current==CampusDesignTheme.LIQUID_GLASS
    val ink=MaterialTheme.colorScheme.onSurface
    val density=LocalDensity.current
    val fontSize=16.sp
    val underlineGap=with(density){(fontSize.toPx()*DailyHeaderMetrics.underlineGapFraction).toDp()}
    val scope=rememberCoroutineScope()
    var firstWidth by remember { mutableIntStateOf(0) }
    val back by remember(scroll,density) { derivedStateOf {
        firstWidth>0 && scroll.value>=firstWidth-with(density){8.dp.roundToPx()}
    } }
    val left=scroll.canScrollBackward
    val right=scroll.canScrollForward
    BoxWithConstraints(Modifier.fillMaxWidth().clipToBounds()) {
        val minimum=maxWidth/dailyDestinations.size
        // Fade the glyphs themselves, leaving the header's vertical backdrop intact.
        val leftFade by androidx.compose.animation.core.animateFloatAsState(if(left) 1f else 0f,label="daily left")
        val rightFade by androidx.compose.animation.core.animateFloatAsState(if(right) 1f else 0f,label="daily right")
        Box(Modifier.fillMaxWidth().graphicsLayer { compositingStrategy=CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val edge=minOf(28.dp.toPx()/size.width.coerceAtLeast(1f),.25f)
                val opaque=Color.Black
                drawRect(Brush.horizontalGradient(
                    0f to opaque.copy(alpha=(1f-leftFade).coerceIn(0f,1f)),
                    edge*.42f to opaque.copy(alpha=(1f-.36f*leftFade).coerceIn(0f,1f)),
                    edge to opaque,1f-edge to opaque,
                    1f-edge*.42f to opaque.copy(alpha=(1f-.36f*rightFade).coerceIn(0f,1f)),
                    1f to opaque.copy(alpha=(1f-rightFade).coerceIn(0f,1f))
                ),blendMode=BlendMode.DstIn)
            }.dailyEdgeBlur(left,right)) {
            Row(Modifier.fillMaxWidth().horizontalScroll(scroll).selectableGroup(),
                verticalAlignment=Alignment.Top) {
                dailyDestinations.forEachIndexed { index,item ->
                    val active=index==selected
                    val color=CampusPalette.tabInk(dark,active,glass,ink)
                    val requester=remember { BringIntoViewRequester() }
                    val source=rememberCampusPressSource()
                    LaunchedEffect(settled) {
                        if(settled==index) requester.bringIntoView()
                    }
                    // Place the measured label itself at the button center. The underline
                    // does not participate in the vertical centering calculation.
                    Layout(modifier=Modifier.onSizeChanged { if(index==0) firstWidth=it.width }.widthIn(min=minimum).bringIntoViewRequester(requester)
                        .selectable(selected=active,role=Role.Tab,interactionSource=source,indication=null,onClick={onSelect(index)})
                        .padding(horizontal=8.dp),
                        content={
                            Text(item.label,fontSize=fontSize,lineHeight=22.sp,color=color,
                                fontWeight=if(active) FontWeight.SemiBold else FontWeight.Normal,maxLines=1)
                            Box(Modifier.clip(RoundedCornerShape(50)).background(if(active) color else Color.Transparent))
                        }) { measurables,constraints ->
                        val label=measurables[0].measure(constraints.copy(minWidth=0,minHeight=0))
                        val labelY=DailyHeaderMetrics.labelTop(CampusHeaderButtonSize.roundToPx(),label.height)
                        val underlineY=labelY+label.height+underlineGap.roundToPx()
                        val lineHeight=3.dp.roundToPx().coerceAtLeast(1)
                        val lineWidth=(label.width*.85f).toInt().coerceAtLeast(1)
                        val line=measurables[1].measure(Constraints.fixed(lineWidth,lineHeight))
                        val width=label.width.coerceIn(constraints.minWidth,constraints.maxWidth)
                        val height=maxOf(CampusHeaderButtonSize.roundToPx(),underlineY+lineHeight+4.dp.roundToPx())
                            .coerceIn(constraints.minHeight,constraints.maxHeight)
                        layout(width,height) {
                            label.placeRelative((width-label.width)/2,labelY)
                            line.placeRelative((width-line.width)/2,underlineY)
                        }
                    }
                }
            }
        }
        if(back) Box(Modifier.align(Alignment.CenterStart).size(36.dp)
            .clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
            .campusClickable(role=Role.Button) { scope.launch { scroll.animateScrollTo(0) } },
            contentAlignment=Alignment.Center) {
            Icon(Icons.Default.KeyboardArrowLeft,"标签滚动到最左侧",modifier=Modifier.size(24.dp))
        }
    }
}
