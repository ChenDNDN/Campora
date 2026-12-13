package com.campus.assistant

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable internal fun BusWeekTable(trips:List<NoticeTrip>,today:Int?) {
    if(trips.isEmpty()) {
        Text("暂无班次数据，请核对原通知")
        return
    }
    val scheme=MaterialTheme.colorScheme
    val shape=RoundedCornerShape(12.dp)
    val fontScale=LocalDensity.current.fontScale.coerceAtLeast(1f)
    BoxWithConstraints(Modifier.fillMaxWidth().clip(shape).border(1.dp,scheme.outlineVariant,shape)) {
        val timeWidth=52.dp*fontScale
        val dayWidth=maxOf((maxWidth-timeWidth)/7,34.dp*fontScale)
        val rowHeight=36.dp*fontScale
        val labels=listOf("一","二","三","四","五","六","日")
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.width(timeWidth)) {
                TableCell("发车",true,false,Modifier.fillMaxWidth().height(rowHeight))
                trips.forEach { row ->
                    TableCell(row.time,false,false,Modifier.fillMaxWidth().height(rowHeight))
                }
            }
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                labels.forEachIndexed { index,label ->
                    val active=index+1==today
                    Column(Modifier.width(dayWidth)) {
                        TableCell("周$label",true,active,Modifier.fillMaxWidth().height(rowHeight))
                        trips.forEach { row ->
                            val count=row.counts[index]
                            TableCell(if(count==0) "—" else "${count}辆",false,active,Modifier.fillMaxWidth().height(rowHeight))
                        }
                    }
                }
            }
        }
    }
    Text("车型为大巴，— 表示该时段无班车",fontSize=12.sp,
        color=scheme.onSurfaceVariant,modifier=Modifier.padding(top=6.dp))
}

@Composable private fun TableCell(label:String,header:Boolean,active:Boolean,modifier:Modifier) {
    val scheme=MaterialTheme.colorScheme
    val fill=when {
        active && header -> scheme.primaryContainer
        active -> scheme.primary.copy(alpha=.07f)
        header -> scheme.surfaceVariant
        else -> Color.Transparent
    }
    Box(modifier.background(fill).border(.5.dp,scheme.outlineVariant.copy(alpha=.65f)),
        contentAlignment=Alignment.Center) {
        Text(label,fontSize=12.sp,maxLines=1,
            fontWeight=if(header || active) FontWeight.SemiBold else FontWeight.Normal,
            color=when {
                label=="—" -> scheme.onSurfaceVariant.copy(alpha=.5f)
                active && header -> scheme.onPrimaryContainer
                else -> scheme.onSurface
            })
    }
}
