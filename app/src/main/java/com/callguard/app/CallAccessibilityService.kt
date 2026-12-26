package com.callguard.app

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.ArrayDeque

/**
 * Optional backup detector for phones/ROMs that aggressively suppress notifications,
 * plus a discreet 3x Volume-Down shortcut to open the PIN pad (or re-lock when unlocked).
 *
 * It may START protection; only notification state (or the test timer) ends it.
 */
class CallAccessibilityService : AccessibilityService() {

    companion object {
        private val ONGOING_UI_SIGNALS = listOf(
            "ongoing call", "ongoing voice call", "ongoing video call",
            "call duration", "end call", "hang up", "return to call"
        )
        private val CALL_CONTROLS = listOf("mute", "speaker", "add participant")

        fun isEnabled(ctx: Context): Boolean {
            val flat = try {
                Settings.Secure.getString(
                    ctx.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                )
            } catch (_: Exception) {
                null
            } ?: return false
            val name = ComponentName(ctx, CallAccessibilityService::class.java).flattenToString()
            return flat.split(":").any { it.equals(name, ignoreCase = true) }
        }
    }

    private val volumeDownTimes = mutableListOf<Long>()

    override fun onServiceConnected() {
        super.onServiceConnected()
        ProtectionController.attach(this)
    }

    override fun onInterrupt() = Unit

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString()
        if (pkg != "com.whatsapp" && pkg != "com.whatsapp.w4b") return
        if (!Prefs.hasPin(this) || !Prefs.isAutoEnabled(this)) return

        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) {
            val root = event.source ?: rootInActiveWindow ?: return
            val joined = collectTexts(root, 120).joinToString(" | ")
            if (joined.contains("missed", ignoreCase = true) ||
                joined.contains("call ended", ignoreCase = true)
            ) {
                ProtectionController.onAccessibilityNonCall(this)
                return
            }
            val signals = ONGOING_UI_SIGNALS.count { joined.contains(it, ignoreCase = true) } +
                CALL_CONTROLS.count { joined.contains(it, ignoreCase = true) }
            if (signals >= 2) {
                ProtectionController.onAccessibilityCallSignal(this)
            } else {
                ProtectionController.onAccessibilityNonCall(this)
            }
        }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN &&
            event.action == KeyEvent.ACTION_DOWN
        ) {
            val now = SystemClock.elapsedRealtime()
            volumeDownTimes.removeAll { now - it > 1_200L }
            volumeDownTimes.add(now)
            if (volumeDownTimes.size >= 3) {
                volumeDownTimes.clear()
                if (ProtectionController.isCallActiveAndUnlocked()) {
                    ProtectionController.relockCurrentCall(this)
                } else {
                    ProtectionController.requestUnlockPad()
                }
            }
        }
        return false // Never swallow hardware volume keys.
    }

    private fun collectTexts(root: AccessibilityNodeInfo, maxNodes: Int): List<String> {
        val result = ArrayList<String>(16)
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < maxNodes) {
            val node = queue.removeFirst()
            visited++
            val text = node.text?.toString()
            val desc = node.contentDescription?.toString()
            if (!text.isNullOrBlank()) result.add(text)
            if (!desc.isNullOrBlank()) result.add(desc)
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return result
    }
}
