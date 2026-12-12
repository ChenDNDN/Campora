package com.campus.assistant

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable internal fun MobileAcademicPage(repo:MobileAcademicRepository,account:String,campus:String,bg:Color,panel:Color,outline:Color,ink:Color,muted:Color) {
    val state by repo.state.collectAsStateWithLifecycle()
    var password by remember(account) { mutableStateOf("") }
    var term by remember(account) { mutableStateOf("") }
    val focus=LocalFocusManager.current
    val keyboard=LocalSoftwareKeyboardController.current
    val dark=bg==CampusPalette.darkBackground
    val fill=if(dark) CampusPalette.darkControl else Color.White
    val buttonInk=if(dark) Color.Black else Color.White
    val ready=state.account==account && !state.busy
    val canConnect=ready && password.isNotBlank()
    val connect:()->Unit={
        if(canConnect) {
            val entered=password;password=""
            focus.clearFocus();keyboard?.hide()
            repo.connect(account,entered,campus)
        }
    }
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        if(!state.connected || state.account!=account) {
            Text("使用已认证的本人学号连接移动教务。密码仅用于本次登录，会话加密保存。",fontSize=14.sp,color=muted)
            SchoolCredentialField(password,{password=it},"教务密码",true,ready,fill,outline,ink,muted,connect)
            Button(enabled=canConnect,onClick=connect,modifier=Modifier.schoolAuthButtonSize(),shape=RoundedCornerShape(50),
                colors=ButtonDefaults.buttonColors(containerColor=ink,contentColor=buttonInk,
                    disabledContainerColor=if(state.busy) ink else ink.copy(alpha=.35f),
                    disabledContentColor=if(state.busy) buttonInk else buttonInk.copy(alpha=.65f))) {
                if(state.busy) CircularProgressIndicator(Modifier.size(20.dp),color=buttonInk,strokeWidth=2.dp)
                else Text("连接移动教务",fontSize=SchoolAuthButtonTextSize)
            }
        } else {
            Text("移动教务已连接",fontSize=18.sp,color=ink)
            Text("查询结果自动显示在课程表、成绩查询、考试安排及空闲教室页面。",fontSize=14.sp,color=muted)
            SchoolCredentialField(term,{term=it},"学期编号（留空使用当前学期）",false,ready,fill,outline,ink,muted) { focus.clearFocus();keyboard?.hide() }
            if(state.terms.isNotEmpty()) Text("可查询学期："+state.terms.joinToString("、"),fontSize=13.sp,color=muted)
            Column(Modifier.fillMaxWidth().settingsCapsule(panel,outline)) {
                MobileQuery.entries.forEachIndexed { i,kind ->
                    if(i>0) HorizontalDivider(color=outline)
                    Row(Modifier.fillMaxWidth().settingsRowHeight().campusClickable(enabled=ready) {
                        focus.clearFocus();keyboard?.hide();repo.query(kind,term,campus)
                    }.padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),verticalAlignment=Alignment.CenterVertically) {
                        Text(kind.label,Modifier.weight(1f),color=ink,fontSize=16.sp)
                        Text("›",color=muted,fontSize=22.sp)
                    }
                }
            }
            Button(enabled=ready,onClick={repo.refresh(campus)},modifier=Modifier.schoolAuthButtonSize(),shape=RoundedCornerShape(50),
                colors=ButtonDefaults.buttonColors(containerColor=ink,contentColor=buttonInk)) { Text("同步全部教务数据",fontSize=SchoolAuthButtonTextSize) }
            OutlinedButton(enabled=ready,onClick=repo::requestDisconnect,modifier=Modifier.schoolAuthButtonSize(),shape=RoundedCornerShape(50)) { Text("断开移动教务") }
            if(state.busy) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).size(24.dp))
        }
        if(state.account==account && state.status.isNotBlank()) Text(state.status,color=muted,fontSize=14.sp)
    }
}
