package com.anticarsick.ui

import android.content.Context
import android.content.SharedPreferences
import com.anticarsick.overlay.DotConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsState(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("anticarsick_settings", Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(loadConfig())
    val config: StateFlow<DotConfig> = _config.asStateFlow()

    private fun loadConfig(): DotConfig {
        return DotConfig(
            dotCount = prefs.getInt(KEY_DOT_COUNT, DotConfig.PRESET_MEDIUM.dotCount),
            dotRadiusDp = prefs.getFloat(KEY_DOT_RADIUS, DotConfig.PRESET_MEDIUM.dotRadiusDp),
            dotColor = prefs.getInt(KEY_DOT_COLOR, DotConfig.DARK_COLOR),
            displacementScale = prefs.getFloat(KEY_DISPLACEMENT_SCALE, DotConfig.PRESET_MEDIUM.displacementScale),
            marginFraction = prefs.getFloat(KEY_MARGIN_FRACTION, 0.15f),
            returnSpeed = prefs.getFloat(KEY_RETURN_SPEED, 0.08f)
        )
    }

    fun updateConfig(config: DotConfig) {
        prefs.edit()
            .putInt(KEY_DOT_COUNT, config.dotCount)
            .putFloat(KEY_DOT_RADIUS, config.dotRadiusDp)
            .putInt(KEY_DOT_COLOR, config.dotColor)
            .putFloat(KEY_DISPLACEMENT_SCALE, config.displacementScale)
            .putFloat(KEY_MARGIN_FRACTION, config.marginFraction)
            .putFloat(KEY_RETURN_SPEED, config.returnSpeed)
            .apply()
        _config.value = config
    }

    fun updateDotCount(count: Int) {
        updateConfig(_config.value.copy(dotCount = count))
    }

    fun updateDotRadius(radiusDp: Float) {
        updateConfig(_config.value.copy(dotRadiusDp = radiusDp))
    }

    fun updateDotColor(color: Int) {
        updateConfig(_config.value.copy(dotColor = color))
    }

    fun updateDisplacementScale(scale: Float) {
        updateConfig(_config.value.copy(displacementScale = scale))
    }

    companion object {
        private const val KEY_DOT_COUNT = "dot_count"
        private const val KEY_DOT_RADIUS = "dot_radius"
        private const val KEY_DOT_COLOR = "dot_color"
        private const val KEY_DISPLACEMENT_SCALE = "displacement_scale"
        private const val KEY_MARGIN_FRACTION = "margin_fraction"
        private const val KEY_RETURN_SPEED = "return_speed"
    }
}
