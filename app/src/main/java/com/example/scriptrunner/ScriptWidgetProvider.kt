package com.example.scriptrunner

import android.app.PendingIntent
import android.app.Service
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.widget.RemoteViews

class ScriptWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        for (id in appWidgetIds) {
            prefs.remove("title_$id")
            prefs.remove("path_$id")
        }
        prefs.apply()
    }

    companion object {
        const val PREFS_NAME = "kimtool_widgets"
        const val ACTION_WIDGET_PINNED = "com.example.scriptrunner.ACTION_WIDGET_PINNED"

        fun saveWidgetConfig(context: Context, appWidgetId: Int, title: String, scriptPath: String) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("title_$appWidgetId", title)
                .putString("path_$appWidgetId", scriptPath)
                .apply()
        }

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val title = prefs.getString("title_$appWidgetId", null)
                ?: prefs.getString("pending_title", "sapu.sh")
                ?: "sapu.sh"
            val path = prefs.getString("path_$appWidgetId", null)
                ?: prefs.getString("pending_path", "/data/adb/sapu_jagat/sapu.sh")
                ?: "/data/adb/sapu_jagat/sapu.sh"

            if (prefs.getString("title_$appWidgetId", null) == null) {
                saveWidgetConfig(context, appWidgetId, title, path)
            }

            val views = RemoteViews(context.packageName, R.layout.widget_script_item)
            views.setTextViewText(R.id.widget_label, title.removeSuffix(".sh"))

            val launchIntent = Intent(context, ConsoleTerminalActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(ConsoleTerminalActivity.EXTRA_SCRIPT_TITLE, title)
                putExtra(ConsoleTerminalActivity.EXTRA_SCRIPT_PATH, path)
                putExtra(ConsoleTerminalActivity.EXTRA_AUTO_RUN, true)
            }

            val pendingFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }

            val pendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId,
                launchIntent,
                pendingFlags
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        fun requestPinScriptWidget(context: Context, title: String, scriptPath: String): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val myProvider = ComponentName(context, ScriptWidgetProvider::class.java)
            if (!appWidgetManager.isRequestPinAppWidgetSupported) return false

            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("pending_title", title)
                .putString("pending_path", scriptPath)
                .apply()

            val callbackIntent = Intent(context, ScriptWidgetProvider::class.java).apply {
                action = ACTION_WIDGET_PINNED
            }
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val successCallback = PendingIntent.getBroadcast(context, 0, callbackIntent, flags)
            return appWidgetManager.requestPinAppWidget(myProvider, null, successCallback)
        }
    }
}

class ScriptWidgetService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
}