package com.reclaim.app

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.graphics.Color
import android.widget.RemoteViews

/**
 * 4x2 Focus Command Center widget: shows live streak, shield status, defense stats,
 * and discreet 1-tap launch buttons for Emergency Mode (Reset Wave), Breathwork, and Journal.
 */
class ReclaimCommandWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val snap = WidgetDataHelper.loadSnapshot(context)
        updateWidgets(context, appWidgetManager, appWidgetIds, snap)
    }

    companion object {
        fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            snap: WidgetSnapshot
        ) {
            for (appWidgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_command_layout)

                views.setTextViewText(R.id.cmd_streak_value, WidgetDataHelper.formatElapsedCompact(snap))
                views.setTextViewText(
                    R.id.cmd_shield_status,
                    if (snap.isShieldActive) "SHIELD ACTIVE" else "SHIELD PAUSED"
                )
                views.setTextColor(
                    R.id.cmd_shield_status,
                    Color.parseColor(if (snap.isShieldActive) "#10B981" else "#EF4444")
                )
                views.setImageViewResource(
                    R.id.cmd_shield_icon,
                    if (snap.isShieldActive) R.drawable.ic_widget_shield_on else R.drawable.ic_widget_shield_off
                )

                views.setTextViewText(
                    R.id.cmd_stats_line,
                    "Blocks ${snap.blockedToday} · Urges ${snap.urgesResisted} · Goal ${snap.targetMilestone}d"
                )

                views.setOnClickPendingIntent(
                    R.id.cmd_root,
                    WidgetDataHelper.createLaunchPendingIntent(context, "/dashboard", 201)
                )
                views.setOnClickPendingIntent(
                    R.id.cmd_btn_sos,
                    WidgetDataHelper.createLaunchPendingIntent(context, "/panic", 202)
                )
                views.setOnClickPendingIntent(
                    R.id.cmd_btn_breathe,
                    WidgetDataHelper.createLaunchPendingIntent(context, "/breathing", 203)
                )
                views.setOnClickPendingIntent(
                    R.id.cmd_btn_journal,
                    WidgetDataHelper.createLaunchPendingIntent(context, "/journal", 204)
                )

                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
