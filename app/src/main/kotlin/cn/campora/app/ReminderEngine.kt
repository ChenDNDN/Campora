package cn.campora.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.format.DateTimeFormatter

internal const val reminderAction="cn.campora.app.REMINDER"
private const val courseId=12701
private const val channel="campus_local_events"
private const val previewId=12702
private val lock=Mutex()
internal fun Context.canNotify()=(Build.VERSION.SDK_INT<33 ||
    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED) &&
    getSystemService(NotificationManager::class.java).areNotificationsEnabled()

internal object ReminderEngine {
    private fun prefs(c:Context)=c.getSharedPreferences("reminders_v1",Context.MODE_PRIVATE)
    private val tag get()=if(VivoReminder.supported) "VIVO_SUPERX_TAG" else "campus.course"
    fun options(c:Context)=ReminderOptions.read(JSONObject(prefs(c).getString("options","{}")!!))
    private fun events(p:SharedPreferences):List<ReminderEvent> {
        val array=JSONArray(p.getString("events","[]"))
        return List(array.length()) { ReminderEvent.decode(array.getJSONArray(it)) }
    }
    private fun timer(c:Context)=PendingIntent.getBroadcast(c,0,Intent(c,ReminderReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    // Called on IO. Only the minimum fields for enabled reminders are kept.
    suspend fun sync(c:Context,opt:ReminderOptions,scope:String,campus:String,data:JSONObject,
                     archive:Boolean):Int=lock.withLock {
        val p=prefs(c)
        val same=p.getString("scope","")==scope && p.getBoolean("archive",false)==archive
        if(!opt.enabled && options(c)==opt && !p.contains("events")) return@withLock 0
        val old=if(same && opt.enabled) events(p) else emptyList()
        val now=System.currentTimeMillis()
        val list=buildList {
            if(opt.enabled && scope.isNotEmpty()) {
                if(opt.before || opt.live) {
                    if(data.has("academicSchedule")) addAll(ReminderPlan.lessons(data))
                    else if(!archive) addAll(old.filter { it.kind==ReminderKind.COURSE })
                }
                if(opt.exams) {
                    if(data.has("examSnapshot")) addAll(ReminderPlan.deadlines(data,ReminderKind.EXAM))
                    else if(!archive) addAll(old.filter { it.kind==ReminderKind.EXAM })
                }
                if(opt.homework) {
                    if(data.has("assignmentSnapshot")) addAll(ReminderPlan.deadlines(data,ReminderKind.HOMEWORK))
                    else if(!archive) addAll(old.filter { it.kind==ReminderKind.HOMEWORK })
                }
            }
        }.filter { ReminderPlan.retain(it,now,opt) }.distinct().sortedBy { it.start }
        if(!same || p.getString("campus","")!=campus || options(c).privateLock!=opt.privateLock) clear(c)
        if(!opt.enabled) {
            c.getSystemService(AlarmManager::class.java).cancel(timer(c))
            clear(c)
            p.edit().clear().putString("options",opt.json()).apply()
            return@withLock 0
        }
        val encoded=JSONArray()
        list.forEach { encoded.put(it.encode()) }
        p.edit().putString("options",opt.json()).putString("campus",campus)
            .putString("scope",scope).putBoolean("archive",archive)
            .putString("events",encoded.toString()).apply()
        render(c)
        list.count { it.end>now }
    }
    suspend fun tick(c:Context,packageReplaced:Boolean)=lock.withLock { render(c,packageReplaced) }

    private fun clear(c:Context) {
        val manager=c.getSystemService(NotificationManager::class.java)
        manager.activeNotifications.filter { it.notification.channelId==channel }
            .forEach { manager.cancel(it.tag,it.id) }
        prefs(c).edit().remove("sent").apply()
    }
    private fun channel(c:Context):NotificationManager {
        val manager=c.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(channel,c.getString(R.string.notif_channel_events_name),NotificationManager.IMPORTANCE_DEFAULT))
        return manager
    }
    private fun tap(c:Context,route:String,archived:Boolean):PendingIntent {
        val intent=Intent(c,MainActivity::class.java).setAction(reminderAction)
            .putExtra("destination",route).putExtra("fromArchive",archived)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(c,route.hashCode(),intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
    private fun base(c:Context,opt:ReminderOptions,tap:PendingIntent)=Notification.Builder(c,channel)
        .setSmallIcon(R.drawable.ic_stat_campora).setContentIntent(tap)
        .setCategory(Notification.CATEGORY_REMINDER)
        .setVisibility(if(opt.privateLock) Notification.VISIBILITY_SECRET else Notification.VISIBILITY_PUBLIC)
        .setOnlyAlertOnce(true)

    @SuppressLint("MissingPermission")
    fun preview(c:Context) {
        if(!c.canNotify()) return
        channel(c).notify(previewId,base(c,options(c),tap(c,"schedule",false))
            .setContentTitle(c.getString(R.string.notif_preview_title)).setContentText(c.getString(R.string.notif_preview_body))
            .setAutoCancel(true).setTimeoutAfter(15_000).build())
    }

    @SuppressLint("MissingPermission")
    private fun render(c:Context,packageReplaced:Boolean=false) {
        val alarm=c.getSystemService(AlarmManager::class.java)
        val pending=timer(c)
        alarm.cancel(pending)
        val p=prefs(c)
        val opt=options(c)
        if(!opt.enabled || !c.canNotify()) { clear(c);return }
        val manager=channel(c)
        val now=System.currentTimeMillis()
        val local=Instant.ofEpochMilli(now).atZone(reminderZone)
        val archive=p.getBoolean("archive",false)
        val items=events(p).toMutableList()
        val campus=p.getString("campus","").orEmpty()
        if(opt.bus && campus in setOf("shahe","xitucheng")) {
            val ref=c.assets.open("school/bupt/campus_reference.json").bufferedReader().use { JSONObject(it.readText()) }
            items.addAll(ReminderPlan.buses(ref,campus,local.toLocalDate()))
        }
        val quiet=opt.quiet && local.hour !in 7..22
        val card=if(quiet) null else ReminderPlan.course(items,now,opt)
        val next=ReminderPlan.next(items,now,opt,card)
        if(next!=null) {
            val exact=alarm.canScheduleExactAlarms()
            try {
                if(exact) alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,pending)
                else alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,pending)
            } catch(_:SecurityException) { alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,pending) }
        }
        val notifications=manager.activeNotifications
        val previous=notifications.firstOrNull { it.id==courseId && it.tag==tag }
        if(card==null) {
            if(previous!=null) manager.cancel(tag,courseId)
        } else {
            val event=card.event
            val during=card.phase==CoursePhase.IN_CLASS
            val phase=when(card.phase) {
                CoursePhase.BEFORE -> "即将上课"
                CoursePhase.IN_CLASS -> "正在上课"
                CoursePhase.BREAK -> "课间 · 下一节"
            }
            val title=phase+" · "+event.title
            val end=Instant.ofEpochMilli(event.end).atZone(reminderZone).format(DateTimeFormatter.ofPattern("HH:mm"))
            val detail=listOf(event.room,event.startClock()+" – "+end,if(archive) "离线课表" else "").filter { it.isNotBlank() }.joinToString(" · ")
            val clock=if(during) "$end 下课" else event.startClock()+" 上课"
            val tap=tap(c,"course/"+android.net.Uri.encode(event.id),archive)
            val left=(card.deadline-now).coerceAtLeast(1)
            val builder=base(c,opt,tap).setContentTitle(title).setContentText(detail)
                .setWhen(card.deadline).setUsesChronometer(true).setChronometerCountDown(true)
                .setOngoing(opt.live).setTimeoutAfter(left)
            if(during && opt.progress) {
                val percent=card.progress(now)
                if(Build.VERSION.SDK_INT>=36) builder.setStyle(Notification.ProgressStyle()
                    .addProgressSegment(Notification.ProgressStyle.Segment(100)).setProgress(percent))
                else builder.setProgress(100,percent,false)
            }
            if(Build.VERSION.SDK_INT>=36 && opt.live) builder.extras.putBoolean("android.requestPromotedOngoing",true)
            if(VivoReminder.supported) builder.addExtras(VivoReminder.extras(c,title,detail,phase,clock,
                ((left+999)/1000).toInt(),tap,if(previous==null) 0 else 1,opt.privateLock))
            runCatching { manager.notify(tag,courseId,builder.build()) }.onFailure {
                manager.notify(tag,courseId,base(c,opt,tap).setContentTitle(title).setContentText(detail)
                    .setTimeoutAfter(left).build())
            }
        }
        val sent=p.getStringSet("sent",emptySet()).orEmpty().toMutableSet()
        val active=mutableSetOf<String>()
        items.filter { it.kind!=ReminderKind.COURSE && now in (it.start-it.kind.lead*minuteMs) until it.start }
            .forEach { event ->
                val key=event.kind.name+":"+event.start+":"+event.title.hashCode()
                active.add(key)
                // Refresh only still-visible reminders on upgrade. Never revive a dismissed card.
                val refresh=packageReplaced && notifications.any { it.id==12703 && it.tag==key }
                if(!quiet && (sent.add(key) || refresh)) {
                    val text=event.startClock()+" · "+event.room+if(event.kind==ReminderKind.BUS) " · 常规班次，请核对假期安排" else ""
                    manager.notify(key,12703,base(c,opt,tap(c,event.kind.route,archive && event.kind!=ReminderKind.BUS))
                        .setContentTitle(event.kind.label+" · "+event.title).setContentText(text)
                        .setTimeoutAfter(event.start-now).setAutoCancel(true).build())
                }
            }
        manager.activeNotifications.filter { it.id==12703 && (quiet || it.tag !in active) }
            .forEach { manager.cancel(it.tag,it.id) }
        p.edit().putStringSet("sent",sent.intersect(active)).apply()
    }
}

class ReminderReceiver:BroadcastReceiver() {
    override fun onReceive(context:Context,intent:Intent) {
        val pending=goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { ReminderEngine.tick(context.applicationContext,intent.action==Intent.ACTION_MY_PACKAGE_REPLACED) }
            catch(e:CancellationException) { throw e }
            catch(_:Exception) { android.util.Log.w("ReminderReceiver","Unable to refresh local reminders") }
            finally { pending.finish() }
        }
    }
}
