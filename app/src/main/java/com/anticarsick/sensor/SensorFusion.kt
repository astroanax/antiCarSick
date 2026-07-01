package com.anticarsick.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

class SensorFusion(context: Context) : SensorEventListener {

    interface MotionCallback {
        fun onMotionUpdate(lateralG: Float, longitudinalG: Float)
    }

    private val sensorManager: SensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val linearAccelerationSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)

    private val gameRotationSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)

    // Fallback: accelerometer if linear acceleration unavailable
    private val accelerometerSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var callback: MotionCallback? = null

    // Sensor data storage
    private val linearAcc = FloatArray(3)
    private val filteredAcc = FloatArray(3)
    private val rotationMatrix = FloatArray(9).apply {
        this[0] = 1f
        this[4] = 1f
        this[8] = 1f
    }
    private val worldAcc = FloatArray(3)
    private val gameRotationVector = FloatArray(4)

    // Low-pass filter coefficient
    private val alpha = 0.3f
    private val deadZone = 0.3f  // m/s^2

    private var hasLinearAcceleration = false
    private var isRunning = false

    fun setCallback(callback: MotionCallback) {
        this.callback = callback
    }

    fun start() {
        if (isRunning) return

        linearAccelerationSensor?.let { sensor ->
            sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
            hasLinearAcceleration = true
        } ?: accelerometerSensor?.let { sensor ->
            sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
            hasLinearAcceleration = false
        }

        gameRotationSensor?.let { sensor ->
            sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
        }

        isRunning = true
    }

    fun stop() {
        sensorManager.unregisterListener(this)
        isRunning = false
    }

    fun destroy() {
        stop()
        callback = null
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_LINEAR_ACCELERATION -> {
                processLinearAcceleration(event.values)
                computeWorldAcceleration()
                emitMotionUpdate()
            }
            Sensor.TYPE_ACCELEROMETER -> {
                if (!hasLinearAcceleration) {
                    processAccelerometer(event.values)
                    computeWorldAcceleration()
                    emitMotionUpdate()
                }
            }
            Sensor.TYPE_GAME_ROTATION_VECTOR -> {
                processRotationVector(event.values)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No-op
    }

    private fun processLinearAcceleration(values: FloatArray) {
        // Store raw linear acceleration (gravity already removed by sensor)
        System.arraycopy(values, 0, linearAcc, 0, 3)

        // Apply low-pass filter
        for (i in 0..2) {
            filteredAcc[i] = alpha * linearAcc[i] + (1 - alpha) * filteredAcc[i]
        }
    }

    private fun processAccelerometer(values: FloatArray) {
        // Fallback: use accelerometer and subtract gravity estimated from rotation
        // For now, just use raw accelerometer as approximation
        System.arraycopy(values, 0, linearAcc, 0, 3)

        // Apply low-pass filter
        for (i in 0..2) {
            filteredAcc[i] = alpha * linearAcc[i] + (1 - alpha) * filteredAcc[i]
        }
    }

    private fun processRotationVector(values: FloatArray) {
        System.arraycopy(values, 0, gameRotationVector, 0, 4)
        SensorManager.getRotationMatrixFromVector(rotationMatrix, gameRotationVector)
    }

    private fun computeWorldAcceleration() {
        // Transform device-frame acceleration to world frame
        // worldAcc = rotationMatrix * filteredAcc
        for (i in 0..2) {
            worldAcc[i] = 0f
            for (j in 0..2) {
                worldAcc[i] += rotationMatrix[i * 3 + j] * filteredAcc[j]
            }
        }
    }

    private fun emitMotionUpdate() {
        // Lateral acceleration (perpendicular to device forward) = worldAcc[0] (x-axis)
        // Longitudinal acceleration (along device forward) = worldAcc[1] (y-axis)
        var lateral = worldAcc[0]
        var longitudinal = worldAcc[1]

        // Apply dead zone
        if (Math.abs(lateral) < deadZone) lateral = 0f
        if (Math.abs(longitudinal) < deadZone) longitudinal = 0f

        // Convert to g-force (divide by ~9.81)
        val lateralG = lateral / 9.81f
        val longitudinalG = longitudinal / 9.81f

        callback?.onMotionUpdate(lateralG, longitudinalG)
    }
}
