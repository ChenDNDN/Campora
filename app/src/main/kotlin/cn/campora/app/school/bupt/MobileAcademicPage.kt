package cn.campora.app.school.bupt

import cn.campora.app.*

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable private fun AcademicToggle(label:String,checked:Boolean,enabled:Boolean,panel:Color,outline:Color,ink:Color,onChange:(Boolean)->Unit) {
    Row(Modifier.fillMaxWidth().settingsCapsule(panel,outline).settingsRowHeight()
        .toggleable(checked,enabled=enabled,role=Role.Switch,interactionSource=rememberCampusPressSource(),
            indication=LocalIndication.current,onValueChange=onChange)
        .padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),
        verticalAlignment=Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f),fontSize=16.sp,color=ink)
        CampusToggle(checked)
    }
}

@Composable internal fun MobileAcademicPage(repo:MobileAcademicRepository,account:String,campus:String,bg:Color,panel:Color,outline:Color,ink:Color,muted:Color) {
    val state by repo.state.collectAsStateWithLifecycle()
    var password by remember(account) { mutableStateOf("") }
    var rememberPassword by remember(account) { mutableStateOf(false) }
    var passwordDialog by remember(account) { mutableStateOf(false) }
    var savedInput by remember(account) { mutableStateOf("") }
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
            repo.connect(account,entered,campus,rememberPassword)
        }
    }
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        if(!state.connected || state.account!=account) {
            SchoolCredentialField(password,{password=it},"教务密码",true,ready,fill,outline,ink,muted,connect)
            AcademicToggle("保存教务密码",rememberPassword,ready,panel,outline,ink) { rememberPassword=it }
            Text("可选。启用后仅在本机加密保存，用于会话失效时自动重新登录。",fontSize=13.sp,color=muted)
            Button(interactionSource=rememberCampusPressSource(),enabled=canConnect,onClick=connect,
                modifier=Modifier.schoolAuthButtonSize(),shape=RoundedCornerShape(50),
                colors=ButtonDefaults.buttonColors(containerColor=ink,contentColor=buttonInk,
                    disabledContainerColor=if(state.busy) ink else ink.copy(alpha=.35f),
                    disabledContentColor=if(state.busy) buttonInk else buttonInk.copy(alpha=.65f))) {
                if(state.busy) CircularProgressIndicator(Modifier.size(20.dp),color=buttonInk,strokeWidth=2.dp)
                else Text("连接移动教务",fontSize=SchoolAuthButtonTextSize)
            }
            if(state.savedPassword && state.account==account) {
                OutlinedButton(interactionSource=rememberCampusPressSource(),enabled=ready,onClick={repo.refresh(campus)},modifier=Modifier.schoolAuthButtonSize(),shape=RoundedCornerShape(50)) { Text("使用已保存密码重试") }
                TextButton(interactionSource=rememberCampusPressSource(),enabled=ready,onClick=repo::forgetPassword) { Text("删除已保存密码") }
            }
        } else {
            AcademicToggle("自动刷新",state.autoRefresh,ready,panel,outline,ink,repo::setAutoRefresh)
            Column(Modifier.fillMaxWidth().settingsCapsule(panel,outline)) {
                MobileQuery.entries.forEachIndexed { i,kind ->
                    if(i>0) SettingsCapsuleDivider()
                    Row(Modifier.fillMaxWidth().settingsRowHeight().campusClickable(enabled=ready) {
                        repo.query(kind,"",campus)
                    }.padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),
                        verticalAlignment=Alignment.CenterVertically) {
                        Text(kind.label,Modifier.weight(1f),color=ink,fontSize=16.sp)
                        val active=kind in state.activeQueries
                        val failed=kind in state.failedQueries
                        val done=kind in state.completedQueries
                        Text(when { active->"刷新中";failed->"刷新失败";done->"刷新完成";else->"" },fontSize=13.sp,color=muted)
                        Spacer(Modifier.width(8.dp))
                        if(active) CircularProgressIndicator(Modifier.size(17.dp),color=ink,strokeWidth=2.dp)
                        else Icon(Icons.Default.Refresh,"刷新"+kind.label,tint=muted,modifier=Modifier.size(22.dp))
                    }
                }
            }
            Button(interactionSource=rememberCampusPressSource(),enabled=ready,onClick={repo.refresh(campus)},
                modifier=Modifier.schoolAuthButtonSize(),shape=RoundedCornerShape(50),
                colors=ButtonDefaults.buttonColors(containerColor=ink,contentColor=buttonInk)) { Text(if(state.busy) "刷新中" else "刷新全部",fontSize=SchoolAuthButtonTextSize) }
            AcademicToggle("保存教务密码",state.savedPassword,ready,panel,outline,ink) {
                if(it) { savedInput="";passwordDialog=true } else repo.forgetPassword()
            }
            AccountActionButton("断开移动教务",ready,destructive=true,onClick=repo::requestDisconnect)
        }
        if(state.account==account && state.status.isNotBlank()) Text(state.status,color=muted,fontSize=14.sp)
    }
    if(passwordDialog) Dialog(
        onDismissRequest={savedInput="";passwordDialog=false},
        properties=DialogProperties(usePlatformDefaultWidth=false)
    ) {
        val canSave=ready && savedInput.isNotBlank()
        Column(
            Modifier.padding(horizontal=32.dp).widthIn(max=340.dp).fillMaxWidth()
                .campusShadow(CampusElevation.Modal,38.dp).clip(RoundedCornerShape(38.dp))
                .background(if(dark) panel else Color.White).padding(18.dp)
        ) {
            Column(Modifier.padding(horizontal=6.dp,vertical=6.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Text("保存教务密码",color=ink,fontSize=21.sp,fontWeight=FontWeight.SemiBold)
                Text("再次验证密码后加密保存，仅用于本机自动重新登录。",color=muted,fontSize=15.sp,lineHeight=22.sp)
                Spacer(Modifier.height(2.dp))
                SchoolCredentialField(savedInput,{savedInput=it},"教务密码",true,ready,fill,outline,ink,muted) {
                    if(canSave) {
                        val entered=savedInput;savedInput="";passwordDialog=false;repo.savePassword(entered)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick={
                    val entered=savedInput;savedInput="";passwordDialog=false;repo.savePassword(entered)
                },
                enabled=canSave,
                modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),
                shape=RoundedCornerShape(50),
                colors=ButtonDefaults.buttonColors(containerColor=ink,contentColor=buttonInk),
                interactionSource=rememberCampusPressSource()
            ) {
                Text("验证并保存",fontSize=16.sp,fontWeight=FontWeight.SemiBold)
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick={savedInput="";passwordDialog=false},
                modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),
                shape=RoundedCornerShape(50),
                colors=ButtonDefaults.buttonColors(
                    containerColor=CampusPalette.control(dark),contentColor=ink
                ),
                interactionSource=rememberCampusPressSource()
            ) {
                Text("取消",fontSize=16.sp,fontWeight=FontWeight.SemiBold)
            }
        }
    }
}
