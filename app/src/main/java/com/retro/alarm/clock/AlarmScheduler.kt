package com.retro.alarm.clock

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.icu.util.Calendar
import android.os.Build

object AlarmScheduler {
    private const val REQUEST_CODE_ALARM = 1001
    private const val REQUEST_CODE_SNOOZE = 1002

    fun scheduleAlarm(
        context: Context,
        hour: Int,
        minute: Int
    ): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (before(now)) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        setAlarm(context, REQUEST_CODE_ALARM, target.timeInMillis)
        return target.timeInMillis
    }

    fun cancelAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java)

        listOf(REQUEST_CODE_ALARM, REQUEST_CODE_SNOOZE).forEach { requestCode ->
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pendingIntent)
        }
        AlarmPreferences.setSnoozeUntil(context, 0L)
    }

    fun scheduleSnooze(context: Context, snoozeMinutes: Int = 5) {
        val triggerAt = System.currentTimeMillis() + snoozeMinutes * 60_000L
        AlarmPreferences.setSnoozeUntil(context, triggerAt)
        setAlarm(context, REQUEST_CODE_SNOOZE, triggerAt)
    }

    private fun setAlarm(
        context: Context,
        requestCode: Int,
        alarmMillis: Long
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Even with the checkExactAlarmPermission() check in MainActivity,
        // wrap setExactAndAllowWhileIdle in a SecurityException guard,
        // just in case a user revokes the permission in Settings while an alarm is toggled ON!

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            // Fallback to inexact alarm if user revoked exact-alarm permission in Settings
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                alarmMillis,
                pendingIntent
            )
        } else {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                alarmMillis,
                pendingIntent
            )
        }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {

        // Keep the alarm switch (see RetroFlipClockAlarmApp) in sync when the alarm fires.
        // Since this is a single-shot alarm (not repeating daily), mark isEnabled = false in
        // AlarmPreferences as soon as AlarmReceiver triggers so the UI toggle reflects that the
        // alarm has fired if you rotate or reopen the app later:
        AlarmPreferences.setEnabled(context, false)
        AlarmPreferences.setSnoozeUntil(context, 0L)

        // snooze/dismiss option
        val serviceIntent = Intent(context, AlarmRingingService::class.java)
        context.startForegroundService(serviceIntent)
    }
}