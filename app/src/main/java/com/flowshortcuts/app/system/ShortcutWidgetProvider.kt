package com.flowshortcuts.app.system

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.flowshortcuts.app.FlowShortcutsApp
import com.flowshortcuts.app.R
import com.flowshortcuts.app.ui.MainActivity
import com.flowshortcuts.app.ui.ShortcutTrampolineActivity

class ShortcutWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_WIDGET_REFRESH) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, ShortcutWidgetProvider::class.java))
            onUpdate(context, mgr, ids)
        }
    }

    companion object {
        const val ACTION_WIDGET_REFRESH = "com.flowshortcuts.app.ACTION_WIDGET_REFRESH"

        fun requestRefresh(context: Context) {
            val intent = Intent(context, ShortcutWidgetProvider::class.java).apply {
                action = ACTION_WIDGET_REFRESH
            }
            context.sendBroadcast(intent)
        }

        private fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_shortcuts)
            val shortcuts = FlowShortcutsApp.instance.repository.shortcuts.value
            val pinned = shortcuts.filter { it.showInWidget }.take(4)

            val openAppIntent = Intent(context, MainActivity::class.java)
            val openAppPi = PendingIntent.getActivity(
                context,
                0,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_open_app, openAppPi)

            val buttonIds = listOf(
                R.id.widget_btn_1,
                R.id.widget_btn_2,
                R.id.widget_btn_3,
                R.id.widget_btn_4
            )

            if (pinned.isEmpty()) {
                views.setViewVisibility(R.id.widget_empty, View.VISIBLE)
                views.setViewVisibility(R.id.widget_row_1, View.GONE)
                views.setViewVisibility(R.id.widget_row_2, View.GONE)
            } else {
                views.setViewVisibility(R.id.widget_empty, View.GONE)
                views.setViewVisibility(R.id.widget_row_1, View.VISIBLE)
                views.setViewVisibility(
                    R.id.widget_row_2,
                    if (pinned.size > 2) View.VISIBLE else View.GONE
                )

                buttonIds.forEachIndexed { index, btnId ->
                    val shortcut = pinned.getOrNull(index)
                    if (shortcut != null) {
                        views.setViewVisibility(btnId, View.VISIBLE)
                        views.setTextViewText(btnId, shortcut.name)
                        val runIntent = Intent(context, ShortcutTrampolineActivity::class.java).apply {
                            action = ShortcutTrampolineActivity.ACTION_RUN_SHORTCUT
                            putExtra(ShortcutTrampolineActivity.EXTRA_SHORTCUT_ID, shortcut.id)
                            putExtra(ShortcutTrampolineActivity.EXTRA_TRIGGER_SOURCE, "Home Widget")
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        val runPi = PendingIntent.getActivity(
                            context,
                            shortcut.id.hashCode() + index,
                            runIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        views.setOnClickPendingIntent(btnId, runPi)
                    } else {
                        views.setViewVisibility(btnId, View.GONE)
                    }
                }
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
