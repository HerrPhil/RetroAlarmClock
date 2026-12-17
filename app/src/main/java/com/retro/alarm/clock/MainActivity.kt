package com.retro.alarm.clock

import android.Manifest
import android.annotation.SuppressLint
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BrightnessLow
import androidx.compose.material.icons.outlined.Delete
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerLayoutType
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import kotlin.math.roundToInt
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

@SuppressLint("ConfigurationScreenWidthHeight")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RetroFlipClockAlarmApp() {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Alarms Feature: handle lists

    // Hydrate preferences on first composition - wrap in remember to only run when changed.
    // Opt to ignore the returned list of AlarmItems.
    remember { AlarmPreferences.load(context) }
    val alarms by AlarmPreferences.alarmsFlow.collectAsState()
    val isAlarmRinging by AlarmRingingService.isRinging.collectAsState()
    val is24Hour by AlarmPreferences.is24HourFlow.collectAsState()
    val nightBrightness by AlarmPreferences.nightBrightnessFlow.collectAsState()
    val soundPlayer = rememberFlipSoundPlayer()
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // At any point in time the client can pick an alarm to edit.
    // Non-null means the Add/Edit dialog is open for that AlarmItem.
    var editingAlarm by rememberSaveable(stateSaver = AlarmItemSaver) {
        mutableStateOf(null)
    }

    // Find the earliest enabled alarm (or snoozed alarm)
    // to display in Landscape's CompactAlarmPill.
    // Refinement: We know that nowMillis ticks (changes) every second.
    // Therefore, we pass nowMillis / 60_000L (the current minute) as a second key.
    // That ensures that if an alarm time passes or expires, nextActiveAlarm stays accurate
    // to the minute without recalculating every second.
    val nextActiveAlarm = remember(alarms, nowMillis / 60_000L) {
        alarms.filter { it.isEnabled }.minByOrNull { alarm ->
            if (alarm.snoozeUntilMillis > System.currentTimeMillis()) {
                alarm.snoozeUntilMillis
            } else {
                // Sort enabled alarms by next upcoming HH:mm
                val now = java.util.Calendar.getInstance()
                val candidate = java.util.Calendar.getInstance().apply {
                    set(java.util.Calendar.HOUR_OF_DAY, alarm.hour)
                    set(java.util.Calendar.MINUTE, alarm.minute)
                    set(java.util.Calendar.SECOND, 0)
                    // If this candidate is before right now,
                    // craft the next time it can occur by adding a day.
                    if (before(now)) add(java.util.Calendar.DAY_OF_YEAR, 1)
                }
                candidate.timeInMillis
            }
        }
    }

    // --- Night Mode State & Smooth Transitions ---
    var isNightMode by rememberSaveable { mutableStateOf(false) }
    val activeNightMode = isLandscape && isNightMode
    var showBrightnessSlider by remember { mutableStateOf(false) }

    // Clock ticker - trigger re-composition every second.
    // For AM/PM badge feature, track Calendar or current time.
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

    // Show the slider when entering night mode, and reset the 4-second countdown
    // every time `nightBrightness` changes while dragging!
    LaunchedEffect(activeNightMode, nightBrightness) {
        if (activeNightMode) {
            showBrightnessSlider = true
            delay(4000L.milliseconds)
            showBrightnessSlider = false
        } else {
            showBrightnessSlider = false
        }
    }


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
            DisposableEffect(isLandscape, activeNightMode, nightBrightness) {

                val window = (context as? Activity)?.window

                if (isLandscape) {
                    window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }

                if (window != null) {
                    val params = window.attributes
                    params.screenBrightness = if (activeNightMode) {
                        nightBrightness // Dynamically tracks 0.02f..0.35f in real time!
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
                            if (!isNightMode) {
                                isNightMode = true
                            } else if (!showBrightnessSlider) {
                                // Slider auto-hid: tap once to bring the controls back without blinding you
                                showBrightnessSlider = true
                            } else {
                                // Slider is already visible: tap again to exit night mode
                                isNightMode = false
                            }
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

                        // used to access time picker dialog to edit alarm values.
                        // Leverage change to editingAlarm to show dialog.
                        CompactAlarmPill(
                            nextAlarm = nextActiveAlarm,
                            is24Hour = is24Hour,
                            onPillClick = {
                                editingAlarm = nextActiveAlarm ?: AlarmItem(
                                    id = AlarmPreferences.nextAvailableId(),
                                    hour = 7,
                                    minute = 0,
                                    isEnabled = true,
                                )
                            },
                            onToggleOff = { alarm ->
                                AlarmScheduler.cancelAlarm(context, alarm.id)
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
                                Intent(
                                    context,
                                    AlarmRingingService::class.java
                                ).apply {
                                    action = AlarmRingingService.ACTION_DISMISS
                                }
                            )
                        })
                    } else {

                        // Fixed-height slot prevents the flip clock
                        // from jumping when the slider fades out.

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            // package is necessary to avoid calling ColumnScope.AnimatedVisibility!
                            androidx.compose.animation.AnimatedVisibility(
                                visible = activeNightMode && showBrightnessSlider,
                                enter = fadeIn(animationSpec = tween(250)),
                                exit = fadeOut(animationSpec = tween(600))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth(0.65f)
                                        .alpha(0.75f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.BrightnessLow,
                                        contentDescription = "Night brightness",
                                        tint = Color(0xFFB83B2A)
                                    )
                                    Slider(
                                        value = nightBrightness,
                                        onValueChange = { newValue ->
                                            AlarmPreferences.setNightBrightness(context, newValue)
                                        },
                                        valueRange = 0.02f..0.35f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = Color(0xFFB83B2A),
                                            activeTrackColor = Color(0xFFB83B2A),
                                            inactiveTrackColor = Color(0xFF2B1411)
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${(nightBrightness * 100).roundToInt()}%",
                                        color = Color(0xFFB83B2A),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            } else {

                // --- PORTRAIT DESK-CLOCK LAYOUT ---

                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {

                    // Revised Portrait for multi-alarm list
                    // Header + 12H/24H Chip

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "RETRO FLIP ALARM",
                            color = Color(0xFFB8B0A2),
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 3.sp,
                            fontSize = 14.sp
                        )
                        // am/pm derives from is24Hour value
                        ToggleAmPmChip(context, is24Hour)
                    }

                    // Flip Clock
                    FlipClockRow(
                        hours = hours,
                        minutes = minutes,
                        cardWidth = 110.dp,
                        cardHeight = 140.dp,
                        amPmBadge = amPmBadge,
                        onFlip = { soundPlayer.play() }
                    )

                    // Active Ringing Banner
                    AnimatedVisibility(
                        visible = isAlarmRinging,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        DismissAlarmButton(
                            onClick = {
                                context.startService(
                                    Intent(
                                        context,
                                        AlarmRingingService::class.java
                                    ).apply {
                                        action = AlarmRingingService.ACTION_DISMISS
                                    }
                                )
                            }
                        )
                    }

                    // Section Header + Add Alarm Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "ALARMS (${alarms.size})",
                            color = Color(0xFF9E9689),
                            fontSize = 12.sp,
                            letterSpacing = 2.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        TextButton(
                            onClick = {
                                editingAlarm = AlarmItem(
                                    id = AlarmPreferences.nextAvailableId(),
                                    hour = 7,
                                    minute = 0,
                                    label = "",
                                    isEnabled = true
                                )
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Add alarm",
                                tint = Color(0xFFE07A5F)
                            )
                            Text(
                                text = "ADD",
                                color = Color(0xFFE07A5F),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Scrollable List of Saved Alarms

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(alarms, key = { it.id }) { alarm ->
                            AlarmItemCard(
                                alarm = alarm,
                                is24Hour = is24Hour,
                                onEdit = { editingAlarm = alarm },
                                onToggle = { enabled: Boolean ->
                                    // copy the alarm with client-selected enabled flag
                                    val updated = alarm.copy(
                                        isEnabled = enabled,
                                        snoozeUntilMillis = 0L // reset snooze until
                                    )
                                    // persist to Flow
                                    AlarmPreferences.upsertAlarm(context, updated)
                                    if (enabled) {
                                        AlarmScheduler.scheduleAlarm(context, updated)
                                    } else {
                                        AlarmScheduler.cancelAlarm(context, alarm.id)
                                    }
                                },
                                onDelete = {
                                    AlarmScheduler.cancelAlarm(context, alarm.id)
                                    AlarmPreferences.deleteAlarm(context, alarm.id)
                                }
                            )
                        }
                    }
                } // portrait column
            } // if/else landscape/portrait
        } //BoxWithConstraints
    } // Surface


    // new - configure picker based on editing alarm under modification!
    // When editing alarm is set then let the picker dialog be composed.

    editingAlarm?.let { targetAlarm ->
        val pickerState = rememberTimePickerState(
            initialHour = targetAlarm.hour,
            initialMinute = targetAlarm.minute,
            is24Hour = is24Hour // The AM/PM badge's is24Hour flag drives this now!
        )
        var labelText by rememberSaveable(targetAlarm.id) { mutableStateOf(targetAlarm.label) }

        // In landscape, require at least 840dp of horizontal width to fit the dial + side controls
        val canShowDial = !isLandscape || configuration.screenWidthDp >= 840

        // Default to compact keyboard input in landscape.
        // Otherwise, force keyboard input whenever `canShowDial` is false.
        var useKeyboardInput by rememberSaveable(isLandscape, canShowDial) {
            mutableStateOf(isLandscape || !canShowDial)
        }
        val effectiveKeyboardInput = if (!canShowDial) true else useKeyboardInput

        BasicAlertDialog(
            onDismissRequest = { editingAlarm = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            // Expand the dialog window itself to 92% of the landscape screen width.
            modifier = if (isLandscape && !effectiveKeyboardInput) {
                Modifier.fillMaxWidth(0.92f)
            } else {
                Modifier.wrapContentWidth()
            }
        ) {

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .wrapContentWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
            ) {

                // latest revision - remove scrolling and selectively display time input or time picker
                if (isLandscape && !effectiveKeyboardInput) { // is landscape and use time picker
                    // --- WIDE LANDSCAPE (>= 840dp): Circular Dial + Side Controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        TimePicker(
                            state = pickerState,
                            layoutType = TimePickerLayoutType.Horizontal
                        )

                        // Right-hand Column matches TimePicker's exact height
                        // and pins actions to the bottom!
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {

                            // Top spacer balances the bottom action row
                            // so `Label` stays vertically centered!
                            Spacer(modifier = Modifier.height(32.dp))

                            OutlinedTextField(
                                value = labelText,
                                onValueChange = { labelText = it },
                                label = { Text("Label (optional)") },
                                singleLine = true,
                                maxLines = 1,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 64.dp),
                            )

                            // Bottom-right aligned action bar
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                IconButton(onClick = { useKeyboardInput = !useKeyboardInput }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Keyboard,
                                        contentDescription = "Toggle input mode"
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = { editingAlarm = null }) {
                                        Text("Cancel")
                                    }

                                    TextButton(
                                        onClick = {
                                            val savedAlarm = targetAlarm.copy(
                                                hour = pickerState.hour,
                                                minute = pickerState.minute,
                                                label = labelText.trim(),
                                                isEnabled = true,
                                                snoozeUntilMillis = 0L
                                            )
                                            AlarmPreferences.upsertAlarm(context, savedAlarm)
                                            AlarmScheduler.scheduleAlarm(context, savedAlarm)
                                            editingAlarm = null // aka close the dialog
                                        }
                                    ) {
                                        Text("Save")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // PORTRAIT OR COMPACT LANDSCAPE (< 840dp): Stacked Layout ---
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (effectiveKeyboardInput) {
                            TimeInput(state = pickerState)
                        } else {
                            TimePicker(state = pickerState)
                        }

                        OutlinedTextField(
                            value = labelText,
                            onValueChange = { labelText = it },
                            label = { Text("Label (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = if (canShowDial) {
                                Arrangement.SpaceBetween
                            } else {
                                // Keeps Cancel/Save cleanly right-aligned when toggle is hidden
                                Arrangement.End
                            }
                        ) {
                            if (canShowDial) {
                                IconButton(onClick = { useKeyboardInput = !useKeyboardInput }) {
                                    Icon(
                                        imageVector = if (useKeyboardInput) Icons.Outlined.Schedule else Icons.Outlined.Keyboard,
                                        contentDescription = "Toggle input mode"
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { editingAlarm = null }) {
                                    Text("Cancel")
                                }

                                TextButton(
                                    onClick = {
                                        val savedAlarm = targetAlarm.copy(
                                            hour = pickerState.hour,
                                            minute = pickerState.minute,
                                            label = labelText.trim(),
                                            isEnabled = true,
                                            snoozeUntilMillis = 0L
                                        )
                                        AlarmPreferences.upsertAlarm(context, savedAlarm)
                                        AlarmScheduler.scheduleAlarm(context, savedAlarm)
                                        editingAlarm = null // aka close the dialog
                                    }
                                ) {
                                    Text("Save")
                                }
                            }
                        }
                    }
                }
            } // Surface of the BasicAlertDialog
        } // BasicAlertDialog
    } // let editingAlarm show dialog when it is set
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
    nextAlarm: AlarmItem?,
    is24Hour: Boolean,
    onPillClick: () -> Unit,
    onToggleOff: (AlarmItem) -> Unit
) {
    // learn the platform locale
    val locale = LocalLocale.current.platformLocale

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
                text = nextAlarm?.label?.ifBlank { "NEXT ALARM" } ?: "ALARM",
                color = Color(0xFF9E9689),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )

            // Deal with the next alarm
            if (nextAlarm != null) {
                // Determine whether the alarm is snoozed
                val isSnoozed = nextAlarm.snoozeUntilMillis > System.currentTimeMillis()
                if (isSnoozed) {
                    // Remember the 3 attributes when they change
                    // then format the snooze until string again.
                    // Otherwise, it remains unchanged from the previous formatting.
                    // Improves recomposition performance.
                    val snoozeUntilFormattedEpoch = remember(
                        nextAlarm.snoozeUntilMillis,
                        locale,
                        is24Hour
                    ) {
                        SimpleDateFormat(
                            if (is24Hour) "HH:mm" else "hh:mm a",
                            locale
                        ).format(Date(nextAlarm.snoozeUntilMillis))
                    }
                    Text(
                        text = "ZZZ $snoozeUntilFormattedEpoch",
                        color = Color(0xFFE07A5F),
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                TextButton(
                    onClick = onPillClick,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = formatHourMinute(
                            hour24 = nextAlarm.hour,
                            minute = nextAlarm.minute,
                            is24Hour = is24Hour
                        ),
                        color = Color(0xFFF2ECE1),
                        fontSize = 20.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Switch(checked = true, onCheckedChange = { onToggleOff(nextAlarm) })
            } else {
                TextButton(
                    onClick = onPillClick,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = "+ SET ALARM",
                        color = Color(0xFFE07A5F),
                        fontSize = 14.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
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
private fun ToggleAmPmChip(context: Context, is24Hour: Boolean) {
    // chip to toggle is24Hour value
    // AM/PM badges transform based on this value
    FilterChip(
        selected = is24Hour,
        onClick = { AlarmPreferences.set24Hour(context, !is24Hour) },
        label = {
            if (is24Hour) Text(text = "24H") else Text(text = "12H")
        }
    )
}

@Composable
private fun AlarmItemCard(
    alarm: AlarmItem,
    is24Hour: Boolean,
    onEdit: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val locale = LocalLocale.current.platformLocale
    val isSnoozeActive = alarm.snoozeUntilMillis > System.currentTimeMillis()
    // Again, memoize snooze text to only contribute to recomposition
    // when one of its 3 key values change.
    val snoozeText = remember(
        alarm.snoozeUntilMillis,
        is24Hour,
        locale
    ) {
        if (isSnoozeActive) {
            SimpleDateFormat(if (is24Hour) "HH:mm" else "hh:mm a", locale)
                .format(Date(alarm.snoozeUntilMillis))
        } else ""// no snooze text derived when inactive!
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEdit() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {

            Column(modifier = Modifier.weight(1f)) {
                if (alarm.label.isNotBlank()) {
                    Text(
                        text = alarm.label.uppercase(),
                        color = Color(0xFF9E9689),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )
                }

                Text(
                    text = formatHourMinute(alarm.hour, alarm.minute, is24Hour),
                    color = if (alarm.isEnabled) Color(0xFFF2ECE1) else Color(0xFF7A746B),
                    fontSize = 26.sp,
                    fontFamily = FontFamily.Monospace
                )

                // animated snooze until text goes here
                AnimatedVisibility(visible = isSnoozeActive) {
                    Surface(
                        color = Color(0xFF2B2B2B),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Text(
                            text = "Snoozed until $snoozeText",
                            color = Color(0xFFE07A5F),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(
                    checked = alarm.isEnabled,
                    onCheckedChange = onToggle
                )
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Delete alarm",
                        tint = Color(0xFF9E9689)
                    )
                }
            }
        }
    }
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