package cn.campora.app.school

import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cn.campora.app.school.bupt.BuptUcloudState
import cn.campora.app.R
import cn.campora.app.design.*
import cn.campora.app.feature.account.*

@Composable internal fun AccountCard(panel:Color,outline:Color,content:@Composable ColumnScope.()->Unit) {
    Column(Modifier.fillMaxWidth().settingsCapsule(panel,outline),content=content)
}
@Composable private fun AccountValue(label:String,value:String,ink:Color) {
    Row(Modifier.fillMaxWidth().settingsRowHeight().padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),
        verticalAlignment=Alignment.CenterVertically) {
        Text(label,fontSize=16.sp,color=ink)
        Spacer(Modifier.width(12.dp))
        Text(value,Modifier.weight(1f),fontSize=16.sp,color=ink,textAlign=TextAlign.End)
    }
}
@Composable internal fun SchoolIdentityHeader(school:CampusSchool,panel:Color,ink:Color,busy:Boolean=false,invisible:Boolean=false) {
    Column(Modifier.fillMaxWidth().alpha(if(invisible) 0f else 1f).padding(top=8.dp,bottom=10.dp),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(14.dp)) {
            val dark=MaterialTheme.colorScheme.background==CampusPalette.darkBackground
            Box(Modifier.size(82.dp).clip(CircleShape),contentAlignment=Alignment.Center) {
                when(school.id) {
                    "bupt" -> Image(painterResource(R.drawable.school_emblem_bupt),
                        contentDescription=school.name+"校徽",
                        modifier=Modifier.fillMaxSize().drawBehind {
                            // The vector's outer crest radius is 44 in a 96-unit viewport.
                            // Fill only inside the crest, not the surrounding transparent margin.
                            drawCircle(Color.White,radius=size.minDimension*(43.5f/96f))
                        },
                        contentScale=ContentScale.Fit)
                    "tust" -> TustIdentityEmblem(school.name+"校徽")
                    else -> Box(Modifier.fillMaxSize().background(if(dark) panel else Color.White),
                        contentAlignment=Alignment.Center) {
                        Icon(Icons.Default.Home,school.name,tint=if(dark) ink else Color(0xFF555555),modifier=Modifier.size(46.dp))
                    }
                }
            }
            Text(school.name,fontSize=26.sp,fontWeight=FontWeight.SemiBold,color=ink,textAlign=TextAlign.Center)
            if(busy) CircularProgressIndicator(Modifier.size(22.dp))
        }
}

/** Match the BUPT vector's 88/96 visible diameter inside the 82dp header.
 * The PNG is an alpha mask; crop only fully transparent outer padding. */
@Composable private fun TustIdentityEmblem(description:String?,diameter:androidx.compose.ui.unit.Dp=75.17.dp) {
    val resources=LocalContext.current.resources
    val emblem=remember(resources) {
        val bitmap=BitmapFactory.decodeResource(resources,R.drawable.school_emblem_tust,
            BitmapFactory.Options().apply { inScaled=false })
        val pixels=IntArray(bitmap.width*bitmap.height)
        bitmap.getPixels(pixels,0,bitmap.width,0,0,bitmap.width,bitmap.height)
        var left=bitmap.width; var right=-1
        var top=bitmap.height; var bottom=-1
        for(y in 0 until bitmap.height) for(x in 0 until bitmap.width) {
            if((pixels[y*bitmap.width+x] ushr 24)>16) {
                left=minOf(left,x);right=maxOf(right,x)
                top=minOf(top,y);bottom=maxOf(bottom,y)
            }
        }
        (if(right>=left && bottom>=top)
            Bitmap.createBitmap(bitmap,left,top,right-left+1,bottom-top+1) else bitmap).asImageBitmap()
    }
    Image(emblem,contentDescription=description,
        colorFilter=ColorFilter.tint(Color(0xFF17366A)),
        modifier=Modifier.size(diameter).clip(CircleShape).drawBehind {
            drawCircle(Color.White,radius=size.minDimension*(43.5f/44f)/2f)
        },contentScale=ContentScale.Fit)
}

@Composable internal fun SchoolIdentityPage(
    school:CampusSchool,identity:SchoolIdentity?,sessionState:String,busy:Boolean,status:String,
    panel:Color,outline:Color,ink:Color,muted:Color,hideHeader:Boolean=false,
    hasSsoCookies:Boolean=false,savedPassword:Boolean=false,ucloud:BuptUcloudState=BuptUcloudState(),
    onSyncUcloud:()->Unit={},onOpenUcloudWeb:()->Unit={},
    onSavePassword:(String)->Unit={},onForgetPassword:()->Unit={},
    onForget:()->Unit
) {
    var confirmClear by remember { mutableStateOf(false) }
    var confirmForgetPassword by remember { mutableStateOf(false) }
    var passwordDialog by remember { mutableStateOf(false) }
    var passwordInput by remember { mutableStateOf("") }
    val dark=LocalCampusDark.current
    val fill=if(dark) CampusPalette.darkControl else Color.White
    val buttonInk=if(dark) Color.Black else Color.White
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(18.dp)) {
        SchoolIdentityHeader(school,panel,ink,busy,invisible=hideHeader)
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            AccountCard(panel,outline) {
                AccountValue("姓名",identity?.name.orEmpty(),ink)
                SettingsCapsuleDivider()
                AccountValue("学号",identity?.studentId.orEmpty(),ink)
            }
            CampusHintNote("身份与会话均以本机 AndroidKeyStore 加密保存",color=muted,modifier=Modifier.padding(horizontal=16.dp))
        }
        if(school.id=="bupt") {
            AccountCard(panel,outline) {
                AccountValue("CAS 单点会话",if(hasSsoCookies) "已保存（支持校内网页免密）" else sessionState,ink)
                SettingsCapsuleDivider()
                val ucloudValue=when {
                    ucloud.busy -> "同步中…"
                    !ucloud.configured -> "尚未配置客户端"
                    ucloud.fetchedAt.isNotBlank() -> "${ucloud.courses.size} 门课 · ${ucloud.assignments.size} 项作业"
                    else -> "待同步"
                }
                Row(
                    Modifier.fillMaxWidth().settingsRowHeight()
                        .then(if(ucloud.configured && !ucloud.busy && !busy) Modifier.campusClickable(role=Role.Button,onClick=onSyncUcloud) else Modifier)
                        .padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),
                    verticalAlignment=Alignment.CenterVertically
                ) {
                    Text("教学云同步",fontSize=16.sp,color=ink)
                    Spacer(Modifier.width(12.dp))
                    Text(ucloudValue,Modifier.weight(1f),fontSize=14.sp,color=muted,textAlign=TextAlign.End)
                    if(ucloud.configured) {
                        Spacer(Modifier.width(8.dp))
                        if(ucloud.busy) CircularProgressIndicator(Modifier.size(16.dp),color=ink,strokeWidth=2.dp)
                        else Icon(Icons.Default.Refresh,"同步教学云",tint=muted,modifier=Modifier.size(19.dp))
                    }
                }
                SettingsCapsuleDivider()
                Row(
                    Modifier.fillMaxWidth().settingsRowHeight()
                        .campusClickable(enabled=!busy,role=Role.Button,onClick=onOpenUcloudWeb)
                        .padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),
                    verticalAlignment=Alignment.CenterVertically
                ) {
                    Text("免密查看教学云作业",Modifier.weight(1f),fontSize=16.sp,color=ink)
                    Icon(Icons.Default.KeyboardArrowRight,null,tint=muted,modifier=Modifier.size(20.dp))
                }
            }
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier.fillMaxWidth().settingsCapsule(panel,outline).settingsRowHeight()
                        .toggleable(value=savedPassword,enabled=!busy,role=Role.Switch,
                            interactionSource=rememberCampusPressSource(),indication=LocalIndication.current,
                            onValueChange={ on ->
                                if(on) { passwordInput="";passwordDialog=true } else confirmForgetPassword=true
                            })
                        .padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),
                    verticalAlignment=Alignment.CenterVertically
                ) {
                    Text("保存统一认证密码",Modifier.weight(1f),fontSize=16.sp,color=ink)
                    CampusToggle(savedPassword)
                }
                CampusHintNote("可选。密码仅加密保存在本机，登录过期时自动续期。",
                    color=muted,modifier=Modifier.padding(horizontal=16.dp))
            }
        }
        AccountActionButton("退出认证",!busy,destructive=true) { confirmClear=true }
        if(status.isNotBlank()) Text(status,fontSize=13.sp,color=muted,modifier=Modifier.padding(horizontal=16.dp))
    }
    if(passwordDialog) Dialog(
        onDismissRequest={passwordInput="";passwordDialog=false},
        properties=DialogProperties(usePlatformDefaultWidth=false)
    ) {
        val canSave=!busy && passwordInput.isNotEmpty()
        Column(
            Modifier.fillMaxWidth()
                .padding(horizontal=24.dp)
                .campusShadow(CampusElevation.Modal,28.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(if(dark) panel else Color.White)
                .then(
                    CampusPalette.cardBorder(dark).let { stroke ->
                        if(stroke.alpha>0f) Modifier.border(.5.dp,stroke,RoundedCornerShape(28.dp)) else Modifier
                    }
                )
                .padding(22.dp),
            verticalArrangement=Arrangement.spacedBy(12.dp)
        ) {
            Text("保存统一认证密码",color=ink,fontSize=19.sp,fontWeight=FontWeight.SemiBold)
            Text("再次验证密码后仅加密保存在本机，登录过期时可自动续期。",color=muted,fontSize=13.5.sp,lineHeight=20.sp)
            SchoolCredentialField(passwordInput,{passwordInput=it},"统一认证密码",true,!busy,fill,outline,ink,muted) {
                if(canSave) {
                    val entered=passwordInput;passwordInput="";passwordDialog=false;onSavePassword(entered)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top=4.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(50))
                        .background(CampusPalette.control(dark))
                        .campusClickable(role=Role.Button) { passwordInput="";passwordDialog=false },
                    contentAlignment=Alignment.Center
                ) { Text("取消",fontSize=15.sp,fontWeight=FontWeight.Medium,color=ink) }
                Box(
                    Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(50))
                        .background(if(canSave) CampusPalette.accent(dark) else CampusPalette.accent(dark).copy(alpha=.35f))
                        .campusClickable(enabled=canSave,role=Role.Button) {
                            val entered=passwordInput;passwordInput="";passwordDialog=false;onSavePassword(entered)
                        },
                    contentAlignment=Alignment.Center
                ) { Text("验证并保存",fontSize=15.sp,fontWeight=FontWeight.SemiBold,color=CampusPalette.onAccent(dark)) }
            }
        }
    }
    if(confirmForgetPassword) SchoolConfirmationCard(
        title="删除已保存密码？",
        message="删除后将不再自动续期，校园身份过期时需要手动重新登录。",
        confirmLabel="确认删除",panel=panel,ink=ink,muted=muted,confirmInk=CampusDanger,
        onDismiss={confirmForgetPassword=false},onConfirm={confirmForgetPassword=false;onForgetPassword()})
    if(confirmClear) SchoolConfirmationCard(
        title="退出学校认证？",
        message="将清除本机保存的学校身份、登录状态与已保存密码，不影响 Campora 账户。",
        confirmLabel="退出认证",panel=panel,ink=ink,muted=muted,confirmInk=CampusDanger,
        onDismiss={confirmClear=false},onConfirm={confirmClear=false;onForget()})
}

/** Shared compact school row used for both pickers and the overview. */
@Composable internal fun SchoolListRow(school:CampusSchool,ink:Color,selected:Boolean=false,
    showCheck:Boolean=true,enabled:Boolean=true,onClick:(()->Unit)?=null) {
    Row(Modifier.fillMaxWidth().settingsRowHeight()
        .then(if(onClick!=null) Modifier.campusClickable(enabled=enabled,role=Role.Button,onClick=onClick) else Modifier)
        .padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),
        verticalAlignment=Alignment.CenterVertically) {
        if(CampusSchools.isSelected(school.id)) {
            val emblem=if(school.id=="tust") R.drawable.school_emblem_tust else R.drawable.school_emblem_bupt
            if(school.id=="tust") Icon(painterResource(emblem),null,tint=Color(0xFF17366A),
                modifier=Modifier.size(29.dp).clip(CircleShape).background(Color.White).padding(1.dp))
            else Image(painterResource(emblem),null,modifier=Modifier.size(29.dp).clip(CircleShape).background(Color.White))
            Spacer(Modifier.width(12.dp))
        }
        Text(school.name,Modifier.weight(1f),fontSize=16.sp,color=ink)
        if(showCheck && selected) Icon(Icons.Default.Check,"已选中",tint=ink,modifier=Modifier.size(24.dp))
    }
}

@Composable internal fun SchoolSelectionPage(
    letter:Char?,schools:List<CampusSchool>,selectedId:String,busy:Boolean,panel:Color,outline:Color,ink:Color,muted:Color,
    onSelect:(String)->Unit
) {
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        if(letter!=null) Text(letter.toString(),fontSize=14.sp,color=muted,modifier=Modifier.padding(start=SettingsCapsule.horizontal))
        AccountCard(panel,outline) {
            schools.forEachIndexed { i,school ->
                if(i>0) SettingsCapsuleDivider()
                SchoolListRow(school,ink,selected=selectedId==school.id,enabled=!busy,onClick={onSelect(school.id)})
            }
        }
    }
}

@Composable internal fun SchoolConfirmationCard(
    title:String,message:String,confirmLabel:String,panel:Color,ink:Color,muted:Color,confirmInk:Color,
    onDismiss:()->Unit,onConfirm:()->Unit
) {
    val dark=LocalCampusDark.current
    val destructive=confirmInk!=ink
    val confirmFill=if(destructive) CampusDanger else CampusPalette.accent(dark)
    val confirmText=if(destructive) Color.White else CampusPalette.onAccent(dark)
    Dialog(
        onDismissRequest=onDismiss,
        properties=DialogProperties(usePlatformDefaultWidth=false)
    ) {
        Column(
            Modifier.fillMaxWidth()
                .padding(horizontal=24.dp)
                .campusShadow(CampusElevation.Modal,28.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(if(dark) panel else Color.White)
                .then(
                    CampusPalette.cardBorder(dark).let { stroke ->
                        if(stroke.alpha>0f) Modifier.border(.5.dp,stroke,RoundedCornerShape(28.dp)) else Modifier
                    }
                )
                .padding(22.dp),
            verticalArrangement=Arrangement.spacedBy(14.dp)
        ) {
            Text(title,color=ink,fontSize=19.sp,lineHeight=25.sp,fontWeight=FontWeight.SemiBold)
            Text(message,color=muted,fontSize=14.sp,lineHeight=21.sp)
            Row(Modifier.fillMaxWidth().padding(top=4.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).height(46.dp)
                        .clip(RoundedCornerShape(50))
                        .background(CampusPalette.control(dark))
                        .campusClickable(role=Role.Button,onClick=onDismiss),
                    contentAlignment=Alignment.Center
                ) {
                    Text("取消",fontSize=15.sp,fontWeight=FontWeight.Medium,color=ink)
                }
                Box(
                    Modifier.weight(1f).height(46.dp)
                        .clip(RoundedCornerShape(50))
                        .background(confirmFill)
                        .campusClickable(role=Role.Button,onClick=onConfirm),
                    contentAlignment=Alignment.Center
                ) {
                    Text(confirmLabel,fontSize=15.sp,fontWeight=FontWeight.SemiBold,color=confirmText)
                }
            }
        }
    }
}
