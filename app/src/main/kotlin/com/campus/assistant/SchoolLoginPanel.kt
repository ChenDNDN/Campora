package com.campus.assistant

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable internal fun SchoolLoginPanel(vm:CampusViewModel,identity:SchoolIdentity?,sessionState:String,
    busy:Boolean,status:String,panel:Color,ink:Color,muted:Color,open:(String)->Unit,
    forceEditing:Boolean=false,prefillAccount:Boolean=false,onOpenAccount:()->Unit={}) {
    val challenge by vm.schoolChallenge.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(forceEditing || identity==null) }
    var account by remember { mutableStateOf(if(prefillAccount) identity?.studentId.orEmpty() else "") }
    var password by remember { mutableStateOf("") }
    var captcha by remember { mutableStateOf("") }
    val initialIdentity=remember { identity }
    LaunchedEffect(identity) { if(identity!=null && (!forceEditing || identity!=initialIdentity)) { editing=false;password="";captcha="" } }
    LaunchedEffect(Unit) { if(editing && challenge==null && !busy) vm.prepareSchoolLogin() }
    DisposableEffect(Unit) { onDispose { password="";captcha="" } }
    Column(Modifier.fillMaxWidth().campusShadow(CampusElevation.Content,28.dp)
        .clip(RoundedCornerShape(28.dp)).background(panel).padding(20.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("北京邮电大学统一身份认证",fontSize=20.sp,fontWeight=FontWeight.Medium,color=ink)
        Text(sessionState,color=muted,fontSize=14.sp)
        identity?.let {
            Text("姓名："+it.name,color=ink)
            Text("学工号："+it.studentId,color=ink)
            Text("上次校验："+java.text.DateFormat.getDateTimeInstance().format(java.util.Date(it.verifiedAt)),fontSize=13.sp,color=muted)
        }
        if(editing) {
            OutlinedTextField(account,{account=it},label={Text("学工号")},singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth())
            OutlinedTextField(password,{password=it},label={Text("学校密码")},singleLine=true,enabled=!busy,
                visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),modifier=Modifier.fillMaxWidth())
            OutlinedButton(enabled=!busy,onClick={captcha="";vm.prepareSchoolLogin()},interactionSource=rememberCampusPressSource()) { Text(if(challenge==null) "加载学校认证" else "重新加载认证页面") }
            challenge?.image?.let { bitmap ->
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    Image(bitmap.asImageBitmap(),"学校验证码",modifier=Modifier.width(120.dp).height(48.dp))
                    TextButton(enabled=!busy,onClick={captcha="";vm.prepareSchoolLogin()},interactionSource=rememberCampusPressSource()) { Text("刷新验证码") }
                }
                OutlinedTextField(captcha,{captcha=it},label={Text("手动输入验证码")},singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth())
            }
            Button(enabled=!busy && challenge!=null && account.isNotBlank() && password.isNotEmpty() &&
                (challenge?.captchaId==null || captcha.isNotBlank()),onClick={
                    vm.submitSchoolLogin(account,password,captcha);password="";captcha=""
                },interactionSource=rememberCampusPressSource()) { Text("认证本人账户") }
            if(identity!=null) TextButton(enabled=!busy,onClick={editing=false;password="";captcha=""},interactionSource=rememberCampusPressSource()) { Text("取消切换") }
        } else {
            OutlinedButton(enabled=!busy,onClick=onOpenAccount,interactionSource=rememberCampusPressSource()) { Text("查看账户") }
            OutlinedButton(enabled=!busy,onClick={editing=true;account="";password="";captcha="";vm.prepareSchoolLogin()},interactionSource=rememberCampusPressSource()) { Text("重新认证 / 切换账号") }
        }
        if(identity!=null && TeachingCloud.configured) OutlinedButton(enabled=!busy,onClick={vm.refreshSchoolSession()},interactionSource=rememberCampusPressSource()) { Text("刷新教学云会话") }
        if(busy) CircularProgressIndicator(Modifier.size(24.dp))
        if(status.isNotBlank()) {
            androidx.compose.foundation.text.selection.SelectionContainer { Text(status,color=muted,fontSize=14.sp) }
        }
        if(!TeachingCloud.configured) Text("当前为 CAS 基础身份认证模式。教学云长期会话需要已授权的 OAuth 客户端配置。",color=muted,fontSize=13.sp)
        if(SchoolCas.configured) OutlinedButton(enabled=!busy,onClick={vm.beginSchoolAuth(launchBrowser=open)},interactionSource=rememberCampusPressSource()) { Text("官方浏览器认证") }
        OutlinedButton(onClick={open("https://ucloud.bupt.edu.cn/")},interactionSource=rememberCampusPressSource()) { Text("打开官方教学云（双因素认证）") }
        if(identity!=null) TextButton(enabled=!busy,onClick={vm.forgetSchoolIdentity();editing=true;password="";captcha=""},interactionSource=rememberCampusPressSource()) { Text("退出并清除本机会话") }
    }
}
