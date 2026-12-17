package cn.campora.app.school

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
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
import cn.campora.app.data.*
import cn.campora.app.design.*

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
                OutlinedButton(
                    interactionSource=rememberCampusPressSource(),
                    onClick={vm.sendTustSms()},
                    enabled=!busy,
                    modifier=Modifier.schoolAuthButtonSize(),
                    shape=RoundedCornerShape(50),
                    contentPadding=SchoolAuthButtonContentPadding
                ) {
                    CampusCenteredButtonText("获取验证码")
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
                    CampusHintNote(
                        "可选。启用后仅在本机加密保存，用于在 CAS 单点登录或教学云会话失效时自动续期。",
                        color=muted,modifier=Modifier.padding(horizontal=16.dp)
                    )
                }
            }
        }
        CampusActionSpinnerButton(
            idleLabel="认证",
            busyLabel="认证中",
            busy=busy,
            succeeded=succeeded,
            enabled=canSubmit,
            containerColor=ink,
            contentColor=buttonInk,
            onClick={ submit() }
        )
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

/** Flagship custom spinning ring + progress text + animated checkmark button shared by
 *  Unified Identity Auth and Mobile Academic connection. */
@Composable internal fun CampusActionSpinnerButton(
    idleLabel:String,
    busyLabel:String,
    busy:Boolean,
    succeeded:Boolean,
    enabled:Boolean,
    containerColor:Color,
    contentColor:Color,
    onClick:()->Unit,
    modifier:Modifier=Modifier
) {
    val tapFeedback=rememberCampusTapFeedback()
    LaunchedEffect(succeeded) {
        if(succeeded) tapFeedback()
    }
    Button(
        interactionSource=rememberCampusPressSource(),
        onClick=onClick,
        enabled=enabled,
        shape=RoundedCornerShape(50),
        modifier=modifier.schoolAuthButtonSize(),
        contentPadding=SchoolAuthButtonContentPadding,
        colors=ButtonDefaults.buttonColors(
            containerColor=containerColor,
            contentColor=contentColor,
            disabledContainerColor=if(busy || succeeded) containerColor else containerColor.copy(alpha=.28f),
            disabledContentColor=if(busy || succeeded) contentColor else contentColor.copy(alpha=.65f)
        )
    ) {
        Box(
            Modifier.fillMaxWidth().defaultMinSize(minHeight=SettingsCapsule.smallHeight),
            contentAlignment=Alignment.Center
        ) {
            AnimatedContent(
                targetState=if(succeeded) 2 else if(busy) 1 else 0,
                modifier=Modifier.fillMaxWidth(),
                transitionSpec={
                    ((fadeIn(tween(180)) + scaleIn(initialScale=.94f,animationSpec=tween(180))) togetherWith fadeOut(tween(110)))
                        .using(SizeTransform(clip=false))
                },
                contentAlignment=Alignment.Center,
                label="campus action spinner"
            ) { state ->
                when(state) {
                    1 -> {
                        val transition=rememberInfiniteTransition(label="ringSpin")
                        val angle by transition.animateFloat(
                            initialValue=0f,targetValue=360f,
                            animationSpec=infiniteRepeatable(tween(860,easing=LinearEasing)),
                            label="ringAngle"
                        )
                        Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
                            Row(
                                verticalAlignment=Alignment.CenterVertically,
                                horizontalArrangement=Arrangement.spacedBy(10.dp)
                            ) {
                                Canvas(Modifier.requiredSize(20.dp)) {
                                    val strokeW=2.2.dp.toPx()
                                    val inset=strokeW/2f
                                    val arcSize=Size(size.width-strokeW,size.height-strokeW)
                                    drawCircle(contentColor.copy(alpha=.18f),radius=size.minDimension/2f-inset,style=Stroke(strokeW))
                                    rotate(angle) {
                                        drawArc(
                                            brush=Brush.sweepGradient(
                                                0f to contentColor.copy(alpha=0f),
                                                0.25f to contentColor.copy(alpha=.35f),
                                                0.85f to contentColor,
                                                1f to contentColor
                                            ),
                                            startAngle=0f,
                                            sweepAngle=275f,
                                            useCenter=false,
                                            topLeft=Offset(inset,inset),
                                            size=arcSize,
                                            style=Stroke(strokeW,cap=StrokeCap.Round)
                                        )
                                    }
                                }
                                CampusCenteredButtonText(busyLabel,fontSize=16.sp,color=contentColor)
                            }
                        }
                    }
                    2 -> {
                        val progress=remember { Animatable(0f) }
                        LaunchedEffect(Unit) {
                            progress.animateTo(1f,tween(360,easing=FastOutSlowInEasing))
                        }
                        Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
                            Canvas(Modifier.requiredSize(24.dp).semantics { contentDescription="操作成功" }) {
                                val w=2.2.dp.toPx()
                                val p=progress.value
                                val circleP=(p/0.55f).coerceIn(0f,1f)
                                val tickP=((p-0.45f)/0.55f).coerceIn(0f,1f)
                                drawArc(
                                    color=contentColor,
                                    startAngle=-90f,
                                    sweepAngle=360f*circleP,
                                    useCenter=false,
                                    topLeft=Offset(w/2f,w/2f),
                                    size=Size(size.width-w,size.height-w),
                                    style=Stroke(w,cap=StrokeCap.Round)
                                )
                                if(tickP>0f) {
                                    val p1=Offset(size.width*.28f,size.height*.52f)
                                    val p2=Offset(size.width*.44f,size.height*.67f)
                                    val p3=Offset(size.width*.73f,size.height*.36f)
                                    val leg1=(tickP/0.45f).coerceIn(0f,1f)
                                    val leg2=((tickP-0.45f)/0.55f).coerceIn(0f,1f)
                                    drawLine(
                                        contentColor,p1,
                                        Offset(p1.x+(p2.x-p1.x)*leg1,p1.y+(p2.y-p1.y)*leg1),
                                        w,StrokeCap.Round
                                    )
                                    if(leg2>0f) {
                                        drawLine(
                                            contentColor,p2,
                                            Offset(p2.x+(p3.x-p2.x)*leg2,p2.y+(p3.y-p2.y)*leg2),
                                            w,StrokeCap.Round
                                        )
                                    }
                                }
                            }
                        }
                    }
                    else -> Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
                        CampusCenteredButtonText(idleLabel)
                    }
                }
            }
        }
    }
}
