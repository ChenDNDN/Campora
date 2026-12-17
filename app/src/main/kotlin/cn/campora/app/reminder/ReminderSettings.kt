package cn.campora.app.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.json.JSONObject
import java.security.MessageDigest
import cn.campora.app.data.*
import cn.campora.app.design.*
import cn.campora.app.feature.home.*
import cn.campora.app.feature.settings.*

internal data class ReminderTarget(val route:String,val archive:Boolean)

internal data class ReminderSyncPlanResult(
    val fromBackup:Boolean,
    val scope:String,
    val spec:ReminderSyncSpec,
    val input:JSONObject,
    val sourceLabels:List<String>
)

internal object ReminderSyncPolicy {
    fun plan(
        opt:ReminderOptions,
        business:CampusBusinessContext,
        data:JSONObject,
        archive:Boolean
    ):ReminderSyncPlanResult {
        val fromBackup=archive && opt.useArchive
        val isBupt=business.school.id=="bupt"
        val hasIdentity=isBupt && business.identity?.schoolId=="bupt"
        val mobileConnected=hasIdentity &&
            business.mobile.connected &&
            business.mobile.account==business.identity.studentId
        val mobileBusy=hasIdentity && business.mobile.busy && !mobileConnected
        val busCampus=if(isBupt && business.campus in setOf("shahe","xitucheng")) business.campus else ""
        val homeworkAvailable=if(fromBackup) {
            business.provider.supportsMobileAcademic && data.has("assignmentSnapshot")
        } else {
            !archive && hasIdentity && data.has("assignmentSnapshot")
        }
        val scheduleAvailable=if(fromBackup) {
            business.provider.supportsMobileAcademic && data.has("academicSchedule")
        } else {
            !archive && mobileConnected && data.has("academicSchedule")
        }
        val examsAvailable=if(fromBackup) {
            business.provider.supportsMobileAcademic && data.has("examSnapshot")
        } else {
            !archive && mobileConnected && data.has("examSnapshot")
        }
        val spec=ReminderSyncSpec(
            keepScheduleWhileBusy=!archive && mobileBusy,
            scheduleAvailable=scheduleAvailable,
            examsAvailable=examsAvailable,
            homeworkAvailable=homeworkAvailable,
            busCampus=busCampus
        )
        val input=if(fromBackup || (!archive && (mobileConnected || homeworkAvailable))) data else JSONObject()
        val scope=when {
            fromBackup -> "local"
            !archive && hasIdentity -> MessageDigest.getInstance("SHA-256")
                .digest(business.scopeKey.toString().toByteArray()).joinToString("") { "%02x".format(it) }
            else -> ""
        }
        val sourceLabels=buildList {
            if(fromBackup) {
                add("离线备份")
            } else {
                if((opt.before || opt.live) && scheduleAvailable || (opt.exams && examsAvailable)) {
                    add("移动教务")
                }
                if(opt.homework && homeworkAvailable) add("教学云作业")
            }
            if(opt.bus && busCampus.isNotBlank()) add("校车班次")
        }
        return ReminderSyncPlanResult(fromBackup,scope,spec,input,sourceLabels)
    }
}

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
        val plan=ReminderSyncPolicy.plan(opt,business,data,archive)
        status.value=try {
            val count=withContext(Dispatchers.IO) {
                ReminderEngine.sync(app,opt,plan.scope,plan.spec,plan.input,plan.fromBackup)
            }
            when {
                !opt.enabled -> "通知已关闭"
                archive && !plan.fromBackup -> "当前查看离线备份，未启用备份日程提醒。"
                count>0 -> (plan.sourceLabels.ifEmpty { listOf("本地提醒") }.joinToString(" / "))+" · 已安排 $count 项日程"
                else -> "没有可用的课程或截止时间，获取数据后将自动更新。"
            }
        } catch(e:CancellationException) { throw e }
          catch(_:Exception) { "未能更新提醒，请检查系统通知设置。" }
    }
}

@Composable internal fun ReminderSettings(vm:CampusViewModel,panel:Color,outline:Color,ink:Color,muted:Color) {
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
    val active=opt.enabled && allowed
    val summary=when {
        !allowed && (denied || opt.enabled) -> "请在系统设置中允许通知"
        active -> status
        else -> ""
    }
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(18.dp)) {
        SettingsGroup(listOf(
            SettingEntry("允许通知",sub=summary,checked=opt.enabled) {
                when {
                    opt.enabled -> save(opt.copy(enabled=false,useArchive=false))
                    ctx.canNotify() -> save(opt.copy(enabled=true))
                    Build.VERSION.SDK_INT>=33 -> permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else -> denied=true
                }
            }
        ),panel,outline,ink,muted)
        if(active) {
            SettingsGroup(listOf(
                SettingEntry("上课提醒",checked=opt.before) { save(opt.copy(before=!opt.before)) }
            ),panel,outline,ink,muted)
            if(opt.before) GeneralChoiceCapsule("提前时间",opt.lead.toString(),
                listOf(5,10,15,30,60).map { it.toString() to "$it 分钟" },
                panel,outline,ink,muted) { save(opt.copy(lead=it.toInt())) }
            SettingsGroup(buildList {
                val mode=if(VivoReminder.supported) "优先使用 OriginOS 原子通知，实际显示取决于设备和场景授权"
                    else "支持时使用系统实时更新，其他设备显示普通通知"
                add(SettingEntry("实时课程通知",sub=mode,checked=opt.live) { save(opt.copy(live=!opt.live)) })
                if(opt.live) {
                    add(SettingEntry("显示课程进度",checked=opt.progress) { save(opt.copy(progress=!opt.progress)) })
                    add(SettingEntry("课间显示下一节课",checked=opt.breaks) { save(opt.copy(breaks=!opt.breaks)) })
                }
            },panel,outline,ink,muted)
            SettingsGroup(listOf(
                SettingEntry("考试提醒",sub="考试开始前 1 小时",checked=opt.exams) { save(opt.copy(exams=!opt.exams)) },
                SettingEntry("作业提醒",sub="教学云或离线备份中未完成的作业，截止前 1 小时",checked=opt.homework) {
                    save(opt.copy(homework=!opt.homework))
                },
                SettingEntry("班车提醒",sub="常用校区每班发车前 15 分钟，节假日请核对学校通知",checked=opt.bus) {
                    save(opt.copy(bus=!opt.bus))
                }
            ),panel,outline,ink,muted)
            SettingsGroup(buildList {
                add(SettingEntry("夜间免打扰",sub="23:00 – 07:00",checked=opt.quiet) { save(opt.copy(quiet=!opt.quiet)) })
                add(SettingEntry("锁屏隐藏通知",checked=opt.privateLock) { save(opt.copy(privateLock=!opt.privateLock)) })
                if(archive || opt.useArchive) add(SettingEntry("使用当前离线备份",sub="请确认是本人数据，退出查看后停止提醒",
                    checked=opt.useArchive) { save(opt.copy(useArchive=!opt.useArchive)) })
            },panel,outline,ink,muted)
        }
        SettingsGroup(buildList {
            if(active && !exact) add(SettingEntry("设置精确提醒",sub="未授权时，省电模式可能延迟提醒") {
                runCatching { ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+ctx.packageName))) }
                    .onFailure { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+ctx.packageName))) }
            })
            if(active) add(SettingEntry("发送测试通知",action=model::preview))
            add(SettingEntry("系统通知设置",sub="管理通知权限、声音与振动") {
                ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE,ctx.packageName))
            })
        },panel,outline,ink,muted)
        CampusHintNote("日程按北京时间计算。仅在本机保存提醒所需的时间、名称和地点，关闭通知后清除提醒计划。",
            Modifier.padding(horizontal=SettingsCapsule.horizontal),color=muted)
    }
}
