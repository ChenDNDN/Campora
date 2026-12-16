package cn.campora.app.reminder

import android.app.PendingIntent
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import cn.campora.app.design.*

/** Local SuperX calendar adapter. Scene approval is controlled by vivo. */
internal object VivoReminder {
    val supported get()=listOf(Build.MANUFACTURER,Build.BRAND).any {
        it.equals("vivo",true) || it.equals("iqoo",true)
    }
    fun extras(ctx:Context,title:String,detail:String,phase:String,clock:String,seconds:Int,
               tap:PendingIntent,operation:Int,privateLock:Boolean):Bundle {
        // Pass the entire artwork to each slot, without the launcher's mask and overscan.
        val style = runCatching { AppIconSwitcher.currentActive(ctx) }.getOrDefault(AppIconOption.DARK)
        val icon = Icon.createWithResource(ctx, style.artworkRes)
        val duration=seconds.coerceIn(1,1800)
        return Bundle().apply {
            putInt("notification.superx.operation",operation)
            putBoolean("notification.superx.showNotify",true)
            putString("notification.superx.scene","METTING")
            putInt("notification.superx.template",1)
            putInt("notification.superx.displays",if(privateLock) 0x101 else 0x111)
            putInt("notification.superx.keepDuration",0)
            putParcelable("notification.superx.clickResp",tap)
            putBundle("notification.superx.baseInfos",Bundle().apply {
                putParcelable("notification.superx.baseInfos.icon",icon)
                putCharSequence("notification.superx.baseInfos.title",title)
                putCharSequence("notification.superx.baseInfos.content",detail)
            })
            putBundle("notification.superx.infos",Bundle().apply {
                putString("notification.superx.infos.coreInfo",clock)
                putString("notification.superx.infos.describe",detail)
                putParcelable("notification.superx.infos.image",icon)
                putParcelable("notification.superx.infos.imageClickResp",tap)
            })
            putBundle("notification.superx.shortInfos",Bundle().apply {
                putParcelable("notification.superx.shortInfos.icon",icon)
                putParcelable("notification.superx.shortInfos.image",icon)
                putParcelable("notification.superx.shortInfos.imageClickResp",tap)
                putString("notification.superx.shortInfos.describeShort",phase)
                putString("notification.superx.shortInfos.coreInfoShort",clock)
            })
            putBundle("notification.superx.capsule",Bundle().apply {
                putInt("notification.superx.capsule.state",1)
                putParcelable("notification.superx.capsule.icon",icon)
                putString("notification.superx.capsule.content",clock)
                putInt("notification.superx.capsule.showTime",duration)
                putParcelable("notification.superx.capsule.clickResp",tap)
            })
            putBundle("notification.superx.island",Bundle().apply {
                putInt("island.superx.template",1)
                putInt("island.superx.leftTemplate",1)
                putInt("island.superx.rightTemplate",4)
                putBundle("island.superx.leftInfo",Bundle().apply {
                    putParcelable("island.superx.leftInfo.icon",icon)
                    putCharSequence("island.superx.leftInfo.content",phase)
                })
                putBundle("island.superx.rightInfo",Bundle().apply {
                    putCharSequence("island.superx.rightInfo.content",clock)
                    putParcelable("island.superx.rightInfo.clickResp",tap)
                })
                putInt("island.superx.islandClick",0)
                putParcelable("island.superx.clickResp",tap)
                putInt("island.superx.showTime",duration)
            })
        }
    }
}
