package com.retro.alarm.clock

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.security.Permission
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds
import androidx.core.net.toUri

class MainActivity : ComponentActivity() {

    // Declare notification permission launcher to allow.
    // Otherwise, startForegroundService() runs silently in the background unless you explicitly
    // ask the user for two permissions at runtime.
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        checkFullScreenIntentPermission()
    }







    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestAlarmUiPermissions()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            RetroFlipClockAlarmApp()
        }
    }

    private fun requestAlarmUiPermissions() {
        // 1. Request Notification permission (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        // 2. Request Full-Screen Intent permission (Android 14+)
        checkFullScreenIntentPermission()
        // 3, Exact Alarm permission (Android 12+)
        checkExactAlarmPermission()
    }

    private fun checkFullScreenIntentPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (!nm.canUseFullScreenIntent()) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                    "package:$packageName".toUri()
                )
                startActivity(intent)
            }
        }
    }

    private fun checkExactAlarmPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!alarmManager.canScheduleExactAlarms()) {
                // Note: Passing Uri.parse("package:$packageName") takes the user directly
                // to Retro Flip Alarms's toggle screen instead of the general list of all apps.
                val intent = Intent(
                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RetroFlipClockAlarmApp() {
    val context = LocalContext.current
    val initialState = remember { AlarmPreferences.load(context)  }
    val isAlarmRinging by AlarmRingingService.isRinging.collectAsState()

    var timeText by remember { mutableStateOf(currentFormattedTime()) }
    var alarmHour by remember { mutableIntStateOf(initialState.hour) }
//    var alarmHour by remember { mutableIntStateOf(7) }
    var alarmMinute by remember { mutableIntStateOf(initialState.minute) }
//    var alarmMinute by remember { mutableIntStateOf(0) }
    // Now, whether the alarm fires (setEnabled(false)), gets snoozed, (setEnabled(true)),
    // or gets toggled by the user, the UI switch always reflects the exact truth.
    val alarmEnabled by AlarmPreferences.isEnabledFlow.collectAsState() // Observe!
//    var alarmEnabled by remember { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    val soundPlayer = rememberFlipSoundPlayer()

    LaunchedEffect(Unit) {
        while (true) {
            timeText = currentFormattedTime()
            delay(1000L.milliseconds)
        }
    }

    val parts = timeText.split(":")
    val hours = parts.getOrElse(0) { "00" }
    val minutes = parts.getOrElse(1) { "00" }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF121212)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding() // Prevents camera cutout and navigation bar overlap
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "RETRO FLIP ALARM",
                color = Color(0xFFB8B0A2),
                fontFamily = FontFamily.Monospace,
                letterSpacing = 3.sp,
                fontSize = 14.sp
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FlipDigitCard(value = hours, onFlip = { soundPlayer.play() })
                Text(
                    text = ":",
                    color = Color(0xFFF2ECE1),
                    fontSize = 64.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.background(Color.Transparent)
                )
                FlipDigitCard(value = minutes, onFlip = { soundPlayer.play() })
            }

            // Now consume the isAlarmRinging mutable state flow and incorporate animated
            // visibility to show the button.
            AnimatedVisibility(
                visible = isAlarmRinging,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {

                // Manual Stop Alarm
                Button(
                    onClick = {
                        val intent = Intent(context, AlarmRingingService::class.java).apply {
                            action = AlarmRingingService.ACTION_DISMISS
                        }
                        context.startService(intent)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD9534F)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "DISMISS ACTIVE ALARM",
                        color = Color.White,
                        fontFamily = FontFamily.Monospace
                    )
                }

            }

            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {

                    Column {
                        Text(
                            text = "ALARM",
                            color = Color(0xFF9E9689),
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        TextButton(
                            onClick = { showTimePicker = true }
                        ) {
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "%02d:%02d",
                                    alarmHour,
                                    alarmMinute
                                ),
                                color = Color(0xFFF2ECE1),
                                fontSize = 28.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    Switch(
                        checked = alarmEnabled,
                        onCheckedChange = { enabled ->
                            // Persist the client's settings
                            AlarmPreferences.save(context, alarmHour, alarmMinute, enabled)
                            if (enabled) {
                                AlarmScheduler.scheduleAlarm(context, alarmHour, alarmMinute)
                            } else {
                                AlarmScheduler.cancelAlarm(context)
                            }
                        }
                    )
                }
            }
        }
    }

    if (showTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = alarmHour,
            initialMinute = alarmMinute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    alarmHour = pickerState.hour
                    alarmMinute = pickerState.minute
                    showTimePicker = false
                    AlarmPreferences.save(context, alarmHour, alarmMinute, alarmEnabled)
                    if (alarmEnabled) {
                        AlarmScheduler.scheduleAlarm(context, alarmHour, alarmMinute)
                    }
                }) {
                    Text("Set")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancel")
                }
            },
            text = { TimePicker(state = pickerState) }
        )
    }
}

private fun currentFormattedTime(): String {
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
}