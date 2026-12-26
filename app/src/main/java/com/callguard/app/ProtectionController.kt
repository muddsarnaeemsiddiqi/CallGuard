package com.callguard.app

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper

/**
 * Single coordinator for call detection and the touch-blocking overlay.
 *
 * Call detection authority: WhatsApp call notifications (NotificationListenerService).
 * Optional AccessibilityService can additionally start protection on OEMs that suppress
 * notifications, but never ends it on its own.
 */
object ProtectionController {
    interface Sink {
        fun showOverlay(isTest: Boolean)
        fun hideOverlay()
        fun setUnlocked(unlocked: Boolean)
        fun showUnlockPad()
        fun stopProtectionService()
    }

    private const val END_DEBOUNCE_MS = 2_500L
    private const val CONFIRM_CALL_MS = 350L
    private const val TEST_DURATION_MS = 15_000L

    private val handler = Handler(Looper.getMainLooper())
    private var appContext: Context? = null
    private var sink: Sink? = null

    private val activeCallKeys = LinkedHashSet<String>()
    private var accessibilityCallActive = false
    private var unlocked = false
    private var testMode = false
    private var lastSignalAt = 0L

    private var endRunnable: Runnable? = null
    private var testRunnable: Runnable? = null
    private var confirmRunnable: Runnable? = null

    fun attach(ctx: Context) {
        appContext = ctx.applicationContext
    }

    private fun canProtect(): Boolean {
        val ctx = appContext ?: return false
        return Prefs.hasPin(ctx) && Prefs.isAutoEnabled(ctx)
    }

    fun register(sink: Sink) {
        this.sink = sink
        val ctx = appContext
        if (testMode) {
            sink.showOverlay(true)
        } else if (ctx != null && canProtect() &&
            (activeCallKeys.isNotEmpty() || accessibilityCallActive) && !unlocked
        ) {
            sink.showOverlay(false)
        } else {
            sink.setUnlocked(unlocked)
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
            activeCallKeys.clear()
            accessibilityCallActive = false
            cancelEnd()
            sink?.hideOverlay()
            sink?.stopProtectionService()
            return
        }

        if (keys.isNotEmpty()) {
            cancelEnd()
            lastSignalAt = System.currentTimeMillis()
            if (activeCallKeys.isEmpty() && !accessibilityCallActive) {
                unlocked = false
            }
            activeCallKeys.clear()
            activeCallKeys.addAll(keys)
            ensureService(ctx)
            if (unlocked) {
                cancelConfirm()
                sink?.setUnlocked(true)
            } else {
                confirmCallBeforeLocking()
            }
        } else if (activeCallKeys.isNotEmpty() || accessibilityCallActive) {
            cancelConfirm()
            activeCallKeys.clear()
            accessibilityCallActive = false
            scheduleEnd(ctx)
        }
    }

    /** Short confirmation window so a transient/leftover notification can never lock the screen. */
    private fun confirmCallBeforeLocking() {
        cancelConfirm()
        val runnable = Runnable {
            confirmRunnable = null
            if (!testMode && !unlocked &&
                (activeCallKeys.isNotEmpty() || accessibilityCallActive)
            ) {
                sink?.showOverlay(false)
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
        if (!accessibilityCallActive) {
            accessibilityCallActive = true
            if (activeCallKeys.isEmpty()) unlocked = false
            ensureService(ctx)
            if (!unlocked) {
                android.util.Log.d("CallGuardDetect", "Ongoing call signal from accessibility")
                confirmCallBeforeLocking()
            }
        }
    }

    fun onAccessibilityNonCall(ctx: Context) {
        attach(ctx)
        if (testMode || !canProtect()) return
        if (activeCallKeys.isEmpty() && accessibilityCallActive) {
            accessibilityCallActive = false
            scheduleEnd(ctx)
        }
    }

    /** Parent entered the correct PIN: unlock only the current call episode. */
    fun onCorrectPin() {
        if (testMode) {
            finishTest()
            return
        }
        unlocked = true
        sink?.hideOverlay()
        sink?.setUnlocked(true)
    }

    fun isCallActiveAndUnlocked(): Boolean =
        !testMode && unlocked && (activeCallKeys.isNotEmpty() || accessibilityCallActive)

    /**
     * Re-arm the touch shield for the rest of the SAME call, without asking for a PIN.
     * Locking is always allowed; only unlocking needs the secret gesture + PIN.
     */
    fun relockCurrentCall(ctx: Context): Boolean {
        attach(ctx)
        if (!isCallActiveAndUnlocked()) return false
        unlocked = false
        cancelEnd()
        cancelConfirm()
        ensureService(ctx)
        sink?.setUnlocked(false)
        sink?.showOverlay(false)
        android.util.Log.d("CallGuardDetect", "Re-locked current call")
        return true
    }

    fun startTest(ctx: Context): Boolean {
        attach(ctx)
        if (!canProtect()) return false
        testMode = true
        unlocked = false
        cancelEnd()
        cancelConfirm()
        testRunnable?.let { handler.removeCallbacks(it) }
        ensureService(ctx)
        sink?.showOverlay(true)
        val timer = Runnable { finishTest() }
        testRunnable = timer
        handler.postDelayed(timer, TEST_DURATION_MS)
        return true
    }

    fun finishTest() {
        if (!testMode) return
        testMode = false
        testRunnable?.let { handler.removeCallbacks(it) }
        testRunnable = null
        sink?.hideOverlay()
        sink?.stopProtectionService()
    }

    /** Called by the optional accessibility service on a 3x Volume-Down press. */
    fun requestUnlockPad() {
        if (isOverlayExpected()) sink?.showUnlockPad()
    }

    fun isTestActive(): Boolean = testMode

    fun isOverlayExpected(): Boolean =
        testMode || (!unlocked && (activeCallKeys.isNotEmpty() || accessibilityCallActive))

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
        cancelEnd()
        cancelConfirm()
        val runnable = Runnable {
            endRunnable = null
            if (testMode) return@Runnable
            if (System.currentTimeMillis() - lastSignalAt >= END_DEBOUNCE_MS - 100L &&
                activeCallKeys.isEmpty() && !accessibilityCallActive
            ) {
                unlocked = false
                sink?.hideOverlay()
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
