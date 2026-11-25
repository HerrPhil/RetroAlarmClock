package com.retro.alarm.clock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val validActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
//            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON"
        )
        if (intent.action !in validActions) return

        // Otherwise ...

        val savedAlarm = AlarmPreferences.load(context)
        if (savedAlarm.isEnabled) {
            AlarmScheduler.scheduleAlarm(
                context = context,
                hour = savedAlarm.hour,
                minute = savedAlarm.minute
            )
        }
    }
}