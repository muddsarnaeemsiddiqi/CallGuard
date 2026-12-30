package com.callguard.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Restarts protection after boot, after an app update, and when the system kills the
 * foreground service and schedules a restart alarm.
 */
class BootReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "CallGuardDetect"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != ProtectionService.ACTION_RESTART
        ) return
        if (!Prefs.isAutoEnabled(context)) return
        try {
            Log.d(TAG, "Restarting protection service ($action)")
            ProtectionController.ensureRunning(context)
        } catch (e: Exception) {
            Log.d(TAG, "Service restart failed: ${e.message}")
        }
    }
}
