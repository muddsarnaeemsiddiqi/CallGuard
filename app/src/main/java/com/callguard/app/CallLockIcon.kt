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
import android.view.ViewConfiguration
import android.view.WindowManager
import kotlin.math.hypot
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat

/**
 * Floating lock icon shown while a WhatsApp call is active.
 *
 * Green ring = touches are not locked yet; single tap locks touches.
 * Red ring  = touches are locked; a single tap does nothing. Press and hold for
 * about 1 second to ask for unlock (PIN pad if PIN is ON, direct unlock if PIN is OFF).
 * Press and drag moves the icon anywhere on the screen; the position is saved.
 */
class CallLockIcon(
    context: Context,
    val locked: Boolean,
    private val windowManager: WindowManager,
    private val params: WindowManager.LayoutParams,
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
    private var downRawX = 0f
    private var downRawY = 0f
    private var startX = 0
    private var startY = 0
    private var dragging = false
    private var longPressFired = false
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val handler = Handler(Looper.getMainLooper())
    private val longPressRunnable = Runnable {
        if (!dragging) {
            longPressFired = true
            alpha = 0.95f
            vibrate(35L)
            onTap()
        }
    }

    init {
        isClickable = true
        contentDescription = if (locked) "Touch and hold to unlock touches" else "Lock touches"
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
                downRawX = event.rawX
                downRawY = event.rawY
                downAt = System.currentTimeMillis()
                startX = params.x
                startY = params.y
                dragging = false
                longPressFired = false
                alpha = 0.7f
                if (locked) {
                    handler.removeCallbacks(longPressRunnable)
                    handler.postDelayed(longPressRunnable, LONG_PRESS_MS)
                }
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY
                if (!dragging && hypot(dx, dy) > touchSlop) {
                    dragging = true
                    handler.removeCallbacks(longPressRunnable)
                }
                if (dragging) {
                    val metrics = resources.displayMetrics
                    val w = if (width > 0) width else params.width
                    val h = if (height > 0) height else params.height
                    val maxX = (metrics.widthPixels - w).coerceAtLeast(0)
                    val maxY = (metrics.heightPixels - h).coerceAtLeast(0)
                    params.x = (startX + dx.toInt()).coerceIn(0, maxX)
                    params.y = (startY + dy.toInt()).coerceIn(0, maxY)
                    try {
                        windowManager.updateViewLayout(this, params)
                    } catch (_: Exception) {
                        // Icon was detached while dragging.
                    }
                }
            }

            MotionEvent.ACTION_UP -> {
                alpha = 0.95f
                handler.removeCallbacks(longPressRunnable)
                if (dragging) {
                    dragging = false
                    Prefs.setIconPosition(context, params.x, params.y)
                    vibrate(15L)
                    return true
                }
                if (longPressFired) {
                    longPressFired = false
                    return true
                }
                // While locked, a single tap never unlocks. Long-press is required.
                if (locked) return true
                val now = System.currentTimeMillis()
                if (now - downAt < 500L &&
                    hypot(event.x - downX, event.y - downY) < dp(20f)
                ) {
                    vibrate(30L)
                    onTap()
                }
            }

            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longPressRunnable)
                longPressFired = false
                dragging = false
                alpha = 0.95f
            }
        }
        return true
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(longPressRunnable)
        super.onDetachedFromWindow()
    }

    companion object {
        private const val LONG_PRESS_MS = 900L
        fun layoutParams(context: Context): WindowManager.LayoutParams {
            val density = context.resources.displayMetrics.density
            val size = (64f * density).toInt()
            val metrics = context.resources.displayMetrics
            val maxX = (metrics.widthPixels - size).coerceAtLeast(0)
            val maxY = (metrics.heightPixels - size).coerceAtLeast(0)
            val saved = Prefs.iconPosition(context)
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
                x = saved?.first?.coerceIn(0, maxX) ?: (10f * density).toInt()
                y = saved?.second?.coerceIn(0, maxY) ?: (44f * density).toInt()
            }
        }
    }
}
