package com.callguard.app

import android.app.AlarmManager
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
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat

class ProtectionService : Service(), ProtectionController.Sink {

    companion object {
        const val ACTION_START = "com.callguard.app.ACTION_START"
        const val ACTION_STOP = "com.callguard.app.ACTION_STOP"
        const val ACTION_LOCK = "com.callguard.app.ACTION_LOCK"
        const val ACTION_UNLOCK = "com.callguard.app.ACTION_UNLOCK"
        const val ACTION_RESTART = "com.callguard.app.ACTION_RESTART"
        private const val TAG = "CallGuardDetect"
        private const val WATCHDOG_MS = 30_000L
        private const val RESTART_REQUEST_CODE = 3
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

        /** Schedules a restart of the protection service after the system kills it. */
        fun scheduleRestart(ctx: Context) {
            try {
                val alarm = ctx.getSystemService(ALARM_SERVICE) as? AlarmManager ?: return
                val intent = Intent(ctx, BootReceiver::class.java).apply {
                    action = ACTION_RESTART
                }
                val pending = PendingIntent.getBroadcast(
                    ctx,
                    RESTART_REQUEST_CODE,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                alarm.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    SystemClock.elapsedRealtime() + 3_000L,
                    pending
                )
            } catch (_: Exception) {
                // Will restart on next boot or app open.
            }
        }
    }

    private lateinit var windowManager: WindowManager
    private var overlay: TouchBlockOverlay? = null
    private var lockIcon: CallLockIcon? = null
    private var iconShown = false
    private var iconLocked = false
    private var iconTest = false
    private var stopping = false
    private val watchdogHandler = Handler(Looper.getMainLooper())
    private val watchdogRunnable = object : Runnable {
        override fun run() {
            if (Prefs.isAutoEnabled(this@ProtectionService)) {
                CallNotificationListener.requestRebindIfNeeded(this@ProtectionService)
            }
            watchdogHandler.postDelayed(this, WATCHDOG_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        ProtectionController.attach(this)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createChannel()
        startForegroundCompat(buildNotification())
        ProtectionController.register(this)
        watchdogHandler.removeCallbacks(watchdogRunnable)
        watchdogHandler.postDelayed(watchdogRunnable, WATCHDOG_MS)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        // App swiped from recents: keep protection alive by restarting if killed.
        if (!stopping && Prefs.isAutoEnabled(this)) scheduleRestart(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ProtectionController.attach(this)
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelfCompat()
                return START_NOT_STICKY
            }
            ACTION_LOCK -> {
                ProtectionController.lockNow(this)
                return START_NOT_STICKY
            }
            ACTION_UNLOCK -> {
                ProtectionController.requestUnlock(this)
                return START_NOT_STICKY
            }
        }
        // startForegroundService() may be called repeatedly while the service is running.
        // Re-registering is idempotent and lets the controller apply current state.
        ProtectionController.register(this)
        return START_STICKY
    }

    override fun onDestroy() {
        watchdogHandler.removeCallbacks(watchdogRunnable)
        val wasStopping = stopping
        stopping = true
        ProtectionController.unregister(this)
        removeOverlayView()
        removeIconView()
        stopForegroundCompat()
        // Killed by the system (not by the user): ask for a restart shortly.
        if (!wasStopping && Prefs.isAutoEnabled(this)) scheduleRestart(this)
        super.onDestroy()
    }

    override fun showIcon(locked: Boolean, isTest: Boolean) {
        if (!Settings.canDrawOverlays(this)) {
            showPermissionAlert()
            return
        }
        getSystemService(NotificationManager::class.java)?.cancel(PERMISSION_ALERT_ID)
        if (iconShown && iconLocked == locked && iconTest == isTest) {
            refreshNotification()
            return
        }
        removeIconView()
        addIconView(locked, isTest)
        refreshNotification()
    }

    private fun addIconView(locked: Boolean, isTest: Boolean) {
        val lp = CallLockIcon.layoutParams(this)
        val view = CallLockIcon(this, locked, windowManager, lp) {
            ProtectionController.onLockIconTap(this)
        }
        try {
            windowManager.addView(view, lp)
            lockIcon = view
            iconShown = true
            iconLocked = locked
            iconTest = isTest
            Log.d(TAG, "Lock icon ON (locked=$locked, test=$isTest)")
        } catch (_: Exception) {
            iconShown = false
            showPermissionAlert()
        }
    }

    override fun hideIcon() {
        removeIconView()
        refreshNotification()
    }

    private fun removeIconView() {
        iconShown = false
        lockIcon?.let { view ->
            try {
                windowManager.removeViewImmediate(view)
            } catch (_: Exception) {
                // Already detached.
            }
            lockIcon = null
        }
    }

    override fun showOverlay(isTest: Boolean) {
        if (!Settings.canDrawOverlays(this)) {
            showPermissionAlert()
            return
        }
        getSystemService(NotificationManager::class.java)?.cancel(PERMISSION_ALERT_ID)
        overlay?.let { existing ->
            if (existing.isTest == isTest) return
            removeOverlayView()
        }
        val view = TouchBlockOverlay(
            this,
            isTest,
            onUnlock = { ProtectionController.onCorrectPin() },
            onUnlockRequest = { ProtectionController.requestUnlock(this) }
        )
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
            Log.d(TAG, "Touch shield ON (test=$isTest)")
        } catch (_: Exception) {
            showPermissionAlert()
            return
        }
        // The overlay was added after the icon, so re-add the icon to keep it on top.
        if (iconShown) {
            removeIconView()
            addIconView(iconLocked, iconTest)
        }
        refreshNotification()
    }

    override fun hideOverlay() {
        removeOverlayView()
        refreshNotification()
    }

    private fun removeOverlayView() {
        overlay?.let { view ->
            try {
                windowManager.removeViewImmediate(view)
            } catch (_: Exception) {
                // Already detached.
            }
            overlay = null
        }
    }

    override fun showUnlockPad() {
        overlay?.requestPinPad()
    }

    override fun stopProtectionService() {
        ProtectionController.unregister(this)
        stopSelfCompat()
    }

    private fun stopSelfCompat() {
        stopping = true
        removeOverlayView()
        removeIconView()
        stopForegroundCompat()
        stopSelf()
    }

    private fun refreshNotification() {
        if (stopping) return
        startForegroundCompat(buildNotification())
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

    private fun pendingLockIntent(): PendingIntent {
        val intent = Intent(this, ProtectionService::class.java).apply {
            action = ACTION_LOCK
        }
        return PendingIntent.getService(
            this, 1, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun pendingUnlockIntent(): PendingIntent {
        val intent = Intent(this, ProtectionService::class.java).apply {
            action = ACTION_UNLOCK
        }
        return PendingIntent.getService(
            this, 2, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildNotification(): Notification {
        val locked = ProtectionController.isLocked()
        val test = ProtectionController.isTestActive()
        val active = ProtectionController.isCallActive()

        val title: String
        val text: String
        when {
            locked -> {
                title = if (test) {
                    getString(R.string.protection_title_test)
                } else {
                    getString(R.string.protection_title_locked)
                }
                text = getString(R.string.protection_locked_text)
            }
            test -> {
                title = getString(R.string.protection_title_test)
                text = getString(R.string.protection_test_text)
            }
            active -> {
                if (ProtectionController.isManualActive()) {
                    title = getString(R.string.protection_title_manual)
                    text = getString(R.string.protection_manual_text)
                } else {
                    title = getString(R.string.protection_title_armed)
                    text = getString(R.string.protection_armed_text)
                }
            }
            else -> {
                title = getString(R.string.protection_notification_title)
                text = getString(R.string.protection_notification_text)
            }
        }

        val contentIntent = when {
            locked -> pendingUnlockIntent()
            test || active -> pendingLockIntent()
            else -> pendingSetupIntent()
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_lock)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setAutoCancel(false)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)

        when {
            locked -> builder.addAction(
                R.drawable.ic_stat_lock,
                getString(R.string.protection_unlock_action),
                pendingUnlockIntent()
            )
            test || active -> builder.addAction(
                R.drawable.ic_stat_lock,
                getString(R.string.protection_lock_action),
                pendingLockIntent()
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
