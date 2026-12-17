package com.reclaim.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class WidgetSnapshot(
    val streakDays: Int,
    val elapsedHours: Int,
    val elapsedMinutes: Int,
    val prevMilestone: Int,
    val targetMilestone: Int,
    val progressInSpan: Int,
    val milestoneSpan: Int,
    val progressPercent: Int,
    val urgesResisted: Int,
    val blockedToday: Int,
    val focusSavedMinutes: Int,
    val isShieldActive: Boolean,
    val dailyQuote: String,
    val dayLabels: List<String>,
    val dayStatuses: List<Int> // 1 = clean, -1 = relapse, 0 = before install
)

object WidgetDataHelper {
    const val PREFS_NAME = "reclaim_widget_cache"
    const val ACTION_REFRESH_ALL = "com.reclaim.app.ACTION_UPDATE_STREAK"

    private val QUOTES = arrayOf(
        "Strength through consistency.",
        "Discipline equals freedom.",
        "Small daily wins create giant victories.",
        "Energy flows where focus goes.",
        "Master your mind, master your world.",
        "One day or day one. You decide.",
        "Focus on the process, not the noise.",
        "Build momentum every single day."
    )

    private val MILESTONES = intArrayOf(3, 7, 14, 30, 60, 90, 180, 365)

    fun saveWidgetCache(
        context: Context,
        streakStartMs: Long,
        installMs: Long,
        relapseDayKeys: Set<String>,
        urgesResisted: Int,
        blockedToday: Int,
        focusSavedMinutes: Int
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putLong("streak_start_ms", streakStartMs)
            .putLong("install_ms", installMs)
            .putStringSet("relapse_day_keys", relapseDayKeys)
            .putInt("urges", urgesResisted)
            .putInt("blocked_today", blockedToday)
            .putInt("focus_saved_min", focusSavedMinutes)
            .apply()
    }

    fun loadSnapshot(context: Context): WidgetSnapshot {
        val cache = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val flutterPrefs = context.getSharedPreferences("FlutterSharedPreferences", Context.MODE_PRIVATE)

        val now = System.currentTimeMillis()

        // Resolve streak start timestamp (matches Flutter StreakTimerHero)
        var streakStartMs = cache.getLong("streak_start_ms", 0L)
        if (streakStartMs <= 0L) {
            streakStartMs = parseIsoTimestamp(flutterPrefs.getString("flutter.streakStartTime", null))
        }

        var installMs = cache.getLong("install_ms", 0L)
        if (installMs <= 0L) {
            installMs = parseIsoTimestamp(flutterPrefs.getString("flutter.installDate", null))
        }

        val elapsedMs = if (streakStartMs in 1..now) (now - streakStartMs) else 0L
        val computedDays = if (streakStartMs > 0L) {
            (elapsedMs / 86_400_000L).toInt()
        } else {
            readFlutterInt(flutterPrefs, "flutter.streak", 0)
        }
        val elapsedHours = ((elapsedMs / 3_600_000L) % 24L).toInt()
        val elapsedMinutes = ((elapsedMs / 60_000L) % 60L).toInt()

        var targetMilestone = 365
        var prevMilestone = 0
        for (m in MILESTONES) {
            if (m > computedDays) {
                targetMilestone = m
                break
            }
            prevMilestone = m
        }
        if (computedDays >= 365) {
            prevMilestone = (computedDays / 30) * 30
            targetMilestone = prevMilestone + 30
        }
        val milestoneSpan = (targetMilestone - prevMilestone).coerceAtLeast(1)
        val progressInSpan = (computedDays - prevMilestone).coerceIn(0, milestoneSpan)
        val progressPercent = ((progressInSpan * 100f) / milestoneSpan).toInt().coerceIn(0, 100)

        val urgesResisted = if (cache.contains("urges")) {
            cache.getInt("urges", 0)
        } else {
            readFlutterInt(flutterPrefs, "flutter.urges", 0)
        }

        val blockedToday = if (cache.contains("blocked_today")) {
            cache.getInt("blocked_today", 0)
        } else {
            readFlutterInt(flutterPrefs, "flutter.blocked_attempts", 0)
        }

        val focusSavedMinutes = if (cache.contains("focus_saved_min")) {
            cache.getInt("focus_saved_min", 0)
        } else {
            readFlutterInt(flutterPrefs, "flutter.focus_time_saved", 0)
        }

        val relapseDays = cache.getStringSet("relapse_day_keys", emptySet()) ?: emptySet()
        val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val weekdayFmt = SimpleDateFormat("EEEEE", Locale.US) // Single-letter weekday: M, T, W...

        val installDayStart = if (installMs > 0L) {
            Calendar.getInstance().apply {
                timeInMillis = installMs
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        } else {
            0L
        }

        val labels = mutableListOf<String>()
        val statuses = mutableListOf<Int>()
        for (offset in 6 downTo 0) {
            val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -offset)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val dateObj = Date(cal.timeInMillis)
            labels.add(weekdayFmt.format(dateObj).uppercase(Locale.US))
            val key = dayFmt.format(dateObj)
            val status = when {
                relapseDays.contains(key) -> -1
                installDayStart > 0L && cal.timeInMillis < installDayStart -> 0
                else -> 1
            }
            statuses.add(status)
        }

        val dayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        val quote = QUOTES[dayOfYear % QUOTES.size]
        val isShieldActive = AccessibilityAutoRestore.isAccessibilityEnabled(context)

        return WidgetSnapshot(
            streakDays = computedDays,
            elapsedHours = elapsedHours,
            elapsedMinutes = elapsedMinutes,
            prevMilestone = prevMilestone,
            targetMilestone = targetMilestone,
            progressInSpan = progressInSpan,
            milestoneSpan = milestoneSpan,
            progressPercent = progressPercent,
            urgesResisted = urgesResisted,
            blockedToday = blockedToday,
            focusSavedMinutes = focusSavedMinutes,
            isShieldActive = isShieldActive,
            dailyQuote = quote,
            dayLabels = labels,
            dayStatuses = statuses
        )
    }

    fun formatElapsedCompact(snap: WidgetSnapshot): String {
        return "${snap.streakDays}d ${snap.elapsedHours.toString().padStart(2, '0')}h"
    }

    fun formatTimeSaved(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return if (h > 0) "${h}h ${m}m" else "${m}m"
    }

    fun createLaunchPendingIntent(context: Context, route: String, requestCode: Int): PendingIntent {
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            putExtra("widget_route", route)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        return PendingIntent.getActivity(context, requestCode, launchIntent, flags)
    }

    fun updateAllReclaimWidgets(context: Context) {
        try {
            val mgr = AppWidgetManager.getInstance(context)
            val snap = loadSnapshot(context)

            val streakIds = mgr.getAppWidgetIds(ComponentName(context, ReclaimStreakWidget::class.java))
            if (streakIds != null && streakIds.isNotEmpty()) {
                ReclaimStreakWidget.updateWidgets(context, mgr, streakIds, snap)
            }

            val cmdIds = mgr.getAppWidgetIds(ComponentName(context, ReclaimCommandWidget::class.java))
            if (cmdIds != null && cmdIds.isNotEmpty()) {
                ReclaimCommandWidget.updateWidgets(context, mgr, cmdIds, snap)
            }

            val barIds = mgr.getAppWidgetIds(ComponentName(context, ReclaimShieldBarWidget::class.java))
            if (barIds != null && barIds.isNotEmpty()) {
                ReclaimShieldBarWidget.updateWidgets(context, mgr, barIds, snap)
            }

            val weeklyIds = mgr.getAppWidgetIds(ComponentName(context, ReclaimWeeklyWidget::class.java))
            if (weeklyIds != null && weeklyIds.isNotEmpty()) {
                ReclaimWeeklyWidget.updateWidgets(context, mgr, weeklyIds, snap)
            }
        } catch (_: Exception) {}
    }

    private fun readFlutterInt(prefs: android.content.SharedPreferences, key: String, fallback: Int): Int {
        return try {
            prefs.getLong(key, fallback.toLong()).toInt()
        } catch (_: Exception) {
            try {
                prefs.getInt(key, fallback)
            } catch (_: Exception) {
                fallback
            }
        }
    }

    private fun parseIsoTimestamp(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val clean = raw.substringBefore('.').removeSuffix("Z")
        val patterns = arrayOf("yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd")
        for (pattern in patterns) {
            try {
                val parsed = SimpleDateFormat(pattern, Locale.US).parse(clean)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {}
        }
        return 0L
    }
}
