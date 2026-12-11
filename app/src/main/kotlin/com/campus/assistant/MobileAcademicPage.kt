package com.campus.assistant

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** Separate diagnostic UI until live responses can be validated against business models. */
@Composable internal fun MobileAcademicPage(account:String,campus:String,panel:Color,outline:Color,ink:Color,muted:Color,open:(String)->Unit) {
    val api=remember(account) { MobileAcademic() }
    val scope=rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var term by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var connected by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<Any?>(null) }
    var title by remember { mutableStateOf("") }
    DisposableEffect(api) { onDispose { api.clear() } }
    fun execute(action:suspend ()->Unit) {
        if(busy) return
        busy=true;status="";result=null
        scope.launch {
            try { action() }
            catch(e:CancellationException) { throw e }
            catch(e:java.io.IOException) { status="无法连接学校移动教务，请检查网络后重试。" }
            catch(e:Exception) { status=e.message?.takeIf { it.length<=100 && !it.contains("http",ignoreCase=true) }?:"查询失败，请重试。" }
            finally { busy=false;connected=api.connected }
        }
    }
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        Text("实验查询：仅连接学校移动教务。教务密码、会话与查询结果不写入磁盘。",fontSize=14.sp,color=muted)
        if(!connected) {
            Text("使用已认证的本人学号登录移动教务",fontSize=16.sp,color=ink)
            OutlinedTextField(password,{password=it},modifier=Modifier.fillMaxWidth(),
                enabled=!busy,singleLine=true,label={Text("教务密码")},visualTransformation=PasswordVisualTransformation(),
                shape=RoundedCornerShape(50))
            val connect:()->Unit={
                val entered=password;password=""
                execute { api.connect(account,entered);connected=true;status="移动教务已连接" }
            }
            if(LocalCampusDesign.current==CampusDesignTheme.LIQUID_GLASS)
                CampusProminentButton(onClick=connect,enabled=!busy && password.isNotBlank(),modifier=Modifier.schoolAuthButtonSize()) { Text("连接移动教务") }
            else Button(enabled=!busy && password.isNotBlank(),onClick=connect,modifier=Modifier.schoolAuthButtonSize()) { Text("连接移动教务",fontSize=SchoolAuthButtonTextSize) }
        } else {
            OutlinedTextField(term,{term=it},modifier=Modifier.fillMaxWidth(),singleLine=true,
                label={Text("学期编号（留空自动获取）")},enabled=!busy)
            Column(Modifier.fillMaxWidth().settingsCapsule(panel,outline)) {
                MobileQuery.entries.forEachIndexed { i,kind ->
                    if(i>0) HorizontalDivider(color=outline)
                    Row(Modifier.fillMaxWidth().settingsRowHeight().campusClickable(enabled=!busy) {
                        title=kind.label
                        execute { result=api.query(kind,term,campus);status="学校已返回数据" }
                    }.padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),
                        verticalAlignment=Alignment.CenterVertically) {
                        Text(kind.label,Modifier.weight(1f),color=ink,fontSize=16.sp)
                        Text("›",color=muted,fontSize=22.sp)
                    }
                }
            }
            val disconnect:()->Unit={api.clear();connected=false;result=null;status=""}
            if(LocalCampusDesign.current==CampusDesignTheme.LIQUID_GLASS)
                CampusProminentButton(onClick=disconnect,enabled=!busy,destructive=true,modifier=Modifier.schoolAuthButtonSize()) { Text("断开移动教务") }
            else OutlinedButton(enabled=!busy,onClick=disconnect,modifier=Modifier.schoolAuthButtonSize()) { Text("断开移动教务") }
        }
        if(LocalCampusDesign.current==CampusDesignTheme.LIQUID_GLASS)
            CampusProminentButton(onClick={open("https://ucloud.bupt.edu.cn/")},modifier=Modifier.fillMaxWidth().settingsRowHeight(large=true)) { Text("课程作业 · 前往官方教学云") }
        else OutlinedButton(onClick={open("https://ucloud.bupt.edu.cn/")},modifier=Modifier.fillMaxWidth().settingsRowHeight(large=true)) { Text("课程作业 · 前往官方教学云") }
        if(busy) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).size(24.dp))
        if(status.isNotBlank()) Text(status,color=muted,fontSize=14.sp)
        result?.let { value ->
            Text(title,color=ink,fontSize=18.sp)
            Text("学校返回的原始业务字段，供接入核验，不代表已解析到正式业务页面。",color=muted,fontSize=13.sp)
            // Bound diagnostic display. Do not expose any authentication material in nested records.
            SelectionContainer { Text(redactedAcademic(value).take(24000),fontSize=13.sp,color=ink) }
        }
    }
}

private fun redactedAcademic(value:Any?):String {
    fun clean(v:Any?,depth:Int):Any? {
        if(depth>15) return "[层级超过限制]"
        return when(v) {
            is JSONObject -> JSONObject().apply {
                val keys=v.keys()
                while(keys.hasNext()) {
                    val k=keys.next()
                    val key=k.lowercase()
                    if(listOf("token","password","pwd","cookie","authorization","secret","credential","session","ticket").none { key.contains(it) })
                        put(k,clean(v.opt(k),depth+1))
                }
            }
            is JSONArray -> JSONArray().apply { for(i in 0 until minOf(v.length(),500)) put(clean(v.opt(i),depth+1)) }
            else -> v
        }
    }
    val safe=clean(value,0)
    return when(safe) { is JSONObject -> safe.toString(2); is JSONArray -> safe.toString(2); else -> safe.toString() }
}
