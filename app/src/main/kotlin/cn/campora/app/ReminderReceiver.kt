package cn.campora.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import cn.campora.app.reminder.ReminderEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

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

