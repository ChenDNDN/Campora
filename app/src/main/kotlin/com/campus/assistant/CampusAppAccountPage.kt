package com.campus.assistant

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.CachePolicy
import androidx.compose.ui.platform.LocalContext

/** Independent app account. School identity and school sessions are never read here. */
@Composable internal fun CampusAppAccountPage(repo:QqAccountRepository,panel:Color,outline:Color,ink:Color,muted:Color,
    open:(String)->Unit,openPrivacy:()->Unit) {
    val state by repo.state.collectAsStateWithLifecycle()
    val activity=LocalActivity.current
    val context=LocalContext.current
    val glass=LocalCampusDesign.current==CampusDesignTheme.LIQUID_GLASS
    var consentDialog by remember { mutableStateOf(false) }
    var confirmation by remember { mutableStateOf("") }
    val profile=state.profile
    fun login() {
        if(state.consent) activity?.let(repo::login) else consentDialog=true
    }
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(top=8.dp,bottom=10.dp),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(82.dp).clip(CircleShape).background(panel),contentAlignment=Alignment.Center) {
                Icon(Icons.Default.Person,null,tint=ink,modifier=Modifier.size(46.dp))
                if(profile?.avatar!=null) AsyncImage(
                    model=ImageRequest.Builder(context).data(profile.avatar).diskCachePolicy(CachePolicy.DISABLED)
                        .memoryCachePolicy(CachePolicy.DISABLED).build(),contentDescription="QQ 头像",
                    modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
            }
            Text(profile?.nickname?.ifBlank { "QQ 账户" } ?: "Campus Assistant",fontSize=26.sp,fontWeight=FontWeight.SemiBold,color=ink)
            Text(if(profile!=null) "QQ 已授权 · 本机账户" else "未登录",fontSize=15.sp,color=muted)
        }
        if(profile==null) {
            QqPageButton("QQ 登录",enabled=!state.busy && activity!=null,glass=glass,onClick=::login)
            AccountCard(panel,outline) {
                Row(Modifier.fillMaxWidth().settingsRowHeight().padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),verticalAlignment=Alignment.CenterVertically) {
                    Text("独立账户登录",Modifier.weight(1f),fontSize=16.sp,color=muted)
                    Text("暂未开放",fontSize=14.sp,color=muted)
                }
            }
        } else {
            AccountCard(panel,outline) {
                Row(Modifier.fillMaxWidth().settingsRowHeight().padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),verticalAlignment=Alignment.CenterVertically) {
                    Text("登录方式",Modifier.weight(1f),fontSize=16.sp,color=ink)
                    Text("QQ",fontSize=16.sp,color=muted)
                }
                HorizontalDivider(Modifier.padding(horizontal=18.dp),color=outline)
                Row(Modifier.fillMaxWidth().settingsRowHeight().padding(horizontal=SettingsCapsule.horizontal,vertical=SettingsCapsule.vertical),verticalAlignment=Alignment.CenterVertically) {
                    Text("账户标识",Modifier.weight(1f),fontSize=16.sp,color=ink)
                    Text(profile.openId.take(4)+"••••"+profile.openId.takeLast(4),fontSize=14.sp,color=muted)
                }
            }
            QqPageButton("刷新账户资料",!state.busy,glass,onClick=repo::refresh)
            QqPageButton("切换 QQ 账户",!state.busy && activity!=null,glass) { confirmation="switch" }
            QqPageButton("退出登录",!state.busy,glass,destructive=true) { confirmation="logout" }
        }
        if(state.busy) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).size(24.dp))
        if(state.message.isNotBlank()) Text(state.message,color=muted,fontSize=14.sp)
        if(state.consent) TextButton(onClick={confirmation="withdraw"},enabled=!state.busy) { Text("撤回 QQ SDK 授权") }
        TextButton(onClick=openPrivacy) { Text("隐私政策") }
        Text("应用账户与学校统一身份认证相互独立；目前仅保存本机登录状态，不提供跨设备同步。",fontSize=13.sp,color=muted)
    }
    if(consentDialog) AlertDialog(onDismissRequest={consentDialog=false},title={Text("QQ 登录授权")},
        text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(QQ_PRIVACY_SUMMARY)
                TextButton(onClick={open(QQ_PRIVACY_URL)}) { Text("阅读 QQ互联SDK隐私保护声明") }
            }
        },
        confirmButton={TextButton(onClick={consentDialog=false;if(repo.grantConsent()) activity?.let(repo::login)}) { Text("同意并登录") }},
        dismissButton={TextButton(onClick={consentDialog=false}) { Text("不同意") }})
    if(confirmation.isNotEmpty()) {
        val action=confirmation
        SchoolConfirmationCard(
            title=when(action) {"switch"->"切换 QQ 账户？";"withdraw"->"撤回 QQ SDK 授权？";else->"退出 QQ 登录？"},
            message=when(action) {"switch"->"将清除本机当前 QQ 会话，再打开 QQ 授权页面。取消新授权后仍为未登录。";"withdraw"->"将退出 QQ 登录，删除本机登录资料并停止调用 QQ SDK。";else->"将清除本机 QQ 登录资料，不影响学校统一身份认证，也不会退出手机 QQ。"},
            confirmLabel=when(action) {"switch"->"切换账户";"withdraw"->"撤回授权";else->"退出登录"},
            panel=panel,ink=ink,muted=muted,confirmInk=Color(0xFFCC3434),
            onDismiss={confirmation=""},onConfirm={
                confirmation=""
                if(repo.logout(withdraw=action=="withdraw") && action=="switch") activity?.let(repo::login)
            })
    }
}

@Composable private fun QqPageButton(label:String,enabled:Boolean,glass:Boolean,destructive:Boolean=false,onClick:()->Unit) {
    if(glass) CampusProminentButton(onClick=onClick,enabled=enabled,destructive=destructive) { Text(label) }
    else Button(onClick=onClick,enabled=enabled,modifier=Modifier.schoolAuthButtonSize(),shape=RoundedCornerShape(50),
        colors=if(destructive) ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.error) else ButtonDefaults.buttonColors()) { Text(label,fontSize=17.sp) }
}
