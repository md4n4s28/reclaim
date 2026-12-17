package com.reclaim.app

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews

/**
 * 4x2 Weekly Momentum Widget: displays 7-day consistency dots, time saved,
 * urges resisted, and milestone progress bar.
 */
class ReclaimWeeklyWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val snap = WidgetDataHelper.loadSnapshot(context)
        updateWidgets(context, appWidgetManager, appWidgetIds, snap)
    }

    companion object {
        private val DAY_LABEL_IDS = intArrayOf(
            R.id.wk_day_lbl_0, R.id.wk_day_lbl_1, R.id.wk_day_lbl_2, R.id.wk_day_lbl_3,
            R.id.wk_day_lbl_4, R.id.wk_day_lbl_5, R.id.wk_day_lbl_6
        )
        private val DAY_DOT_IDS = intArrayOf(
            R.id.wk_day_dot_0, R.id.wk_day_dot_1, R.id.wk_day_dot_2, R.id.wk_day_dot_3,
            R.id.wk_day_dot_4, R.id.wk_day_dot_5, R.id.wk_day_dot_6
        )

        fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            snap: WidgetSnapshot
        ) {
            for (appWidgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_weekly_layout)

                views.setTextViewText(R.id.wk_streak_pill, "${snap.streakDays}D STREAK")
                views.setTextViewText(
                    R.id.wk_stats_right,
                    "Saved ${WidgetDataHelper.formatTimeSaved(snap.focusSavedMinutes)} · ${snap.urgesResisted} Won"
                )

                for (i in 0 until 7) {
                    val lbl = snap.dayLabels.getOrNull(i) ?: "-"
                    views.setTextViewText(DAY_LABEL_IDS[i], lbl)
                    val dotRes = when (snap.dayStatuses.getOrNull(i) ?: 0) {
                        1 -> R.drawable.widget_dot_clean
                        -1 -> R.drawable.widget_dot_relapse
                        else -> R.drawable.widget_dot_inactive
                    }
                    views.setImageViewResource(DAY_DOT_IDS[i], dotRes)
                }

                views.setProgressBar(R.id.wk_progress, snap.milestoneSpan, snap.progressInSpan, false)
                views.setTextViewText(R.id.wk_quote, snap.dailyQuote)

                views.setOnClickPendingIntent(
                    R.id.wk_root,
                    WidgetDataHelper.createLaunchPendingIntent(context, "/progress", 401)
                )

                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
