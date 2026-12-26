package com.callguard.app

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log

/**
 * Detects ONLY an actually running (connected) WhatsApp audio/video call.
 *
 * Opening WhatsApp, old missed-call / call-log notifications and incoming ringing
 * notifications never lock the screen. A call must be freshly posted and confirmed
 * as an ongoing call (ongoing/foreground-service flag + call category/channel +
 * "End call"/"Mute"/"Speaker"/duration evidence, with no missed/ended wording).
 */
class CallNotificationListener : NotificationListenerService() {

    companion object {
        private const val TAG = "CallGuardDetect"
        private val WHATSAPP_PACKAGES = setOf("com.whatsapp", "com.whatsapp.w4b")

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

    /** Only notifications confirmed fresh & ongoing may ever arm the touch shield. */
    private val confirmedCallKeys = mutableSetOf<String>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        val now = System.currentTimeMillis()
        val initial = try {
            activeNotifications.filter {
                isOngoingCallNotification(it) && now - it.postTime <= 30_000L
            }.map { it.key }.toSet()
        } catch (_: Exception) {
            emptySet()
        }
        confirmedCallKeys.clear()
        confirmedCallKeys.addAll(initial)
        pushState()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        confirmedCallKeys.clear()
        ProtectionController.syncCallKeys(this, emptySet())
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        super.onNotificationPosted(sbn)
        val now = System.currentTimeMillis()
        if (isOngoingCallNotification(sbn) && now - sbn.postTime <= 10_000L) {
            confirmedCallKeys.add(sbn.key)
            Log.d(
                TAG,
                "Confirmed ongoing call: key=${sbn.key} channel=${sbn.notification.channelId} " +
                    "category=${sbn.notification.category} flags=${sbn.notification.flags}"
            )
        }
        pushState()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        super.onNotificationRemoved(sbn)
        confirmedCallKeys.remove(sbn.key)
        pushState()
    }

    private fun pushState() {
        val activeKeys = try {
            activeNotifications.map { it.key }.toSet()
        } catch (_: Exception) {
            emptySet()
        }
        confirmedCallKeys.retainAll(activeKeys)
        ProtectionController.syncCallKeys(this, confirmedCallKeys.toSet())
    }
}
