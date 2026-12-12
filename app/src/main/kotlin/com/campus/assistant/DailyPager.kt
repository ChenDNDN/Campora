package com.campus.assistant

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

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
@Composable internal fun DailyPager(content:@Composable (String)->Unit) {
    val pager=rememberPagerState(initialPage=0,pageCount={dailyDestinations.size})
    val scope=rememberCoroutineScope()
    val parentRoute=LocalScrollRoute.current
    val top=LocalPageTop.current
    Column(Modifier.fillMaxSize().padding(top=top).clipToBounds()) {
        DailyTabStrip(pager.currentPage,pager.settledPage) { index ->
            scope.launch { pager.animateScrollToPage(index) }
        }
        HorizontalPager(state=pager,modifier=Modifier.weight(1f).fillMaxWidth(),
            key={dailyDestinations[it].route}) { index ->
            val route=dailyDestinations[index].route
            CompositionLocalProvider(
                LocalPageTop provides 8.dp,
                LocalDailyPage provides true,
                LocalScrollRoute provides "$parentRoute/daily/$route"
            ) { content(route) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable private fun DailyTabStrip(selected:Int,settled:Int,onSelect:(Int)->Unit) {
    val scroll=rememberScrollState()
    val dark=LocalCampusDark.current
    val glass=LocalCampusDesign.current==CampusDesignTheme.LIQUID_GLASS
    val bg=MaterialTheme.colorScheme.background
    val ink=MaterialTheme.colorScheme.onSurface
    val density=LocalDensity.current
    val fontSize=16.sp
    val underlineGap=with(density){(fontSize.toPx()*.5f).toDp()}
    val left=scroll.canScrollBackward
    val right=scroll.canScrollForward
    BoxWithConstraints(Modifier.fillMaxWidth().background(bg).clipToBounds()) {
        val minimum=maxWidth/dailyDestinations.size
        Box(Modifier.fillMaxWidth().dailyEdgeBlur(left,right)) {
            Row(Modifier.fillMaxWidth().horizontalScroll(scroll).selectableGroup(),
                verticalAlignment=Alignment.CenterVertically) {
                dailyDestinations.forEachIndexed { index,item ->
                    val active=index==selected
                    val color=CampusPalette.tabInk(dark,active,glass,ink)
                    val requester=remember { BringIntoViewRequester() }
                    val source=rememberCampusPressSource()
                    var textWidth by remember { mutableIntStateOf(0) }
                    LaunchedEffect(settled) {
                        if(settled==index) requester.bringIntoView()
                    }
                    Column(Modifier.widthIn(min=minimum).bringIntoViewRequester(requester)
                        .selectable(selected=active,role=Role.Tab,interactionSource=source,indication=null,onClick={onSelect(index)})
                        .heightIn(min=56.dp).padding(horizontal=13.dp,vertical=10.dp),
                        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                        Text(item.label,fontSize=fontSize,lineHeight=22.sp,color=color,
                            fontWeight=if(active) FontWeight.SemiBold else FontWeight.Normal,maxLines=1,
                            onTextLayout={textWidth=it.size.width})
                        Spacer(Modifier.height(underlineGap))
                        Box(Modifier.width(with(density){(textWidth*.85f).toDp()}).height(3.dp)
                            .clip(RoundedCornerShape(50)).background(if(active) color else Color.Transparent))
                    }
                }
            }
        }
        // Fades also cover the few pixels at the clipped boundary; API 33+ adds real optical blur.
        if(left || right) Box(Modifier.matchParentSize()) {
            if(left) Box(Modifier.align(Alignment.CenterStart).width(14.dp).fillMaxHeight()
                .background(Brush.horizontalGradient(listOf(bg,Color.Transparent))))
            if(right) Box(Modifier.align(Alignment.CenterEnd).width(14.dp).fillMaxHeight()
                .background(Brush.horizontalGradient(listOf(Color.Transparent,bg))))
        }
    }
}
