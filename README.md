# AntiCarSick

Android application to reduce vehicle motion sickness using animated peripheral cues.

## Overview

AntiCarSick displays transparent, animated dots along the edges of the Android screen. These dots translate in response to vehicle acceleration, turning, and braking. The visual motion matches the acceleration forces sensed by the inner ear, reducing the sensory conflict that causes motion sickness.

## Implementation Details

The application uses the following technical approach:

1. Foreground Service: Runs a persistent background service to maintain sensor connection and update the system overlay.
2. System Alert Window: Draws translucent dots on top of other applications using WindowManager TYPE_APPLICATION_OVERLAY layout parameters.
3. Sensor Fusion: Combines linear accelerometer and game rotation vector sensors to isolate lateral and longitudinal acceleration forces relative to the vehicle frame.
4. Auto Detection: Monitors average acceleration magnitudes to automatically start the cues when vehicle motion begins.
5. Quick Settings Tile: Provides a pull-down quick setting toggle to enable or disable the service.

## Configuration Options

The application settings screen allows the user to customize:

1. Dot Count: Density of peripheral dots (from 20 to 60).
2. Dot Size: Radius of the visual cue dots (from 4dp to 16dp).
3. Sensitivity: G-force displacement scale factor (from 10 to 600 pixels per meter per second squared).
4. Color Theme: High-contrast light or dark styling options with automated borders.

## Requirements

1. Minimum SDK: Android API 26 (Android 8.0)
2. Target SDK: Android API 35 (Android 15)
3. Permissions: SYSTEM_ALERT_WINDOW, FOREGROUND_SERVICE, FOREGROUND_SERVICE_SPECIAL_USE, POST_NOTIFICATIONS
