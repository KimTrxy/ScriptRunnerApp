package com.example.scriptrunner

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.widget.RemoteViews
import android.widget.Toast
import com.topjohnwu.superuser.Shell
import java.util.concurrent.Executors

class ScriptWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_RUN_SCRIPT = "com.example.scriptrunner.ACTION_RUN_WIDGET_SCRIPT"
        const val EXTRA_SCRIPT_PATH = "extra_script_path"
        const val EXTRA_SCRIPT_NAME = "extra_script_name"
        const val PREFS_NAME = "kimtool_widgets"

        fun updateWidgetView(context: Context, manager: AppWidgetManager, appWidgetId: Int) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            var path = prefs.getString("path_$appWidgetId", null)
            var name = prefs.getString("name_$appWidgetId", null)

            if (path == null) {
                val pendingPath = prefs.getString("pending_path", null)
                val pendingName = prefs.getString("pending_name", null)
                if (pendingPath != null && pendingName != null) {
                    path = pendingPath
                    name = pendingName
                    prefs.edit()
                        .putString("path_$appWidgetId", path)
                        .putString("name_$appWidgetId", name)
                        .remove("pending_path")
                        .remove("pending_name")
                        .apply()
                }
            }

            val views = RemoteViews(context.packageName, R.layout.widget_script)
            views.setTextViewText(R.id.widget_title, name ?: "KimTool Script")
            views.setTextViewText(
                R.id.widget_subtitle,
                if (path != null) "Ketuk untuk jalankan" else "Pilih dari aplikasi"
            )

            val clickIntent = if (path != null) {
                Intent(context, ScriptWidgetProvider::class.java).apply {
                    action = ACTION_RUN_SCRIPT
                    putExtra(EXTRA_SCRIPT_PATH, path)
                    putExtra(EXTRA_SCRIPT_NAME, name)
                }
            } else {
                Intent(context, MainActivity::class.java)
            }

            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val pendingIntent = if (path != null) {
                PendingIntent.getBroadcast(context, appWidgetId, clickIntent, flags)
            } else {
                PendingIntent.getActivity(context, appWidgetId, clickIntent, flags)
            }

            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            manager.updateAppWidget(appWidgetId, views)
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (id in appWidgetIds) {
            updateWidgetView(context, appWidgetManager, id)
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        for (id in appWidgetIds) {
            editor.remove("path_$id").remove("name_$id")
        }
        editor.apply()
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_RUN_SCRIPT) {
            val scriptPath = intent.getStringExtra(EXTRA_SCRIPT_PATH) ?: return
            val scriptName = intent.getStringExtra(EXTRA_SCRIPT_NAME) ?: "script.sh"
            val svcIntent = Intent(context, ScriptWidgetService::class.java).apply {
                putExtra(EXTRA_SCRIPT_PATH, scriptPath)
                putExtra(EXTRA_SCRIPT_NAME, scriptName)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(svcIntent)
            } else {
                context.startService(svcIntent)
            }
        }
    }
}

class ScriptWidgetService : Service() {

    companion object {
        private const val CHANNEL_ID = "kimtool_widget_channel"
        private const val NOTIF_ID = 1042
    }

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "KimTool Widget Runner",
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val scriptPath = intent?.getStringExtra(ScriptWidgetProvider.EXTRA_SCRIPT_PATH)
        val scriptName = intent?.getStringExtra(ScriptWidgetProvider.EXTRA_SCRIPT_NAME) ?: "script.sh"

        val notification = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("KimTool")
            .setContentText("Menjalankan $scriptName...")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .build()
        startForeground(NOTIF_ID, notification)

        if (scriptPath.isNullOrBlank()) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        mainHandler.post {
            Toast.makeText(applicationContext, "â–¶ Menjalankan $scriptName", Toast.LENGTH_SHORT).show()
        }

        executor.execute {
            val result = Shell.cmd("sh \"$scriptPath\"").exec()
            mainHandler.post {
                val msg = if (result.isSuccess) {
                    "âœ” Selesai: $scriptName"
                } else {
                    "âœ– Gagal (${result.code}): $scriptName"
                }
                Toast.makeText(applicationContext, msg, Toast.LENGTH_SHORT).show()
            }
            stopSelf(startId)
        }

        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }
}