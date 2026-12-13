package com.campus.assistant

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.json.JSONObject
import java.security.MessageDigest

internal data class ReminderTarget(val route:String,val archive:Boolean)

internal class ReminderCoordinator(private val app:Application,private val jobs:CoroutineScope) {
    val target=MutableStateFlow<ReminderTarget?>(null)
    val viewingArchive=MutableStateFlow(false)
    val options=MutableStateFlow<ReminderOptions?>(null)
    val status=MutableStateFlow("")
    val revision=MutableStateFlow(0)

    init {
        jobs.launch {
            options.value=withContext(Dispatchers.IO) { ReminderEngine.options(app) }
        }
    }
    fun refresh() { revision.update { it+1 } }
    fun preview() { jobs.launch(Dispatchers.IO) { ReminderEngine.preview(app) } }

    suspend fun sync(opt:ReminderOptions,business:CampusBusinessContext,data:JSONObject,archive:Boolean) {
        if(!business.ready) return
        viewingArchive.value=archive
        if(opt.enabled && !archive && business.identity!=null && business.mobile.busy && !business.mobile.connected) return
        val fromBackup=archive && opt.useArchive
        val live=business.mobile.connected && business.identity!=null
        val input=if(fromBackup || (!archive && live)) data else JSONObject()
        val campus=if(business.school.id=="bupt") business.campus else ""
        status.value=try {
            val count=withContext(Dispatchers.IO) {
                val scope=when {
                    fromBackup -> "local"
                    !archive && live -> MessageDigest.getInstance("SHA-256")
                        .digest(business.scopeKey.toString().toByteArray()).joinToString("") { "%02x".format(it) }
                    else -> ""
                }
                ReminderEngine.sync(app,opt,scope,campus,input,fromBackup)
            }
            when {
                !opt.enabled -> "通知已关闭"
                archive && !fromBackup -> "当前查看离线备份，未启用备份日程提醒。"
                count>0 -> (if(fromBackup) "离线备份" else "移动教务")+" · 已安排 $count 项日程"
                else -> "没有可用的课程或截止时间，获取数据后将自动更新。"
            }
        } catch(e:CancellationException) { throw e }
          catch(_:Exception) { "未能更新提醒，请检查系统通知设置。" }
    }
}

@Composable internal fun ReminderSettings(vm:CampusViewModel) {
    val ctx=LocalContext.current
    val model=vm.reminders
    val config by model.options.collectAsStateWithLifecycle()
    val opt=config ?: return
    val archive by model.viewingArchive.collectAsStateWithLifecycle()
    val status by model.status.collectAsStateWithLifecycle()
    var allowed by remember { mutableStateOf(ctx.canNotify()) }
    val alarm=remember { ctx.getSystemService(AlarmManager::class.java) }
    var exact by remember { mutableStateOf(alarm.canScheduleExactAlarms()) }
    var denied by remember { mutableStateOf(false) }
    fun save(value:ReminderOptions) { model.options.value=value }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed=granted && ctx.canNotify()
        denied=!allowed
        if(allowed) save(opt.copy(enabled=true))
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        allowed=ctx.canNotify()
        exact=alarm.canScheduleExactAlarms()
    }
    val muted=MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        ReminderToggle("允许通知",opt.enabled) { enable ->
            when {
                !enable -> save(opt.copy(enabled=false,useArchive=false))
                ctx.canNotify() -> save(opt.copy(enabled=true))
                Build.VERSION.SDK_INT>=33 -> permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else -> denied=true
            }
        }
        if(!allowed && (denied || opt.enabled)) Text("系统通知权限未开启，请在系统中允许通知。",color=muted,fontSize=14.sp)
        if(opt.enabled && allowed) {
            Text(status,color=muted,fontSize=14.sp)
            Text("课程通知",fontWeight=FontWeight.SemiBold)
            ReminderToggle("上课提醒",opt.before) { save(opt.copy(before=it)) }
            if(opt.before) Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                listOf(5,10,15,30,60).forEach { n ->
                    FilterChip(selected=opt.lead==n,onClick={save(opt.copy(lead=n))},label={Text("$n 分钟前")})
                }
            }
            ReminderToggle("实时课程通知",opt.live) { save(opt.copy(live=it)) }
            if(opt.live) {
                ReminderToggle("显示课程进度",opt.progress) { save(opt.copy(progress=it)) }
                ReminderToggle("课间显示下一节课",opt.breaks) { save(opt.copy(breaks=it)) }
                Text(if(VivoReminder.supported) "优先请求 OriginOS 原子通知，实际显示取决于设备和场景授权。"
                    else "在支持的设备上请求系统实时更新，其他设备使用普通通知。",color=muted,fontSize=13.sp)
            }
            Text("其他提醒",fontWeight=FontWeight.SemiBold)
            ReminderToggle("考试前 1 小时",opt.exams) { save(opt.copy(exams=it)) }
            ReminderToggle("作业截止前 1 小时",opt.homework) { save(opt.copy(homework=it)) }
            ReminderToggle("常用校区班车发车前 15 分钟",opt.bus) { save(opt.copy(bus=it)) }
            Text("仅提醒有明确日期和时间的考试与未完成作业。作业来自已授权的离线备份。班车按北邮常规班次逐班提醒，假期和临时调整请核对通知。",color=muted,fontSize=13.sp)
            Text("通知偏好",fontWeight=FontWeight.SemiBold)
            ReminderToggle("夜间免打扰 23:00 – 07:00",opt.quiet) { save(opt.copy(quiet=it)) }
            ReminderToggle("锁屏隐藏通知",opt.privateLock) { save(opt.copy(privateLock=it)) }
            if(archive || opt.useArchive) {
                ReminderToggle("使用当前离线备份安排提醒",opt.useArchive) { save(opt.copy(useArchive=it)) }
                Text("只在明确打开备份后使用。请确认是本人数据，退出查看后停止使用备份。",color=muted,fontSize=13.sp)
            }
            if(!exact) {
                Text("未授予精确闹钟权限，省电模式可能延迟提醒。",color=muted,fontSize=13.sp)
                OutlinedButton(onClick={
                    runCatching { ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+ctx.packageName))) }
                        .onFailure { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+ctx.packageName))) }
                }) { Text("设置精确提醒") }
            }
            OutlinedButton(onClick=model::preview,modifier=Modifier.fillMaxWidth()) { Text("发送测试通知") }
        }
        TextButton(onClick={ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE,ctx.packageName))}) { Text("系统通知、声音与振动") }
        Text("日程按北京时间计算，提醒所需的时间、名称和地点保存在应用私有空间。关闭通知后清除提醒计划。",fontSize=13.sp,color=muted)
    }
}

@Composable private fun ReminderToggle(label:String,value:Boolean,onChange:(Boolean)->Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
        .toggleable(value,role=Role.Switch,onValueChange=onChange).padding(horizontal=16.dp,vertical=8.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Text(label,Modifier.weight(1f),fontSize=16.sp)
        Switch(checked=value,onCheckedChange=null)
    }
}
