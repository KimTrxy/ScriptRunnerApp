package com.example.scriptrunner

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.IBinder
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class ScriptExecService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        val runningWidgets = ConcurrentHashMap<Int, String>()
        private const val CHANNEL_ID = "script_widget_channel"
        private const val NOTIF_ID = 1001
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Eksekusi Widget Skrip",
            NotificationManager.IMPORTANCE_LOW
        )
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Shell Script Runner")
            .setContentText("Menjalankan skrip dari widget...")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .build()
        startForeground(NOTIF_ID, notification)

        val appWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            checkAndStopSelf()
            return START_NOT_STICKY
        }

        val appWidgetManager = AppWidgetManager.getInstance(this)
        val prefs = getSharedPreferences(ScriptWidgetProvider.PREFS_NAME, Context.MODE_PRIVATE)
        val scriptName = prefs.getString("widget_name_$appWidgetId", null)
        val scriptPath = prefs.getString("widget_path_$appWidgetId", null)

        if (scriptName == null || scriptPath == null) {
            checkAndStopSelf()
            return START_NOT_STICKY
        }

        if (runningWidgets.containsKey(appWidgetId)) {
            val pid = runningWidgets.remove(appWidgetId)
            val pidFile = "/data/local/tmp/widget_${appWidgetId}.pid"
            serviceScope.launch {
                if (!pid.isNullOrEmpty()) {
                    Shell.cmd("pkill -9 -P $pid 2>/dev/null; kill -9 $pid 2>/dev/null; rm -f \"$pidFile\"").exec()
                } else {
                    Shell.cmd("pkill -9 -f \"$scriptPath\" 2>/dev/null; rm -f \"$pidFile\"").exec()
                }
                ScriptWidgetProvider.updateWidgetUi(
                    applicationContext,
                    appWidgetManager,
                    appWidgetId,
                    isRunning = false,
                    customStatus = "Dihentikan paksa",
                    statusColor = Color.parseColor("#F87171")
                )
                checkAndStopSelf()
            }
            return START_NOT_STICKY
        }

        runningWidgets[appWidgetId] = ""
        ScriptWidgetProvider.updateWidgetUi(
            applicationContext,
            appWidgetManager,
            appWidgetId,
            isRunning = true
        )

        serviceScope.launch {
            val pidFile = "/data/local/tmp/widget_${appWidgetId}.pid"
            val cmd = """
                sh "$scriptPath" &
                CHILD_PID=$!
                echo ${'$'}CHILD_PID > "$pidFile"
                wait ${'$'}CHILD_PID
                EXIT_CODE=$?
                rm -f "$pidFile"
                exit ${'$'}EXIT_CODE
            """.trimIndent()

            launch {
                delay(300)
                val pid = Shell.cmd("cat \"$pidFile\" 2>/dev/null").exec().out.firstOrNull()?.trim()
                if (!pid.isNullOrEmpty() && runningWidgets.containsKey(appWidgetId)) {
                    runningWidgets[appWidgetId] = pid
                }
            }

            val result = Shell.cmd(cmd).exec()
            val wasStoppedManually = !runningWidgets.containsKey(appWidgetId)
            runningWidgets.remove(appWidgetId)

            if (!wasStoppedManually) {
                val ok = result.code == 0
                ScriptWidgetProvider.updateWidgetUi(
                    applicationContext,
                    appWidgetManager,
                    appWidgetId,
                    isRunning = false,
                    customStatus = if (ok) "Selesai (OK)" else "Exit Code: ${result.code}",
                    statusColor = if (ok) Color.parseColor("#4ADE80") else Color.parseColor("#F87171")
                )
            }
            checkAndStopSelf()
        }

        return START_NOT_STICKY
    }

    private fun checkAndStopSelf() {
        if (runningWidgets.isEmpty()) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }
}