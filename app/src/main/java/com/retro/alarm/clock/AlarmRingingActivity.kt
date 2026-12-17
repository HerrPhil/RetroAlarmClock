package com.retro.alarm.clock

import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

class AlarmRingingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableShowOverLockScreen()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            AlarmRingingScreen(
                onSnooze = {
                    // service knows the active alarm ID - no need to pass here
                    sendServiceAction(AlarmRingingService.ACTION_SNOOZE)
                    finish()
                },
                onDismiss = {
                    // service knows the active alarm ID - no need to pass here
                    sendServiceAction(AlarmRingingService.ACTION_DISMISS)
                    finish()
                }
            )
        }
    }

    private fun enableShowOverLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            @Suppress("Deprecation")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                        WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
    }

    private fun sendServiceAction(action: String) {
        val intent = Intent(this, AlarmRingingService::class.java).apply {
            this.action = action
        }
        startService(intent)
    }
}

// THE UI

@Composable
fun AlarmRingingScreen(
    onSnooze: () -> Unit,
    onDismiss: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val context = LocalContext.current // e.g. AlarmPreferences needs context
    // Hydrate preferences in case AlarmRingingActivity launched in a fresh process
    remember { AlarmPreferences.load(context) }
    val is24Hour by AlarmPreferences.is24HourFlow.collectAsState()

    // Clock ticker pattern - start
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000.milliseconds)
        }
    }
    // Clock ticker pattern - end

    // Prepare the calendar of NOW
    val calendar = remember(nowMillis) {
        Calendar.getInstance().apply { timeInMillis = nowMillis }
    }
    val rawHour24 = calendar.get(Calendar.HOUR_OF_DAY)
    val rawMinute = calendar.get(Calendar.MINUTE)
    val hours = remember(rawHour24, is24Hour) {
        val displayHour = if (is24Hour) {
            rawHour24
        } else {
            when {
                rawHour24 == 0 -> 12
                rawHour24 > 12 -> rawHour24 - 12
                else -> rawHour24
            }
        }
        String.format(Locale.US, "%02d", displayHour)
    }
    val minutes = remember(rawMinute) {
        String.format(Locale.US, "%02d", rawMinute)
    }
    val amPmBadge = if (is24Hour) null else if (rawHour24 < 12) "AM" else "PM"

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF121212)
    ) {

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(24.dp)
        ) {

            if (isLandscape) {
                // start landscape

                // --- LANDSCAPE RINGING LAYOUT ---

                val cardHeight = (maxHeight * 0.54f).coerceIn(110.dp, 200.dp)
                val cardWidth = cardHeight * 0.82f

                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "ALARM",
                        color = Color(0xFFE07A5F),
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 4.sp,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )

                    RingingClockRow(
                        hours = hours,
                        minutes = minutes,
                        cardWidth = cardWidth,
                        cardHeight = cardHeight,
                        amPmBadge = amPmBadge
                    )

                    // Side-by-side action buttons so landscape height stays roomy
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        SnoozeButton(
                            onClick = onSnooze,
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                        )
                        DismissButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                        )
                    }
                }

                // end landscape
            } else {
                // start portrait

                // --- PORTRAIT RINGING LAYOUT

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "ALARM",
                        color = Color(0xFFE07A5F),
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 4.sp,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )

                    RingingClockRow(
                        hours = hours,
                        minutes = minutes,
                        cardWidth = 115.dp,
                        cardHeight = 150.dp,
                        amPmBadge = amPmBadge
                    )

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        SnoozeButton(
                            onClick = onSnooze,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(60.dp)
                        )
                        DismissButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(60.dp)
                        )
                    }
                }

                // end portrait
            }
        }
    }
}

@Composable
private fun RingingClockRow(
    hours: String,
    minutes: String,
    cardWidth: Dp,
    cardHeight: Dp,
    amPmBadge: String?
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        FlipDigitCard(
            value = hours,
            width = cardWidth,
            height = cardHeight,
            cornerBadge = amPmBadge
        )
        Text(
            text = ":",
            color = Color(0xFFF2ECE1),
            fontSize = (cardHeight.value * 0.45f).sp,
            fontFamily = FontFamily.Monospace
        )
        FlipDigitCard(
            value = minutes,
            width = cardWidth,
            height = cardHeight
        )
    }
}

@Composable
private fun SnoozeButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2B2B2B)),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier // caller configures modifier - makes snooze button reusable
    ) {
        Text(
            text = "SNOOZE (5 MIN)",
            color = Color(0xFFF2ECE1),
            fontFamily = FontFamily.Monospace,
            fontSize = 18.sp
        )
    }
}

@Composable
private fun DismissButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD9534F)),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier // caller configures modifier - makes dismiss button reusable
    ) {
        Text(
            text = "DISMISS",
            color = Color.White,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )
    }
}