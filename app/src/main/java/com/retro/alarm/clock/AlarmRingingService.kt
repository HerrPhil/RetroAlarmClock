package com.retro.alarm.clock

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AlarmRingingService : Service() {

    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null
    private var activeAlarmId: Int = -1

    companion object {
        const val CHANNEL_ID = "retro_alarm_channel"
        const val NOTIFICATION_ID = 2001
        const val ACTION_DISMISS = "ACTION_DISMISS"
        const val ACTION_SNOOZE = "ACTION_SNOOZE"
        private val _isRinging = MutableStateFlow(false)
        val isRinging: StateFlow<Boolean> = _isRinging.asStateFlow()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {

        // Learning: Checking if (incomingId != -1) is a great safety guard;
        // if MainActivity's DisarmAlarmButton calls ACTION_DISMISS without passing EXTRA_ALARM_ID,
        // activeAlarmId preserves the ID of the currently ringing alarm instead of getting
        // overwritten with -1!

        // Capture the active alarm ID passed by intent extra.
        // 1. The check explained: preserves a valid activeAlarmId
        //    if a follow-up Intent omits the extra.
        val incomingId = intent?.getIntExtra(
            AlarmScheduler.EXTRA_ALARM_ID,
            -1
        ) ?: -1
        if (incomingId != -1) {
            activeAlarmId = incomingId
        }
        val label = AlarmPreferences.load(this).find { it.id == activeAlarmId }?.label
        when (intent?.action) {
            ACTION_DISMISS -> {
                // When dismissing an active alarm, then there is no need to mark isEnabled = false
                // and snoozeUntilMillis = 0L. This was done in AlarmReceiver when the service
                // is called.
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_SNOOZE -> {
                // 2. Guard inside `when`: avoids scheduling/updating with an invalid -1 ID
                if (activeAlarmId != -1) {
                    AlarmScheduler.scheduleSnooze( // schedule and enable
                        context = this,
                        alarmId = activeAlarmId,
                        snoozeMinutes = 5
                    )
                }
                stopSelf()
                return START_NOT_STICKY
            }
        }

        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification(label))
        startAlarmAudioAndVibration()
        _isRinging.value = true

        return START_STICKY
    }

    private fun startAlarmAudioAndVibration() {
        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        ringtone = RingtoneManager.getRingtone(this, alarmUri)?.apply {
            audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                isLooping = true
            }
            play()
        }

        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(VIBRATOR_SERVICE) as Vibrator
        }

        val pattern = longArrayOf(0, 600, 400)
        vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
    }

    private fun buildNotification(label: String?): Notification {
        val fullScreenIntent = Intent(this, AlarmRingingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this, 0, fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = PendingIntent.getService(
            this,
            activeAlarmId * 10 + 1,
            Intent(this, AlarmRingingService::class.java).apply {
                action = ACTION_DISMISS
                putExtra(AlarmScheduler.EXTRA_ALARM_ID, activeAlarmId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = PendingIntent.getService(
            this,
            activeAlarmId * 10 + 2,
            Intent(this, AlarmRingingService::class.java).apply {
                action = ACTION_SNOOZE
                putExtra(AlarmScheduler.EXTRA_ALARM_ID, activeAlarmId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Good UI learning about notifications:
        // By added .setContentIntent(fullScreenPendingIntent), if the phone happens to be unlocked
        // when an alarm fires and Android displays a heads-up notification banner instead of waking
        // the lock screen, tapping the notification banner will also open AlarmRingingActivity.
        @Suppress("FullScreenIntentPolicy")
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Retro Flip Alarm")
            .setContentText(label?.ifBlank { "Wake up!" } ?: "Wake up!")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(fullScreenPendingIntent) // unlocked screen
            .setFullScreenIntent(fullScreenPendingIntent, true) // locked screen
            .addAction(0, "Snooze (5m)", snoozeIntent)
            .addAction(0, "Dismiss", dismissIntent)
            .setOngoing(true)
            .build()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Alarm Ringing",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            setSound(null, null) // Service handles alarm audio directly
            enableVibration(false)
        }
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(channel)
    }

    override fun onDestroy() {
        _isRinging.value = false
        ringtone?.stop()
        vibrator?.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

}