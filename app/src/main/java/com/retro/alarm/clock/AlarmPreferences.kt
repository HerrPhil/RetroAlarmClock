package com.retro.alarm.clock

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AlarmState(
    val hour: Int = 7,
    val minute: Int = 0,
    val isEnabled: Boolean = false
)

object AlarmPreferences {
    private const val PREFS_NAME = "retro_flip_alarm_prefs"
    private const val KEY_HOUR = "alarm_hour"
    private const val KEY_MINUTE = "alarm_minute"
    private const val KEY_ENABLED = "alarm_enabled"
    private const val KEY_SNOOZE_UNTIL = "alarm_snooze until"
    private const val KEY_IS_24_HOUR = "alarm_is_24_hour"

    private val _isEnabledFlow = MutableStateFlow(false)
    val isEnabledFlow: StateFlow<Boolean> = _isEnabledFlow.asStateFlow()

    private val _snoozeUntilFlow = MutableStateFlow(0L)
    val snoozeUntilFlow: StateFlow<Long> = _snoozeUntilFlow.asStateFlow()

    private val _is24HourFlow = MutableStateFlow(false)
    val is24HourFlow: StateFlow<Boolean> = _is24HourFlow.asStateFlow()

    fun save(
        context: Context,
        hour: Int,
        minute: Int,
        isEnabled: Boolean
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                putInt(KEY_HOUR, hour)
                    .putInt(KEY_MINUTE, minute)
                    .putBoolean(KEY_ENABLED, isEnabled)
            }
        _isEnabledFlow.value = isEnabled
    }

    fun setEnabled(
        context: Context,
        isEnabled: Boolean
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                    putBoolean(KEY_ENABLED, isEnabled)
            }
        _isEnabledFlow.value = isEnabled
    }

    fun setSnoozeUntil(
        context: Context,
        snoozeUntilMillis: Long
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                putLong(KEY_SNOOZE_UNTIL, snoozeUntilMillis)
            }
        _snoozeUntilFlow.value = snoozeUntilMillis
    }

    fun set24Hour(
        context: Context,
        is24Hour: Boolean
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                putBoolean(KEY_IS_24_HOUR, is24Hour)
            }
        _is24HourFlow.value = is24Hour
    }

    fun load(context: Context): AlarmState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean(KEY_ENABLED, false)
        _isEnabledFlow.value = enabled

        // Edge-case:
        // The issue: Imagine a user snoozes an alarm until 07:06, turns off their phone at 07:04,
        // and turns it back on at 08:00, snoozeUntilMillis is still stored on disk at 07:06 (>0L),
        // so the badge would falsely say "Snoozed until 07:06" in the past!
        // The fix: Check snoozeUntilMillis > System.currentTimeMillis(), and
        // clear the stale value right now on load.
        val rawSnooze = prefs.getLong(KEY_SNOOZE_UNTIL, 0L)
        val validSnooze = if (rawSnooze > System.currentTimeMillis()) rawSnooze else 0L
        if (rawSnooze != validSnooze) {
            prefs.edit {
                putLong(KEY_SNOOZE_UNTIL, 0L)
            }
        }
        _snoozeUntilFlow.value = validSnooze

        // 12/24 hour AM/PM toggle feature
        val is24Hour = prefs.getBoolean(KEY_IS_24_HOUR, false)
        _is24HourFlow.value = is24Hour

        return AlarmState(
         hour = prefs.getInt(KEY_HOUR, 7),
            minute = prefs.getInt(KEY_MINUTE, 0),
            isEnabled = enabled
        )
    }
}