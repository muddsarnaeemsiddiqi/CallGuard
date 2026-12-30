package com.callguard.app

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log

/**
 * Single coordinator for call detection, the floating lock icon and the touch-blocking overlay.
 *
 * Flow: a WhatsApp call starts -> the service shows a floating green lock icon and touches
 * are NOT blocked. Tapping the icon locks touches (icon turns red and stays on top of the
 * overlay). Tapping the red icon unlocks: PIN pad if the PIN is ON, otherwise direct unlock.
 *
 * Call detection authority: WhatsApp call notifications (NotificationListenerService).
 * Optional AccessibilityService is a backup detector.
 */
object ProtectionController {
    interface Sink {
        fun showIcon(locked: Boolean, isTest: Boolean)
        fun hideIcon()
        fun showOverlay(isTest: Boolean)
        fun hideOverlay()
        fun showUnlockPad()
        fun stopProtectionService()
    }

    private const val TAG = "CallGuardDetect"
    private const val END_DEBOUNCE_MS = 2_500L
    private const val CONFIRM_CALL_MS = 350L
    private const val TEST_DURATION_MS = 15_000L
    private const val ACCESSIBILITY_TIMEOUT_MS = 60_000L

    private val handler = Handler(Looper.getMainLooper())
    private var appContext: Context? = null
    private var sink: Sink? = null

    private val activeCallKeys = LinkedHashSet<String>()
    private var accessibilityCallActive = false
    private var locked = false
    private var testMode = false
    /** Manual mode: the parent armed protection on any screen without an active call. */
    private var manualMode = false
    private var lastSignalAt = 0L

    private var endRunnable: Runnable? = null
    private var testRunnable: Runnable? = null
    private var confirmRunnable: Runnable? = null
    private var accessibilityTimeoutRunnable: Runnable? = null

    fun attach(ctx: Context) {
        appContext = ctx.applicationContext
        CallNotificationListener.requestRebindIfNeeded(ctx.applicationContext)
    }

    /** Starts the foreground service if protection is allowed. Used after boot or restart. */
    fun ensureRunning(ctx: Context) {
        attach(ctx)
        if (canProtect()) ensureService(ctx.applicationContext)
    }

    private fun canProtect(): Boolean {
        val ctx = appContext ?: return false
        return Prefs.isAutoEnabled(ctx)
    }

    private fun isCallActiveInternal(): Boolean =
        activeCallKeys.isNotEmpty() || accessibilityCallActive

    fun register(sink: Sink) {
        this.sink = sink
        val ctx = appContext
        if (testMode) {
            if (locked) sink.showOverlay(true)
            sink.showIcon(locked, true)
        } else if (ctx != null && manualMode) {
            if (locked) sink.showOverlay(false)
            sink.showIcon(locked, false)
        } else if (ctx != null && canProtect() && isCallActiveInternal()) {
            if (locked) sink.showOverlay(false)
            sink.showIcon(locked, false)
        }
    }

    fun unregister(sink: Sink) {
        if (this.sink === sink) this.sink = null
    }

    /** Reconciles protection state with all currently posted WhatsApp call notifications. */
    fun syncCallKeys(ctx: Context, keys: Set<String>) {
        attach(ctx)
        if (testMode) return
        if (!canProtect()) {
            if (manualMode) {
                // Manual lock stays active even when auto-protect is OFF.
                activeCallKeys.clear()
                accessibilityCallActive = false
                cancelConfirm()
                cancelEnd()
                return
            }
            resetAll()
            sink?.hideIcon()
            sink?.hideOverlay()
            sink?.stopProtectionService()
            return
        }

        if (keys.isNotEmpty()) {
            cancelEnd()
            lastSignalAt = System.currentTimeMillis()
            if (!isCallActiveInternal()) locked = false
            activeCallKeys.clear()
            activeCallKeys.addAll(keys)
            ensureService(ctx)
            if (!locked) confirmCallBeforeLocking()
        } else if (isCallActiveInternal()) {
            cancelConfirm()
            activeCallKeys.clear()
            accessibilityCallActive = false
            cancelAccessibilityTimeout()
            scheduleEnd(ctx)
        }
    }

    /** Short confirmation window so a transient/leftover notification never shows the icon. */
    private fun confirmCallBeforeLocking() {
        cancelConfirm()
        val runnable = Runnable {
            confirmRunnable = null
            if (!testMode && !locked && isCallActiveInternal()) {
                sink?.showIcon(false, false)
            }
        }
        confirmRunnable = runnable
        handler.postDelayed(runnable, CONFIRM_CALL_MS)
    }

    private fun cancelConfirm() {
        confirmRunnable?.let { handler.removeCallbacks(it) }
        confirmRunnable = null
    }

    /** Backup detector: WhatsApp call screen observed via accessibility. */
    fun onAccessibilityCallSignal(ctx: Context) {
        attach(ctx)
        if (testMode || !canProtect()) return
        cancelEnd()
        lastSignalAt = System.currentTimeMillis()
        scheduleAccessibilityTimeout()
        if (!accessibilityCallActive) {
            accessibilityCallActive = true
            if (activeCallKeys.isEmpty()) locked = false
            ensureService(ctx)
            if (!locked) {
                Log.d(TAG, "Ongoing call signal from accessibility")
                confirmCallBeforeLocking()
            }
        }
    }

    fun onAccessibilityNonCall(ctx: Context) {
        attach(ctx)
        if (testMode || !canProtect()) return
        if (activeCallKeys.isEmpty() && accessibilityCallActive) {
            accessibilityCallActive = false
            cancelAccessibilityTimeout()
            scheduleEnd(ctx)
        }
    }

    /**
     * No accessibility signal for 60 s while no WhatsApp notification backs the call:
     * treat the call as ended so the overlay can never stay stuck on screen.
     */
    private fun scheduleAccessibilityTimeout() {
        cancelAccessibilityTimeout()
        val runnable = Runnable {
            accessibilityTimeoutRunnable = null
            val ctx = appContext ?: return@Runnable
            if (testMode || !accessibilityCallActive || activeCallKeys.isNotEmpty()) return@Runnable
            if (System.currentTimeMillis() - lastSignalAt >= ACCESSIBILITY_TIMEOUT_MS - 500L) {
                Log.d(TAG, "Accessibility call signal timed out")
                accessibilityCallActive = false
                scheduleEnd(ctx)
            }
        }
        accessibilityTimeoutRunnable = runnable
        handler.postDelayed(runnable, ACCESSIBILITY_TIMEOUT_MS)
    }

    private fun cancelAccessibilityTimeout() {
        accessibilityTimeoutRunnable?.let { handler.removeCallbacks(it) }
        accessibilityTimeoutRunnable = null
    }

    /** Single tap on the floating icon: lock when armed, unlock when locked. */
    fun onLockIconTap(ctx: Context) {
        attach(ctx)
        if (testMode) {
            if (locked) requestUnlock(ctx) else lockNow(ctx)
            return
        }
        if (manualMode) {
            if (locked) requestUnlock(ctx) else lockNow(ctx)
            return
        }
        if (!canProtect() || !isCallActiveInternal()) return
        if (locked) requestUnlock(ctx) else lockNow(ctx)
    }

    /** Arms the floating lock icon on any screen, without a call. */
    fun startManualLock(ctx: Context): Boolean {
        attach(ctx)
        if (testMode) finishTest()
        cancelEnd()
        cancelConfirm()
        cancelAccessibilityTimeout()
        manualMode = true
        ensureService(ctx)
        sink?.showIcon(locked, false)
        Log.d(TAG, "Manual lock armed")
        return true
    }

    /** Stops manual mode when it is not locked. A locked screen must be unlocked first. */
    fun stopManualLock(ctx: Context) {
        attach(ctx)
        if (locked) return
        manualMode = false
        if (isCallActiveInternal() && canProtect()) {
            cancelConfirm()
            confirmCallBeforeLocking()
        } else {
            sink?.hideIcon()
            sink?.stopProtectionService()
        }
        Log.d(TAG, "Manual lock stopped")
    }

    fun isManualMode(): Boolean = manualMode

    fun isManualActive(): Boolean = manualMode && !isCallActiveInternal()

    /** Turn the touch shield ON for the current call (or test). No PIN needed to lock. */
    fun lockNow(ctx: Context): Boolean {
        attach(ctx)
        if (testMode) {
            if (!locked) {
                locked = true
                sink?.showOverlay(true)
                sink?.showIcon(true, true)
            }
            return true
        }
        if (!manualMode && (!canProtect() || !isCallActiveInternal())) return false
        if (locked) return true
        locked = true
        cancelConfirm()
        cancelEnd()
        ensureService(ctx)
        sink?.showOverlay(false)
        sink?.showIcon(true, false)
        Log.d(TAG, "Locked current call")
        return true
    }

    /** Called when the red icon (or an unlock action) is tapped. */
    fun requestUnlock(ctx: Context) {
        attach(ctx)
        if (!locked) return
        if (Prefs.isPinRequired(ctx)) {
            sink?.showUnlockPad()
        } else {
            unlockNow()
        }
    }

    /** Parent entered the correct PIN: unlock (or end the test). */
    fun onCorrectPin() {
        if (testMode) {
            finishTest()
            return
        }
        unlockNow()
    }

    private fun unlockNow() {
        if (testMode) {
            finishTest()
            return
        }
        if (!locked) return
        locked = false
        sink?.hideOverlay()
        if (manualMode) manualMode = false
        if (isCallActiveInternal() && (canProtect() || manualMode)) {
            sink?.showIcon(false, false)
        } else {
            cancelEnd()
            sink?.hideIcon()
            sink?.stopProtectionService()
        }
        Log.d(TAG, "Unlocked")
    }

    fun isCallActive(): Boolean = !testMode && (isCallActiveInternal() || manualMode)

    fun isLocked(): Boolean = locked

    fun startTest(ctx: Context): Boolean {
        attach(ctx)
        if (!canProtect()) return false
        testMode = true
        manualMode = false
        locked = false
        cancelEnd()
        cancelConfirm()
        cancelAccessibilityTimeout()
        testRunnable?.let { handler.removeCallbacks(it) }
        ensureService(ctx)
        sink?.showIcon(false, true)
        val timer = Runnable { finishTest() }
        testRunnable = timer
        handler.postDelayed(timer, TEST_DURATION_MS)
        return true
    }

    fun finishTest() {
        if (!testMode) return
        testMode = false
        locked = false
        testRunnable?.let { handler.removeCallbacks(it) }
        testRunnable = null
        sink?.hideOverlay()
        if (isCallActiveInternal() && canProtect()) {
            cancelConfirm()
            confirmCallBeforeLocking()
        } else {
            sink?.hideIcon()
            sink?.stopProtectionService()
        }
    }

    fun isTestActive(): Boolean = testMode

    private fun resetAll() {
        activeCallKeys.clear()
        accessibilityCallActive = false
        locked = false
        manualMode = false
        cancelEnd()
        cancelConfirm()
        cancelAccessibilityTimeout()
        testRunnable?.let { handler.removeCallbacks(it) }
        testRunnable = null
        testMode = false
    }

    private fun ensureService(ctx: Context) {
        val intent = Intent(ctx, ProtectionService::class.java).apply {
            action = ProtectionService.ACTION_START
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ctx.startForegroundService(intent)
        } else {
            ctx.startService(intent)
        }
    }

    private fun scheduleEnd(ctx: Context) {
        if (endRunnable != null) return // Already scheduled; do not push the end out again.
        cancelConfirm()
        val runnable = object : Runnable {
            override fun run() {
                if (testMode) {
                    endRunnable = null
                    return
                }
                if (isCallActiveInternal()) {
                    endRunnable = null
                    return
                }
                val remaining = END_DEBOUNCE_MS - (System.currentTimeMillis() - lastSignalAt)
                if (remaining > 0L) {
                    handler.postDelayed(this, remaining)
                    return
                }
                endRunnable = null
                if (manualMode) {
                    // Call ended, but the parent is still using manual lock.
                    if (!locked) sink?.showIcon(false, false)
                    return
                }
                locked = false
                sink?.hideOverlay()
                sink?.hideIcon()
                sink?.stopProtectionService()
            }
        }
        endRunnable = runnable
        handler.postDelayed(runnable, END_DEBOUNCE_MS)
    }

    private fun cancelEnd() {
        endRunnable?.let { handler.removeCallbacks(it) }
        endRunnable = null
    }
}
