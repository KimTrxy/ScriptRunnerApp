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
        const val ACTION_STOP_SCRIPT = "com.example.scriptrunner.ACTION_STOP_WIDGET_SCRIPT"
        const val EXTRA_WIDGET_ID = "extra_widget_id"
        const val EXTRA_SCRIPT_PATH = "extra_script_path"
        const val EXTRA_SCRIPT_NAME = "extra_script_name"
        const val EXTRA_CMD_MODE = "extra_cmd_mode"
        const val PREFS_NAME = "kimtool_widgets"

        fun updateWidgetView(context: Context, manager: AppWidgetManager, appWidgetId: Int) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            var path = prefs.getString("path_$appWidgetId", null)
            var name = prefs.getString("name_$appWidgetId", null)
            val isRunning = prefs.getBoolean("running_$appWidgetId", false)

            if (path == null) {
                val pendingPath = prefs.getString("pending_path", null)
                val pendingName = prefs.getString("pending_name", null)
                if (pendingPath != null && pendingName != null) {
                    path = pendingPath
                    name = pendingName
                    prefs.edit()
                        .putString("path_$appWidgetId", path)
                        .putString("name_$appWidgetId", name)
                        .putBoolean("running_$appWidgetId", false)
                        .remove("pending_path")
                        .remove("pending_name")
                        .apply()
                }
            }

            val displayLabel = (name ?: "KimTool").removeSuffix(".sh")
            val views = RemoteViews(context.packageName, R.layout.widget_script)
            views.setTextViewText(
                R.id.widget_title,
                if (isRunning) "â–  $displayLabel" else displayLabel
            )

            if (isRunning) {
                views.setInt(R.id.widget_icon_box, "setBackgroundResource", R.drawable.widget_icon_running_bg)
                views.setInt(R.id.widget_status_badge, "setBackgroundResource", R.drawable.widget_badge_stop)
                views.setImageViewResource(R.id.widget_status_badge, android.R.drawable.ic_delete)
            } else {
                views.setInt(R.id.widget_icon_box, "setBackgroundResource", R.drawable.widget_icon_idle_bg)
                views.setInt(R.id.widget_status_badge, "setBackgroundResource", R.drawable.widget_badge_play)
                views.setImageViewResource(R.id.widget_status_badge, android.R.drawable.ic_media_play)
            }

            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val pendingIntent = if (path != null) {
                if (isRunning) {
                    val stopIntent = Intent(context, ScriptWidgetProvider::class.java).apply {
                        action = ACTION_STOP_SCRIPT
                        putExtra(EXTRA_WIDGET_ID, appWidgetId)
                        putExtra(EXTRA_SCRIPT_PATH, path)
                        putExtra(EXTRA_SCRIPT_NAME, name)
                    }
                    PendingIntent.getBroadcast(context, appWidgetId * 10 + 2, stopIntent, flags)
                } else {
                    val runIntent = Intent(context, ScriptWidgetProvider::class.java).apply {
                        action = ACTION_RUN_SCRIPT
                        putExtra(EXTRA_WIDGET_ID, appWidgetId)
                        putExtra(EXTRA_SCRIPT_PATH, path)
                        putExtra(EXTRA_SCRIPT_NAME, name)
                    }
                    PendingIntent.getBroadcast(context, appWidgetId * 10 + 1, runIntent, flags)
                }
            } else {
                val openIntent = Intent(context, MainActivity::class.java)
                PendingIntent.getActivity(context, appWidgetId * 10, openIntent, flags)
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
            editor.remove("path_$id").remove("name_$id").remove("running_$id")
        }
        editor.apply()
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_RUN_SCRIPT -> {
                val widgetId = intent.getIntExtra(EXTRA_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                val scriptPath = intent.getStringExtra(EXTRA_SCRIPT_PATH) ?: return
                val scriptName = intent.getStringExtra(EXTRA_SCRIPT_NAME) ?: "script.sh"
                val svcIntent = Intent(context, ScriptWidgetService::class.java).apply {
                    putExtra(EXTRA_CMD_MODE, "START")
                    putExtra(EXTRA_WIDGET_ID, widgetId)
                    putExtra(EXTRA_SCRIPT_PATH, scriptPath)
                    putExtra(EXTRA_SCRIPT_NAME, scriptName)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(svcIntent)
                } else {
                    context.startService(svcIntent)
                }
            }
            ACTION_STOP_SCRIPT -> {
                val widgetId = intent.getIntExtra(EXTRA_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                val scriptPath = intent.getStringExtra(EXTRA_SCRIPT_PATH) ?: ""
                val scriptName = intent.getStringExtra(EXTRA_SCRIPT_NAME) ?: "script.sh"
                val svcIntent = Intent(context, ScriptWidgetService::class.java).apply {
                    putExtra(EXTRA_CMD_MODE, "STOP")
                    putExtra(EXTRA_WIDGET_ID, widgetId)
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
}

class ScriptWidgetService : Service() {

    companion object {
        private const val CHANNEL_ID = "kimtool_widget_channel"
        private const val NOTIF_ID = 1042
    }

    private val executor = Executors.newCachedThreadPool()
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

    private fun setWidgetRunningState(widgetId: Int, running: Boolean) {
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        getSharedPreferences(ScriptWidgetProvider.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("running_$widgetId", running)
            .apply()
        val mgr = AppWidgetManager.getInstance(applicationContext)
        ScriptWidgetProvider.updateWidgetView(applicationContext, mgr, widgetId)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val mode = intent?.getStringExtra(ScriptWidgetProvider.EXTRA_CMD_MODE) ?: "START"
        val widgetId = intent?.getIntExtra(
            ScriptWidgetProvider.EXTRA_WIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val scriptPath = intent?.getStringExtra(ScriptWidgetProvider.EXTRA_SCRIPT_PATH) ?: ""
        val scriptName = intent?.getStringExtra(ScriptWidgetProvider.EXTRA_SCRIPT_NAME) ?: "script.sh"

        val notification = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("KimTool")
            .setContentText(if (mode == "STOP") "Menghentikan $scriptName..." else "Menjalankan $scriptName...")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .build()
        startForeground(NOTIF_ID, notification)

        val pidFile = "/data/local/tmp/kimtool_w_${widgetId}.pid"

        if (mode == "STOP") {
            executor.execute {
                val killCmd = """
                    if [ -f "$pidFile" ]; then
                        TPID=${'$'}(cat "$pidFile" 2>/dev/null)
                        if [ -n "${'$'}TPID" ]; then
                            pkill -9 -P ${'$'}TPID 2>/dev/null
                            kill -9 ${'$'}TPID 2>/dev/null
                        fi
                        rm -f "$pidFile"
                    fi
                    if [ -n "$scriptPath" ]; then
                        pkill -9 -f "$scriptPath" 2>/dev/null
                    fi
                """.trimIndent()
                Shell.cmd(killCmd).exec()
                mainHandler.post {
                    setWidgetRunningState(widgetId, false)
                    Toast.makeText(applicationContext, "âœ– Dihentikan: $scriptName", Toast.LENGTH_SHORT).show()
                }
                stopSelf(startId)
            }
            return START_NOT_STICKY
        }

        if (scriptPath.isBlank()) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        setWidgetRunningState(widgetId, true)
        mainHandler.post {
            Toast.makeText(applicationContext, "â–¶ Mulai: $scriptName (Ketuk lagi untuk Stop)", Toast.LENGTH_SHORT).show()
        }

        executor.execute {
            val runCmd = """
                sh "$scriptPath" &
                CHILD_PID=$!
                echo ${'$'}CHILD_PID > "$pidFile"
                wait ${'$'}CHILD_PID
                EXIT_CODE=$?
                rm -f "$pidFile"
                exit ${'$'}EXIT_CODE
            """.trimIndent()
            val result = Shell.cmd(runCmd).exec()
            val wasManuallyStopped = !getSharedPreferences(ScriptWidgetProvider.PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean("running_$widgetId", false)

            mainHandler.post {
                setWidgetRunningState(widgetId, false)
                if (!wasManuallyStopped) {
                    val msg = if (result.isSuccess) {
                        "âœ” Selesai: $scriptName"
                    } else {
                        "â–  Berhenti (${result.code}): $scriptName"
                    }
                    Toast.makeText(applicationContext, msg, Toast.LENGTH_SHORT).show()
                }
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