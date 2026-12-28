package com.callguard.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import kotlin.math.hypot

/**
 * Full-screen TRANSPARENT-to-apps overlay that eats every touch so a child cannot
 * decline, minimize or hang up a WhatsApp call.
 *
 * Secret unlock (two independent factors):
 *   1. Hidden trigger: 2-finger press & hold for 1 s anywhere, OR 5 quick taps in the
 *      top-left corner, OR 3 quick Volume-Down presses (accessibility enabled).
 *   2. Parent's own 4-6 digit PIN on a private on-screen keypad.
 */
class TouchBlockOverlay(
    context: Context,
    val isTest: Boolean,
    private val onUnlock: () -> Unit,
    private val onUnlockRequest: () -> Unit
) : FrameLayout(context) {

    private val handler = Handler(Looper.getMainLooper())
    private val lockedView = LockedView(context)
    private var pinPad: PinPadView? = null
    private var mode = MODE_LOCKED

    // Hidden gesture tracking
    private var twoFingerRunnable: Runnable? = null
    private var twoFingerStartX = 0f
    private var twoFingerStartY = 0f
    private var multiTouchSequence = false
    private var singleDownX = 0f
    private var singleDownY = 0f
    private var singleDownAt = 0L
    private val cornerTaps = mutableListOf<Long>()

    init {
        isClickable = true
        addView(lockedView, LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }

    fun requestPinPad() {
        if (mode == MODE_LOCKED) showPinPad()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (mode == MODE_PIN && event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
            showLockedView()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun dp(value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics).toInt()

    private fun vibrate(ms: Long) {
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(ms)
        }
    }

    private fun cancelTwoFingerHold() {
        twoFingerRunnable?.let { handler.removeCallbacks(it) }
        twoFingerRunnable = null
    }

    private fun recordCornerTap(x: Float, y: Float) {
        val now = System.currentTimeMillis()
        cornerTaps.removeAll { now - it > 2_500L }
        val inCorner = x < width * 0.22f && y < height * 0.22f && y > dp(24f)
        if (inCorner) {
            cornerTaps.add(now)
            if (cornerTaps.size >= 5) {
                cornerTaps.clear()
                requestUnlock()
            }
        } else {
            cornerTaps.clear()
        }
    }

    /**
     * Hidden gestures never open the PIN pad directly. They ask the controller to
     * unlock: the controller shows the PIN pad when the PIN is ON, or unlocks directly
     * when the PIN is OFF.
     */
    private fun requestUnlock() {
        cancelTwoFingerHold()
        cornerTaps.clear()
        if (mode == MODE_LOCKED) onUnlockRequest()
    }

    private fun showPinPad() {
        cancelTwoFingerHold()
        cornerTaps.clear()
        mode = MODE_PIN
        lockedView.visibility = GONE
        val pad = PinPadView(context, onUnlock = {
            vibrate(45)
            onUnlock()
        }, onCancel = {
            showLockedView()
        })
        pinPad = pad
        addView(pad, LayoutParams(MATCH_PARENT, MATCH_PARENT))
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        vibrate(35)
    }

    private fun showLockedView() {
        pinPad?.let { removeView(it) }
        pinPad = null
        mode = MODE_LOCKED
        lockedView.visibility = VISIBLE
    }

    private inner class LockedView(context: Context) : View(context) {
        private val scrimPaint = Paint().apply { color = Color.argb(30, 0, 0, 0) }
        private val badgePaint = Paint().apply { isAntiAlias = true }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)

            // Subtle lock badge only - no visible "disable" control for a child to tap.
            val badgeW = dp(42f).toFloat()
            val badgeH = dp(30f).toFloat()
            val left = (width - badgeW) / 2f
            val top = dp(46f).toFloat()
            val radius = badgeH / 2f
            badgePaint.color = Color.argb(130, 15, 23, 42)
            canvas.drawRoundRect(RectF(left, top, left + badgeW, top + badgeH), radius, radius, badgePaint)

            val icon: Drawable? = ContextCompat.getDrawable(context, R.drawable.ic_stat_lock)?.mutate()
            icon?.let {
                DrawableCompat.setTint(it, Color.argb(215, 255, 255, 255))
                val size = dp(17f)
                val cx = left + (badgeW - size) / 2f
                val cy = top + (badgeH - size) / 2f
                it.setBounds(cx.toInt(), cy.toInt(), (cx + size).toInt(), (cy + size).toInt())
                it.draw(canvas)
            }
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
                        cornerTaps.clear()
                        cancelTwoFingerHold()
                        twoFingerStartX = (event.getX(0) + event.getX(1)) / 2f
                        twoFingerStartY = (event.getY(0) + event.getY(1)) / 2f
                        twoFingerRunnable = Runnable {
                            twoFingerRunnable = null
                            requestUnlock()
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
                        recordCornerTap(event.x, event.y)
                    }
                }

                MotionEvent.ACTION_CANCEL -> cancelTwoFingerHold()
            }
            return true // Always consume - nothing underneath ever sees a touch.
        }
    }

    private inner class PinPadView(
        context: Context,
        private val onUnlock: () -> Unit,
        private val onCancel: () -> Unit
    ) : FrameLayout(context) {

        private val pinLength = Prefs.pinLength(context)
        private val buffer = StringBuilder()
        private var wrongAttempts = 0
        private var cooldownUntil = 0L
        private var cooldownRunnable: Runnable? = null

        private val dots = mutableListOf<View>()
        private val messageText: TextView
        private val digitButtons = mutableListOf<Button>()

        init {
            setBackgroundColor(Color.argb(238, 12, 18, 30))
            isClickable = true

            val root = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
            }
            addView(root, LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER))

            val padWidth = dp(276f)
            root.addView(TextView(context).apply {
                text = "Enter PIN to unlock"
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f)
                gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(padWidth, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12f)
            })

            val subtitle = if (isTest) "Test mode · auto-ends in 15 s" else "Touch protection active"
            root.addView(TextView(context).apply {
                text = subtitle
                setTextColor(Color.argb(190, 226, 232, 240))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(padWidth, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(24f)
            })

            val dotsRow = LinearLayout(context).apply { gravity = Gravity.CENTER }
            repeat(pinLength) { i ->
                val dot = View(context).apply {
                    background = circleDrawable(Color.argb(70, 255, 255, 255))
                }
                dots.add(dot)
                dotsRow.addView(dot, LinearLayout.LayoutParams(dp(14f), dp(14f)).apply {
                    leftMargin = if (i == 0) 0 else dp(12f)
                })
            }
            root.addView(dotsRow, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
                bottomMargin = dp(12f)
            })

            messageText = TextView(context).apply {
                text = " "
                setTextColor(Color.parseColor("#FCA5A5"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                gravity = Gravity.CENTER
            }
            root.addView(messageText, LinearLayout.LayoutParams(padWidth, dp(24f)).apply {
                bottomMargin = dp(12f)
            })

            val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "C", "0", "<")
            val grid = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
            for (row in 0..3) {
                val rowLayout = LinearLayout(context).apply { gravity = Gravity.CENTER }
                for (col in 0..2) {
                    val label = keys[row * 3 + col]
                    val btn = Button(context).apply {
                        text = label
                        setTextSize(
                            TypedValue.COMPLEX_UNIT_SP,
                            if (label == "C" || label == "<") 17f else 23f
                        )
                        setTextColor(Color.WHITE)
                        background = roundedButtonDrawable()
                        isAllCaps = false
                        setOnClickListener { onKey(label) }
                        if (label.all(Char::isDigit)) digitButtons.add(this)
                    }
                    rowLayout.addView(btn, LinearLayout.LayoutParams(dp(80f), dp(62f)).apply {
                        leftMargin = if (col == 0) 0 else dp(10f)
                    })
                }
                grid.addView(rowLayout, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
                    bottomMargin = dp(10f)
                })
            }
            root.addView(grid)

            root.addView(Button(context).apply {
                text = "Back"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                setTextColor(Color.argb(220, 226, 232, 240))
                background = roundedButtonDrawable()
                isAllCaps = false
                setOnClickListener { onCancel() }
            }, LinearLayout.LayoutParams(padWidth, dp(50f)).apply {
                topMargin = dp(4f)
            })
            updateDots()
        }

        private fun roundedButtonDrawable(): GradientDrawable =
            GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14f).toFloat()
                setColor(Color.argb(55, 255, 255, 255))
            }

        private fun circleDrawable(color: Int): GradientDrawable =
            GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color)
            }

        private fun updateDots() {
            dots.forEachIndexed { index, dot ->
                dot.background = circleDrawable(
                    if (index < buffer.length) Color.parseColor("#34D399")
                    else Color.argb(70, 255, 255, 255)
                )
            }
        }

        private fun onKey(key: String) {
            val now = System.currentTimeMillis()
            if (now < cooldownUntil) {
                val secs = ((cooldownUntil - now) / 1000) + 1
                messageText.text = "Too many tries · wait ${secs}s"
                return
            }
            when (key) {
                "C" -> {
                    buffer.clear()
                    messageText.text = " "
                    updateDots()
                }
                "<" -> {
                    if (buffer.isNotEmpty()) buffer.deleteCharAt(buffer.length - 1)
                    messageText.text = " "
                    updateDots()
                }
                else -> {
                    if (buffer.length >= pinLength) return
                    buffer.append(key)
                    updateDots()
                    if (buffer.length == pinLength) verify()
                }
            }
        }

        private fun verify() {
            val entered = buffer.toString()
            buffer.clear()
            if (Prefs.verifyPin(context, entered)) {
                wrongAttempts = 0
                cooldownRunnable?.let { handler.removeCallbacks(it) }
                updateDots()
                onUnlock()
                return
            }
            wrongAttempts++
            vibrate(160)
            updateDots()
            if (wrongAttempts >= 5) {
                cooldownUntil = System.currentTimeMillis() + 15_000L
                startCooldownTicker()
            } else {
                messageText.text = "Wrong PIN · ${5 - wrongAttempts} tries left"
            }
        }

        private fun startCooldownTicker() {
            cooldownRunnable?.let { handler.removeCallbacks(it) }
            digitButtons.forEach { it.isEnabled = false }
            val tick = object : Runnable {
                override fun run() {
                    val remaining = cooldownUntil - System.currentTimeMillis()
                    if (remaining <= 0) {
                        cooldownRunnable = null
                        wrongAttempts = 0
                        digitButtons.forEach { it.isEnabled = true }
                        messageText.text = "Try again"
                        return
                    }
                    messageText.text = "Too many tries · wait ${(remaining / 1000) + 1}s"
                    handler.postDelayed(this, 500L)
                }
            }
            cooldownRunnable = tick
            handler.postDelayed(tick, 0L)
        }

        override fun onDetachedFromWindow() {
            cooldownRunnable?.let { handler.removeCallbacks(it) }
            super.onDetachedFromWindow()
        }
    }

    companion object {
        private const val MODE_LOCKED = 0
        private const val MODE_PIN = 1
    }
}
