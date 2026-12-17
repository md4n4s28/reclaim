package com.reclaim.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

/**
 * BootReceiver — DISABLED VPN auto-start.
 * VPN was causing internet breakage.
 * Now using Accessibility Service for blocking instead.
 */
class BootReceiver : BroadcastReceiver() {

    companion object {
        const val TAG = "ReclaimBoot"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            Log.d(TAG, "System event ($action) - checking protection & alarms")
            MotivationReceiver.scheduleMotivationAlarms(context)
            val restored = AccessibilityAutoRestore.ensureEnabledIfPermitted(context)
            if (!restored) {
                AccessibilityAutoRestore.showShieldOfflineNotificationIfNeeded(context)
            }
            WidgetDataHelper.updateAllReclaimWidgets(context)
        }
    }
}
