package com.anticarsick.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.Choreographer
import android.view.View

class MotionCueView(context: Context, private var config: DotConfig = DotConfig()) : View(context) {

    private data class Dot(
        val baseX: Float,
        val baseY: Float,
        var offsetX: Float = 0f,
        var offsetY: Float = 0f
    )

    private val dots = mutableListOf<Dot>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = config.dotColor
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    private var targetOffsetX = 0f
    private var targetOffsetY = 0f

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            updateDots()
            invalidate()
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    init {
        setWillNotDraw(false)
        // Dots will be generated when layout is ready
        addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            if (dots.isEmpty() && width > 0 && height > 0) {
                generateDots()
            }
        }
    }

    private fun generateDots() {
        dots.clear()
        val marginX = width * config.marginFraction
        val marginY = height * config.marginFraction
        val innerLeft = marginX
        val innerRight = width - marginX
        val innerTop = marginY
        val innerBottom = height - marginY

        // Generate dots in peripheral margin zones
        val dotsPerZone = config.dotCount / 4
        val remaining = config.dotCount % 4
        val random = java.util.Random()

        // Left margin zone
        for (i in 0 until dotsPerZone + if (remaining > 0) 1 else 0) {
            dots.add(Dot(
                baseX = random.nextFloat() * marginX,
                baseY = random.nextFloat() * height
            ))
        }
        if (remaining > 0) remaining - 1

        // Right margin zone
        for (i in 0 until dotsPerZone) {
            dots.add(Dot(
                baseX = innerRight + random.nextFloat() * marginX,
                baseY = random.nextFloat() * height
            ))
        }

        // Top margin zone
        for (i in 0 until dotsPerZone) {
            dots.add(Dot(
                baseX = marginX + random.nextFloat() * (width - 2 * marginX),
                baseY = random.nextFloat() * marginY
            ))
        }

        // Bottom margin zone
        for (i in 0 until dotsPerZone) {
            dots.add(Dot(
                baseX = marginX + random.nextFloat() * (width - 2 * marginX),
                baseY = innerBottom + random.nextFloat() * marginY
            ))
        }
    }

    private fun updateDots() {
        for (dot in dots) {
            dot.offsetX += (targetOffsetX - dot.offsetX) * config.returnSpeed
            dot.offsetY += (targetOffsetY - dot.offsetY) * config.returnSpeed
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        paint.color = config.dotColor

        val radius = dpToPx(config.dotRadiusDp)
        val strokeWidth = dpToPx(1.5f)
        borderPaint.strokeWidth = strokeWidth

        val dotColor = config.dotColor
        val r = (dotColor shr 16) and 0xFF
        val g = (dotColor shr 8) and 0xFF
        val b = dotColor and 0xFF
        val luminance = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
        val borderColor = if (luminance > 0.5f) {
            0x99000000.toInt()
        } else {
            0x99FFFFFF.toInt()
        }
        borderPaint.color = borderColor

        for (dot in dots) {
            val x = dot.baseX + dot.offsetX
            val y = dot.baseY + dot.offsetY
            canvas.drawCircle(x, y, radius, paint)
            canvas.drawCircle(x, y, radius + strokeWidth / 2f, borderPaint)
        }
    }

    fun updateDisplacement(dx: Float, dy: Float) {
        targetOffsetX = dx
        targetOffsetY = dy
    }

    fun updateConfig(newConfig: DotConfig) {
        config = newConfig
        paint.color = config.dotColor
        if (width > 0 && height > 0) {
            generateDots()
        }
    }

    private fun dpToPx(dp: Float): Float {
        return dp * resources.displayMetrics.density
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        Choreographer.getInstance().removeFrameCallback(frameCallback)
    }
}
