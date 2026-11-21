package com.retro.alarm.clock

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
//        enableEdgeToEdge()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            RetroFlipClockAlarmApp()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RetroFlipClockAlarmApp() {
    val context = LocalContext.current
    var timeText by remember { mutableStateOf(currentFormattedTime()) }
    var alarmHour by remember { mutableIntStateOf(7) }
    var alarmMinute by remember { mutableIntStateOf(0) }
    var alarmEnabled by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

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
                FlipDigitCard(value = hours)
                Text(
                    text = ":",
                    color = Color(0xFFF2ECE1),
                    fontSize = 64.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.background(Color.Transparent)
                )
                FlipDigitCard(minutes)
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
                            alarmEnabled = enabled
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
            onDismissRequest = {showTimePicker = false},
            confirmButton = {
                TextButton(onClick = {
                    alarmHour = pickerState.hour
                    alarmMinute = pickerState.minute
                    showTimePicker = false
                    if (alarmEnabled) {
                        AlarmScheduler.scheduleAlarm(context, alarmHour, alarmMinute)
                    }
                }) {
                    Text("Set")
                }
            },
            dismissButton = {
                TextButton(onClick = {showTimePicker = false}){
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