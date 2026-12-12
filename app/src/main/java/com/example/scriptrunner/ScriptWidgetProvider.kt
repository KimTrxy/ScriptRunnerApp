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

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_WIDGET_PINNED) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val pinnedId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val pendingTitle = prefs.getString("pending_title", null)
            val pendingPath = prefs.getString("pending_path", null)
            if (pinnedId != AppWidgetManager.INVALID_APPWIDGET_ID && pendingTitle != null && pendingPath != null) {
                saveWidgetConfig(context, pinnedId, pendingTitle, pendingPath)
                updateAppWidget(context, appWidgetManager, pinnedId)
            }
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateAppWidget(context, appWidgetManager, id)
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
        const val SPECIAL_PATH_BACKUP = "__VAULT_QUICK_BACKUP__"
        const val SPECIAL_PATH_RESTORE = "__VAULT_QUICK_RESTORE__"
        const val SPECIAL_PATH_VISIT = "__WIDGET_AUTO_VISIT__"
        const val SPECIAL_PATH_SHELL = "__WIDGET_FULL_TERMINAL__"

        fun saveWidgetConfig(context: Context, appWidgetId: Int, title: String, scriptPath: String) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString("title_$appWidgetId", title).putString("path_$appWidgetId", scriptPath).apply()
        }

        fun updateAppWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val title = prefs.getString("title_$appWidgetId", null) ?: prefs.getString("pending_title", "Backup") ?: "Backup"
            val path = prefs.getString("path_$appWidgetId", null) ?: prefs.getString("pending_path", "/data/adb/sapu_jagat/backup.sh") ?: "/data/adb/sapu_jagat/backup.sh"
            if (prefs.getString("title_$appWidgetId", null) == null) saveWidgetConfig(context, appWidgetId, title, path)

            val views = RemoteViews(context.packageName, R.layout.widget_script_item)
            views.setTextViewText(R.id.widget_label, title.removeSuffix(".sh"))

            val launchIntent = when (path) {
                SPECIAL_PATH_BACKUP -> Intent(context, ConsoleTerminalActivity::class.java).apply {
                    action = "com.example.scriptrunner.SHORTCUT_BACKUP_$appWidgetId"
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(ConsoleTerminalActivity.EXTRA_SCRIPT_TITLE, "Backup Snapshot")
                    putExtra(ConsoleTerminalActivity.EXTRA_SCRIPT_PATH, "/data/adb/sapu_jagat/backup.sh")
                    putExtra(ConsoleTerminalActivity.EXTRA_AUTO_RUN, true)
                }
                SPECIAL_PATH_RESTORE -> Intent(context, VaultQuickActivity::class.java).apply {
                    action = "com.example.scriptrunner.SHORTCUT_RESTORE_$appWidgetId"
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(VaultQuickActivity.EXTRA_MODE, VaultQuickActivity.MODE_RESTORE)
                }
                SPECIAL_PATH_VISIT -> Intent(context, VisitQuickActivity::class.java).apply {
                    action = "com.example.scriptrunner.SHORTCUT_VISIT_$appWidgetId"
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                SPECIAL_PATH_SHELL -> Intent(context, ConsoleTerminalActivity::class.java).apply {
                    action = "com.example.scriptrunner.SHORTCUT_SHELL_$appWidgetId"
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(ConsoleTerminalActivity.EXTRA_SCRIPT_TITLE, "Root Shell")
                    putExtra(ConsoleTerminalActivity.EXTRA_SCRIPT_PATH, "/data/adb/sapu_jagat/sapu.sh")
                    putExtra(ConsoleTerminalActivity.EXTRA_AUTO_RUN, false)
                    putExtra(ConsoleTerminalActivity.EXTRA_FREE_SHELL, true)
                }
                else -> Intent(context, ConsoleTerminalActivity::class.java).apply {
                    action = "com.example.scriptrunner.SHORTCUT_SCRIPT_$appWidgetId"
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(ConsoleTerminalActivity.EXTRA_SCRIPT_TITLE, title)
                    putExtra(ConsoleTerminalActivity.EXTRA_SCRIPT_PATH, path)
                    putExtra(ConsoleTerminalActivity.EXTRA_AUTO_RUN, true)
                }
            }

            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else PendingIntent.FLAG_UPDATE_CURRENT

            views.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(context, appWidgetId + 5000, launchIntent, flags))
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        fun requestPinScriptWidget(context: Context, title: String, scriptPath: String): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            val mgr = AppWidgetManager.getInstance(context)
            val provider = ComponentName(context, ScriptWidgetProvider::class.java)
            if (!mgr.isRequestPinAppWidgetSupported) return false

            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString("pending_title", title).putString("pending_path", scriptPath).apply()

            val cbIntent = Intent(context, ScriptWidgetProvider::class.java).apply { action = ACTION_WIDGET_PINNED }
            val cbFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else PendingIntent.FLAG_UPDATE_CURRENT

            return mgr.requestPinAppWidget(provider, null, PendingIntent.getBroadcast(context, 902, cbIntent, cbFlags))
        }
    }
}

class ScriptWidgetService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
}