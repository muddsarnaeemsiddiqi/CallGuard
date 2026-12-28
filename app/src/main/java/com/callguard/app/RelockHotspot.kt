package com.callguard.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat

/**
 * Small floating lock icon shown ONLY while a call is active and the parent has
 * unlocked the screen. Tap the icon 3 times quickly to lock the call again.
 * No PIN is needed to lock; unlocking always needs the secret gesture + PIN.
 */
class RelockHotspot(
    context: Context,
    private val onRelock: () -> Unit
) : View(context) {

    private val handler = Handler(Looper.getMainLooper())
    private val taps = mutableListOf<Long>()
    private val circlePaint = Paint().apply { isAntiAlias = true }
    private val dotPaint = Paint().apply { isAntiAlias = true }
    private val icon: Drawable? =
        ContextCompat.getDrawable(context, R.drawable.ic_stat_lock)?.mutate()?.also {
            DrawableCompat.setTint(it, Color.WHITE)
        }

    private var downX = 0f
    private var downY = 0f
    private var downAt = 0L

    init {
        isClickable = true
        contentDescription = "Lock call"
        alpha = 0.92f
    }

    private fun dp(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics)

    private fun vibrate(ms: Long) {
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(ms)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = dp(25f)

        // Dark circular badge with a thin light border.
        circlePaint.color = Color.argb(150, 15, 23, 42)
        canvas.drawCircle(cx, cy, radius, circlePaint)
        circlePaint.style = Paint.Style.STROKE
        circlePaint.strokeWidth = dp(1.5f)
        circlePaint.color = Color.argb(120, 255, 255, 255)
        canvas.drawCircle(cx, cy, radius, circlePaint)
        circlePaint.style = Paint.Style.FILL

        icon?.let {
            val size = dp(22f).toInt()
            val left = (cx - size / 2f).toInt()
            val top = (cy - size / 2f).toInt()
            it.setBounds(left, top, left + size, top + size)
            it.draw(canvas)
        }

        // Tap progress dots (3 taps to lock).
        val active = taps.count { System.currentTimeMillis() - it <= TAP_WINDOW_MS }
        val dotRadius = dp(2.5f)
        val gap = dp(9f)
        val startX = cx - gap
        val y = height - dp(5f)
        for (i in 0 until TAPS_NEEDED) {
            dotPaint.color = if (i < active) Color.WHITE else Color.argb(90, 255, 255, 255)
            canvas.drawCircle(startX + i * gap, y, dotRadius, dotPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                downAt = System.currentTimeMillis()
            }

            MotionEvent.ACTION_UP -> {
                val now = System.currentTimeMillis()
                if (now - downAt < 400L &&
                    kotlin.math.hypot(event.x - downX, event.y - downY) < dp(16f)
                ) {
                    taps.removeAll { now - it > TAP_WINDOW_MS }
                    taps.add(now)
                    if (taps.size >= TAPS_NEEDED) {
                        taps.clear()
                        vibrate(45L)
                        onRelock()
                    } else {
                        vibrate(15L)
                    }
                    invalidate()
                    handler.removeCallbacksAndMessages(null)
                    handler.postDelayed({ invalidate() }, TAP_WINDOW_MS)
                }
            }

            MotionEvent.ACTION_CANCEL -> invalidate()
        }
        return true
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacksAndMessages(null)
        taps.clear()
        super.onDetachedFromWindow()
    }

    companion object {
        private const val TAPS_NEEDED = 3
        private const val TAP_WINDOW_MS = 2_500L

        fun layoutParams(context: Context): WindowManager.LayoutParams {
            val density = context.resources.displayMetrics.density
            val size = (64f * density).toInt()
            return WindowManager.LayoutParams(
                size,
                size,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = (10f * density).toInt()
                y = (44f * density).toInt()
            }
        }
    }
}
