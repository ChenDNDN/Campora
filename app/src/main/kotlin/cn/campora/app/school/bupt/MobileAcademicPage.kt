package cn.campora.app.school.bupt

import cn.campora.app.*

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import cn.campora.app.design.*
import cn.campora.app.feature.account.*
import cn.campora.app.school.*

@Composable private fun AcademicToggle(label:String,checked:Boolean,enabled:Boolean,panel:Color,outline:Color,ink:Color,onChange:(Boolean)->Unit) {
    Row(Modifier.fillMaxWidth().settingsCapsule(panel).settingsRowHeight()
        .toggleable(checked,enabled=enabled,role=Role.Switch,interactionSource=rememberCampusPressSource(),
            indication=LocalIndication.current,onValueChange=onChange)
        .padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),
        verticalAlignment=Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f),fontSize=16.sp,color=ink)
        CampusToggle(checked)
    }
}

@Composable internal fun MobileAcademicPage(
    repo:MobileAcademicRepository,account:String,campus:String,bg:Color,panel:Color,outline:Color,ink:Color,muted:Color,
    school:CampusSchool?=null,hideHeader:Boolean=false
) {
    val state by repo.state.collectAsStateWithLifecycle()
    var password by remember(account) { mutableStateOf("") }
    var rememberPassword by remember(account) { mutableStateOf(false) }
    var passwordDialog by remember(account) { mutableStateOf(false) }
    var savedInput by remember(account) { mutableStateOf("") }
    var confirmAction by remember(account) { mutableStateOf("") }
    val focus=LocalFocusManager.current
    val keyboard=LocalSoftwareKeyboardController.current
    val dark=bg==CampusPalette.darkBackground
    val fill=if(dark) CampusPalette.darkControl else Color.White
    val buttonInk=if(dark) Color.Black else Color.White
    var wasBusy by remember { mutableStateOf(false) }
    var connectFailed by remember { mutableStateOf(false) }
    LaunchedEffect(state.busy, state.loginSucceeded, state.connected) {
        if (state.busy) {
            wasBusy = true
            connectFailed = false
        } else if (wasBusy) {
            wasBusy = false
            if (!state.loginSucceeded && !state.connected) {
                connectFailed = true
            }
        }
    }
    LaunchedEffect(connectFailed) {
        if (connectFailed) {
            kotlinx.coroutines.delay(950L)
            connectFailed = false
        }
    }
    val ready=state.account==account && !state.busy && !state.loginSucceeded && !connectFailed
    val canConnect=ready && password.isNotBlank()
    val connect:()->Unit={
        if(canConnect) {
            val entered=password;password=""
            focus.clearFocus();keyboard?.hide()
            repo.connect(account,entered,campus,rememberPassword)
        }
    }
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        if(school!=null) {
            SchoolIdentityHeader(school,panel,ink,invisible=hideHeader)
        }
        if(!state.connected || state.account!=account) {
            SchoolCredentialField(password,{password=it},"教务密码",true,ready,fill,outline,ink,muted,connect)
            AcademicToggle("保存教务密码",rememberPassword,ready,panel,outline,ink) { rememberPassword=it }
            CampusHintNote("可选。密码仅加密保存在本机，登录过期时自动重新连接。",color=muted,modifier=Modifier.padding(horizontal=8.dp))
            CampusActionSpinnerButton(
                idleLabel="连接移动教务",
                busyLabel="连接中",
                busy=state.busy,
                succeeded=state.loginSucceeded,
                failed=connectFailed,
                enabled=canConnect,
                containerColor=ink,
                contentColor=buttonInk,
                onClick=connect
            )
            if(state.savedPassword && state.account==account) {
                OutlinedButton(
                    interactionSource=rememberCampusPressSource(),
                    enabled=ready,
                    onClick={repo.refresh(campus)},
                    modifier=Modifier.campusPrimaryButtonSize(),
                    shape=RoundedCornerShape(50),
                    contentPadding=SchoolAuthButtonContentPadding
                ) { CampusCenteredButtonText("使用已保存密码重试") }
                TextButton(interactionSource=rememberCampusPressSource(),enabled=ready,onClick={confirmAction="forget_password"}) { Text("删除已保存密码") }
            }
        } else {
            AcademicToggle("自动刷新",state.autoRefresh,ready,panel,outline,ink,repo::setAutoRefresh)
            Column(Modifier.fillMaxWidth().settingsCapsule(panel)) {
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
                        Text(when { active->"刷新中";failed->"刷新失败";done->"已更新";else->"" },fontSize=13.sp,color=muted)
                        Spacer(Modifier.width(8.dp))
                        if(active) CircularProgressIndicator(Modifier.size(17.dp),color=ink,strokeWidth=2.dp)
                        else Icon(Icons.Default.Refresh,"刷新"+kind.label,tint=muted,modifier=Modifier.size(22.dp))
                    }
                }
            }
            Button(
                interactionSource=rememberCampusPressSource(),
                enabled=ready,
                onClick={repo.refresh(campus)},
                modifier=Modifier.campusPrimaryButtonSize(),
                shape=RoundedCornerShape(50),
                contentPadding=SchoolAuthButtonContentPadding,
                colors=ButtonDefaults.buttonColors(containerColor=ink,contentColor=buttonInk)
            ) { CampusCenteredButtonText(if(state.busy) "刷新中" else "刷新全部") }
            AcademicToggle("保存教务密码",state.savedPassword,ready,panel,outline,ink) {
                if(it) { savedInput="";passwordDialog=true } else confirmAction="forget_password"
            }
            AccountActionButton("断开移动教务",ready,destructive=true) { confirmAction="disconnect" }
        }
        val showStatus = state.account==account && state.status.isNotBlank() && !state.busy &&
            state.status!="刷新中" && state.status!="连接中"
        if(showStatus) Text(state.status,color=muted,fontSize=14.sp)
    }
    if(confirmAction.isNotEmpty()) {
        val action=confirmAction
        SchoolConfirmationCard(
            title=if(action=="disconnect") "断开移动教务？" else "删除已保存的教务密码？",
            message=if(action=="disconnect") "断开后将清除当前教务连接状态，已同步的本地课表与成绩不受影响。"
                else "删除后将不再自动续期，登录过期时需要手动输入教务密码。",
            confirmLabel=if(action=="disconnect") "确认断开" else "确认删除",
            panel=panel,ink=ink,muted=muted,confirmInk=CampusDanger,
            onDismiss={confirmAction=""},
            onConfirm={
                confirmAction=""
                if(action=="disconnect") repo.requestDisconnect() else repo.forgetPassword()
            }
        )
    }
    if(passwordDialog) Dialog(
        onDismissRequest={savedInput="";passwordDialog=false},
        properties=DialogProperties(usePlatformDefaultWidth=false)
    ) {
        val canSave=ready && savedInput.isNotBlank()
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
            Text("保存教务密码",color=ink,fontSize=19.sp,fontWeight=FontWeight.SemiBold)
            Text("再次验证密码后仅加密保存在本机，登录过期时自动重新连接。",color=muted,fontSize=13.5.sp,lineHeight=20.sp)
            SchoolCredentialField(savedInput,{savedInput=it},"教务密码",true,ready,fill,outline,ink,muted) {
                if(canSave) {
                    val entered=savedInput;savedInput="";passwordDialog=false;repo.savePassword(entered)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top=4.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(50))
                        .background(CampusPalette.control(dark))
                        .campusClickable(role=Role.Button) { savedInput="";passwordDialog=false },
                    contentAlignment=Alignment.Center
                ) { Text("取消",fontSize=15.sp,fontWeight=FontWeight.Medium,color=ink) }
                Box(
                    Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(50))
                        .background(if(canSave) CampusPalette.accent(dark) else CampusPalette.accent(dark).copy(alpha=.35f))
                        .campusClickable(enabled=canSave,role=Role.Button) {
                            val entered=savedInput;savedInput="";passwordDialog=false;repo.savePassword(entered)
                        },
                    contentAlignment=Alignment.Center
                ) { Text("验证并保存",fontSize=15.sp,fontWeight=FontWeight.SemiBold,color=CampusPalette.onAccent(dark)) }
            }
        }
    }
}
