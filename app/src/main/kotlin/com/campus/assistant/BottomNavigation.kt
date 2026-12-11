package com.campus.assistant

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal enum class MainNavigationStyle(val id:String,val label:String) {
    CLASSIC("classic","经典"), GLASS("glass","液态玻璃");
    companion object {
        fun fromId(id:String?)=entries.firstOrNull { it.id==id } ?: CLASSIC
    }
}

private data class BottomDestination(val route:String,val label:String)
private val destinations = listOf(
    BottomDestination("home","首页"),
    BottomDestination("schedule","课程表"),
    BottomDestination("services","更多")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun CampusBottomNav(route:String,style:MainNavigationStyle=MainNavigationStyle.CLASSIC,onSelect:(String)->Unit) {
    if(style==MainNavigationStyle.GLASS) {
        LiquidGlassBottomNav(route,onSelect)
        return
    }
    val selected=route
    val bg=MaterialTheme.colorScheme.background
    val selectedColor=CampusPalette.selected(bg)
    val dark=bg==CampusPalette.darkBackground
    Column(Modifier.fillMaxWidth()) {
        // Only the transition above the bar is translucent. The bar and system
        // navigation area keep the original solid background.
        Box(Modifier.fillMaxWidth().height(36.dp)
            .background(Brush.verticalGradient(0f to bg.copy(alpha=0f),0.18f to bg.copy(alpha=0.07f),0.36f to bg.copy(alpha=0.24f),0.55f to bg.copy(alpha=0.56f),0.75f to bg.copy(alpha=0.86f),1f to bg)))
        Row(
        Modifier.fillMaxWidth()
            .background(bg)
            .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
            .height(62.dp)
            .padding(horizontal=18.dp)
            .selectableGroup(),
        verticalAlignment=Alignment.CenterVertically
    ) {
        destinations.forEach { item ->
            val active = selected==item.route
            val interaction=rememberCampusPressSource()
            // Interpolate alpha only, never the RGB of transparent black.
            // The departing tab clears immediately so two pills cannot appear selected.
            val opacity by animateFloatAsState(
                targetValue=if(active) 1f else 0f,
                animationSpec=tween(if(active) 150 else 0,easing=FastOutSlowInEasing),label="navigation pill opacity"
            )
            val pill=selectedColor.copy(alpha=if(active) opacity.coerceIn(0f,1f) else 0f)
            Box(Modifier.weight(1f),contentAlignment=Alignment.Center) {
                Box(
                    Modifier.width(74.dp).height(48.dp)
                        .clip(RoundedCornerShape(50))
                        .background(pill)
                        .selectable(selected=active,role=Role.Tab,interactionSource=interaction,indication=null,onClick={onSelect(item.route)})
                        .semantics { contentDescription=item.label },
                    contentAlignment=Alignment.Center
                ) {
                    BottomGlyph(item.route,active,
                        if(dark && !active) CampusPalette.darkInactiveGlyph else MaterialTheme.colorScheme.onSurface,
                        cutout=selectedColor)
                }
            }
        }
        }
    }
}

/** Floating glass surface over the page's existing regional backdrop blur.
 * The selected lens follows the current tab without recreating page hosts. */
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun LiquidGlassBottomNav(route:String,onSelect:(String)->Unit) {
    val bg=MaterialTheme.colorScheme.background
    val dark=bg==CampusPalette.darkBackground
    val ink=MaterialTheme.colorScheme.onSurface
    val shape=RoundedCornerShape(32.dp)
    val surface=if(dark) Color(0xFF292929) else Color(0xFFF9F9F9)
    val lens=if(dark) Color(0xFF555555) else Color(0xFFDCDDE0)
    val rim=Brush.verticalGradient(listOf(Color.White.copy(alpha=if(dark) .32f else .96f),
        if(dark) Color(0xFF707070).copy(alpha=.26f) else Color(0xFFA7A7AA).copy(alpha=.24f),
        Color.White.copy(alpha=if(dark) .12f else .8f)))
    Box(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
        .padding(start=20.dp,end=20.dp,bottom=10.dp,top=4.dp),contentAlignment=Alignment.Center) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(62.dp)
            .campusShadow(CampusElevation.Floating,32.dp).clip(shape)
            .background(Brush.verticalGradient(listOf(surface.copy(alpha=if(dark) .78f else .72f),
                surface.copy(alpha=if(dark) .60f else .52f))))
            .border(1.dp,rim,shape).padding(5.dp).selectableGroup()) {
            val slot=maxWidth/destinations.size
            val index=destinations.indexOfFirst { it.route==route }.coerceAtLeast(0)
            val position by animateDpAsState(slot*index,
                animationSpec=tween(280,easing=FastOutSlowInEasing),label="glass navigation lens")
            Box(Modifier.offset(x=position).width(slot).fillMaxHeight().padding(horizontal=3.dp)
                .clip(RoundedCornerShape(50))
                .background(Brush.verticalGradient(listOf(lens.copy(alpha=.94f),lens.copy(alpha=.68f))))
                .border(.8.dp,Brush.verticalGradient(listOf(Color.White.copy(alpha=if(dark) .32f else .88f),
                    Color.White.copy(alpha=.08f))),RoundedCornerShape(50)))
            Row(Modifier.fillMaxSize(),verticalAlignment=Alignment.CenterVertically) {
                destinations.forEach { item ->
                    val active=route==item.route
                    val interaction=rememberCampusPressSource()
                    Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(50))
                        .selectable(selected=active,role=Role.Tab,interactionSource=interaction,
                            indication=null,onClick={onSelect(item.route)})
                        .semantics { contentDescription=item.label },contentAlignment=Alignment.Center) {
                        BottomGlyph(item.route,active,if(dark && !active) CampusPalette.darkInactiveGlyph else ink,
                            cutout=lens)
                    }
                }
            }
        }
    }
}

@Composable internal fun BottomGlyph(route:String,selected:Boolean,color:Color,
    cutout:Color=MaterialTheme.colorScheme.surfaceVariant) {
    Canvas(Modifier.size(26.dp)) {
        scale(size.width / 24f,size.height / 24f,pivot=Offset.Zero) {
            val stroke=Stroke(width=1.9f,cap=StrokeCap.Round,join=StrokeJoin.Round)
            when(route) {
                "home" -> {
                    val house=Path().apply {
                        moveTo(3f,10f); lineTo(11f,3.1f)
                        quadraticBezierTo(12f,2.3f,13f,3.1f)
                        lineTo(21f,10f); lineTo(21f,19f)
                        quadraticBezierTo(21f,21f,19f,21f)
                        lineTo(15f,21f); lineTo(15f,15f)
                        quadraticBezierTo(15f,14f,14f,14f)
                        lineTo(10f,14f); quadraticBezierTo(9f,14f,9f,15f)
                        lineTo(9f,21f); lineTo(5f,21f)
                        quadraticBezierTo(3f,21f,3f,19f); close()
                    }
                    if(selected) drawPath(house,color)
                    drawPath(house,color,style=stroke)
                }
                "schedule" -> {
                    val rect=Size(18f,17f)
                    val start=Offset(3f,4.5f)
                    if(selected) drawRoundRect(color,start,rect,CornerRadius(3f,3f))
                    drawRoundRect(color,start,rect,CornerRadius(3f,3f),style=stroke)
                    val ink=if(selected) cutout else color
                    drawLine(color,Offset(8f,2.5f),Offset(8f,6.5f),2f,StrokeCap.Round)
                    drawLine(color,Offset(16f,2.5f),Offset(16f,6.5f),2f,StrokeCap.Round)
                    drawLine(ink,Offset(5f,9.5f),Offset(19f,9.5f),1.5f,StrokeCap.Round)
                    for(x in listOf(7.5f,12f,16.5f)) for(y in listOf(13f,17f))
                        drawRoundRect(ink,Offset(x-1.25f,y-1.1f),Size(2.5f,2.2f),CornerRadius(0.5f,0.5f))
                }
                else -> {
                    for(x in listOf(6.8f,17.2f)) for(y in listOf(6.8f,17.2f))
                        if(selected) drawCircle(color,4.45f,Offset(x,y)) else drawCircle(color,3.5f,Offset(x,y),style=stroke)
                }
            }
        }
    }
}
