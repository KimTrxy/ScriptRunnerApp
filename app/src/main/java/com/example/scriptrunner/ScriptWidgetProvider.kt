package com.example.scriptrunner

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews

class ScriptWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_TOGGLE_SCRIPT = "com.example.scriptrunner.ACTION_TOGGLE_SCRIPT"
        const val PREFS_NAME = "script_runner_prefs"

        fun updateWidgetUi(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            isRunning: Boolean = false,
            customStatus: String? = null,
            statusColor: Int = Color.parseColor("#4ADE80")
        ) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            var scriptName = prefs.getString("widget_name_$appWidgetId", null)
            var scriptPath = prefs.getString("widget_path_$appWidgetId", null)

            if (scriptName == null || scriptPath == null) {
                val pendingName = prefs.getString("pending_pin_name", null)
                val pendingPath = prefs.getString("pending_pin_path", null)
                if (pendingName != null && pendingPath != null) {
                    scriptName = pendingName
                    scriptPath = pendingPath
                    prefs.edit()
                        .putString("widget_name_$appWidgetId", scriptName)
                        .putString("widget_path_$appWidgetId", scriptPath)
                        .remove("pending_pin_name")
                        .remove("pending_pin_path")
                        .apply()
                }
            }

            val views = RemoteViews(context.packageName, R.layout.widget_script)

            if (scriptName != null && scriptPath != null) {
                val prefix = if (isRunning) "â– " else "â–¶"
                val statusText = customStatus ?: if (isRunning) "Berjalan... (Ketuk stop)" else "Ketuk untuk mulai"
                val finalColor = if (isRunning) Color.parseColor("#FACC15") else statusColor

                views.setTextViewText(R.id.widget_title, "$prefix $scriptName")
                views.setTextViewText(R.id.widget_status, statusText)
                views.setTextColor(R.id.widget_status, finalColor)

                val clickIntent = Intent(context, ScriptWidgetProvider::class.java).apply {
                    action = ACTION_TOGGLE_SCRIPT
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                }
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    appWidgetId,
                    clickIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            } else {
                views.setTextViewText(R.id.widget_title, "Belum dikonfigurasi")
                views.setTextViewText(R.id.widget_status, "Ketuk untuk pilih skrip")

                val configIntent = Intent(context, WidgetConfigActivity::class.java).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    appWidgetId,
                    configIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            val isRunning = ScriptExecService.runningWidgets.containsKey(appWidgetId)
            updateWidgetUi(context, appWidgetManager, appWidgetId, isRunning)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TOGGLE_SCRIPT) {
            val appWidgetId = intent.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID
            )
            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                val serviceIntent = Intent(context, ScriptExecService::class.java).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                }
                context.startForegroundService(serviceIntent)
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        for (id in appWidgetIds) {
            prefs.remove("widget_name_$id")
            prefs.remove("widget_path_$id")
        }
        prefs.apply()
    }
}