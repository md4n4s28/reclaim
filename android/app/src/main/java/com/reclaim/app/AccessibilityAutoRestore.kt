package com.reclaim.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/**
 * Handles Accessibility status checks, one-time-ADB WRITE_SECURE_SETTINGS auto-restore,
 * and highlighted Settings deep-links when manual re-enabling is required.
 */
object AccessibilityAutoRestore {
    private const val TAG = "ReclaimA11yRestore"
    private const val RECOVERY_CHANNEL_ID = "reclaim_shield_recovery"
    private const val RECOVERY_NOTIFICATION_ID = 404

    fun getServiceId(context: Context): String {
        val cn = ComponentName(context.packageName, ReclaimAccessibilityService::class.java.name)
        return cn.flattenToString()
    }

    fun isAccessibilityEnabled(context: Context): Boolean {
        try {
            val pkg = context.packageName
            val serviceId = "$pkg/${ReclaimAccessibilityService::class.java.canonicalName}"
            val serviceIdShort = "$pkg/.ReclaimAccessibilityService"

            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false

            val colonSplitter = TextUtils.SimpleStringSplitter(':')
            colonSplitter.setString(enabledServices)

            while (colonSplitter.hasNext()) {
                val service = colonSplitter.next()
                if (service.equals(serviceId, ignoreCase = true) ||
                    service.equals(serviceIdShort, ignoreCase = true)
                ) {
                    return true
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error checking accessibility service", e)
        }
        return false
    }

    fun hasWriteSecureSettings(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_SECURE_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Automatically re-enables ReclaimAccessibilityService if WRITE_SECURE_SETTINGS
     * was granted (e.g. via one-time `adb shell pm grant`), preserving all other services.
     */
    fun ensureEnabledIfPermitted(context: Context): Boolean {
        if (isAccessibilityEnabled(context)) return true
        if (!hasWriteSecureSettings(context)) return false

        return try {
            val existing = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: ""

            val serviceId = getServiceId(context)
            val entries = existing
                .split(':')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toMutableList()

            if (entries.none {
                    it.equals(serviceId, ignoreCase = true) ||
                        it.equals("${context.packageName}/.ReclaimAccessibilityService", ignoreCase = true)
                }
            ) {
                entries.add(serviceId)
            }

            Settings.Secure.putString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                entries.joinToString(":")
            )
            Settings.Secure.putInt(
                context.contentResolver,
                Settings.Secure.ACCESSIBILITY_ENABLED,
                1
            )

            val restored = isAccessibilityEnabled(context)
            Log.d(TAG, "Auto-restore accessibility result=$restored")
            restored
        } catch (e: SecurityException) {
            Log.w(TAG, "WRITE_SECURE_SETTINGS denied at runtime", e)
            false
        } catch (e: Exception) {
            Log.e(TAG, "Failed to auto-restore accessibility", e)
            false
        }
    }

    /**
     * Opens Accessibility Settings and hints Android to highlight/scroll to Reclaim Protection.
     */
    fun buildHighlightedAccessibilityIntent(context: Context): Intent {
        val serviceComponent = getServiceId(context)
        val args = Bundle().apply {
            putString(":settings:fragment_args_key", serviceComponent)
        }
        return Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            putExtra(":settings:fragment_args_key", serviceComponent)
            putExtra(":settings:show_fragment_args", args)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun showShieldOfflineNotificationIfNeeded(context: Context) {
        try {
            val flutterPrefs = context.getSharedPreferences("FlutterSharedPreferences", Context.MODE_PRIVATE)
            val onboardingDone = flutterPrefs.getBoolean("flutter.onboarding_completed", false)
            if (!onboardingDone || isAccessibilityEnabled(context)) return

            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    RECOVERY_CHANNEL_ID,
                    "Protection Recovery Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts if Reclaim Accessibility protection was turned off after an update or restart."
                }
                nm.createNotificationChannel(channel)
            }

            val settingsIntent = buildHighlightedAccessibilityIntent(context)
            val pendingIntent = PendingIntent.getActivity(
                context,
                RECOVERY_NOTIFICATION_ID,
                settingsIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, RECOVERY_CHANNEL_ID)
                .setContentTitle("Reclaim Shield Paused")
                .setContentText("Tap to quickly re-enable Accessibility protection.")
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentIntent(pendingIntent)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build()

            nm.notify(RECOVERY_NOTIFICATION_ID, notification)
        } catch (e: Exception) {
            Log.e(TAG, "Error showing recovery notification", e)
        }
    }
}
