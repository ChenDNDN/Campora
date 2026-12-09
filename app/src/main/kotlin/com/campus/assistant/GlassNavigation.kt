package com.campus.assistant

import android.os.Build
import android.graphics.RuntimeShader
import android.graphics.BlendMode
import android.graphics.RenderEffect as NativeEffect
import android.graphics.Shader
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp

internal val LocalPageTop=staticCompositionLocalOf { 12.dp }
internal val LocalPageBottom=staticCompositionLocalOf { 12.dp }

// Two native Gaussian blur branches are composited with a continuous alpha mask.
private const val gradientMask = """
uniform shader image;
uniform float2 extent;
uniform float topMode;
uniform float headerHeight;
uniform float bottomHeight;
uniform float bottomSolid;
half4 main(float2 p) {
    float weight = topMode > 0.5
        ? max(1.0-smoothstep(headerHeight*0.35,headerHeight,p.y),smoothstep(extent.y-bottomHeight,extent.y-bottomSolid,p.y))
        : 1.0-smoothstep(0.0,extent.x,p.x);
    return image.eval(p)*half(clamp(weight,0.0,1.0));
}
"""

@RequiresApi(33)
private fun spatialEffect(w:Float,h:Float,p:Float,density:Float,top:Boolean,header:Float,bottomHeight:Float,bottomSolid:Float):NativeEffect {
    val weak=if(top) NativeEffect.createOffsetEffect(0f,0f)
        else NativeEffect.createBlurEffect(17f*density*p,17f*density*p,Shader.TileMode.CLAMP)
    val r=(if(top) 15f else 44f)*density*p
    val strong=NativeEffect.createBlurEffect(r,r,Shader.TileMode.CLAMP)
    val mask=RuntimeShader(gradientMask)
    mask.setFloatUniform("extent",w,h)
    mask.setFloatUniform("topMode",if(top) 1f else 0f)
    mask.setFloatUniform("headerHeight",header)
    mask.setFloatUniform("bottomHeight",bottomHeight)
    mask.setFloatUniform("bottomSolid",bottomSolid)
    val masked=NativeEffect.createChainEffect(NativeEffect.createRuntimeShaderEffect(mask,"image"),strong)
    return NativeEffect.createBlendModeEffect(weak,masked,BlendMode.SRC_OVER)
}

internal fun Modifier.spatialBlur(progress:Float,top:Boolean=false,bottomHeight:Dp=112.dp,bottomSolid:Dp=39.dp):Modifier {
    if(progress<0.001f || Build.VERSION.SDK_INT<31 || (top && Build.VERSION.SDK_INT<33)) return this
    return graphicsLayer {
        if(size.width>1f && size.height>1f) {
            val r=(if(top) 15.dp else 34.dp).toPx()*progress
            val effect=if(Build.VERSION.SDK_INT>=33) runCatching {
                spatialEffect(size.width,size.height,progress,1.dp.toPx(),top,112.dp.toPx(),bottomHeight.toPx(),bottomSolid.toPx())
            }.getOrElse {
                NativeEffect.createBlurEffect(r,r,Shader.TileMode.CLAMP)
            } else NativeEffect.createBlurEffect(r,r,Shader.TileMode.CLAMP)
            renderEffect=effect.asComposeRenderEffect()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun CampusFloatingHeader(onMenu:()->Unit,onGo:(String)->Unit) {
    val bg=MaterialTheme.colorScheme.background
    val pill=MaterialTheme.colorScheme.surfaceVariant.copy(alpha=1f)
    var expanded by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(
        0f to bg.copy(alpha=0.92f),0.42f to bg.copy(alpha=0.64f),1f to Color.Transparent
    )).windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility).height(78.dp).padding(horizontal=16.dp,vertical=10.dp)) {
        Box(Modifier.align(Alignment.TopStart).size(48.dp).clip(CircleShape)
            .background(pill).campusClickable(role=Role.Button,onClick=onMenu)
            .semantics{contentDescription="打开导航"},contentAlignment=Alignment.Center) {
            val color=MaterialTheme.colorScheme.onSurface
            Canvas(Modifier.size(24.dp)) {
                drawLine(color,Offset(size.width*0.14f,size.height*0.32f),Offset(size.width*0.86f,size.height*0.32f),2.dp.toPx(),StrokeCap.Round)
                drawLine(color,Offset(size.width*0.14f,size.height*0.65f),Offset(size.width*0.59f,size.height*0.65f),2.dp.toPx(),StrokeCap.Round)
            }
        }
        Box(Modifier.align(Alignment.TopEnd)) {
            Row(Modifier.height(48.dp).clip(RoundedCornerShape(50)).background(pill),
                verticalAlignment=Alignment.CenterVertically) {
                IconButton(interactionSource=rememberCampusPressSource(),onClick={onGo("search")}) { Icon(Icons.Default.Search,"搜索功能") }
                IconButton(interactionSource=rememberCampusPressSource(),onClick={expanded=true}) { Icon(Icons.Default.MoreVert,"更多操作") }
            }
            DropdownMenu(expanded,{expanded=false}) {
                (BusinessNavigation.groups.map { it.route to it.title }+listOf("settings" to "设置")).forEach { (id,label) ->
                    DropdownMenuItem(interactionSource=rememberCampusPressSource(),text={Text(label)},onClick={expanded=false;onGo(id)})
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun CampusGlassMenu(progress:Float,onGo:(String)->Unit,onClose:()->Unit) {
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val ink=MaterialTheme.colorScheme.onSurface
    val bg=MaterialTheme.colorScheme.background
    val light=bg==Color.White
    val capsule=if(light) Color.White.copy(alpha=0.96f) else Color(0xFF303030).copy(alpha=0.96f)
    val capsuleBorder=if(light) Color(0xFFE9E9E9) else Color(0xFF494949)
    val safeTop=WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val safeBottom=WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
    val primary=BusinessNavigation.tabs.map { it.route to it.title }
    val groups=if(searching) listOf("搜索结果" to BusinessNavigation.search(query).map { it.route }) else BusinessNavigation.drawerGroups
    val interactive=progress>=0.995f
    val textOpacity=(progress*1.6f).coerceIn(0f,1f)
    val buttonProgress=((progress-0.12f)/0.72f).coerceIn(0f,1f)
    val buttonAlpha=buttonProgress*buttonProgress*(3f-2f*buttonProgress)
    val closeLatest by rememberUpdatedState(onClose)
    // Parent detects blank taps only; child clickable/scroll gestures consume their own events.
    Box(Modifier.fillMaxSize().background(bg.copy(alpha=progress*0.10f))
        .pointerInput(Unit) { detectTapGestures(onTap={closeLatest()}) }) {
        LazyColumn(Modifier.fillMaxSize().graphicsLayer {
                translationX=-(1f-progress)*size.width*0.38f
                alpha=textOpacity
            }.padding(horizontal=18.dp),
            userScrollEnabled=interactive,
            contentPadding=PaddingValues(top=safeTop+60.dp,bottom=safeBottom+94.dp)) {
            if(searching) item {
                OutlinedTextField(query,{query=it},modifier=Modifier.fillMaxWidth().padding(bottom=12.dp),
                    singleLine=true,placeholder={Text("搜索功能")},shape=RoundedCornerShape(28.dp))
            }
            items(if(searching) emptyList() else primary) { (id,label) ->
                Box(Modifier.height(62.dp),contentAlignment=Alignment.CenterStart) {
                    Row(Modifier.widthIn(max=230.dp).fillParentMaxWidth(0.64f).height(56.dp)
                        .clip(RoundedCornerShape(50))
                        .campusClickable(enabled=interactive,role=Role.Button){onGo(id)}
                        .padding(horizontal=20.dp),verticalAlignment=Alignment.CenterVertically) {
                        BottomGlyph(id,false,ink)
                        Spacer(Modifier.width(20.dp))
                        Text(label,fontSize=25.sp,fontWeight=FontWeight.Medium,color=ink)
                    }
                }
            }
            groups.forEach { (label,ids) ->
                item { Text(label,Modifier.padding(start=12.dp,top=24.dp,bottom=10.dp),fontSize=17.sp,fontWeight=FontWeight.Medium,color=ink) }
                if(ids.isEmpty()) item { Text("没有匹配的功能",Modifier.padding(start=30.dp),color=ink) }
                items(ids,key={it}) { id ->
                    Box(Modifier.height(52.dp).padding(start=12.dp),contentAlignment=Alignment.CenterStart) {
                        Box(Modifier.height(48.dp).clip(RoundedCornerShape(50))
                            .campusClickable(enabled=interactive,role=Role.Button){onGo(id)}
                            .padding(horizontal=18.dp),contentAlignment=Alignment.CenterStart) {
                            Text(BusinessNavigation.titles.getValue(id),fontSize=18.sp,color=ink,fontWeight=FontWeight.Normal)
                        }
                    }
                }
            }
        }
        // The footer is independent of the translated list. Fade the full-width
        // background in place, so no moving rectangular edge can cross the screen.
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .height(safeBottom+88.dp)
            .background(Brush.verticalGradient(0f to Color.Transparent,1f to bg.copy(alpha=0.55f*buttonAlpha))))
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .graphicsLayer { alpha=buttonAlpha }
            .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility).padding(start=18.dp,end=18.dp,top=14.dp,bottom=14.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
            val returnSource=rememberCampusPressSource()
            val returnPressed by returnSource.collectIsPressedAsState()
            val primaryColor=MaterialTheme.colorScheme.primary
            Row(Modifier.height(52.dp).clip(RoundedCornerShape(50))
                .background(primaryColor)
                .background(if(returnPressed) Color.Black.copy(alpha=0.13f) else Color.Transparent)
                .clickable(enabled=interactive,role=Role.Button,interactionSource=returnSource,indication=null,onClick=onClose)
                .padding(horizontal=22.dp),verticalAlignment=Alignment.CenterVertically) {
                val foreground=MaterialTheme.colorScheme.onPrimary
                Icon(Icons.Default.ArrowBack,"返回当前页面",tint=foreground)
                Spacer(Modifier.width(10.dp))
                Text("返回",fontSize=16.sp,fontWeight=FontWeight.Medium,color=foreground)
            }
            Row(Modifier.height(52.dp).clip(RoundedCornerShape(50)).background(capsule)
                .border(1.dp,capsuleBorder,RoundedCornerShape(50)),
                verticalAlignment=Alignment.CenterVertically) {
                DrawerFooterButton(interactive,light,{searching=!searching;if(!searching)query=""}) {
                    Icon(Icons.Outlined.Search,"搜索菜单",tint=ink,modifier=Modifier.size(27.dp))
                }
                DrawerFooterButton(interactive,light,{onGo("settings")}) {
                    Icon(Icons.Outlined.Settings,"设置",tint=ink,modifier=Modifier.size(27.dp))
                }
            }
        }
    }
}

@Composable private fun DrawerFooterButton(enabled:Boolean,light:Boolean,onClick:()->Unit,content:@Composable ()->Unit) {
    val source=rememberCampusPressSource()
    val pressed by source.collectIsPressedAsState()
    val overlay=if(light) Color.Black.copy(alpha=0.10f) else Color.White.copy(alpha=0.12f)
    Box(Modifier.width(56.dp).fillMaxHeight().clip(CircleShape)
        .background(if(pressed) overlay else Color.Transparent)
        .clickable(enabled=enabled,role=Role.Button,interactionSource=source,indication=null,onClick=onClick),
        contentAlignment=Alignment.Center) { content() }
}
