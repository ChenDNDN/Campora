package com.campus.assistant

import androidx.compose.foundation.layout.*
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

/** Fixed external label; never floats or cuts into the capsule border. */
@Composable private fun SchoolCredentialField(value:String,onChange:(String)->Unit,label:String,
    password:Boolean,enabled:Boolean,fill:Color,outline:Color,ink:Color,muted:Color,onAction:()->Unit) {
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
    Text(label,Modifier.padding(start=20.dp),fontSize=16.sp,color=muted)
    OutlinedTextField(value=value,onValueChange=onChange,singleLine=true,enabled=enabled,
        modifier=Modifier.fillMaxWidth().heightIn(min=SchoolRowHeight).semantics { contentDescription=label },
        textStyle=LocalTextStyle.current.copy(fontSize=17.sp),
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

@Composable internal fun SchoolLoginPanel(vm:CampusViewModel,school:CampusSchool,busy:Boolean,succeeded:Boolean,status:String,
    bg:Color,outline:Color,ink:Color,muted:Color,onSwitchSchool:()->Unit) {
    var account by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val focus=LocalFocusManager.current
    val keyboard=LocalSoftwareKeyboardController.current
    val fill=if(bg==CampusPalette.darkBackground) CampusPalette.darkControl else Color.White
    val buttonInk=if(bg==CampusPalette.darkBackground) Color.Black else Color.White
    val canSubmit=!busy && !succeeded && account.isNotBlank() && password.isNotEmpty()
    fun submit() {
        if(!canSubmit) return
        focus.clearFocus(force=true);keyboard?.hide()
        vm.submitSchoolLogin(account,password)
        password=""
    }
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(22.dp)) {
        SchoolChoiceRow(school,fill,outline,ink,muted,!busy) {
            focus.clearFocus(force=true);keyboard?.hide();password="";onSwitchSchool()
        }
        SchoolCredentialField(account,{account=it},"学工号",false,!busy,fill,outline,ink,muted) { focus.moveFocus(FocusDirection.Next) }
        SchoolCredentialField(password,{password=it},"密码",true,!busy,fill,outline,ink,muted) { submit() }
        Button(onClick={submit()},enabled=canSubmit,shape=RoundedCornerShape(50),
            modifier=Modifier.fillMaxWidth().heightIn(min=54.dp),
            colors=ButtonDefaults.buttonColors(containerColor=ink,contentColor=buttonInk,
                disabledContainerColor=if(busy || succeeded) ink else ink.copy(alpha=.28f),
                disabledContentColor=if(busy || succeeded) buttonInk else buttonInk.copy(alpha=.65f)),
            interactionSource=rememberCampusPressSource()) {
            AnimatedContent(targetState=if(succeeded) 2 else if(busy) 1 else 0,
                transitionSpec={fadeIn(tween(160)) togetherWith fadeOut(tween(100))},
                contentAlignment=Alignment.Center,label="school auth feedback") { state ->
                when(state) {
                    1 -> CircularProgressIndicator(Modifier.size(23.dp),color=buttonInk,strokeWidth=2.dp)
                    2 -> Canvas(Modifier.size(25.dp).semantics { contentDescription="认证成功" }) {
                        val w=2.dp.toPx()
                        drawCircle(buttonInk,radius=size.minDimension/2-w/2,style=Stroke(w))
                        drawLine(buttonInk,Offset(size.width*.27f,size.height*.51f),Offset(size.width*.44f,size.height*.67f),w,StrokeCap.Round)
                        drawLine(buttonInk,Offset(size.width*.44f,size.height*.67f),Offset(size.width*.74f,size.height*.34f),w,StrokeCap.Round)
                    }
                    else -> Text("认证",fontSize=17.sp)
                }
            }
        }
        if(status.isNotBlank() && !busy) {
            androidx.compose.foundation.text.selection.SelectionContainer { Text(status,color=muted,fontSize=14.sp) }
        }
    }
}
