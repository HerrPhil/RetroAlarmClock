package com.retro.alarm.clock

import android.content.Context
import androidx.compose.runtime.saveable.Saver
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class AlarmItem(
    val id: Int,
    val hour: Int,
    val minute: Int,
    val label: String = "",
    val isEnabled: Boolean = true,
    val snoozeUntilMillis: Long = 0L
)

val AlarmItemSaver = Saver<AlarmItem?, List<Any>>(
    save = { item ->
        if (item == null) emptyList()
        else listOf(
            item.id,
            item.hour,
            item.minute,
            item.label,
            item.isEnabled,
            item.snoozeUntilMillis
        )
    },
    restore = { list ->
        if (list.isEmpty()) null
        else AlarmItem(
            id = list[0] as Int,
            hour = list[1] as Int,
            minute = list[2] as Int,
            label = list[3] as String,
            isEnabled = list[4] as Boolean,
            snoozeUntilMillis = list[5] as Long
        )
    }
)

object AlarmPreferences {
    private const val PREFS_NAME = "retro_flip_alarm_prefs"
    private const val KEY_IS_24_HOUR = "alarm_is_24_hour"
    private const val KEY_ALARMS_JSON = "saved_alarms_json"
    private const val KEY_NIGHT_BRIGHTNESS = "alarm_night_brightness"
    private val _is24HourFlow = MutableStateFlow(false)
    val is24HourFlow: StateFlow<Boolean> = _is24HourFlow.asStateFlow()
    private val _nightBrightnessFlow = MutableStateFlow(0.10f)
    val nightBrightnessFlow: StateFlow<Float> = _nightBrightnessFlow.asStateFlow()
    private val _alarmsFlow = MutableStateFlow<List<AlarmItem>>(emptyList())
    val alarmsFlow: StateFlow<List<AlarmItem>> = _alarmsFlow.asStateFlow()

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

    fun setNightBrightness(context: Context, brightness: Float) {
        val clamped = brightness.coerceIn(0.02f, 0.35f)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                putFloat(KEY_NIGHT_BRIGHTNESS, clamped)
            }
        _nightBrightnessFlow.value = clamped
    }

    fun load(context: Context): List<AlarmItem> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        // 12/24 hour AM/PM toggle feature
        val is24Hour = prefs.getBoolean(KEY_IS_24_HOUR, false)
        _is24HourFlow.value = is24Hour

        // Night Brightness feature
        val savedBrightness = prefs
            .getFloat(KEY_NIGHT_BRIGHTNESS, 0.10f)
            .coerceIn(0.02f, 0.35f)
        _nightBrightnessFlow.value = savedBrightness

        // multi-alarm list
        val now = System.currentTimeMillis()
        val rawJson = prefs.getString(KEY_ALARMS_JSON, null)
        val parsed = if (rawJson.isNullOrBlank()) {
            // Seed with one default 7:00 AM alarm on first launch
            listOf(AlarmItem(id = 1001, hour = 7, minute = 0, label = "Wake up", isEnabled = false))
        } else {
            val array = JSONArray(rawJson)
            (0 until array.length()).map { i ->
                val obj = array.getJSONObject(i)
                val rawSnooze = obj.optLong("snoozeUntilMillis", 0L)
                AlarmItem(
                    id = obj.getInt("id"),
                    hour = obj.getInt("hour"),
                    minute = obj.getInt("minute"),
                    label = obj.optString("label", ""),
                    isEnabled = obj.optBoolean("isEnabled", false),
                    // edge case: Check snoozeUntilMillis > System.currentTimeMillis()
                    snoozeUntilMillis = if (rawSnooze > now) rawSnooze else 0L
                )
            }
        }
        val sorted = parsed.sortedWith(compareBy({ it.hour }, { it.minute }))
        saveList(context, sorted)
        return sorted
    }

    fun upsertAlarm(context: Context, alarm: AlarmItem) {
        val current = _alarmsFlow.value.toMutableList()
        val index = current.indexOfFirst { it.id == alarm.id }
        if (index >= 0) current[index] = alarm else current.add(alarm)
        saveList(context, current.sortedWith(compareBy({ it.hour }, { it.minute })))
    }

    fun deleteAlarm(context: Context, alarmId: Int) {
        val updated = _alarmsFlow.value.filterNot { it.id == alarmId }
        saveList(context, updated) // no sort - removed value from sorted list
    }

    fun updateAlarmStatus(
        context: Context,
        alarmId: Int,
        isEnabled: Boolean,
        snoozeUntilMillis: Long = 0L
    ) {
        // Ensure _alarmsFlow is hydrated if called from a background Receiver/Service
        if (_alarmsFlow.value.isEmpty()) load(context)
        val updated = _alarmsFlow.value.map { item ->
            if (item.id == alarmId) {
                item.copy(isEnabled = isEnabled, snoozeUntilMillis = snoozeUntilMillis)
            } else {
                item
            }
        }
        saveList(context, updated)
    }

    fun nextAvailableId(): Int {
        val maxId = _alarmsFlow.value.maxOfOrNull { it.id } ?: 1000
        return maxId + 1
    }

    private fun saveList(context: Context, alarms: List<AlarmItem>) {
        val array = JSONArray()
        alarms.forEach { alarm ->
            array.put(
                JSONObject().apply {
                    put("id", alarm.id)
                    put("hour", alarm.hour)
                    put("minute", alarm.minute)
                    put("label", alarm.label)
                    put("isEnabled", alarm.isEnabled)
                    put("snoozeUntilMillis", alarm.snoozeUntilMillis)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putString(KEY_ALARMS_JSON, array.toString()) }
        _alarmsFlow.value = alarms
    }

}