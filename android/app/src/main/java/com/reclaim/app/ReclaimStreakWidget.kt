package com.reclaim.app

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews

/**
 * Discreet 2x2 Android Home Screen App Widget ("Daily Focus").
 * Fixed to compute live streak/elapsed time directly from streakStartTime,
 * display shield status, and use a custom RemoteViews-safe progress drawable.
 */
class ReclaimStreakWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val snap = WidgetDataHelper.loadSnapshot(context)
        updateWidgets(context, appWidgetManager, appWidgetIds, snap)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == AppWidgetManager.ACTION_APPWIDGET_UPDATE ||
            intent.action == ACTION_UPDATE_STREAK
        ) {
            WidgetDataHelper.updateAllReclaimWidgets(context)
        }
    }

    companion object {
        const val ACTION_UPDATE_STREAK = WidgetDataHelper.ACTION_REFRESH_ALL

        fun updateAllWidgets(context: Context) {
            WidgetDataHelper.updateAllReclaimWidgets(context)
        }

        fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            snap: WidgetSnapshot
        ) {
            for (appWidgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_streak_layout)

                views.setTextViewText(R.id.widget_streak_count, snap.streakDays.toString())
                val dayUnit = if (snap.streakDays == 1) "DAY" else "DAYS"
                val hh = snap.elapsedHours.toString().padStart(2, '0')
                val mm = snap.elapsedMinutes.toString().padStart(2, '0')
                views.setTextViewText(R.id.widget_streak_label, "$dayUnit · ${hh}H ${mm}M")

                views.setTextViewText(R.id.widget_shield_badge, if (snap.isShieldActive) "SHIELD" else "PAUSED")
                views.setTextColor(
                    R.id.widget_shield_badge,
                    Color.parseColor(if (snap.isShieldActive) "#10B981" else "#EF4444")
                )

                views.setProgressBar(R.id.widget_progress, snap.milestoneSpan, snap.progressInSpan, false)
                views.setTextViewText(
                    R.id.widget_subtag,
                    "GOAL ${snap.targetMilestone}D · ${snap.progressPercent}%"
                )
                views.setTextViewText(R.id.widget_quote, snap.dailyQuote)

                views.setOnClickPendingIntent(
                    R.id.widget_root,
                    WidgetDataHelper.createLaunchPendingIntent(context, "/dashboard", 101)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_shield_badge,
                    WidgetDataHelper.createLaunchPendingIntent(context, "/block", 102)
                )

                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
