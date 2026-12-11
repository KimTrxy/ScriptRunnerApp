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
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import com.topjohnwu.superuser.CallbackList
import com.topjohnwu.superuser.Shell
import java.io.File
import java.util.ArrayDeque
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

object ConsoleOutputBus {
    private val lines = ArrayDeque<String>(400).apply {
        add("Siap. Ketuk 'Daftar Skrip' atau jalankan dari Widget Home Screen.")
    }

    @Volatile var version: Int = 1
    @Volatile var activeScriptName: String? = null
    @Volatile var activeScriptPath: String? = null
    @Volatile var activePid: String? = null
    @Volatile var activeWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    @Volatile var openConsoleSignal: Int = 0

    fun appendLine(rawLine: String) {
        // Bersihkan kode ANSI warna terminal agar terbaca rapi di Console UI
        val clean = rawLine.replace(Regex("\u001B\\[[;\\d]*[ -/]*[@-~]"), "")
        synchronized(lines) {
            if (lines.size >= 380) lines.removeFirst()
            lines.addLast(clean)
        }
        version++
    }

    fun clear() {
        synchronized(lines) {
            lines.clear()
        }
        version++
    }

    fun snapshot(): String {
        synchronized(lines) {
            return if (lines.isEmpty()) "" else lines.joinToString("\n") + "\n"
        }
    }

    fun requestOpenConsole() {
        openConsoleSignal++
    }
}

class ScriptWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_RUN_WIDGET_SCRIPT = "com.example.scriptrunner.ACTION_RUN_WIDGET_SCRIPT"
        const val ACTION_STOP_WIDGET_SCRIPT = "com.example.scriptrunner.ACTION_STOP_WIDGET_SCRIPT"
        const val EXTRA_SCRIPT_PATH = "extra_script_path"
        const val EXTRA_SCRIPT_NAME = "extra_script_name"
        const val EXTRA_WIDGET_ID = "extra_widget_id"
        const val EXTRA_OPEN_CONSOLE = "extra_open_console"
        const val PREFS_NAME = "script_widget_prefs"

        fun updateWidgetView(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            var scriptPath = prefs.getString("path_$appWidgetId", null)
            var scriptName = prefs.getString("name_$appWidgetId", null)

            if (scriptPath == null) {
                val pendingPath = prefs.getString("pending_path", null)
                val pendingName = prefs.getString("pending_name", null)
                if (pendingPath != null && pendingName != null) {
                    scriptPath = pendingPath
                    scriptName = pendingName
                    prefs.edit()
                        .putString("path_$appWidgetId", scriptPath)
                        .putString("name_$appWidgetId", scriptName)
                        .remove("pending_path")
                        .remove("pending_name")
                        .apply()
                }
            }

            val isRunning = prefs.getBoolean("running_$appWidgetId", false)
            val views = RemoteViews(context.packageName, R.layout.widget_script_item)
            val label = scriptName
                ?.substringBefore(" (")
                ?.removeSuffix(".sh")
                ?: "KimTool"

            if (isRunning) {
                views.setTextViewText(R.id.widget_script_name, "Stop: $label")
                views.setInt(R.id.widget_icon_frame, "setBackgroundResource", R.drawable.widget_bg_running)
                views.setViewVisibility(R.id.widget_stop_overlay, View.VISIBLE)
            } else {
                views.setTextViewText(R.id.widget_script_name, label)
                views.setInt(R.id.widget_icon_frame, "setBackgroundResource", R.drawable.widget_bg_idle)
                views.setViewVisibility(R.id.widget_stop_overlay, View.GONE)
            }

            if (scriptPath != null) {
                val action = if (isRunning) ACTION_STOP_WIDGET_SCRIPT else ACTION_RUN_WIDGET_SCRIPT
                val intent = Intent(context, ScriptWidgetProvider::class.java).apply {
                    this.action = action
                    putExtra(EXTRA_SCRIPT_PATH, scriptPath)
                    putExtra(EXTRA_SCRIPT_NAME, scriptName ?: "script.sh")
                    putExtra(EXTRA_WIDGET_ID, appWidgetId)
                }
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    appWidgetId,
                    intent,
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
            updateWidgetView(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action == ACTION_RUN_WIDGET_SCRIPT || action == ACTION_STOP_WIDGET_SCRIPT) {
            val scriptPath = intent.getStringExtra(EXTRA_SCRIPT_PATH) ?: return
            val scriptName = intent.getStringExtra(EXTRA_SCRIPT_NAME) ?: "script.sh"
            val widgetId = intent.getIntExtra(EXTRA_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)

            // Saat widget diklik untuk menjalankan skrip, langsung buka tampilan Console Output KimTool
            if (action == ACTION_RUN_WIDGET_SCRIPT) {
                ConsoleOutputBus.requestOpenConsole()
                val uiIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(EXTRA_OPEN_CONSOLE, true)
                    putExtra(EXTRA_SCRIPT_NAME, scriptName)
                }
                try {
                    context.startActivity(uiIntent)
                } catch (_: Exception) {
                }
            }

            val serviceIntent = Intent(context, ScriptWidgetService::class.java).apply {
                this.action = action
                putExtra(EXTRA_SCRIPT_PATH, scriptPath)
                putExtra(EXTRA_SCRIPT_NAME, scriptName)
                putExtra(EXTRA_WIDGET_ID, widgetId)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        for (id in appWidgetIds) {
            editor.remove("path_$id").remove("name_$id").remove("running_$id")
        }
        editor.apply()
    }
}

class ScriptWidgetService : Service() {

    companion object {
        private const val CHANNEL_ID = "kimtool_widget_channel"
        private const val NOTIF_ID = 1042
        private val runningWidgets = ConcurrentHashMap<Int, Boolean>()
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
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun setWidgetRunningState(widgetId: Int, running: Boolean) {
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        if (running) runningWidgets[widgetId] = true else runningWidgets.remove(widgetId)

        getSharedPreferences(ScriptWidgetProvider.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("running_$widgetId", running)
            .apply()

        val mgr = AppWidgetManager.getInstance(applicationContext)
        ScriptWidgetProvider.updateWidgetView(applicationContext, mgr, widgetId)
    }

    private fun stopSelfIfIdle() {
        if (runningWidgets.isEmpty()) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val scriptPath = intent?.getStringExtra(ScriptWidgetProvider.EXTRA_SCRIPT_PATH)
        val scriptName = intent?.getStringExtra(ScriptWidgetProvider.EXTRA_SCRIPT_NAME) ?: "script.sh"
        val widgetId = intent?.getIntExtra(ScriptWidgetProvider.EXTRA_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID

        val notif = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("KimTool Terminal")
            .setContentText("Menjalankan: $scriptName")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(true)
            .build()
        startForeground(NOTIF_ID, notif)

        if (scriptPath.isNullOrBlank()) {
            stopSelfIfIdle()
            return START_NOT_STICKY
        }

        val pidFile = "/data/local/tmp/kimtool_w_${widgetId}.pid"

        if (action == ScriptWidgetProvider.ACTION_STOP_WIDGET_SCRIPT) {
            executor.execute {
                val pid = Shell.cmd("cat \"$pidFile\" 2>/dev/null").exec().out.firstOrNull()?.trim()
                if (!pid.isNullOrEmpty()) {
                    Shell.cmd("pkill -9 -P $pid 2>/dev/null; kill -9 $pid 2>/dev/null; rm -f \"$pidFile\"").exec()
                }
                Shell.cmd("pkill -9 -f \"$scriptPath\" 2>/dev/null; rm -f \"$pidFile\"").exec()

                ConsoleOutputBus.appendLine("✖ [DIHENTIKAN DARI WIDGET] $scriptName")
                if (ConsoleOutputBus.activeWidgetId == widgetId) {
                    ConsoleOutputBus.activeScriptName = null
                    ConsoleOutputBus.activeScriptPath = null
                    ConsoleOutputBus.activePid = null
                    ConsoleOutputBus.activeWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
                }

                mainHandler.post {
                    setWidgetRunningState(widgetId, false)
                    Toast.makeText(applicationContext, "■ Dihentikan: $scriptName", Toast.LENGTH_SHORT).show()
                    stopSelfIfIdle()
                }
            }
            return START_NOT_STICKY
        }

        if (runningWidgets[widgetId] == true) {
            return START_NOT_STICKY
        }

        setWidgetRunningState(widgetId, true)
        ConsoleOutputBus.activeScriptName = scriptName
        ConsoleOutputBus.activeScriptPath = scriptPath
        ConsoleOutputBus.activeWidgetId = widgetId
        ConsoleOutputBus.appendLine("\n▶ [WIDGET MULAI] $scriptName")

        val liveCallback = object : CallbackList<String>() {
            override fun onAddElement(line: String?) {
                line?.let { ConsoleOutputBus.appendLine(it) }
            }
        }

        executor.execute {
            // Pastikan direktori /data/adb/sapu_jagat & sapu.sh tersinkron sebelum eksekusi
            val sapuManaged = File(ScriptRepository.getManagedScriptsDir(applicationContext), "builtin_sapu_jagat.sh")
            if (sapuManaged.exists()) {
                Shell.cmd(
                    "mkdir -p /data/adb/sapu_jagat /data/adb/sapu_jagat/vaults /data/adb/sapu_jagat/backup",
                    "cp \"${sapuManaged.absolutePath}\" /data/adb/sapu_jagat/sapu.sh",
                    "chmod 755 /data/adb/sapu_jagat/sapu.sh"
                ).exec()
            }

            val file = File(scriptPath)
            val exitCode = if (!file.exists()) {
                ConsoleOutputBus.appendLine("[ERROR] File skrip tidak ditemukan: $scriptPath")
                -1
            } else {
                executor.execute {
                    try {
                        Thread.sleep(280)
                        val pid = Shell.cmd("cat \"$pidFile\" 2>/dev/null").exec().out.firstOrNull()?.trim()
                        if (!pid.isNullOrEmpty()) {
                            ConsoleOutputBus.activePid = pid
                        }
                    } catch (_: Exception) {
                    }
                }

                val cmd = """
                    sh "$scriptPath" &
                    CHILD_PID=${'$'}!
                    echo ${'$'}CHILD_PID > "$pidFile"
                    wait ${'$'}CHILD_PID
                    EXIT_CODE=${'$'}?
                    rm -f "$pidFile"
                    exit ${'$'}EXIT_CODE
                """.trimIndent()
                Shell.cmd(cmd).to(liveCallback).exec().code
            }

            ConsoleOutputBus.appendLine("■ [WIDGET SELESAI] $scriptName (Exit Code: $exitCode)")
            if (ConsoleOutputBus.activeWidgetId == widgetId) {
                ConsoleOutputBus.activeScriptName = null
                ConsoleOutputBus.activeScriptPath = null
                ConsoleOutputBus.activePid = null
                ConsoleOutputBus.activeWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
            }

            mainHandler.post {
                setWidgetRunningState(widgetId, false)
                val msg = when (exitCode) {
                    -1 -> "✖ File tidak ditemukan: $scriptName"
                    0 -> "✔ Selesai: $scriptName"
                    137, 143 -> "■ Dihentikan: $scriptName"
                    else -> "■ Selesai ($exitCode): $scriptName"
                }
                Toast.makeText(applicationContext, msg, Toast.LENGTH_SHORT).show()
                stopSelfIfIdle()
            }
        }

        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }
}

object AutoVisitStateHolder {
    @Volatile var isRunning: Boolean = false
    @Volatile var currentUrl: String? = null
    @Volatile var countdownSec: Int = 0
    @Volatile var visitedCount: Int = 0
    @Volatile var syncTick: Int = 0
}

class AutoVisitService : Service() {

    companion object {
        private const val CHANNEL_ID = "kimtool_autovisit_channel"
        private const val NOTIF_ID = 1088
        const val ACTION_START = "com.example.scriptrunner.ACTION_START_AUTOVISIT"
        const val ACTION_STOP = "com.example.scriptrunner.ACTION_STOP_AUTOVISIT"
    }

    private var workerThread: Thread? = null
    @Volatile private var keepRunning = false
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "KimTool Auto Visit",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(text: String) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val notif = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("KimTool • Auto Visit")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setOngoing(true)
            .build()
        nm.notify(NOTIF_ID, notif)
    }

    private fun launchExternalBrowser(url: String): Boolean {
        val hasRoot = try {
            Shell.getShell().isRoot
        } catch (_: Exception) {
            false
        }
        if (hasRoot) {
            val safeUrl = url.replace("\"", "\\\"")
            val res = Shell.cmd("am start -a android.intent.action.VIEW -d \"$safeUrl\" >/dev/null 2>&1").exec()
            if (res.isSuccess) return true
        }
        return try {
            val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            applicationContext.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopWorker()
            stopSelf()
            return START_NOT_STICKY
        }

        val initialNotif = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("KimTool • Auto Visit")
            .setContentText("Memulai kunjungan browser otomatis...")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setOngoing(true)
            .build()
        startForeground(NOTIF_ID, initialNotif)

        if (keepRunning) return START_NOT_STICKY

        keepRunning = true
        AutoVisitStateHolder.isRunning = true
        AutoVisitStateHolder.visitedCount = 0
        AutoVisitStateHolder.syncTick++

        workerThread = Thread {
            try {
                while (keepRunning) {
                    var links = LinkRepository.loadLinks(applicationContext)
                    val loopEnabled = LinkRepository.loadLoop(applicationContext)
                    val autoDelete = LinkRepository.loadAutoDelete(applicationContext)
                    val delaySec = LinkRepository.loadDelay(applicationContext).coerceIn(1, 3600)

                    var targetIdx = links.indexOfFirst { it.status == LinkVisitStatus.PENDING }
                    if (targetIdx == -1) {
                        if (loopEnabled && links.isNotEmpty()) {
                            links = links.map { it.copy(status = LinkVisitStatus.PENDING) }
                            LinkRepository.saveLinks(applicationContext, links)
                            targetIdx = 0
                        } else {
                            mainHandler.post {
                                Toast.makeText(
                                    applicationContext,
                                    "✔ Auto Visit selesai (${AutoVisitStateHolder.visitedCount} link)",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            break
                        }
                    }

                    val target = links[targetIdx]
                    AutoVisitStateHolder.currentUrl = target.url
                    AutoVisitStateHolder.countdownSec = 0
                    links = links.map {
                        if (it.id == target.id) it.copy(status = LinkVisitStatus.VISITING) else it
                    }
                    LinkRepository.saveLinks(applicationContext, links)
                    AutoVisitStateHolder.syncTick++

                    updateNotification("Membuka: ${target.url}")
                    val ok = launchExternalBrowser(target.url)

                    if (!keepRunning) break

                    AutoVisitStateHolder.visitedCount++
                    links = if (autoDelete) {
                        links.filterNot { it.id == target.id }
                    } else {
                        links.map {
                            if (it.id == target.id) {
                                it.copy(status = if (ok) LinkVisitStatus.DONE else LinkVisitStatus.ERROR)
                            } else it
                        }
                    }
                    LinkRepository.saveLinks(applicationContext, links)
                    AutoVisitStateHolder.syncTick++

                    val hasMore = links.any { it.status == LinkVisitStatus.PENDING } || (loopEnabled && links.isNotEmpty())
                    if (!hasMore) {
                        mainHandler.post {
                            Toast.makeText(
                                applicationContext,
                                "✔ Auto Visit selesai (${AutoVisitStateHolder.visitedCount} link)",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        break
                    }

                    for (rem in delaySec downTo 1) {
                        if (!keepRunning) break
                        AutoVisitStateHolder.countdownSec = rem
                        AutoVisitStateHolder.syncTick++
                        updateNotification("Link berikutnya dalam ${rem}d • Selesai: ${AutoVisitStateHolder.visitedCount}")
                        Thread.sleep(1000L)
                    }
                    AutoVisitStateHolder.countdownSec = 0
                }
            } catch (_: InterruptedException) {
            } finally {
                keepRunning = false
                AutoVisitStateHolder.isRunning = false
                AutoVisitStateHolder.currentUrl = null
                AutoVisitStateHolder.countdownSec = 0
                val cleaned = LinkRepository.loadLinks(applicationContext).map {
                    if (it.status == LinkVisitStatus.VISITING) it.copy(status = LinkVisitStatus.PENDING) else it
                }
                LinkRepository.saveLinks(applicationContext, cleaned)
                AutoVisitStateHolder.syncTick++
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }.apply { start() }

        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun stopWorker() {
        keepRunning = false
        workerThread?.interrupt()
        AutoVisitStateHolder.isRunning = false
        AutoVisitStateHolder.currentUrl = null
        AutoVisitStateHolder.countdownSec = 0
        AutoVisitStateHolder.syncTick++
    }

    override fun onDestroy() {
        stopWorker()
        super.onDestroy()
    }
}