package com.callguard.app

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log

/**
 * Detects ONLY an actually running (connected) WhatsApp audio/video call.
 *
 * Opening WhatsApp, old missed-call / call-log notifications and incoming ringing
 * notifications never show the lock icon. A call must be confirmed as an ongoing call
 * (ongoing/foreground-service flag + call category/channel + "End call"/"Mute"/"Speaker"/
 * duration evidence, with no missed/ended wording).
 */
class CallNotificationListener : NotificationListenerService() {

    companion object {
        private const val TAG = "CallGuardDetect"
        private val WHATSAPP_PACKAGES = setOf("com.whatsapp", "com.whatsapp.w4b")

        @Volatile
        private var connected = false

        private val rebindHandler = Handler(Looper.getMainLooper())

        /** Asks Android to re-bind the listener if it dropped and never came back. */
        fun requestRebindIfNeeded(ctx: Context) {
            if (connected) return
            if (!isEnabled(ctx)) return
            try {
                requestRebind(ComponentName(ctx, CallNotificationListener::class.java))
                Log.d(TAG, "Requested notification listener re-bind")
            } catch (_: Exception) {
                // Ignore; the next attach will try again.
            }
        }

        fun isConnected(): Boolean = connected

        private val NEGATIVE = Regex(
            "(?i)\\b(missed|ended|declined|rejected|canceled|cancelled|" +
                "unanswered|dismissed|voicemail|callback|call back)\\b"
        )
        private val ONGOING_WORDS = Regex(
            "(?i)(ongoing|call duration|end call|hang up|return to call|" +
                "\\b\\d{1,2}:\\d{2}\\b)"
        )
        private val ONGOING_ACTION = Regex(
            "(?i)(end call|hang up|mute|speaker|video|add participant)"
        )
        private val INCOMING_ACTION = Regex("(?i)(answer|decline|reject)")

        fun isEnabled(ctx: Context): Boolean {
            val flat = try {
                android.provider.Settings.Secure.getString(
                    ctx.contentResolver,
                    "enabled_notification_listeners"
                )
            } catch (_: Exception) {
                null
            } ?: return false
            return flat.split(":").any { entry ->
                ComponentName.unflattenFromString(entry)?.packageName == ctx.packageName
            }
        }

        fun isOngoingCallNotification(sbn: StatusBarNotification): Boolean {
            if (sbn.packageName !in WHATSAPP_PACKAGES) return false
            val n = sbn.notification
            val extras = n.extras
            val category = n.category.orEmpty()
            val channel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                n.channelId.orEmpty()
            } else {
                ""
            }
            val callType = extras.getInt("android.callType", -1)
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            val ticker = n.tickerText?.toString().orEmpty()
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
            val actions = n.actions?.mapNotNull { it.title?.toString() }.orEmpty()
            val header = "$title | $ticker"
            val all = "$header | $text | ${actions.joinToString(" | ")}"

            if (NEGATIVE.containsMatchIn(all)) return false
            if (channel.contains("missed", ignoreCase = true) ||
                channel.contains("call_log", ignoreCase = true)
            ) return false

            val strongCallSignal = category == Notification.CATEGORY_CALL ||
                channel.contains("call", ignoreCase = true) ||
                channel.contains("voip", ignoreCase = true) ||
                callType in 1..3
            if (!strongCallSignal) return false

            // Ringing incoming call: let the parent answer without unlocking.
            if (INCOMING_ACTION.containsMatchIn(actions.joinToString(" | ")) &&
                callType != 3 && !ONGOING_ACTION.containsMatchIn(actions.joinToString(" | ")) &&
                !ONGOING_WORDS.containsMatchIn(all)
            ) return false
            if (header.contains("incoming", ignoreCase = true) &&
                callType != 3 && !ONGOING_ACTION.containsMatchIn(actions.joinToString(" | ")) &&
                !ONGOING_WORDS.containsMatchIn(all)
            ) return false

            val ongoingNotificationFlag = (n.flags and
                (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE)) != 0
            val hasOngoingEvidence = callType == 3 ||
                ONGOING_WORDS.containsMatchIn(all) ||
                ONGOING_ACTION.containsMatchIn(actions.joinToString(" | ")) ||
                channel.contains("ongoing", ignoreCase = true)

            return ongoingNotificationFlag && hasOngoingEvidence
        }
    }

    /** Only notifications confirmed as ongoing may ever arm the lock icon. */
    private val confirmedCallKeys = mutableSetOf<String>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        connected = true
        val initial = try {
            activeNotifications.filter { isOngoingCallNotification(it) }.map { it.key }.toSet()
        } catch (_: Exception) {
            emptySet()
        }
        confirmedCallKeys.clear()
        confirmedCallKeys.addAll(initial)
        pushState()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        connected = false
        Log.d(TAG, "Notification listener disconnected; scheduling reconnect")
        confirmedCallKeys.clear()
        ProtectionController.syncCallKeys(this, emptySet())
        // Android sometimes drops the listener binding. Ask for a re-bind shortly.
        val appCtx = applicationContext
        rebindHandler.postDelayed({
            if (!connected && isEnabled(appCtx)) {
                requestRebindIfNeeded(appCtx)
            }
        }, 2_000L)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        super.onNotificationPosted(sbn)
        // Ignore every non-WhatsApp notification: it can not change call state.
        if (sbn.packageName !in WHATSAPP_PACKAGES) return
        if (isOngoingCallNotification(sbn)) {
            val added = confirmedCallKeys.add(sbn.key)
            Log.d(
                TAG,
                "Confirmed ongoing call: key=${sbn.key} channel=${sbn.notification.channelId} " +
                    "category=${sbn.notification.category} flags=${sbn.notification.flags}"
            )
            if (added) pushState()
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        super.onNotificationRemoved(sbn)
        if (sbn.packageName !in WHATSAPP_PACKAGES) return
        if (confirmedCallKeys.remove(sbn.key)) pushState()
    }

    private fun pushState() {
        val activeKeys = try {
            activeNotifications.map { it.key }.toSet()
        } catch (_: Exception) {
            null
        }
        if (activeKeys != null) confirmedCallKeys.retainAll(activeKeys)
        ProtectionController.syncCallKeys(this, confirmedCallKeys.toSet())
    }
}
