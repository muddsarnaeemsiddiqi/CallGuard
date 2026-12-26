package com.callguard.app

import android.content.Context
import android.graphics.PixelFormat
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
import kotlin.math.hypot

/**
 * Invisible top-left hotspot shown ONLY while a call is active and the parent has
 * unlocked the screen. It eats taps on WhatsApp's back/minimize corner and lets the
 * parent re-arm the touch shield for the rest of the same call with a secret gesture:
 *   5 quick taps in this corner, OR a 2-finger press & hold for 1 second here.
 * No PIN is needed to lock again.
 */
class RelockHotspot(
    context: Context,
    private val onRelock: () -> Unit
) : View(context) {

    private val handler = Handler(Looper.getMainLooper())
    private val taps = mutableListOf<Long>()
    private var twoFingerRunnable: Runnable? = null
    private var twoFingerStartX = 0f
    private var twoFingerStartY = 0f
    private var multiTouchSequence = false
    private var singleDownX = 0f
    private var singleDownY = 0f
    private var singleDownAt = 0L

    init {
        isClickable = true
        alpha = 0f // Completely invisible - no visible control for a child to tap.
    }

    private fun dp(value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics).toInt()

    private fun cancelTwoFingerHold() {
        twoFingerRunnable?.let { handler.removeCallbacks(it) }
        twoFingerRunnable = null
    }

    override fun onDetachedFromWindow() {
        cancelTwoFingerHold()
        super.onDetachedFromWindow()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val now = System.currentTimeMillis()
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                multiTouchSequence = false
                singleDownX = event.x
                singleDownY = event.y
                singleDownAt = now
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                if (event.pointerCount >= 2) {
                    multiTouchSequence = true
                    taps.clear()
                    cancelTwoFingerHold()
                    twoFingerStartX = (event.getX(0) + event.getX(1)) / 2f
                    twoFingerStartY = (event.getY(0) + event.getY(1)) / 2f
                    twoFingerRunnable = Runnable {
                        twoFingerRunnable = null
                        triggerRelock()
                    }.also { handler.postDelayed(it, 1_000L) }
                }
            }

            MotionEvent.ACTION_MOVE -> {
                if (event.pointerCount >= 2 && twoFingerRunnable != null) {
                    val midX = (event.getX(0) + event.getX(1)) / 2f
                    val midY = (event.getY(0) + event.getY(1)) / 2f
                    if (hypot(midX - twoFingerStartX, midY - twoFingerStartY) > dp(48f).toFloat()) {
                        cancelTwoFingerHold()
                    }
                }
            }

            MotionEvent.ACTION_POINTER_UP -> {
                if (event.pointerCount <= 2) cancelTwoFingerHold()
            }

            MotionEvent.ACTION_UP -> {
                cancelTwoFingerHold()
                if (!multiTouchSequence && event.pointerCount == 1 &&
                    now - singleDownAt < 400L &&
                    hypot(event.x - singleDownX, event.y - singleDownY) < dp(16f).toFloat()
                ) {
                    taps.removeAll { now - it > 2_500L }
                    taps.add(now)
                    if (taps.size >= 5) {
                        taps.clear()
                        triggerRelock()
                    }
                }
            }

            MotionEvent.ACTION_CANCEL -> cancelTwoFingerHold()
        }
        return true // Consume every touch in this corner, including the back arrow.
    }

    private fun triggerRelock() {
        cancelTwoFingerHold()
        taps.clear()
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        if (vibrator != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(45L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(45L)
            }
        }
        onRelock()
    }

    companion object {
        fun layoutParams(context: Context): WindowManager.LayoutParams {
            val density = context.resources.displayMetrics.density
            val width = (140f * density).toInt()
            val height = (112f * density).toInt()
            return WindowManager.LayoutParams(
                width,
                height,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
            }
        }
    }
}
