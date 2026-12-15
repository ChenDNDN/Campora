package cn.campora.app

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.campora.app.school.tust.TustMethod

/** Fixed external label; never floats or cuts into the capsule border. */
@Composable internal fun SchoolCredentialField(value:String,onChange:(String)->Unit,label:String,
    password:Boolean,enabled:Boolean,fill:Color,outline:Color,ink:Color,muted:Color,onAction:()->Unit) {
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
    Text(label,Modifier.padding(start=20.dp),fontSize=16.sp,color=muted)
    OutlinedTextField(value=value,onValueChange=onChange,singleLine=true,enabled=enabled,
        modifier=Modifier.fillMaxWidth().settingsRowHeight().semantics { contentDescription=label },
        textStyle=LocalTextStyle.current.copy(fontSize=16.sp),
        shape=RoundedCornerShape(50),
        colors=OutlinedTextFieldDefaults.colors(
            focusedContainerColor=fill,unfocusedContainerColor=fill,disabledContainerColor=fill,
            focusedBorderColor=muted,unfocusedBorderColor=outline,disabledBorderColor=outline,
            focusedLabelColor=muted,unfocusedLabelColor=muted,disabledLabelColor=muted,
            focusedTextColor=ink,unfocusedTextColor=ink,disabledTextColor=muted,cursorColor=ink),
        visualTransformation=if(password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions=KeyboardOptions(keyboardType=if(password) KeyboardType.Password else KeyboardType.Text,
            imeAction=if(password) ImeAction.Done else ImeAction.Next),
        keyboardActions=if(password) KeyboardActions(onDone={onAction()}) else KeyboardActions(onNext={onAction()}))
    }
}

internal class SchoolLoginDraft {
    val account=mutableStateOf("")
    val password=mutableStateOf("")
    val smsCode=mutableStateOf("")
    val rememberPassword=mutableStateOf(false)
}
@Composable internal fun SchoolLoginPanel(vm:CampusViewModel,school:CampusSchool,busy:Boolean,succeeded:Boolean,status:String,
    bg:Color,outline:Color,ink:Color,muted:Color,tustSms:Boolean=false,tustMethod:TustMethod?=null,draft:SchoolLoginDraft,hideHeader:Boolean=false) {
    var account by draft.account
    var password by draft.password
    var smsCode by draft.smsCode
    var rememberPassword by draft.rememberPassword
    val smsStep=school.id=="tust" && tustSms
    val focus=LocalFocusManager.current
    val keyboard=LocalSoftwareKeyboardController.current
    val dark=bg==CampusPalette.darkBackground
    val panel=CampusPalette.panel(dark)
    val fill=if(dark) CampusPalette.darkControl else Color.White
    val buttonInk=if(dark) Color.Black else Color.White
    val canSubmit=!busy && !succeeded && if(smsStep) tustMethod?.validCode(smsCode)==true else account.isNotBlank() && password.isNotEmpty()
    fun submit() {
        if(!canSubmit) return
        focus.clearFocus(force=true);keyboard?.hide()
        if(smsStep) { vm.submitTustSms(smsCode);smsCode="" }
        else { vm.submitSchoolLogin(account,password,rememberPassword=school.id=="bupt" && rememberPassword);password="" }
    }
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(22.dp)) {
        SchoolIdentityHeader(school,fill,ink,invisible=hideHeader)
        if(smsStep) {
            val otp=tustMethod==TustMethod.OTP
            val methodLabel=tustMethod?.label?:"验证码"
            Text("学校要求二次认证，请输入"+methodLabel+"。验证通过后，应用将自动请求信任本设备。",color=muted,fontSize=14.sp)
            OutlinedTextField(smsCode,{smsCode=it.filter { c -> if(otp) c in '0'..'9' else c.isLetterOrDigit() }.take(if(otp) 6 else 12)},singleLine=true,
                enabled=!busy,modifier=Modifier.fillMaxWidth().settingsRowHeight(),
                label={Text(methodLabel)},shape=RoundedCornerShape(50),
                keyboardOptions=KeyboardOptions(keyboardType=if(otp) KeyboardType.Number else KeyboardType.Text,imeAction=ImeAction.Done),
                keyboardActions=KeyboardActions(onDone={submit()}))
            if(tustMethod?.channel!=null) {
                OutlinedButton(interactionSource=rememberCampusPressSource(),onClick={vm.sendTustSms()},enabled=!busy,modifier=Modifier.schoolAuthButtonSize(),shape=RoundedCornerShape(50)) {
                    Text("获取验证码",fontSize=SchoolAuthButtonTextSize)
                }
            }
            if(status.startsWith("验证码已发送")) Text(status,color=muted,fontSize=13.sp)
            TextButton(interactionSource=rememberCampusPressSource(),onClick={vm.cancelTustChallenge()},enabled=!busy) { Text("返回账号登录") }
        } else {
            SchoolCredentialField(account,{account=it},"学工号",false,!busy,fill,outline,ink,muted) { focus.moveFocus(FocusDirection.Next) }
            SchoolCredentialField(password,{password=it},"密码",true,!busy,fill,outline,ink,muted) { submit() }
            if(school.id=="bupt") {
                Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth().settingsCapsule(panel,outline).settingsRowHeight()
                            .toggleable(value=rememberPassword,enabled=!busy,role=Role.Switch,
                                interactionSource=rememberCampusPressSource(),indication=LocalIndication.current,
                                onValueChange={ rememberPassword=it })
                            .padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),
                        verticalAlignment=Alignment.CenterVertically
                    ) {
                        Text("保存统一认证密码",Modifier.weight(1f),fontSize=16.sp,color=ink)
                        CampusToggle(rememberPassword)
                    }
                    Text(
                        "可选。启用后仅在本机加密保存，用于在 CAS 单点登录或教学云会话失效时自动续期。",
                        fontSize=13.sp,lineHeight=19.sp,color=muted,modifier=Modifier.padding(horizontal=16.dp)
                    )
                }
            }
        }
        val feedback:@Composable (Color)->Unit = { feedbackInk ->
            AnimatedContent(targetState=if(succeeded) 2 else if(busy) 1 else 0,
                transitionSpec={fadeIn(tween(160)) togetherWith fadeOut(tween(100))},
                contentAlignment=Alignment.Center,label="school auth feedback") { state ->
                when(state) {
                    1 -> CircularProgressIndicator(Modifier.size(23.dp),color=feedbackInk,strokeWidth=2.dp)
                    2 -> Canvas(Modifier.size(25.dp).semantics { contentDescription="认证成功" }) {
                        val w=2.dp.toPx()
                        drawCircle(feedbackInk,radius=size.minDimension/2-w/2,style=Stroke(w))
                        drawLine(feedbackInk,Offset(size.width*.27f,size.height*.51f),Offset(size.width*.44f,size.height*.67f),w,StrokeCap.Round)
                        drawLine(feedbackInk,Offset(size.width*.44f,size.height*.67f),Offset(size.width*.74f,size.height*.34f),w,StrokeCap.Round)
                    }
                    else -> Text("认证",fontSize=SchoolAuthButtonTextSize)
                }
            }
        }
        Button(interactionSource=rememberCampusPressSource(),onClick={submit()},enabled=canSubmit,shape=RoundedCornerShape(50),
            modifier=Modifier.schoolAuthButtonSize(),
            colors=ButtonDefaults.buttonColors(containerColor=ink,contentColor=buttonInk,
                disabledContainerColor=if(busy || succeeded) ink else ink.copy(alpha=.28f),
                disabledContentColor=if(busy || succeeded) buttonInk else buttonInk.copy(alpha=.65f)),
            ) {
            feedback(buttonInk)
        }
        val code=schoolErrorCode(status)
        if(code!=null && !busy) {
            Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,
                verticalArrangement=Arrangement.spacedBy(5.dp)) {
                Text("错误码："+code,Modifier.fillMaxWidth(),color=muted,fontSize=14.sp,
                    textAlign=androidx.compose.ui.text.style.TextAlign.Center)
                Text(schoolErrorCatalog.getValue(code),Modifier.fillMaxWidth(),color=muted,fontSize=13.sp,
                    textAlign=androidx.compose.ui.text.style.TextAlign.Center)
                Text("请到页面右上角查看处理建议",Modifier.fillMaxWidth(),color=muted,fontSize=13.sp,
                    textAlign=androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}
