package com.campus.assistant

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.NavigationGlassMaterial
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/** One pixel-aligned geometry for the glass surface and complementary glyph masks. */
internal data class NavCapsuleMask(val left:Int,val top:Int,val width:Int,val height:Int) {
    val right get()=left+width
    val bottom get()=top+height
    val radius get()=minOf(width,height)/2f
    fun path():Path=Path().apply {
        addRoundRect(RoundRect(Rect(left.toFloat(),top.toFloat(),right.toFloat(),bottom.toFloat()),
            CornerRadius(radius,radius)))
    }
}
internal fun navCapsuleMask(width:Int,height:Int,inset:Float,count:Int,position:Float,press:Float):NavCapsuleMask {
    val slot=(width-2f*inset).coerceAtLeast(1f)/count.coerceAtLeast(1)
    val p=position.coerceIn(0f,(count-1).coerceAtLeast(0).toFloat())
    val flex=sin((p-kotlin.math.floor(p))*Math.PI).toFloat().coerceIn(0f,1f)
    val touch=press.coerceIn(0f,1f)
    val w=(slot*(1f+.13f*flex+.04f*touch)).roundToInt().coerceIn(1,width.coerceAtLeast(1))
    val h=((height-2*inset)*(1f-.07f*flex+.045f*touch)).roundToInt().coerceIn(1,height.coerceAtLeast(1))
    val x=(inset+(p+.5f)*slot-w/2f).roundToInt().coerceIn(0,(width-w).coerceAtLeast(0))
    return NavCapsuleMask(x,((height-h)/2f).roundToInt(),w,h)
}

/** Stock Glasmio selects whole glyphs at rest. Keep its Clear optical renderer,
 * but use one host-owned continuous capsule and draw both glyph planes clipped
 * to its path. Selected route is used only as motion destination/semantics. */
@Composable internal fun CampusGlasmioBottomBar(route:String,onBounds:(Rect)->Unit,onSelect:(String)->Unit) {
    val tabs=destinations
    val count=tabs.size
    val routeIndex=tabs.indexOfFirst { it.route==route }.coerceAtLeast(0)
    var position by remember { mutableFloatStateOf(routeIndex.toFloat()) }
    var dragging by remember { mutableStateOf(false) }
    var pressed by remember { mutableStateOf(false) }
    val press by animateFloatAsState(if(pressed) 1f else 0f,
        spring(dampingRatio=.63f,stiffness=530f),label="glass tab touch")
    val scope=rememberCoroutineScope()
    var settling by remember { mutableStateOf<Job?>(null) }
    val currentRoute by rememberUpdatedState(routeIndex)
    val selectLatest by rememberUpdatedState(onSelect)
    fun settle(index:Int,velocity:Float=0f) {
        settling?.cancel()
        settling=scope.launch {
            animate(initialValue=position,targetValue=index.toFloat(),initialVelocity=velocity.coerceIn(-8f,8f),
                animationSpec=spring(dampingRatio=.72f,stiffness=430f)) { value,_ ->
                position=value.coerceIn(0f,(count-1).toFloat())
            }
            position=index.toFloat()
        }
    }
    LaunchedEffect(routeIndex) { if(!dragging) settle(routeIndex) }
    val density=LocalDensity.current
    val dark=LocalCampusDark.current
    val outside=MaterialTheme.colorScheme.onSurfaceVariant
    val inside=MaterialTheme.colorScheme.onSurface
    val parentBackdrop=LocalGlassBackdrop.current
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal=20.dp,vertical=8.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(60.dp)
            .onGloballyPositioned { onBounds(it.boundsInRoot()) }) {
            val width=with(density){maxWidth.roundToPx()}.coerceAtLeast(1)
            val height=with(density){60.dp.roundToPx()}
            val inset=with(density){4.dp.toPx()}
            val slot=(width-2*inset).coerceAtLeast(1f)/count
            val mask=navCapsuleMask(width,height,inset,count,position,press)
            val currentMask by rememberUpdatedState(mask)
            val pointer=Modifier.pointerInput(width,height,count) {
                awaitEachGesture {
                    val down=awaitFirstDown(requireUnconsumed=false)
                    val velocity=VelocityTracker()
                    velocity.addPosition(down.uptimeMillis,down.position)
                    var horizontal=false
                    var completed=false
                    pressed=true
                    try {
                        while(true) {
                            val event=awaitPointerEvent()
                            val change=event.changes.firstOrNull { it.id==down.id } ?: break
                            velocity.addPosition(change.uptimeMillis,change.position)
                            val dx=change.position.x-down.position.x
                            val dy=change.position.y-down.position.y
                            if(!horizontal && abs(dy)>viewConfiguration.touchSlop && abs(dy)>abs(dx)) break
                            if(!horizontal && abs(dx)>viewConfiguration.touchSlop && abs(dx)>=abs(dy)) {
                                horizontal=true;dragging=true;settling?.cancel()
                            }
                            if(horizontal) {
                                position=((change.position.x-inset)/slot-.5f).coerceIn(0f,(count-1).toFloat())
                                change.consume()
                            }
                            if(!change.pressed) {
                                if(horizontal) {
                                    val v=velocity.calculateVelocity().x/slot
                                    val target=(position+v.coerceIn(-6f,6f)*.10f).roundToInt().coerceIn(0,count-1)
                                    dragging=false
                                    settle(target,v)
                                    selectLatest(tabs[target].route)
                                }
                                completed=true;break
                            }
                        }
                    } finally {
                        pressed=false
                        if(horizontal && !completed) { dragging=false;settle(currentRoute) }
                    }
                }
            }
            Box(Modifier.matchParentSize().then(pointer)) {
                GlasmioBackdropHost(modifier=Modifier.matchParentSize(),sampledContent={
                    GlassSurface(modifier=Modifier.matchParentSize(),backdrop=parentBackdrop,
                        shape=CircleShape,material=NavigationGlassMaterial.Clear) {}
                },overlayContent={ shell ->
                    val g=currentMask
                    GlassSurface(
                        modifier=Modifier.offset { IntOffset(g.left,g.top) }
                            .requiredSize(with(density){g.width.toDp()},with(density){g.height.toDp()}),
                        backdrop=shell,shape=CircleShape,material=NavigationGlassMaterial.Clear,
                        navigationSurfaceColor=if(dark) Color.White.copy(alpha=.12f) else Color.Black.copy(alpha=.08f)
                    ) {}
                })
                TabIconPlane(false,outside,Modifier.matchParentSize().clearAndSetSemantics {}
                    .drawWithContent { clipPath(currentMask.path(),ClipOp.Difference) { this@drawWithContent.drawContent() } })
                TabIconPlane(true,inside,Modifier.matchParentSize().clearAndSetSemantics {}
                    .drawWithContent { clipPath(currentMask.path()) { this@drawWithContent.drawContent() } })
                Row(Modifier.matchParentSize().padding(horizontal=4.dp).selectableGroup(),verticalAlignment=Alignment.CenterVertically) {
                    tabs.forEachIndexed { index,tab ->
                        Column(Modifier.weight(1f).fillMaxHeight().selectable(
                            selected=index==routeIndex,role=Role.Tab,interactionSource=null,indication=null,
                            onClick={ settle(index);selectLatest(tab.route) }).semantics { contentDescription=tab.label },
                            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                            Spacer(Modifier.size(26.dp));Spacer(Modifier.height(3.dp))
                            Text(tab.label,color=inside,fontSize=11.sp,fontWeight=FontWeight.Medium,maxLines=1)
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun TabIconPlane(covered:Boolean,tint:Color,modifier:Modifier) {
    Row(modifier.padding(horizontal=4.dp),verticalAlignment=Alignment.CenterVertically) {
        destinations.forEach { tab ->
            Column(Modifier.weight(1f).fillMaxHeight(),horizontalAlignment=Alignment.CenterHorizontally,
                verticalArrangement=Arrangement.Center) {
                Icon(ClassicTabVectors.get(tab.route,covered),null,tint=tint,modifier=Modifier.size(26.dp))
                Spacer(Modifier.height(3.dp))
                Text(tab.label,color=Color.Transparent,fontSize=11.sp,fontWeight=FontWeight.Medium,maxLines=1)
            }
        }
    }
}
