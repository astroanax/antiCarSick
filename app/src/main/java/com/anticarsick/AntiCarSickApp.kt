package com.anticarsick

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager

class AntiCarSickApp : Application() {

    companion object {
        const val CHANNEL_ID = "anticarsick_motion_cues"
        const val CHANNEL_NAME = "Motion Cues Active"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows when vehicle motion cues are active"
            setShowBadge(false)
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }
}
