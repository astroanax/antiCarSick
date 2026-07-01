package com.anticarsick.overlay

data class DotConfig(
    val dotCount: Int = 40,                    // 20, 40, 60
    val dotRadiusDp: Float = 8f,               // 4-16 dp
    val dotColor: Int = 0x99333333.toInt(),    // dark gray 60% alpha
    val marginFraction: Float = 0.15f,         // peripheral margin as fraction of screen
    val displacementScale: Float = 30f,        // px per m/s^2
    val returnSpeed: Float = 0.08f             // lerp factor per frame (0..1)
) {
    companion object {
        val PRESET_LOW = DotConfig(dotCount = 20)
        val PRESET_MEDIUM = DotConfig(dotCount = 40)
        val PRESET_HIGH = DotConfig(dotCount = 60)

        val LIGHT_COLOR = 0x99FFFFFF.toInt()
        val DARK_COLOR = 0x99333333.toInt()
    }
}
