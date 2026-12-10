package com.example.scriptrunner

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.topjohnwu.superuser.CallbackList
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    init {
        Shell.enableVerboseLogging = false
        Shell.setDefaultBuilder(
            Shell.Builder.create()
                .setFlags(Shell.FLAG_REDIRECT_STDERR)
                .setTimeout(15)
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ScriptRunnerScreen()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScriptRunnerScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(ScriptWidgetProvider.PREFS_NAME, Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    val logScrollState = rememberScrollState()

    var folderPath by remember { mutableStateOf(prefs.getString("folder_path", "/sdcard/scripts") ?: "/sdcard/scripts") }
    var scriptFiles by remember { mutableStateOf<List<String>>(emptyList()) }
    var activeScript by remember { mutableStateOf<String?>(null) }
    var activePid by remember { mutableStateOf<String?>(null) }
    var isRootAvailable by remember { mutableStateOf(false) }
    var logs by remember { mutableStateOf("Menunggu perintah...\n") }

    fun scanScripts() {
        prefs.edit().putString("folder_path", folderPath).apply()
        scope.launch(Dispatchers.IO) {
            val result = Shell.cmd("ls -1 \"$folderPath\"/*.sh 2>/dev/null").exec()
            val files = result.out.mapNotNull { it.substringAfterLast('/').takeIf { n -> n.isNotBlank() } }
            withContext(Dispatchers.Main) {
                scriptFiles = files
                logs += "[INFO] Ditemukan ${files.size} skrip di $folderPath\n"
            }
        }
    }

    fun pinAsWidget(fileName: String) {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val provider = ComponentName(context, ScriptWidgetProvider::class.java)
        if (appWidgetManager.isRequestPinAppWidgetSupported) {
            prefs.edit()
                .putString("pending_pin_name", fileName)
                .putString("pending_pin_path", "$folderPath/$fileName")
                .apply()
            appWidgetManager.requestPinAppWidget(provider, null, null)
        } else {
            Toast.makeText(context, "Launcher tidak mendukung pin otomatis. Tambahkan lewat menu Widget layar utama.", Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val root = Shell.getShell().isRoot
            withContext(Dispatchers.Main) {
                isRootAvailable = root
                logs += if (root) "[OK] Sesi Root aktif.\n" else "[WARN] Akses Root tidak tersedia.\n"
                if (root) scanScripts()
            }
        }
    }

    fun startScript(fileName: String) {
        if (activeScript != null) return
        val fullPath = "$folderPath/$fileName"
        val pidFile = "/data/local/tmp/runner_active.pid"
        activeScript = fileName
        logs += "\nâ–¶ [MULAI] $fileName\n"

        val liveCallback = object : CallbackList<String>() {
            override fun onAddElement(line: String?) {
                line?.let { scope.launch(Dispatchers.Main) { logs += "$it\n" } }
            }
        }

        scope.launch(Dispatchers.IO) {
            val cmd = """
                sh "$fullPath" &
                CHILD_PID=$!
                echo ${'$'}CHILD_PID > "$pidFile"
                wait ${'$'}CHILD_PID
                EXIT_CODE=$?
                rm -f "$pidFile"
                exit ${'$'}EXIT_CODE
            """.trimIndent()

            launch {
                kotlinx.coroutines.delay(300)
                val pid = Shell.cmd("cat \"$pidFile\" 2>/dev/null").exec().out.firstOrNull()?.trim()
                if (!pid.isNullOrEmpty()) {
                    withContext(Dispatchers.Main) { activePid = pid }
                }
            }

            val execResult = Shell.cmd(cmd).to(liveCallback).exec()

            withContext(Dispatchers.Main) {
                logs += "â–  [SELESAI] $fileName (Exit Code: ${execResult.code})\n"
                activeScript = null
                activePid = null
            }
        }
    }

    fun stopActiveScript() {
        val pid = activePid
        val name = activeScript ?: return
        scope.launch(Dispatchers.IO) {
            if (!pid.isNullOrEmpty()) {
                Shell.cmd("pkill -9 -P $pid 2>/dev/null; kill -9 $pid 2>/dev/null; rm -f /data/local/tmp/runner_active.pid").exec()
            } else {
                Shell.cmd("pkill -9 -f \"$folderPath/$name\" 2>/dev/null").exec()
            }
            withContext(Dispatchers.Main) {
                logs += "âœ– [DIHENTIKAN PAKSA] $name\n"
                activeScript = null
                activePid = null
            }
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Shell Script Runner", fontWeight = FontWeight.Bold) }) }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = folderPath,
                    onValueChange = { folderPath = it },
                    label = { Text("Folder Skrip (.sh)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = { scanScripts() }, enabled = isRootAvailable && activeScript == null) {
                    Text("Scan")
                }
            }

            if (activeScript != null) {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1E3A5F)), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sedang Berjalan:", fontSize = 12.sp, color = Color.LightGray)
                            Text(activeScript ?: "", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                        Button(
                            onClick = { stopActiveScript() },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("Berhenti")
                        }
                    }
                }
            }

            Text("Daftar Skrip:", fontWeight = FontWeight.SemiBold)
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (scriptFiles.isEmpty()) {
                    item {
                        Text("Tidak ada file .sh ditemukan. Pastikan path benar lalu tekan Scan.", fontSize = 13.sp, color = Color.Gray)
                    }
                } else {
                    items(scriptFiles) { file ->
                        val isThisRunning = activeScript == file
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = file, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f), maxLines = 1)
                                OutlinedButton(
                                    onClick = { pinAsWidget(file) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text("Widget", fontSize = 12.sp)
                                }
                                if (isThisRunning) {
                                    Button(
                                        onClick = { stopActiveScript() },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                    ) {
                                        Text("Stop", fontSize = 12.sp)
                                    }
                                } else {
                                    Button(
                                        onClick = { startScript(file) },
                                        enabled = isRootAvailable && activeScript == null,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                    ) {
                                        Text("Mulai", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Log Output:", fontWeight = FontWeight.SemiBold)
                TextButton(onClick = { logs = "" }) { Text("Clear") }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF121212), RoundedCornerShape(8.dp))
                    .padding(12.dp)
                    .verticalScroll(logScrollState)
            ) {
                Text(
                    text = logs,
                    color = Color(0xFF00E676),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
        }
    }
}