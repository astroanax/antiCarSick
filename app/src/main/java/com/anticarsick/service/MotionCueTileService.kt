package com.anticarsick.service

import android.content.ComponentName
import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import com.anticarsick.MainActivity

class MotionCueTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        val isRunning = MotionCueService.isServiceRunning
        val serviceIntent = Intent(this, MotionCueService::class.java)
        if (isRunning) {
            serviceIntent.action = MotionCueService.ACTION_STOP
            startService(serviceIntent)
        } else {
            val overlayManager = OverlayManager(this)
            if (overlayManager.hasPermission()) {
                ContextCompat.startForegroundService(this, serviceIntent)
            } else {
                val intent = Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivityAndCollapse(intent)
            }
        }
        
        // Update local tile state immediately
        val tile = qsTile
        if (tile != null) {
            tile.state = if (isRunning) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
            tile.updateTile()
        }
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        val isRunning = MotionCueService.isServiceRunning
        tile.state = if (isRunning) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}
