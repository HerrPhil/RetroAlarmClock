# Part 1: End-to-End Alarm Lifecycle Flow

To make an alarm clock reliable on modern Android (Android 13–16), the app separates **UI state**, **OS scheduling**, and **background audio/wake execution** across four distinct stages:

**Stage 1: Configuration & Reactive Persistence (AlarmPreferences)**

* **Single Source of Truth:** Every alarm is stored as an AlarmItem (id, hour in 0..23 24-hour format, minute, label, isEnabled, and snoozeUntilMillis).
* **Zero-Boilerplate Reactivity:** Rather than wiring callbacks between screens, services, and receivers, AlarmPreferences serializes the alarm list to JSON in SharedPreferences and exposes a StateFlow\<List\<AlarmItem\>\>. Whenever an alarm is edited, toggled, fired, or snoozed, the UI recomposes automatically.
* **Surviving Configuration Changes:** An open Add/Edit dialog uses a custom Saver\<AlarmItem?, List\<Any\>\>  
  with rememberSaveable so rotating the device mid-edit preserves both the dialog and any unsaved time or label input.

**Stage 2: Exact Scheduling & Reboot Survival (AlarmScheduler & BootReceiver)**

* **Isolated PendingIntent Slots:** Each AlarmItem uses its unique positive id (e.g., 1001) as the PendingIntent request code for its primary alarm, and its negative \-id (\-1001) for snoozes. This lets multiple alarms and active snoozes coexist in Android's AlarmManager without overwriting one another.
* **Exact Wake-Up & Permission Fallback:** AlarmScheduler registers alarms via setExactAndAllowWhileIdle(RTC\_WAKEUP, ...) so Doze mode doesn't delay wake-up times, while guarding with canScheduleExactAlarms() to fall back gracefully if system permissions are revoked.
* **Reboot Recovery:** Because AlarmManager clears its queue on device restart, BootReceiver listens for BOOT\_COMPLETED, hydrates enabled alarms from AlarmPreferences, and re-registers them with the OS.

**Stage 3: The Broadcast Bridge (AlarmReceiver)**

* **Why Not Start a Service Directly?** Routing AlarmManager through a BroadcastReceiver first is a deliberate Android architectural requirement:
    1. **Guaranteed Wake Lock:** Android holds a CPU wake lock until AlarmReceiver.onReceive() finishes, preventing the device from falling back asleep before audio starts.
    2. **Background Service Exemption:** On Android 12+, receiving an RTC\_WAKEUP broadcast grants the temporary background exemption needed to call startForegroundService().
    3. **Immediate State Sync:** AlarmReceiver marks the single-shot alarm isEnabled \= false and clears snoozeUntilMillis \= 0L before starting the ringing service, keeping the UI toggle accurate even if the app was closed.

**Stage 4: Lock-Screen Wake, Audio & Snooze (AlarmRingingService & AlarmRingingActivity)**

* **Foreground Media & Vibration:** AlarmRingingService runs as a mediaPlayback foreground service, looping the system alarm tone (USAGE\_ALARM) and running a waveform vibration pattern independently of any Activity lifecycle.
* **Waking Over the Lock Screen:** The service attaches a high-priority fullScreenIntent to its foreground notification (plus setContentIntent if the device is already unlocked). When locked, Android wakes the display and launches AlarmRingingActivity using setShowWhenLocked(true) and setTurnScreenOn(true)—intentionally avoiding requestDismissKeyguard() so rotating the ringing screen sideways never triggers an intrusive PIN/pattern prompt.
* **Dismiss vs. Snooze:** Tapping **Dismiss** stops the service and cleans up the notification; tapping **Snooze** schedules a \-id alarm 5 minutes out, updates snoozeUntilMillis so a countdown badge appears on the main screen, and stops the ringing service.

---

# Part 2: Deep Dive into UI & UX Engineering Decisions

**1\. 3D Split-Flap Geometry & Mechanical Sound (FlipCard.kt)**

Simulating a physical Solari split-flap display in Jetpack Compose requires solving two visual illusions: **bisecting a single glyph cleanly** and **avoiding a backwards mirror image mid-flip**.

kotlin

```
// Bisecting a full-height digit inside a half-height clipped window
Box(
    modifier = modifier
        .clipToBounds()
        .background(cardColor),
    contentAlignment = Alignment.Center
) {
    Box(
        modifier = Modifier
            .requiredHeight(fullHeight)
            .offset(y = if (isTop) fullHeight / 4 else -fullHeight / 4),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, fontSize = fontSize, /* ... */)
    }
}
```

Use code with caution.

* **Glyph Bisection:** Each HalfCard is a clipped container (height / 2), while its inner Text box is forced to requiredHeight(fullHeight). Shifting the inner box by \+fullHeight / 4 (top half) or \-fullHeight / 4 (bottom half) aligns the top or bottom 50% of the number right against the center seam.
* **The \-90° Edge-On Swap:** Animatable rotates rotationX from 0° to \-180°.
    * From 0° to \-90°, the flap pivots from its bottom edge (TransformOrigin(0.5f, 1f)), showing the top half of the *old* digit falling forward while revealing the static top half of the *new* digit behind it.
    * At \-90° (edge-on to the viewer), the flap swaps to the bottom half of the *new* digit, switches its hinge to its top edge (TransformOrigin(0.5f, 0f)), and remaps the angle (180f \+ flipAngle.value) from \+90° down to 0° so the new bottom half lands right-side-up.
* **Low-Latency Audio:** SoundPool preloads a short .ogg mechanical click into memory (USAGE\_ASSISTANCE\_SONIFICATION) and triggers on every digit change, preserving the tactile charm of an analog clock without latency.

**2\. Posture-Based Adaptation (Single-Screen Master–Detail)**

Instead of separating "Alarms" and "Desk Clock" into two screens with navigation bars, the app treats **physical device orientation as the navigation gesture**:

* **Portrait (Setup Posture):** Displays a compact flip clock above a scrollable LazyColumn of saved alarms for one-handed management.
* **Landscape (Ambient / Docked Posture):** BoxWithConstraints scales the flip cards proportionally (maxHeight \* 0.62f) to fill the screen, collapses all alarms into a single **"Next Alarm"** status pill, and enables FLAG\_KEEP\_SCREEN\_ON.
* **Viewport-Aware Dialogs:** In landscape, the Add/Edit dialog adapts to screen width—using a side-by-side circular TimePicker \+ label column on wide screens (\>= 840dp), and automatically locking to compact TimeInput on narrower landscape phones (\< 840dp) so vertical dial scrubbing never conflicts with scrolling.

**3\. Bedside OLED Night-Mode Dimming**

To make the clock usable in a pitch-black bedroom without harsh glare:

* **Wavelength & Contrast Shift:** Tapping the landscape screen interpolates (animateColorAsState) the background to near-true OLED black (\#050505), cards to \#0E0909, and digits to low-wavelength red-amber (\#B83B2A) to preserve night vision, while fading non-essential UI chrome to 35% opacity.
* **Hardware Backlight Override:** A DisposableEffect overrides window.attributes.screenBrightness to a user-tunable 2%–35% range while active, restoring BRIGHTNESS\_OVERRIDE\_NONE (\-1f) when returning to portrait or exiting night mode.
* **Zero-Shift Auto-Hiding Slider:** Adjusting the brightness slider resets a 4-second LaunchedEffect timer. Instead of AnimatedVisibility (which could shift layout bounds), animateFloatAsState fades the slider's .alpha() inside a fixed-height 52.dp slot and removes hit-testing once alpha \== 0f—so the flip cards never move a single pixel.