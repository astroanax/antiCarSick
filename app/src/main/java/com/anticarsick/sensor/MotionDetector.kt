package com.anticarsick.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.sqrt

class MotionDetector(context: Context) : SensorEventListener {

    enum class MotionState {
        UNKNOWN,
        MOVING,
        STOPPED
    }

    interface MotionStateCallback {
        fun onMotionStateChanged(state: MotionState)
    }

    private val sensorManager: SensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val accelerometer: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var callback: MotionStateCallback? = null
    private var isRunning = false

    // Rolling window for acceleration magnitudes (5 seconds at 50Hz = 250 samples)
    private val windowSize = 250
    private val accelerationWindow = FloatArray(windowSize)
    private var windowIndex = 0
    private var isWindowFull = false

    // Thresholds
    private val movingThreshold = 0.5f  // m/s^2
    private val movingDurationMs = 2000L  // 2 seconds
    private val stoppedDurationMs = 10000L  // 10 seconds

    // Timing
    private var lastMovingTimestamp = 0L
    private var lastStoppedTimestamp = 0L
    private var currentState = MotionState.UNKNOWN

    private val _motionState = MutableStateFlow(MotionState.UNKNOWN)
    val motionState: StateFlow<MotionState> = _motionState.asStateFlow()

    fun setCallback(callback: MotionStateCallback) {
        this.callback = callback
    }

    fun start() {
        if (isRunning) return
        accelerometer?.let { sensor ->
            sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
            isRunning = true
        }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
        isRunning = false
        reset()
    }

    fun destroy() {
        stop()
        callback = null
    }

    private fun reset() {
        windowIndex = 0
        isWindowFull = false
        lastMovingTimestamp = 0L
        lastStoppedTimestamp = 0L
        currentState = MotionState.UNKNOWN
        _motionState.value = MotionState.UNKNOWN
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return

        val values = event.values
        // Calculate magnitude of acceleration (excluding gravity)
        // Approximate: magnitude = sqrt(ax^2 + ay^2 + az^2) - 9.81
        val magnitude = sqrt(
            (values[0] * values[0] + values[1] * values[1] + values[2] * values[2]).toDouble()
        ).toFloat() - 9.81f

        // Add to rolling window
        accelerationWindow[windowIndex] = magnitude
        windowIndex = (windowIndex + 1) % windowSize
        if (windowIndex == 0) isWindowFull = true

        // Calculate average magnitude over window
        val count = if (isWindowFull) windowSize else windowIndex
        if (count == 0) return

        var sum = 0f
        for (i in 0 until count) {
            sum += accelerationWindow[i]
        }
        val averageMagnitude = sum / count

        // Determine state
        val now = System.currentTimeMillis()
        if (averageMagnitude > movingThreshold) {
            lastMovingTimestamp = now
            if (currentState != MotionState.MOVING) {
                if (lastMovingTimestamp - lastStoppedTimestamp > movingDurationMs) {
                    currentState = MotionState.MOVING
                    _motionState.value = MotionState.MOVING
                    callback?.onMotionStateChanged(MotionState.MOVING)
                }
            }
        } else {
            lastStoppedTimestamp = now
            if (currentState != MotionState.STOPPED) {
                if (lastStoppedTimestamp - lastMovingTimestamp > stoppedDurationMs) {
                    currentState = MotionState.STOPPED
                    _motionState.value = MotionState.STOPPED
                    callback?.onMotionStateChanged(MotionState.STOPPED)
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No-op
    }
}
