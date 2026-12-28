package com.callguard.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.os.Build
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
 * Floating lock icon shown while a WhatsApp call is active.
 *
 * Green ring = touches are not locked yet; single tap locks touches.
 * Red ring  = touches are locked; single tap asks to unlock (PIN pad if PIN is ON).
 */
class CallLockIcon(
    context: Context,
    val locked: Boolean,
    private val onTap: () -> Unit
) : View(context) {

    private val circlePaint = Paint().apply { isAntiAlias = true }
    private val ringPaint = Paint().apply { isAntiAlias = true; style = Paint.Style.STROKE }
    private val icon: Drawable? =
        ContextCompat.getDrawable(context, R.drawable.ic_stat_lock)?.mutate()?.also {
            DrawableCompat.setTint(it, Color.WHITE)
        }

    private var downX = 0f
    private var downY = 0f
    private var downAt = 0L

    init {
        isClickable = true
        contentDescription = if (locked) "Unlock touches" else "Lock touches"
        alpha = 0.95f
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

        // Dark circular badge.
        circlePaint.color = Color.argb(170, 15, 23, 42)
        canvas.drawCircle(cx, cy, radius, circlePaint)

        // State ring: green = armed (tap to lock), red = locked (tap to unlock).
        ringPaint.strokeWidth = dp(3.5f)
        ringPaint.color = if (locked) Color.parseColor("#EF4444") else Color.parseColor("#34D399")
        canvas.drawCircle(cx, cy, radius, ringPaint)

        icon?.let {
            val size = dp(22f).toInt()
            val left = (cx - size / 2f).toInt()
            val top = (cy - size / 2f).toInt()
            it.setBounds(left, top, left + size, top + size)
            it.draw(canvas)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                downAt = System.currentTimeMillis()
                alpha = 0.7f
            }

            MotionEvent.ACTION_UP -> {
                alpha = 0.95f
                val now = System.currentTimeMillis()
                if (now - downAt < 500L &&
                    kotlin.math.hypot(event.x - downX, event.y - downY) < dp(20f)
                ) {
                    vibrate(30L)
                    onTap()
                }
            }

            MotionEvent.ACTION_CANCEL -> alpha = 0.95f
        }
        return true
    }

    companion object {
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
