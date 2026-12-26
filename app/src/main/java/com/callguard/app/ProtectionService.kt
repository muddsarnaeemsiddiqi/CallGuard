package com.callguard.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat

class ProtectionService : Service(), ProtectionController.Sink {

    companion object {
        const val ACTION_START = "com.callguard.app.ACTION_START"
        const val ACTION_STOP = "com.callguard.app.ACTION_STOP"
        const val ACTION_RELOCK = "com.callguard.app.ACTION_RELOCK"
        private const val CHANNEL_ID = "callguard_protection"
        private const val FOREGROUND_ID = 1001
        private const val PERMISSION_ALERT_ID = 1002

        fun stop(ctx: Context) {
            val intent = Intent(ctx, ProtectionService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                ctx.stopService(intent)
            } catch (_: Exception) {
                // Service already stopped.
            }
        }
    }

    private lateinit var windowManager: WindowManager
    private var overlay: TouchBlockOverlay? = null
    private var relockHotspot: RelockHotspot? = null
    private var unlocked = false

    override fun onCreate() {
        super.onCreate()
        ProtectionController.attach(this)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createChannel()
        startForegroundCompat(buildNotification())
        ProtectionController.register(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ProtectionController.attach(this)
        if (intent?.action == ACTION_STOP) {
            stopSelfCompat()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_RELOCK) {
            ProtectionController.relockCurrentCall(this)
            return START_NOT_STICKY
        }
        // startForegroundService() may be called repeatedly while the service is running.
        // Re-registering is idempotent and lets the controller apply current state.
        ProtectionController.register(this)
        return START_STICKY
    }

    override fun onDestroy() {
        ProtectionController.unregister(this)
        hideOverlay()
        stopForegroundCompat()
        super.onDestroy()
    }

    override fun showOverlay(isTest: Boolean) {
        if (!Settings.canDrawOverlays(this)) {
            showPermissionAlert()
            return
        }
        getSystemService(NotificationManager::class.java)?.cancel(PERMISSION_ALERT_ID)
        hideRelockHotspot()
        overlay?.let { existing ->
            if (existing.isTest == isTest) return
            hideOverlay()
        }
        val view = TouchBlockOverlay(this, isTest) {
            ProtectionController.onCorrectPin()
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        try {
            windowManager.addView(view, lp)
            overlay = view
            android.util.Log.d("CallGuardDetect", "Touch shield ON (test=$isTest)")
        } catch (_: Exception) {
            showPermissionAlert()
        }
    }

    override fun hideOverlay() {
        hideRelockHotspot()
        overlay?.let { view ->
            try {
                windowManager.removeViewImmediate(view)
            } catch (_: Exception) {
                // Already detached.
            }
            overlay = null
        }
    }

    private fun showRelockHotspot() {
        if (relockHotspot != null || !Settings.canDrawOverlays(this)) return
        val view = RelockHotspot(this) {
            ProtectionController.relockCurrentCall(this)
        }
        try {
            windowManager.addView(view, RelockHotspot.layoutParams(this))
            relockHotspot = view
            android.util.Log.d("CallGuardDetect", "Unlocked hotspot ON")
        } catch (_: Exception) {
            // Overlay permission revoked; next lock attempt will show the alert.
        }
    }

    private fun hideRelockHotspot() {
        relockHotspot?.let { view ->
            try {
                windowManager.removeViewImmediate(view)
            } catch (_: Exception) {
                // Already detached.
            }
            relockHotspot = null
        }
    }

    override fun setUnlocked(unlocked: Boolean) {
        if (this.unlocked == unlocked) {
            if (unlocked) showRelockHotspot()
            return
        }
        this.unlocked = unlocked
        if (unlocked) {
            hideOverlay()
            showRelockHotspot()
        } else {
            hideRelockHotspot()
        }
        startForegroundCompat(buildNotification())
    }

    override fun showUnlockPad() {
        overlay?.requestPinPad()
    }

    override fun stopProtectionService() {
        ProtectionController.unregister(this)
        stopSelfCompat()
    }

    private fun stopSelfCompat() {
        hideOverlay()
        stopForegroundCompat()
        stopSelf()
    }

    private fun startForegroundCompat(notification: Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, FOREGROUND_ID, notification, type)
    }

    private fun stopForegroundCompat() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.channel_description)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_SECRET
        }
        nm.createNotificationChannel(channel)
    }

    private fun pendingSetupIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun pendingRelockIntent(): PendingIntent {
        val intent = Intent(this, ProtectionService::class.java).apply {
            action = ACTION_RELOCK
        }
        return PendingIntent.getService(
            this, 1, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildNotification(): Notification {
        val title = getString(R.string.protection_notification_title)
        val canRelock = unlocked && ProtectionController.isCallActiveAndUnlocked()
        val text = if (unlocked) {
            getString(R.string.protection_unlocked_notification_text)
        } else {
            getString(R.string.protection_notification_text)
        }
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_lock)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(if (canRelock) pendingRelockIntent() else pendingSetupIntent())
            .setOngoing(true)
            .setAutoCancel(false)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
        if (canRelock) {
            builder.addAction(
                R.drawable.ic_stat_lock,
                getString(R.string.protection_relock_action),
                pendingRelockIntent()
            )
        }
        return builder.build()
    }

    private fun showPermissionAlert() {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_lock)
            .setContentTitle(getString(R.string.permission_notification_title))
            .setContentText(getString(R.string.permission_notification_text))
            .setContentIntent(pendingSetupIntent())
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .build()
        getSystemService(NotificationManager::class.java)?.notify(PERMISSION_ALERT_ID, notification)
    }
}
