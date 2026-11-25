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

    private val _isEnabledFlow = MutableStateFlow(false)
    val isEnabledFlow: StateFlow<Boolean> = _isEnabledFlow.asStateFlow()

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

    fun load(context: Context): AlarmState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean(KEY_ENABLED, false)
        _isEnabledFlow.value = enabled
        return AlarmState(
         hour = prefs.getInt(KEY_HOUR, 7),
            minute = prefs.getInt(KEY_MINUTE, 0),
            isEnabled = enabled
        )
    }
}