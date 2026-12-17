package com.retro.alarm.clock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val validActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON"
        )
        if (intent.action !in validActions) return

        // Otherwise ...

        // Hydrate all alarms
        val alarms = AlarmPreferences.load(context)
        //only re-schedule the enabled alarms
        alarms.filter { it.isEnabled }.forEach { alarm ->
            AlarmScheduler.scheduleAlarm(context, alarm)
        }
    }
}