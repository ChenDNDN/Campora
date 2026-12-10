package com.campus.assistant

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Home
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val SchoolRowHeight=SettingsCapsule.smallHeight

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
@Composable internal fun SchoolChoiceRow(school:CampusSchool,panel:Color,outline:Color,ink:Color,muted:Color,
    enabled:Boolean=true,onClick:()->Unit) {
    val shape=RoundedCornerShape(SettingsCapsule.corner)
    Row(Modifier.fillMaxWidth().settingsRowHeight().clip(shape).background(panel).border(1.dp,outline,shape)
        .campusClickable(enabled=enabled,role=Role.Button,onClick=onClick).padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),
        verticalAlignment=Alignment.CenterVertically) {
        Text("学校",fontSize=16.sp,color=ink)
        Spacer(Modifier.weight(1f))
        Text(school.name,fontSize=16.sp,color=muted)
        Spacer(Modifier.width(8.dp))
        Icon(Icons.Default.KeyboardArrowRight,"更换学校",tint=muted,modifier=Modifier.size(22.dp))
    }
}

@Composable internal fun SchoolIdentityPage(
    school:CampusSchool,identity:SchoolIdentity?,sessionState:String,busy:Boolean,status:String,
    panel:Color,outline:Color,ink:Color,muted:Color,
    onSwitchSchool:()->Unit,onForget:()->Unit
) {
    var confirmClear by remember { mutableStateOf(false) }
    var confirmSwitch by remember { mutableStateOf(false) }
    val danger=if(MaterialTheme.colorScheme.background==CampusPalette.darkBackground) Color(0xFFFF6969) else Color(0xFFCC3434)
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(top=8.dp,bottom=10.dp),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(14.dp)) {
            val dark=MaterialTheme.colorScheme.background==CampusPalette.darkBackground
            Box(Modifier.size(82.dp).clip(CircleShape),contentAlignment=Alignment.Center) {
                when(school.id) {
                    "bupt" -> Image(painterResource(R.drawable.school_emblem_bupt),
                        contentDescription=school.name+"校徽",
                        modifier=if(dark) Modifier.fillMaxSize().drawBehind {
                            // The vector's outer crest radius is 44 in a 96-unit viewport.
                            // Fill only inside the crest, not the surrounding transparent margin.
                            drawCircle(Color.White,radius=size.minDimension*(43.5f/96f))
                        } else Modifier.fillMaxSize().background(Color.White).padding(3.dp),
                        contentScale=ContentScale.Fit)
                    "tust" -> Icon(painterResource(R.drawable.school_emblem_tust),
                        contentDescription=school.name+"校徽",tint=Color(0xFF17366A),
                        modifier=Modifier.fillMaxSize().background(Color.White).padding(3.dp))
                    else -> Box(Modifier.fillMaxSize().background(if(dark) panel else Color.White),
                        contentAlignment=Alignment.Center) {
                        Icon(Icons.Default.Home,school.name,tint=if(dark) ink else Color(0xFF555555),modifier=Modifier.size(46.dp))
                    }
                }
            }
            Text(school.name,fontSize=26.sp,fontWeight=FontWeight.SemiBold,color=ink,textAlign=TextAlign.Center)
            if(busy) CircularProgressIndicator(Modifier.size(22.dp))
        }
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            AccountCard(panel,outline) {
                AccountValue("姓名",identity?.name.orEmpty(),ink)
                HorizontalDivider(Modifier.padding(horizontal=18.dp),color=outline)
                AccountValue("学号",identity?.studentId.orEmpty(),ink)
            }
            Text("信息已加密保存",color=muted,fontSize=13.sp,modifier=Modifier.padding(horizontal=16.dp))
        }
        SchoolChoiceRow(school,panel,outline,ink,muted,!busy) { confirmSwitch=true }
        val shape=RoundedCornerShape(SettingsCapsule.corner)
        Box(Modifier.fillMaxWidth().settingsRowHeight().clip(shape).background(panel)
            .border(.5.dp,outline,shape).campusClickable(enabled=!busy,role=Role.Button){confirmClear=true}
            .padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),contentAlignment=Alignment.Center) {
            Text("退出认证",fontSize=16.sp,color=if(busy) muted else danger)
        }
        if(status.isNotBlank() && (status.contains("失败") || sessionState=="会话已过期" || sessionState=="在线状态待确认"))
            Text(status,fontSize=13.sp,color=muted)
    }
    if(confirmSwitch) SchoolConfirmationCard(
        title="更换学校？",
        message="切换到其他学校需要先退出当前学校认证。是否继续选择学校？重新选择当前学校不会退出认证。",
        confirmLabel="继续选择",panel=panel,ink=ink,muted=muted,confirmInk=ink,
        onDismiss={confirmSwitch=false},onConfirm={confirmSwitch=false;onSwitchSchool()})
    if(confirmClear) SchoolConfirmationCard(
        title="退出学校认证？",
        message="将清除本机保存的学校身份和会话凭据。不会影响 Campus Assistant 独立账户，也不会注销系统浏览器中的学校会话。",
        confirmLabel="退出认证",panel=panel,ink=ink,muted=muted,confirmInk=danger,
        onDismiss={confirmClear=false},onConfirm={confirmClear=false;onForget()})
}

@Composable internal fun SchoolSelectionPage(
    letter:Char?,schools:List<CampusSchool>,selected:CampusSchool,authenticated:Boolean,busy:Boolean,panel:Color,outline:Color,ink:Color,muted:Color,
    onSelect:(String,Boolean)->Unit
) {
    var pending by remember { mutableStateOf<CampusSchool?>(null) }
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        if(letter!=null) Text(letter.toString(),fontSize=14.sp,color=muted,modifier=Modifier.padding(start=SettingsCapsule.horizontal))
        AccountCard(panel,outline) {
            schools.forEachIndexed { i,school ->
                if(i>0) HorizontalDivider(Modifier.padding(horizontal=16.dp),color=outline)
                Row(Modifier.fillMaxWidth().settingsRowHeight()
                    .campusClickable(enabled=!busy,role=Role.Button) {
                        if(authenticated && school.id!=selected.id) pending=school else onSelect(school.id,false)
                    }.padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),verticalAlignment=Alignment.CenterVertically) {
                    if(CampusSchools.isSelected(school.id)) {
                        val emblem=if(school.id=="tust") R.drawable.school_emblem_tust else R.drawable.school_emblem_bupt
                        if(school.id=="tust") Icon(painterResource(emblem),null,tint=Color(0xFF17366A),
                            modifier=Modifier.size(29.dp).clip(CircleShape).background(Color.White).padding(1.dp))
                        else Image(painterResource(emblem),null,modifier=Modifier.size(29.dp).clip(CircleShape).background(Color.White))
                        Spacer(Modifier.width(12.dp))
                    }
                    Text(school.name,Modifier.weight(1f),fontSize=16.sp,color=ink)
                    if(selected.id==school.id) Icon(Icons.Default.Check,"已选中",tint=ink,modifier=Modifier.size(24.dp))
                }
            }
        }
    }
    pending?.let { school ->
        val danger=if(MaterialTheme.colorScheme.background==CampusPalette.darkBackground) Color(0xFFFF6969) else Color(0xFFCC3434)
        SchoolConfirmationCard(title="退出认证并更换学校？",
            message=if(school.id=="none") "取消学校选择将退出当前学校认证。是否继续？" else "切换至"+school.name+"将退出当前学校认证。是否继续？",
            confirmLabel="退出并切换",panel=panel,ink=ink,muted=muted,confirmInk=danger,
            onDismiss={pending=null},onConfirm={pending=null;onSelect(school.id,true)})
    }
}


@Composable internal fun SchoolConfirmationCard(
    title:String,message:String,confirmLabel:String,panel:Color,ink:Color,muted:Color,confirmInk:Color,
    onDismiss:()->Unit,onConfirm:()->Unit
) {
    val dark=MaterialTheme.colorScheme.background==CampusPalette.darkBackground
    val destructive=confirmInk!=ink
    val confirmFill=if(destructive) Color(0xFFBE2424) else if(dark) Color.White else Color.Black
    val confirmText=if(destructive || !dark) Color.White else Color.Black
    androidx.compose.ui.window.Dialog(onDismissRequest=onDismiss,
        properties=androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false)) {
        Column(Modifier.padding(horizontal=32.dp).widthIn(max=340.dp).fillMaxWidth()
            .campusShadow(CampusElevation.Modal,38.dp).clip(RoundedCornerShape(38.dp))
            .background(if(dark) panel else Color.White).padding(16.dp)) {
            Column(Modifier.padding(horizontal=8.dp,vertical=8.dp)) {
                Text(title,color=ink,fontSize=22.sp,fontWeight=FontWeight.SemiBold)
                Spacer(Modifier.height(14.dp))
                Text(message,color=muted,fontSize=16.sp,lineHeight=25.sp)
            }
            Spacer(Modifier.height(18.dp))
            Button(onClick=onConfirm,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),
                shape=RoundedCornerShape(50),colors=ButtonDefaults.buttonColors(containerColor=confirmFill,contentColor=confirmText),
                interactionSource=rememberCampusPressSource()) {
                Text(confirmLabel,fontSize=16.sp,fontWeight=FontWeight.SemiBold)
            }
            Spacer(Modifier.height(12.dp))
            Button(onClick=onDismiss,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),
                shape=RoundedCornerShape(50),colors=ButtonDefaults.buttonColors(
                    containerColor=if(dark) Color(0xFF424242) else Color(0xFFF2F2F2),contentColor=ink),
                interactionSource=rememberCampusPressSource()) {
                Text("取消",fontSize=16.sp,fontWeight=FontWeight.SemiBold)
            }
        }
    }
}
