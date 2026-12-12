package com.campus.assistant

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.geometry.Rect

internal data class BottomDestination(val route:String,val label:String)
internal val destinations = listOf(
    BottomDestination("home","首页"),
    BottomDestination("schedule","日常"),
    BottomDestination("services","更多"),
    BottomDestination("my","我的")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun CampusBottomNav(route:String,style:CampusDesignTheme,onGlassBounds:(Rect)->Unit={},onSelect:(String)->Unit) {
    if(style==CampusDesignTheme.LIQUID_GLASS) {
        CampusGlasmioBottomBar(route,onGlassBounds,onSelect)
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
            .height(MainChromeMetrics.classicTabSlotDp.dp)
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
            // The 62dp full-width slot owns the touch target; the 48dp pill is visual only.
            Box(Modifier.weight(1f).fillMaxHeight()
                .selectable(selected=active,role=Role.Tab,interactionSource=interaction,indication=null,onClick={onSelect(item.route)})
                .semantics { contentDescription=item.label },contentAlignment=Alignment.Center) {
                Box(
                    Modifier.widthIn(max=74.dp).fillMaxWidth(.95f).height(48.dp)
                        .clip(RoundedCornerShape(50)).background(pill),
                    contentAlignment=Alignment.Center
                ) {
                    BottomGlyph(item.route,active,
                        CampusPalette.tabInk(dark,active,false,MaterialTheme.colorScheme.onSurface),
                        cutout=selectedColor)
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
                "my" -> {
                    val head=Offset(12f,7.2f)
                    if(selected) drawCircle(color,3.8f,head) else drawCircle(color,3.8f,head,style=stroke)
                    val body=Path().apply {
                        moveTo(3.8f,20.2f);lineTo(3.8f,18.8f)
                        cubicTo(3.8f,12.7f,20.2f,12.7f,20.2f,18.8f)
                        lineTo(20.2f,20.2f);quadraticBezierTo(20.2f,21.2f,19.2f,21.2f)
                        lineTo(4.8f,21.2f);quadraticBezierTo(3.8f,21.2f,3.8f,20.2f);close()
                    }
                    if(selected) drawPath(body,color)
                    drawPath(body,color,style=stroke)
                }
                else -> {
                    for(x in listOf(6.8f,17.2f)) for(y in listOf(6.8f,17.2f))
                        if(selected) drawCircle(color,4.45f,Offset(x,y)) else drawCircle(color,3.5f,Offset(x,y),style=stroke)
                }
            }
        }
    }
}
