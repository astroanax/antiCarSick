package com.anticarsick.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.IBinder
import android.service.quicksettings.TileService
import androidx.core.app.NotificationCompat
import com.anticarsick.AntiCarSickApp
import com.anticarsick.MainActivity
import com.anticarsick.R
import com.anticarsick.overlay.DotConfig
import com.anticarsick.overlay.MotionCueView
import com.anticarsick.sensor.SensorFusion

class MotionCueService : Service(), SensorFusion.MotionCallback, SharedPreferences.OnSharedPreferenceChangeListener {

    private lateinit var sensorFusion: SensorFusion
    private lateinit var overlayManager: OverlayManager
    private var motionCueView: MotionCueView? = null
    private var dotConfig = DotConfig()
    private lateinit var prefs: SharedPreferences

    companion object {
        const val ACTION_STOP = "com.anticarsick.ACTION_STOP"
        const val NOTIFICATION_ID = 1

        @Volatile
        var isServiceRunning = false
            private set
    }

    override fun onCreate() {
        super.onCreate()
        isServiceRunning = true
        sensorFusion = SensorFusion(this)
        sensorFusion.setCallback(this)
        overlayManager = OverlayManager(this)
        prefs = getSharedPreferences("anticarsick_settings", Context.MODE_PRIVATE)
        prefs.registerOnSharedPreferenceChangeListener(this)
        loadConfigFromPrefs()
        updateTile()
    }

    private fun loadConfigFromPrefs() {
        dotConfig = DotConfig(
            dotCount = prefs.getInt("dot_count", DotConfig.PRESET_MEDIUM.dotCount),
            dotRadiusDp = prefs.getFloat("dot_radius", DotConfig.PRESET_MEDIUM.dotRadiusDp),
            dotColor = prefs.getInt("dot_color", DotConfig.DARK_COLOR),
            displacementScale = prefs.getFloat("displacement_scale", DotConfig.PRESET_MEDIUM.displacementScale),
            marginFraction = prefs.getFloat("margin_fraction", 0.15f),
            returnSpeed = prefs.getFloat("return_speed", 0.08f)
        )
        motionCueView?.updateConfig(dotConfig)
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        loadConfigFromPrefs()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, createNotification())

        if (!overlayManager.hasPermission()) {
            // Show notification asking user to grant permission
            stopSelf()
            return START_NOT_STICKY
        }

        loadConfigFromPrefs()
        motionCueView = MotionCueView(this, dotConfig)
        overlayManager.showOverlay(motionCueView!!)
        sensorFusion.start()

        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    override fun onDestroy() {
        super.onDestroy()
        isServiceRunning = false
        sensorFusion.stop()
        sensorFusion.destroy()
        overlayManager.hideOverlay()
        motionCueView = null
        prefs.unregisterOnSharedPreferenceChangeListener(this)
        updateTile()
    }

    private fun updateTile() {
        try {
            val component = ComponentName(this, MotionCueTileService::class.java)
            TileService.requestListeningState(this, component)
        } catch (e: Exception) {
            // Ignore
        }
    }

    override fun onMotionUpdate(lateralG: Float, longitudinalG: Float) {
        motionCueView?.let { view ->
            val dx = lateralG * dotConfig.displacementScale
            val dy = longitudinalG * dotConfig.displacementScale
            view.updateDisplacement(dx, dy)
        }
    }

    private fun createNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            0,
            Intent(this, MotionCueService::class.java).apply {
                action = ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, AntiCarSickApp.CHANNEL_ID)
            .setContentTitle("Vehicle Motion Cues")
            .setContentText("Reducing motion sickness")
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(pendingIntent)
            .addAction(R.drawable.ic_notification, "Stop", stopIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    fun updateConfig(newConfig: DotConfig) {
        dotConfig = newConfig
        motionCueView?.updateConfig(newConfig)
    }
}
