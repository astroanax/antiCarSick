# AntiCarSick — Android Vehicle Motion Cues App

> **For Hermes:** Use subagent-driven-development skill to implement this plan task-by-task.

**Goal:** Build an Android app that displays animated peripheral dots overlaid on all apps, driven by real-time accelerometer/gyroscope data, to reduce motion sickness while using a phone in a moving vehicle — replicating Apple's "Vehicle Motion Cues" feature.

**Architecture:** A foreground service hosts a transparent system overlay (TYPE_APPLICATION_OVERLAY) that renders animated dots on a custom SurfaceView/Canvas. A sensor fusion pipeline (accelerometer + gyroscope + magnetometer) computes device orientation and linear acceleration relative to the vehicle frame. Dots translate horizontally/vertically in proportion to detected lateral and longitudinal accelerations. The app is controlled via a notification and a minimal settings Activity.

**Tech Stack:** Kotlin, Jetpack Compose (settings UI only), Android Sensor API (SensorManager, TYPE_LINEAR_ACCELERATION, TYPE_GAME_ROTATION_VECTOR), WindowManager with TYPE_APPLICATION_OVERLAY, Notification Foreground Service, Room (optional, for settings persistence), Gradle/Kotlin DSL.

---

## 1. Feature Analysis: Apple Vehicle Motion Cues

Based on The Verge article and Apple's documentation, the key behaviors are:

| Feature | Apple Implementation |
|---|---|
| **Dot placement** | Periphery of screen only (not center) |
| **Dot movement** | Dots translate opposite to perceived motion: car turns right → dots sweep left; car brakes → dots slide forward (down on screen) |
| **Dot appearance** | Small circles, dark on light backgrounds; invert to white on dark. Configurable color, size, density |
| **Motion detection** | Uses accelerometer + gyroscope to detect vehicle turning, braking, accelerating |
| **Auto mode** | Can auto-enable when vehicle motion detected; can be toggled manually |
| **Platform** | iOS, iPadOS, macOS; **No Android equivalent exists** |

---

## 2. Technical Analysis: Android Overlay Approaches

### Option A: System Alert Window (TYPE_APPLICATION_OVERLAY)
- **Permission:** `SYSTEM_ALERT_WINDOW` — user grants via Settings → Apps → Special access → Display over other apps
- **Capability:** Draws over all apps including Settings. Does NOT draw over system dialogs or lock screen on Android 12+.
- **Battery:** Minimal overhead — only when overlay is visible. No background polling.
- **Google Play:** Allowed for non-accessibility apps. No special review burden.
- **Limitation:** Cannot draw over lock screen (Android 12+). Minor; user won't be on lock screen while actively using the phone.
- **Verdict: BEST CHOICE** — minimal permissions, no review friction, sufficient coverage.

### Option B: Accessibility Service
- **Permission:** User enables in Settings → Accessibility → [app]. Must accept a scary warning dialog.
- **Capability:** Can draw over everything including system UI. Also provides access to window content, node trees, etc.
- **Battery:** Moderate — service runs continuously, the system keeps the process alive.
- **Google Play:** Heavily restricted since 2022. Google requires justification; apps that misuse accessibility services get banned. A motion cue overlay is NOT a legitimate accessibility use case by Google's policy.
- **Risk:** App may be flagged/banned from Play Store. Sideload-only viable.
- **Verdict: REJECT** — unnecessary capability, high Play Store risk, worse battery.

### Option C: Foreground Service + System Alert Window (COMBINED)
- **Foreground Service:** Keeps sensor listener alive reliably even when app is backgrounded. Shows persistent notification (required by Android 8+).
- **System Alert Window:** Handles the actual overlay rendering.
- **Verdict: THIS IS THE RECOMMENDED ARCHITECTURE** — combines reliable background sensor reading with overlay drawing.

### Option D: Floating Window via WindowManager (same as A, but clarifying)
- The `WindowManager.addView()` with `TYPE_APPLICATION_OVERLAY` is the standard API for drawing over other apps.
- Layout params: `MATCH_PARENT` × `MATCH_PARENT`, `FLAG_NOT_FOCUSABLE` (so touches pass through), `FLAG_NOT_TOUCHABLE` if we don't need any interaction with the overlay at all.
- Pixel format: `PixelFormat.TRANSLUCENT` for transparency.

### Decision Summary

| Criterion | Overlay (A) | Accessibility (B) | Fg Service + Overlay (C) |
|---|---|---|---|
| Play Store safe | ✅ Yes | ❌ Risk of ban | ✅ Yes |
| Draw over all apps | ✅ | ✅ | ✅ |
| Background sensor | ❌ App killed | ✅ | ✅ |
| Battery impact | Low | Medium | Low |
| User permission friction | Low (one toggle) | High (scary dialog) | Low (one toggle + notification) |
| Lock screen overlay | ❌ (12+) | ✅ | ❌ (12+) |

**Winner: Option C — Foreground Service + TYPE_APPLICATION_OVERLAY**

---

## 3. Sensor Fusion Strategy

### Problem
The phone is in a moving vehicle. We need to distinguish:
- **Lateral acceleration** (turning left/right) → translate dots horizontally
- **Longitudinal acceleration** (braking/accelerating) → translate dots vertically
- **Device orientation** (portrait/landscape, tilted) → rotate the motion vector accordingly

### Approach
1. **TYPE_LINEAR_ACCELERATION** (Sensor type 10) — provides acceleration minus gravity. This is the raw motion of the device. Available on most devices (falls back to TYPE_ACCELEROMETER minus gravity estimate if not).
2. **TYPE_GAME_ROTATION_VECTOR** (Sensor type 15) — provides device orientation without needing magnetometer. More reliable in vehicles (magnetic interference from engine/metal).
3. **Sensor fusion:** Transform linear acceleration from device coordinate frame → world coordinate frame using the rotation vector. Extract lateral (perpendicular to device forward) and longitudinal (along device forward) components.
4. **Low-pass filter:** Apply a simple exponential moving average (α ≈ 0.3) to smooth sensor noise and avoid jittery dots.
5. **Threshold:** Ignore accelerations below ~0.3 m/s² to avoid dot movement when stationary or on smooth roads.

### Fallback
If `TYPE_LINEAR_ACCELERATION` is unavailable, use `TYPE_ACCELEROMETER` and subtract the gravity vector estimated from `TYPE_GAME_ROTATION_VECTOR`.

---

## 4. Dot Rendering Design

### Layout
- A transparent `View` (custom `View` subclass) filling the entire screen via `WindowManager`
- Canvas draws dots only in a peripheral margin zone (inner ~80% is left transparent so content is visible)
- Dots are small circles: default 8px diameter, dark gray (#333333) with 60% opacity

### Animation
- Each dot has a base position (randomly assigned within the peripheral zone at init)
- On each sensor update (~50Hz), each dot is displaced by `(dx, dy)` = (lateral_accel × scale, longitudinal_accel × scale)
- Scale factor: ~30 px per m/s² (tunable)
- Dots smoothly return to base position (spring or lerp) when acceleration drops to zero
- Dot color inverts to white (#FFFFFF) when underlying content is dark (optional: detect via screenshot/AccessibilityNodeInfo — too expensive). Simpler: let user pick dark or light dot color, or add a brightness threshold setting.

### Dot Count & Density
- Default: ~40 dots around periphery
- Configurable: Low (20), Medium (40), High (60)
- Positioned in a margin strip ~15% of screen width on each side, ~15% of screen height on top/bottom

---

## 5. App Structure

```
android-anti-carsick/
├── app/
│   ├── src/main/
│   │   ├── java/com/anticarsick/
│   │   │   ├── AntiCarSickApp.kt              # Application class
│   │   │   ├── MainActivity.kt                 # Settings/compose UI
│   │   │   ├── service/
│   │   │   │   ├── MotionCueService.kt         # Foreground service
│   │   │   │   └── OverlayManager.kt           # WindowManager overlay control
│   │   │   ├── sensor/
│   │   │   │   ├── SensorFusion.kt             # Sensor data processing
│   │   │   │   └── MotionDetector.kt           # Vehicle motion detection (auto-mode)
│   │   │   ├── overlay/
│   │   │   │   ├── MotionCueView.kt            # Custom View — dot rendering
│   │   │   │   ├── DotConfig.kt                # Dot appearance parameters
│   │   │   │   └── MotionCueAnimator.kt        # Animation loop (Choreographer)
│   │   │   └── ui/
│   │   │       └── SettingsScreen.kt           # Compose settings UI
│   │   ├── res/
│   │   │   ├── layout/
│   │   │   │   └── settings_activity.xml       # Compose host (if not using setContent)
│   │   │   ├── values/
│   │   │   │   ├── strings.xml
│   │   │   │   └── themes.xml
│   │   │   └── drawable/
│   │   │       └── ic_notification.xml
│   │   └── AndroidManifest.xml
│   ├── build.gradle.kts
│   └── proguard-rules.pro
├── build.gradle.kts                            # Root build file
├── settings.gradle.kts
├── gradle.properties
├── gradle/
│   └── wrapper/
│       ├── gradle-wrapper.jar
│       └── gradle-wrapper.properties
└── PLAN.md
```

---

## 6. Step-by-Step Implementation Plan

### Task 1: Project Scaffolding
**Objective:** Create a minimal Android project that compiles and installs.

**Files:**
- Create: `android-anti-carsick/build.gradle.kts`
- Create: `android-anti-carsick/settings.gradle.kts`
- Create: `android-anti-carsick/gradle.properties`
- Create: `android-anti-carsick/app/build.gradle.kts`
- Create: `android-anti-carsick/app/src/main/AndroidManifest.xml`
- Create: `android-anti-carsick/app/src/main/java/com/anticarsick/AntiCarSickApp.kt`
- Create: `android-anti-carsick/app/src/main/java/com/anticarsick/MainActivity.kt`
- Create: `android-anti-carsick/app/src/main/res/values/strings.xml`
- Create: `android-anti-carsick/app/src/main/res/values/themes.xml`

**Steps:**
1. Write all project files (Gradle wrapper config, build scripts, manifest, minimal Activity)
2. Set compileSdk = 35, minSdk = 26 (Android 8.0), targetSdk = 35
3. Add dependencies: `androidx.core:core-ktx`, `androidx.activity:activity-compose`, `androidx.compose.material3`, `org.jetbrains.kotlinx:kotlinx-coroutines-android`
4. Create `MainActivity` with a simple "Hello AntiCarSick" Compose screen
5. Verify build compiles (if Gradle is available; otherwise verify structure)

**Verification:** Project structure is complete, manifest is valid, Kotlin files have no syntax errors.

---

### Task 2: Overlay Permission & OverlayManager
**Objective:** Handle SYSTEM_ALERT_WINDOW permission and manage the transparent overlay window.

**Files:**
- Create: `android-anti-carsick/app/src/main/java/com/anticarsick/service/OverlayManager.kt`

**Steps:**
1. Create `OverlayManager` class that:
   - Takes `Context` as constructor parameter
   - Has `hasPermission(): Boolean` — checks `Settings.canDrawOverlays(context)`
   - Has `requestPermission(activity: Activity)` — launches `Settings.ACTION_MANAGE_OVERLAY_PERMISSION` intent
   - Has `showOverlay(view: View)` — adds view to WindowManager with `TYPE_APPLICATION_OVERLAY`, `MATCH_PARENT` × `MATCH_PARENT`, `FLAG_NOT_TOUCHABLE`, `FLAG_NOT_FOCUSABLE`, `PixelFormat.TRANSLUCENT`
   - Has `hideOverlay()` — removes the view from WindowManager
   - Has `updateOverlay(view: View)` — removes and re-adds (for config changes)
2. Use `WindowManager.LayoutParams` with:
   ```
   type = TYPE_APPLICATION_OVERLAY
   flags = FLAG_NOT_TOUCHABLE or FLAG_NOT_FOCUSABLE
   format = PixelFormat.TRANSLUCENT
   width = MATCH_PARENT
   height = MATCH_PARENT
   ```

**Verification:** Class compiles. Permission check and request flow are correct per Android docs.

---

### Task 3: Dot Configuration & MotionCueView
**Objective:** Create the custom View that renders animated dots on a transparent canvas.

**Files:**
- Create: `android-anti-carsick/app/src/main/java/com/anticarsick/overlay/DotConfig.kt`
- Create: `android-anti-carsick/app/src/main/java/com/anticarsick/overlay/MotionCueView.kt`

**Steps:**
1. Create `DotConfig` data class:
   ```kotlin
   data class DotConfig(
       val dotCount: Int = 40,          // 20, 40, 60
       val dotRadius: Float = 8f,       // dp
       val dotColor: Int = 0x99333333.toInt(),  // dark gray 60% alpha
       val marginFraction: Float = 0.15f, // peripheral margin as fraction of screen
       val displacementScale: Float = 30f, // px per m/s²
       val returnSpeed: Float = 0.08f     // lerp factor per frame (0..1)
   )
   ```
2. Create `MotionCueView` extending `View`:
   - `init` block: generate dot base positions randomly within peripheral margin zones (left strip, right strip, top strip, bottom strip — excluding inner rectangle)
   - Store each dot as `data class Dot(val baseX: Float, val baseY: Float, var offsetX: Float = 0f, var offsetY: Float = 0f)`
   - `onDraw(canvas: Canvas)`: for each dot, compute current position = `(baseX + offsetX, baseY + offsetY)`, draw circle at that position with `Paint` using `DotConfig`
   - `fun updateDisplacement(dx: Float, dy: Float)`: store latest displacement, called from sensor callback
   - Internal frame callback: on each `invalidate()`, lerp each dot's offset toward the displacement value (smooth return animation)
   - Override `onAttachedToWindow` / `onDetachedFromWindow` to start/stop the Choreographer frame callback
   - Ensure `setWillNotDraw(false)` in init

**Verification:** View class compiles. Dot positions are within peripheral zones. Drawing logic is correct.

---

### Task 4: Sensor Fusion Pipeline
**Objective:** Read accelerometer + gyroscope, compute lateral/longitudinal acceleration in the device frame.

**Files:**
- Create: `android-anti-carsick/app/src/main/java/com/anticarsick/sensor/SensorFusion.kt`

**Steps:**
1. Create `SensorFusion` class:
   - Constructor takes `Context`
   - Registers listeners for `TYPE_LINEAR_ACCELERATION` (or fallback `TYPE_ACCELEROMETER`) and `TYPE_GAME_ROTATION_VECTOR` via `SensorManager`
   - `SensorEventListener.onSensorChanged()`:
     - For linear acceleration: store `(ax, ay, az)` in device frame
     - For rotation vector: convert to rotation matrix via `SensorManager.getRotationMatrixFromVector()`
     - Apply low-pass filter: `filteredAcc = α * newAcc + (1 - α) * prevAcc` (α = 0.3)
     - Transform filtered acceleration to "world" frame using rotation matrix
     - Extract lateral component (x) and longitudinal component (y)
     - Apply threshold: if `|component| < 0.3`, set to 0
     - Call `onMotionUpdate(lateralG: Float, longitudinalG: Float)` callback
   - `onAccuracyChanged`: no-op
   - `fun start()` / `fun stop()`: register/unregister listeners
   - `fun destroy()`: call stop + cleanup
2. Use `SensorManager.SENSOR_DELAY_GAME` (~20ms / 50Hz) for responsive updates

**Verification:** SensorFusion compiles. Callback interface is defined. Low-pass filter math is correct.

---

### Task 5: MotionCueService (Foreground Service)
**Objective:** Create the foreground service that ties sensor input to overlay rendering.

**Files:**
- Create: `android-anti-carsick/app/src/main/java/com/anticarsick/service/MotionCueService.kt`
- Modify: `android-anti-carsick/app/src/main/AndroidManifest.xml` (add service declaration + foreground service type)

**Steps:**
1. Update `AndroidManifest.xml`:
   - Add `<service android:name=".service.MotionCueService" android:foregroundServiceType="specialUse" android:exported="false" />`
   - Add `<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />`
   - Add `<uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE" />`
   - Add `<uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW" />`
   - Add `<uses-feature android:name="android.hardware.sensor.accelerometer" android:required="true" />`
2. Create `MotionCueService` extending `Service`:
   - `onCreate()`: initialize `SensorFusion`, `OverlayManager`, `MotionCueView`, `DotConfig`
   - `onStartCommand()`:
     - Create foreground notification (CHANNEL_ID = "anticarsick", channel name = "Motion Cues", IMPORTANCE_LOW)
     - Call `startForeground(NOTIFICATION_ID, notification)`
     - Check overlay permission → if not granted, show notification with intent to settings
     - Start sensor listening
     - Show overlay
   - `SensorFusion.onMotionUpdate(lateral, longitudinal)` callback:
     - `MotionCueView.updateDisplacement(lateral * config.displacementScale, longitudinal * config.displacementScale)`
   - `onDestroy()`: stop sensors, hide overlay, cleanup
   - `onBind()`: return null (not a bound service)
3. Notification channel setup (create on Android 8+):
   - Channel ID: `"anticarsick_motion_cues"`
   - Name: `"Motion Cues Active"`
   - Importance: `IMPORTANCE_LOW` (no sound/vibration)
   - Notification content: "Vehicle motion cues active" with stop action button

**Verification:** Service compiles. Manifest is valid. Foreground service type is correct for Android 14+.

---

### Task 6: MainActivity — Permission Flow & Toggle
**Objective:** Build the main Activity that checks permissions, starts/stops the service, and provides settings.

**Files:**
- Create: `android-anti-carsick/app/src/main/java/com/anticarsick/MainActivity.kt` (overwrite from Task 1)

**Steps:**
1. Rewrite `MainActivity` with Compose:
   - `onCreate`: check if overlay permission granted → if not, show rationale + request
   - Main screen shows:
     - Large toggle switch: "Motion Cues" (on/off)
     - When toggled ON: start `MotionCueService` via `ContextCompat.startForegroundService()`
     - When toggled OFF: stop service via `stopService(Intent)`
     - Status indicator: "Service running" / "Service stopped"
     - Permission status: "Overlay permission: granted / not granted"
   - Handle `ActivityResult` from overlay permission request
   - On resume, refresh permission status

**Verification:** Activity compiles. Permission flow is correct. Service start/stop intents are correct.

---

### Task 7: Settings UI — Dot Customization
**Objective:** Add settings for dot count, size, color, and displacement sensitivity.

**Files:**
- Create: `android-anti-carsick/app/src/main/java/com/anticarsick/ui/SettingsScreen.kt`
- Create: `android-anti-carsick/app/src/main/java/com/anticarsick/ui/SettingsState.kt`
- Modify: `android-anti-carsick/app/src/main/java/com/anticarsick/MainActivity.kt`

**Steps:**
1. Create `SettingsState`:
   - Holds current `DotConfig` values
   - Persists via `SharedPreferences`
   - Exposes `StateFlow<DotConfig>` for reactive UI
   - On change, sends broadcast or uses `LocalBroadcastManager` to notify service (or use a bound service pattern)
2. Create `SettingsScreen` Composable:
   - Dot count: `Slider` with labels "Low (20)" / "Medium (40)" / "High (60)"
   - Dot size: `Slider` 4dp–16dp
   - Displacement sensitivity: `Slider` 10–60 px/m/s²
   - Dot color: Two-button toggle (dark / light) since full color picker is YAGNI for v1
   - "Test dots" button: temporarily shows overlay on home screen
3. Update `MainActivity` to include settings below the main toggle

**Verification:** Settings UI compiles. SharedPreferences read/write is correct.

---

### Task 8: Notification Actions
**Objective:** Add a stop button to the foreground notification.

**Files:**
- Modify: `android-anti-carsick/app/src/main/java/com/anticarsick/service/MotionCueService.kt`

**Steps:**
1. Add a `PendingIntent` to stop the service:
   ```kotlin
   val stopIntent = Intent(this, MotionCueService::class.java).apply {
       action = ACTION_STOP
   }
   val stopPendingIntent = PendingIntent.getService(this, 0, stopIntent,
       PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
   ```
2. Add action to notification: `addAction(R.drawable.ic_stop, "Stop", stopPendingIntent)`
3. Handle `ACTION_STOP` in `onStartCommand()` → call `stopSelf()`

**Verification:** Notification displays with stop button. Pressing it stops the service.

---

### Task 9: Auto-Mode (Vehicle Motion Detection)
**Objective:** Auto-enable/disable motion cues when vehicle motion is detected.

**Files:**
- Create: `android-anti-carsick/app/src/main/java/com/anticarsick/sensor/MotionDetector.kt`
- Modify: `android-anti-carsick/app/src/main/java/com/anticarsick/service/MotionCueService.kt`
- Modify: `android-anti-carsick/app/src/main/java/com/anticarsick/ui/SettingsScreen.kt`

**Steps:**
1. Create `MotionDetector`:
   - Wraps `SensorFusion`
   - Tracks a rolling window of 5 seconds of acceleration magnitudes
   - If average magnitude > threshold (0.5 m/s²) for >2 seconds → emit `VehicleMotionDetected`
   - If average magnitude < threshold for >10 seconds → emit `VehicleMotionStopped`
   - Exposes `StateFlow<MotionState>` (UNKNOWN, MOVING, STOPPED)
2. Update `MotionCueService`:
   - If auto-mode enabled: observe `MotionDetector` state
   - On MOVING → show overlay + start sensors
   - On STOPPED (10s) → hide overlay, keep service alive for monitoring
3. Update settings:
   - Add toggle: "Auto mode" (on/off, default OFF)
   - Add threshold slider: sensitivity (low/medium/high)

**Verification:** MotionDetector compiles. Auto-enable/disable logic is correct. Service responds to motion state changes.

---

### Task 10: Edge Cases & Polish
**Objective:** Handle edge cases and polish the experience.

**Files:**
- Modify: various files as needed

**Steps:**
1. Handle orientation change: when device rotates (portrait ↔ landscape), recompute dot positions and remap motion vector accordingly
2. Handle `onConfigurationChanged` in service: recreate overlay view with new dimensions
3. Handle permission revoked while service running: stop service gracefully
4. Handle device without `TYPE_LINEAR_ACCELERATION`: use accelerometer + gravity subtraction fallback
5. Handle Android 14+ foreground service type restrictions: ensure `specialUse` type with proper description in manifest
6. Add battery optimization exemption prompt: guide user to disable battery optimization for the app (needed for reliable foreground service on some OEMs)
7. Handle screen off: optionally pause overlay to save battery (configurable)

**Verification:** Edge cases are handled. App doesn't crash on rotation, permission revocation, or missing sensors.

---

### Task 11: App Icon & Play Store Metadata
**Objective:** Create a minimal app icon and store listing description.

**Files:**
- Create: `android-anti-carsick/app/src/main/res/mipmap-*/ic_launcher.xml` (adaptive icon)
- Create: `android-anti-carsick/app/src/main/res/drawable/ic_launcher_foreground.xml` (vector icon)

**Steps:**
1. Create a simple vector icon: a circle with dots around the periphery (matches the app's visual metaphor)
2. Create adaptive icon XML referencing the vector
3. Write short description: "Reduce motion sickness with peripheral motion cues while using your phone in a moving vehicle."

**Verification:** Icon renders correctly at all densities.

---

## 7. Risks & Tradeoffs

| Risk | Mitigation |
|---|---|
| `SYSTEM_ALERT_WINDOW` draws over everything — can block interaction | Use `FLAG_NOT_TOUCHABLE` so all touches pass through |
| Foreground service notification is permanent | Use low-importance channel so it's quiet; user expects it |
| Some OEMs kill foreground services aggressively (Xiaomi, Huawei) | Guide user to disable battery optimization; document per-OEM steps |
| `TYPE_LINEAR_ACCELERATION` not available on all devices | Fallback to TYPE_ACCELEROMETER - gravity |
| Dot color inversion (dark/light) is hard without reading screen pixels | Skip auto-inversion in v1; let user manually pick dark or light |
| Android 14+ requires `foregroundServiceType` declaration | Use `specialUse` with proper metadata |
| Google Play may question SYSTEM_ALERT_WINDOW usage | App's purpose is clearly legitimate (accessibility/comfort); document in Play Store listing |

---

## 8. Open Questions

1. Should v1 include auto-mode (Task 9) or defer to v2? Recommendation: include it — it's a major UX improvement and not much extra code.
2. Should the app be open-source? Recommendation: yes, for trust (users are granting overlay permission to a small app).
3. Minimum SDK: 26 (Android 8) covers ~97% of devices. Acceptable.

---

## 9. Build Order Summary

1. **Task 1:** Scaffolding — project compiles
2. **Task 2:** OverlayManager — permission + window management
3. **Task 3:** MotionCueView + DotConfig — dot rendering
4. **Task 4:** SensorFusion — sensor processing
5. **Task 5:** MotionCueService — ties it all together (core feature works!)
6. **Task 6:** MainActivity — permission flow + toggle
7. **Task 7:** Settings UI — customization
8. **Task 8:** Notification actions — stop button
9. **Task 9:** Auto-mode — vehicle detection
10. **Task 10:** Edge cases & polish
11. **Task 11:** App icon & metadata

**After Task 6, the app is fully functional.** Tasks 7–11 are enhancements.
