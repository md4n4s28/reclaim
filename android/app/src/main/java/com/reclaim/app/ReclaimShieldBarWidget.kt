package com.reclaim.app

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.graphics.Color
import android.widget.RemoteViews

/**
 * Compact 3x1 Shield & Quick Reset bar for minimalist home screen rows.
 */
class ReclaimShieldBarWidget : AppWidgetProvider() {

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
                val views = RemoteViews(context.packageName, R.layout.widget_shield_bar_layout)

                views.setImageViewResource(
                    R.id.bar_shield_icon,
                    if (snap.isShieldActive) R.drawable.ic_widget_shield_on else R.drawable.ic_widget_shield_off
                )
                views.setTextViewText(
                    R.id.bar_shield_title,
                    if (snap.isShieldActive) "SHIELD ON" else "SHIELD PAUSED"
                )
                views.setTextColor(
                    R.id.bar_shield_title,
                    Color.parseColor(if (snap.isShieldActive) "#10B981" else "#EF4444")
                )
                views.setTextViewText(
                    R.id.bar_streak_sub,
                    "${WidgetDataHelper.formatElapsedCompact(snap)} · Goal ${snap.targetMilestone}d"
                )

                views.setOnClickPendingIntent(
                    R.id.bar_root,
                    WidgetDataHelper.createLaunchPendingIntent(context, "/block", 301)
                )
                views.setOnClickPendingIntent(
                    R.id.bar_btn_sos,
                    WidgetDataHelper.createLaunchPendingIntent(context, "/panic", 302)
                )

                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
