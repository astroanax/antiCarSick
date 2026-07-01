package com.anticarsick.service

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.View
import android.view.WindowManager

class OverlayManager(private val context: Context) {

    private val windowManager: WindowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var currentOverlay: View? = null

    fun hasPermission(): Boolean {
        return Settings.canDrawOverlays(context)
    }

    fun requestPermission(activity: Activity) {
        if (!hasPermission()) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
            activity.startActivityForResult(intent, REQUEST_OVERLAY_PERMISSION)
        }
    }

    fun showOverlay(view: View) {
        if (!hasPermission()) return

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )

        // Remove existing overlay first
        hideOverlay()

        windowManager.addView(view, params)
        currentOverlay = view
    }

    fun hideOverlay() {
        currentOverlay?.let { view ->
            try {
                windowManager.removeViewImmediate(view)
            } catch (e: IllegalArgumentException) {
                // View not attached, ignore
            }
            currentOverlay = null
        }
    }

    fun updateOverlay(view: View) {
        hideOverlay()
        showOverlay(view)
    }

    companion object {
        const val REQUEST_OVERLAY_PERMISSION = 1001
    }
}
