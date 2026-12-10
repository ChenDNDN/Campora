package com.campus.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable private fun AccountCard(panel:Color,outline:Color,content:@Composable ColumnScope.()->Unit) {
    val shape=RoundedCornerShape(24.dp)
    Column(Modifier.fillMaxWidth().campusShadow(CampusElevation.Content,24.dp)
        .clip(shape).background(panel).border(.5.dp,outline,shape),content=content)
}
@Composable private fun AccountValue(label:String,value:String,ink:Color,muted:Color) {
    Row(Modifier.fillMaxWidth().heightIn(min=78.dp).padding(horizontal=18.dp,vertical=16.dp),
        verticalAlignment=Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f),fontSize=17.sp,color=ink)
        Spacer(Modifier.width(12.dp))
        Text(value,Modifier.weight(1f),fontSize=17.sp,color=if(value=="未认证") muted else ink,textAlign=TextAlign.End)
    }
}
@Composable private fun AccountAction(label:String,ink:Color,muted:Color,enabled:Boolean=true,onClick:()->Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min=66.dp).campusClickable(enabled=enabled,role=Role.Button,onClick=onClick)
        .padding(horizontal=16.dp,vertical=16.dp),verticalAlignment=Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f),fontSize=17.sp,color=if(enabled) ink else muted)
        Icon(Icons.Default.KeyboardArrowRight,null,tint=muted,modifier=Modifier.size(23.dp))
    }
}

@Composable internal fun SchoolAccountPage(
    school:CampusSchool,identity:SchoolIdentity?,sessionState:String,busy:Boolean,status:String,
    panel:Color,outline:Color,ink:Color,muted:Color,
    onVerify:()->Unit,onSwitchAccount:()->Unit,onSwitchSchool:()->Unit,onOpenCloud:()->Unit,onForget:()->Unit
) {
    var confirmClear by remember { mutableStateOf(false) }
    val danger=if(MaterialTheme.colorScheme.background==CampusPalette.darkBackground) Color(0xFFFF6969) else Color(0xFFCC3434)
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(top=8.dp,bottom=10.dp),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(82.dp).clip(CircleShape).background(panel),contentAlignment=Alignment.Center) {
                Icon(Icons.Default.Person,null,tint=ink,modifier=Modifier.size(46.dp))
            }
            Text(school.name,fontSize=26.sp,fontWeight=FontWeight.SemiBold,color=ink,textAlign=TextAlign.Center)
            Text(if(identity==null) "尚未认证" else if(sessionState=="身份已记录") "学校身份已校验（本机记录）" else sessionState,
                fontSize=15.sp,color=muted,textAlign=TextAlign.Center)
            if(busy) CircularProgressIndicator(Modifier.size(22.dp))
        }
        AccountCard(panel,outline) {
            AccountValue("姓名",identity?.name?:"未认证",ink,muted)
            HorizontalDivider(Modifier.padding(horizontal=18.dp),color=outline)
            AccountValue("学号",identity?.let { maskedSchoolId(it.studentId) }?:"未认证",ink,muted)
            HorizontalDivider(Modifier.padding(horizontal=18.dp),color=outline)
            AccountValue("身份记录",if(identity!=null) "已加密保存" else "未认证",ink,muted)
        }
        AccountCard(panel,outline) {
            AccountAction(if(identity==null) "学校统一身份认证" else "重新校验身份",ink,muted,!busy,onVerify)
            HorizontalDivider(Modifier.padding(horizontal=16.dp),color=outline)
            AccountAction("切换账号",ink,muted,!busy,onSwitchAccount)
            HorizontalDivider(Modifier.padding(horizontal=16.dp),color=outline)
            AccountAction("更换学校",ink,muted,!busy,onSwitchSchool)
            HorizontalDivider(Modifier.padding(horizontal=16.dp),color=outline)
            AccountAction("打开学校官方教学云",ink,muted,true,onOpenCloud)
        }
        if(identity!=null) {
            val shape=RoundedCornerShape(32.dp)
            Box(Modifier.fillMaxWidth().heightIn(min=56.dp).campusShadow(CampusElevation.Content,32.dp)
                .clip(shape).background(panel).border(.5.dp,outline,shape)
                .campusClickable(enabled=!busy,role=Role.Button){confirmClear=true}.padding(16.dp),
                contentAlignment=Alignment.Center) {
                Text("清除本机认证记录",fontSize=17.sp,color=if(busy) muted else danger)
            }
            Text("本机身份记录不代表学校在线会话仍然有效。",fontSize=13.sp,color=muted,
                modifier=Modifier.padding(horizontal=8.dp))
        }
        if(status.isNotBlank()) androidx.compose.foundation.text.selection.SelectionContainer {
            Text(status,fontSize=13.sp,color=muted,modifier=Modifier.padding(horizontal=8.dp))
        }
    }
    if(confirmClear) AlertDialog(onDismissRequest={confirmClear=false},
        title={Text("清除本机认证记录？")},
        text={Text("将移除本机加密保存的身份和会话凭据，不会删除学校账号，也不会清除浏览器中的学校会话。")},
        confirmButton={TextButton(onClick={confirmClear=false;onForget()},interactionSource=rememberCampusPressSource()) { Text("清除",color=danger) }},
        dismissButton={TextButton(onClick={confirmClear=false},interactionSource=rememberCampusPressSource()) { Text("取消") }})
}

@Composable internal fun SchoolSelectionPage(
    selected:CampusSchool,panel:Color,outline:Color,ink:Color,muted:Color,onSelect:(String)->Unit
) {
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        Text("选择学校",fontSize=22.sp,fontWeight=FontWeight.SemiBold,color=ink,modifier=Modifier.padding(horizontal=8.dp))
        AccountCard(panel,outline) {
            CampusSchools.supported.forEachIndexed { i,school ->
                if(i>0) HorizontalDivider(Modifier.padding(horizontal=16.dp),color=outline)
                Row(Modifier.fillMaxWidth().heightIn(min=72.dp).campusClickable(role=Role.Button){onSelect(school.id)}
                    .padding(horizontal=18.dp,vertical=14.dp),verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        Text(school.name,fontSize=18.sp,color=ink)
                        if(selected.id==school.id) Text("当前学校",fontSize=13.sp,color=muted)
                    }
                    if(selected.id==school.id) Icon(Icons.Default.Check,"已选中",tint=ink,modifier=Modifier.size(24.dp))
                }
            }
        }
        Text("目前仅支持北京邮电大学。",fontSize=14.sp,color=muted,modifier=Modifier.padding(horizontal=8.dp))
    }
}
