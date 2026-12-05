package com.retro.alarm.clock

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

class MainActivity : ComponentActivity() {

    // Declare notification permission launcher to allow the app to prompt for notification access
    // and opens the "Full Screen Notifications" toggle if it is disabled.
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
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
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
            val alarmManager = getSystemService(ALARM_SERVICE) as AlarmManager
            if (!alarmManager.canScheduleExactAlarms()) {
                // Note: Passing Uri.parse("package:$packageName") takes the user directly
                // to Retro Flip Alarms's toggle screen instead of the general list of all apps.
                val intent = Intent(
                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    "package:$packageName".toUri()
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
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val initialState = remember { AlarmPreferences.load(context) }
    val isAlarmRinging by AlarmRingingService.isRinging.collectAsState()
    val alarmEnabled by AlarmPreferences.isEnabledFlow.collectAsState()
    val snoozeUntilMillis by AlarmPreferences.snoozeUntilFlow.collectAsState()
    // new state for AM/PM badge
    val is24Hour by AlarmPreferences.is24HourFlow.collectAsState()

    // Edge-case:
    // The issue: RetroFlipClockAlarmApp recomposes every 1,000 ms
    // because timeText ticks every second.
    // Currently, SimpleDateFormat(...).format(Date(snoozeUntilMillis)) allocates a new
    // SimpleDateFormat and Date  object on every 1-second tick, even when snoozeUntilMillis is 0L!
    // The fix: Memoize it so it only formats when snoozeUntilMillis actually changes:
    val locale = LocalLocale.current.platformLocale
    // Remember the 3 attributes when they change then format the snooze until string again.
    // Otherwise, it remains unchanged from the previous formatting.
    // Improves recomposition performance.
    val snoozeUntilFormattedEpoch = remember(
        snoozeUntilMillis,
        locale,
        is24Hour) {
        if (snoozeUntilMillis > 0L) {
            SimpleDateFormat(
                if (is24Hour) "HH:mm" else "hh:mm a",
                locale
            ).format(Date(snoozeUntilMillis))
        } else {
            ""
        }
    }
    val soundPlayer = rememberFlipSoundPlayer()

    var alarmHour by remember { mutableIntStateOf(initialState.hour) }
    var alarmMinute by remember { mutableIntStateOf(initialState.minute) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    // --- Night Mode State & Smooth Transitions ---
    var isNightMode by rememberSaveable { mutableStateOf(false) }

    // Clock ticker - trigger re-composition every second.
    // For AM/PM badge feature, track Calendar or current time.
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L.milliseconds)
        }
    }

    // Exit night mode
    LaunchedEffect(isLandscape, isAlarmRinging) {
        if (!isLandscape || isAlarmRinging) {
            isNightMode = false
        }
    }

    // night-mode values
    val activeNightMode = isLandscape && isNightMode

    val backgroundColor by animateColorAsState(
        targetValue = if (activeNightMode) Color(0xFF050505) else Color(0xFF121212),
        animationSpec = tween(durationMillis = 400),
        label = "bgColor"
    )

    val cardColor by animateColorAsState(
        targetValue = if (activeNightMode) Color(0xFF0E0909) else Color(0xFF1E1E1E),
        animationSpec = tween(durationMillis = 400),
        label = "cardColor"
    )

    val digitColor by animateColorAsState(
        targetValue = if (activeNightMode) Color(0xFFB83B2A) else Color(0xFFF2ECE1),
        animationSpec = tween(durationMillis = 400),
        label = "digitColor"
    )

    val chromeAlpha by animateFloatAsState(
        targetValue = if (activeNightMode) 0.35f else 1f,
        animationSpec = tween(durationMillis = 400),
        label = "chromeAlpha"
    )

    // attributes for AM/PM badge

    val calendar = remember(nowMillis) {
        java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }
    }
    val rawHour24 = calendar.get(java.util.Calendar.HOUR_OF_DAY)
    val rawMinute = calendar.get(java.util.Calendar.MINUTE)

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
    // This is the AM/PM business rule; UI stays dumb - always pass badge to flip card!
    val amPmBadge = if (is24Hour) null else if (rawHour24 < 12) "AM" else "PM"

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = backgroundColor // Compose knows to extract Color from State
    ) {

        // Some things that BoxWithConstraints does for us:
        // * No manual orientation listeners: BoxWithConstraints automatically recomposes
        //   with new maxWidth and maxHeight on rotation, split-screen, or foldable devices
        // * Single source of truth: Both portrait and landscape share the exact same
        //   FlipClockRow, DismissAlarmButton, and AlarmPreferences state - rotating the phone
        //   smoothly scales the cards up and keeps the screen awake without interrupting
        //   a flip animation.

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding() // Prevents camera cutout and navigation bar overlap
                .padding(24.dp)
        ) {

            // Keep screen awake in landscape AND dim backlight to 2% in night mode.
            DisposableEffect(isLandscape, activeNightMode) {

                val window = (context as? Activity)?.window

                if (isLandscape) {
                    window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }

                if (window != null) {
                    val params = window.attributes
                    params.screenBrightness = if (activeNightMode) {
                        0.02f
                    } else {
                        WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    }
                    window.attributes = params
                }

                onDispose {
                    window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    if (window != null) {
                        val params = window.attributes
                        params.screenBrightness =
                            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                        window.attributes = params
                    }
                }
            }

            if (isLandscape) {

                // --- LANDSCAPE DESK-CLOCK LAYOUT ---

                val cardHeight = (maxHeight * 0.62f).coerceIn(130.dp, 240.dp)
                val cardWidth = cardHeight * 0.82f

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null // Prevents bright ripple flash in a dark room
                        ) {
                            isNightMode = !isNightMode
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {

                    // Compact Top Bar: Title + Compact Alarm Pill
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(chromeAlpha),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "RETRO FLIP ALARM",
                            color = Color(0xFFB8B0A2),
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 3.sp,
                            fontSize = 13.sp
                        )

                        // AM/PM badge filter chip to toggle is24Hour
                        ToggleAmPmChip(context, is24Hour)

                        CompactAlarmPill(
                            alarmHour = alarmHour,
                            alarmMinute = alarmMinute,
                            alarmEnabled = alarmEnabled,
                            snoozeUntilMillis = snoozeUntilMillis,
                            snoozeUntilFormattedEpoch = snoozeUntilFormattedEpoch,
                            is24Hour = is24Hour,
                            onTimeClick = { showTimePicker = true },
                            onToggle = { enabled ->
                                AlarmPreferences.save(context, alarmHour, alarmMinute, enabled)
                                if (enabled) {
                                    AlarmScheduler.scheduleAlarm(context, alarmHour, alarmMinute)
                                } else {
                                    AlarmScheduler.cancelAlarm(context)
                                }
                            }
                        )
                    }

                    // Oversized Center Flip Clock
                    FlipClockRow(
                        hours = hours,
                        minutes = minutes,
                        cardWidth = cardWidth,
                        cardHeight = cardHeight,
                        cardColor = cardColor,
                        textColor = digitColor,
                        amPmBadge = amPmBadge,
                        onFlip = { soundPlayer.play() }
                    )

                    // Bottom Dismiss Button (only visible when ringing) or Spacer
                    if (isAlarmRinging) {
                        DismissAlarmButton(onClick = {
                            context.startService(
                                Intent(context, AlarmRingingService::class.java).apply {
                                    action = AlarmRingingService.ACTION_DISMISS
                                }
                            )
                        })
                    } else {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            } else {

                // --- PORTRAIT DESK-CLOCK LAYOUT ---

                Column(
                    modifier = Modifier.fillMaxSize(),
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

                    // AM/PM badge filter chip to toggle is24Hour
                    ToggleAmPmChip(context, is24Hour)

                    FlipClockRow(
                        hours = hours,
                        minutes = minutes,
                        cardWidth = 115.dp,
                        cardHeight = 150.dp,
                        amPmBadge = amPmBadge,
                        onFlip = { soundPlayer.play() }
                    )

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AnimatedVisibility(
                            visible = isAlarmRinging,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            DismissAlarmButton(onClick = {
                                context.startService(
                                    Intent(context, AlarmRingingService::class.java).apply {
                                        action = AlarmRingingService.ACTION_DISMISS
                                    }
                                )
                            })
                        }

                        // Full Portrait Alarm Card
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

                                    // Snooze Until small pill/badge for portrait mode when active
                                    val isSnoozeActive =
                                        snoozeUntilMillis > System.currentTimeMillis()

                                    // Edge-case:
                                    // The issue: In portrait mode, the Surface wrapping
                                    // "Snoozed until ..." has color = Color(0xFF1E1E1E), which is
                                    // the exact same background color as its parent Card, and no
                                    // internal padding or warm highlight color - making it blend
                                    // into the card background!
                                    // The fix: Give it a slightly lighter pill surface
                                    // (Color(0xFF2B2B2B), padding, and the same warm amber text
                                    // (Color(0xFFE07A5F) used in landscape so it visually pops
                                    // as an active status badge.
                                    AnimatedVisibility(visible = isSnoozeActive) {
                                        Surface(
                                            color = Color(0xFF2B2B2B),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.padding(top = 4.dp)
                                        ) {
                                            Text(
                                                text = "Snoozed until $snoozeUntilFormattedEpoch",
                                                color = Color(0xFFE07A5F),
                                                fontSize = 12.sp,
                                                fontFamily = FontFamily.Monospace,
                                                modifier = Modifier.padding(
                                                    horizontal = 8.dp,
                                                    vertical = 4.dp
                                                )
                                            )
                                        }
                                    }

                                    TextButton(
                                        onClick = { showTimePicker = true }
                                    ) {
                                        Text(
                                            text = formatHourMinute(
                                                hour24 = alarmHour,
                                                minute = alarmMinute,
                                                is24Hour),
                                            color = Color(0xFFF2ECE1),
                                            fontSize = 28.sp,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                } // time picker column

                                Switch(
                                    checked = alarmEnabled,
                                    onCheckedChange = { enabled ->
                                        // Persist the client's settings
                                        AlarmPreferences.save(
                                            context,
                                            alarmHour,
                                            alarmMinute,
                                            enabled
                                        )
                                        if (enabled) {
                                            AlarmScheduler.scheduleAlarm(
                                                context,
                                                alarmHour,
                                                alarmMinute
                                            )
                                        } else {
                                            AlarmScheduler.cancelAlarm(context)
                                        }
                                    }
                                ) // alarm switch
                            } // alarm row
                        } // alarm card
                    } // dismiss button and card column
                } // portrait column
            } // if/else landscape/portrait
        } //BoxWithConstraints
    } // Surface

    if (showTimePicker) {

        val pickerState = rememberTimePickerState(
            initialHour = alarmHour,
            initialMinute = alarmMinute,
            is24Hour = is24Hour // The AM/PM badge's is24Hour flag drives this now!
        )

        // Automatically default to compact keyboard input in landscape, with a toggle to switch
        var useKeyboardInput by rememberSaveable { mutableStateOf(isLandscape) }

        // Refactoring for Landscape
        BasicAlertDialog(
            onDismissRequest = { showTimePicker = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .wrapContentWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {

                    if (useKeyboardInput) {
                        TimeInput(state = pickerState)
                    } else {
                        TimePicker(state = pickerState)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Toggle between circular dial and compact keyboard input
                        IconButton(
                            onClick = { useKeyboardInput = !useKeyboardInput }
                        ) {
                            Icon(
                                imageVector = if (useKeyboardInput) Icons.Outlined.Schedule else Icons.Outlined.Keyboard,
                                contentDescription = "Toggle input mode"
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = { showTimePicker = false }
                            ) {
                                Text("Cancel")
                            }
                            TextButton(
                                onClick = {
                                    alarmHour = pickerState.hour
                                    alarmMinute = pickerState.minute
                                    showTimePicker = false
                                    AlarmPreferences.save(
                                        context,
                                        alarmHour,
                                        alarmMinute,
                                        alarmEnabled
                                    )
                                    if (alarmEnabled) {
                                        AlarmScheduler.scheduleAlarm(
                                            context,
                                            alarmHour,
                                            alarmMinute
                                        )
                                    }
                                }
                            ) {
                                Text("Set")
                            }
                        }
                    }
                }
            }
        }
    }
}

// Pass cardColor and textColor through FlipClockRow down to FlipDigitCard
// (with default values so the portrait FlipClockRow call doesn't even need changes).
@Composable
private fun FlipClockRow(
    hours: String,
    minutes: String,
    cardWidth: Dp,
    cardHeight: Dp,
    cardColor: Color = Color(0xFF1E1E1E),
    textColor: Color = Color(0xFFF2ECE1),
    amPmBadge: String?,
    onFlip: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        FlipDigitCard(
            value = hours,
            width = cardWidth,
            height = cardHeight,
            cardColor = cardColor,
            textColor = textColor,
            cornerBadge = amPmBadge,
            onFlip = onFlip
        )
        Text(
            text = ":",
            color = textColor,
            fontSize = (cardHeight.value * 0.45f).sp,
            fontFamily = FontFamily.Monospace
        )
        // Leave minutes corner badge null (default)
        FlipDigitCard(
            value = minutes,
            width = cardWidth,
            height = cardHeight,
            cardColor = cardColor,
            textColor = textColor,
            onFlip = onFlip
        )
    }
}

@Composable
private fun CompactAlarmPill(
    alarmHour: Int,
    alarmMinute: Int,
    alarmEnabled: Boolean,
    snoozeUntilMillis: Long,
    snoozeUntilFormattedEpoch: String,
    is24Hour: Boolean,
    onTimeClick: () -> Unit,
    onToggle: (Boolean) -> Unit
) {
    Surface(
        color = Color(0xFF1E1E1E),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "ALARM",
                color = Color(0xFF9E9689),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
            // Ultra-compact snooze until Text in amber color for landscape mode
            val isSnoozeActive = snoozeUntilMillis > System.currentTimeMillis()
            AnimatedVisibility(visible = isSnoozeActive) {
                Text(
                    text = "ZZZ $snoozeUntilFormattedEpoch",
                    color = Color(0xFFE07A5F),
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
            TextButton(
                onClick = onTimeClick,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
            ) {
                Text(
                    text = formatHourMinute(
                        hour24 = alarmHour,
                        minute = alarmMinute,
                        is24Hour),
                    color = Color(0xFFF2ECE1),
                    fontSize = 20.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
            Switch(checked = alarmEnabled, onCheckedChange = onToggle)
        }
    }
}

@Composable
private fun DismissAlarmButton(
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD9534F)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        Text(
            text = "DISMISS ACTIVE ALARM",
            color = Color.White,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp
        )
    }
}

@Composable
fun ToggleAmPmChip(context: Context, is24Hour: Boolean) {
    // AM/PM badge filter chip to toggle is24Hour
    FilterChip(
        selected = is24Hour,
        onClick = { AlarmPreferences.set24Hour(context, !is24Hour) },
        label = {
            if (is24Hour) Text(text = "24H") else Text(text = "12H")
        }
    )

}

private fun formatHourMinute(
    hour24: Int,
    minute: Int,
    is24Hour: Boolean
): String {
    return if (is24Hour) {
        String.format(Locale.US, "%02d:%02d", hour24, minute)
    } else {
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        val amPm = if (hour24 < 12) "AM" else "PM"
        String.format(Locale.US, "%02d:%02d %s", hour12, minute, amPm)
    }
}