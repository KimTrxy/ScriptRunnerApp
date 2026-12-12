package com.example.scriptrunner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.Locale

class ConsoleTerminalActivity : ComponentActivity() {
    companion object {
        const val EXTRA_SCRIPT_TITLE = "extra_script_title"
        const val EXTRA_SCRIPT_PATH = "extra_script_path"
        const val EXTRA_SCRIPT_ARGS = "extra_script_args"
        const val EXTRA_AUTO_RUN = "extra_auto_run"
        const val EXTRA_FREE_SHELL = "extra_free_shell"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val title = intent.getStringExtra(EXTRA_SCRIPT_TITLE) ?: "KimTool Terminal"
        val path = intent.getStringExtra(EXTRA_SCRIPT_PATH) ?: "/data/adb/sapu_jagat/sapu.sh"
        val args = intent.getStringExtra(EXTRA_SCRIPT_ARGS) ?: ""
        val autoRun = intent.getBooleanExtra(EXTRA_AUTO_RUN, true)
        val freeShell = intent.getBooleanExtra(EXTRA_FREE_SHELL, false)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF06090E)) {
                    InteractiveConsoleScreen(
                        initialTitle = title,
                        scriptPath = path,
                        scriptArgs = args,
                        autoRun = autoRun,
                        freeShell = freeShell,
                        onClose = { finish() }
                    )
                }
            }
        }
    }
}

@Composable
fun InteractiveConsoleScreen(
    initialTitle: String,
    scriptPath: String,
    scriptArgs: String = "",
    autoRun: Boolean,
    freeShell: Boolean = false,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    var isEditorMode by remember { mutableStateOf(false) }
    var scriptContent by remember { mutableStateOf("") }
    var terminalText by remember { mutableStateOf("") }
    var stdinInput by remember { mutableStateOf("") }
    var isRunning by remember { mutableStateOf(false) }
    var exitCodeState by remember { mutableStateOf<Int?>(null) }
    var elapsedTenths by remember { mutableIntStateOf(0) }
    var activeProcess by remember { mutableStateOf<Process?>(null) }
    var processWriter by remember { mutableStateOf<BufferedWriter?>(null) }

    fun stripAnsi(raw: String): String = raw.replace(Regex("\u001B\\[[;\\d]*[ -/]*[@-~]"), "")

    fun appendTerminal(chunk: String) {
        terminalText += stripAnsi(chunk)
        if (terminalText.length > 35000) terminalText = terminalText.takeLast(28000)
    }

    fun stopProcess() {
        try { processWriter?.close() } catch (_: Exception) {}
        try { activeProcess?.destroyForcibly() } catch (_: Exception) {}
        activeProcess = null
        processWriter = null
        isRunning = false
    }

    fun sendInputToStdin(text: String, appendNewline: Boolean = true) {
        val writer = processWriter ?: return
        if (!isRunning) return
        scope.launch(Dispatchers.IO) {
            try {
                if (appendNewline) {
                    withContext(Dispatchers.Main) { appendTerminal("$text\n") }
                    writer.write(text)
                    writer.newLine()
                } else {
                    writer.write(text)
                }
                writer.flush()
            } catch (_: Exception) {}
        }
    }

    fun startInteractiveSession(runFreeShell: Boolean = freeShell) {
        if (isRunning) stopProcess()
        isEditorMode = false
        exitCodeState = null
        elapsedTenths = 0
        val cmdLine = if (runFreeShell) {
            "su -mm (Interactive Root Shell)"
        } else {
            val fileShort = scriptPath.substringAfterLast('/')
            if (scriptArgs.isNotBlank()) "sh $fileShort $scriptArgs" else "sh $fileShort"
        }
        terminalText = "kimtool@root:/data/adb/sapu_jagat# $cmdLine\n"
        isRunning = true

        scope.launch(Dispatchers.IO) {
            try {
                BuiltinScriptsRepository.syncToWorkDir()
                val launchCmd = if (runFreeShell) {
                    "cd /data/adb/sapu_jagat && if command -v nsenter >/dev/null 2>&1; then exec nsenter -t 1 -m -- /system/bin/sh; else exec /system/bin/sh; fi"
                } else {
                    val argPart = if (scriptArgs.isNotBlank()) " $scriptArgs" else ""
                    "if command -v nsenter >/dev/null 2>&1; then exec nsenter -t 1 -m -- /system/bin/sh \"$scriptPath\"$argPart; else exec /system/bin/sh \"$scriptPath\"$argPart; fi"
                }
                val pb = ProcessBuilder("su", "-c", launchCmd)
                pb.redirectErrorStream(true)
                val proc = pb.start()
                val writer = BufferedWriter(OutputStreamWriter(proc.outputStream, Charsets.UTF_8))
                withContext(Dispatchers.Main) {
                    activeProcess = proc
                    processWriter = writer
                    if (runFreeShell) {
                        appendTerminal("KimTool Interactive Root Terminal v2.7.0\nGlobal Mount Namespace (PID 1) aktif.\n")
                    }
                }
                val reader = InputStreamReader(proc.inputStream, Charsets.UTF_8)
                val buf = CharArray(256)
                while (true) {
                    val n = reader.read(buf)
                    if (n == -1) break
                    val chunk = String(buf, 0, n)
                    withContext(Dispatchers.Main) { appendTerminal(chunk) }
                }
                val code = proc.waitFor()
                VaultWidgetProvider.triggerAsyncRefresh(context)
                withContext(Dispatchers.Main) {
                    exitCodeState = code
                    appendTerminal("\n[Proses selesai (Exit $code) - tekan Enter untuk keluar]\n")
                    isRunning = false
                    activeProcess = null
                    processWriter = null
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    appendTerminal("\n[ERROR] ${e.message}\n")
                    isRunning = false
                }
            }
        }
    }

    LaunchedEffect(isRunning) {
        while (isRunning) {
            delay(100)
            elapsedTenths += 1
        }
    }

    LaunchedEffect(scriptPath, freeShell) {
        withContext(Dispatchers.IO) {
            BuiltinScriptsRepository.syncToWorkDir()
            val loaded = BuiltinScriptsRepository.readRootFile(scriptPath)
            withContext(Dispatchers.Main) {
                scriptContent = loaded
                if (freeShell) startInteractiveSession(true)
                else if (autoRun) startInteractiveSession(false)
            }
        }
    }

    LaunchedEffect(terminalText) {
        scrollState.scrollTo(scrollState.maxValue)
    }

    DisposableEffect(Unit) {
        onDispose { try { activeProcess?.destroyForcibly() } catch (_: Exception) {} }
    }

    // Chip pilihan cepat kontekstual sesuai skrip yang sedang aktif
    val quickChips: List<Pair<String, String>> = remember(scriptPath, freeShell, terminalText) {
        when {
            scriptPath.endsWith("spoofer_menu.sh") -> {
                if (terminalText.contains("Pilih mode eksekusi")) {
                    listOf(
                        "⚡ [1] Live (Tanpa Reboot)" to "1",
                        "↻ [2] Full + Reboot" to "2",
                        "↩ [0] Ganti Pilihan HP" to "0"
                    )
                } else {
                    listOf(
                        "🎲 [0] Acak" to "0",
                        "[1] S24 Ultra" to "1",
                        "[7] Xiaomi 14 Pro" to "7",
                        "[13] POCO F5" to "13",
                        "[20] Vivo V27" to "20",
                        "[32] Pixel 8 Pro" to "32"
                    )
                }
            }
            scriptPath.endsWith("cleaner_menu.sh") -> listOf(
                "🔥 [1] Full Clean" to "1",
                "[2] WebView/Core" to "2",
                "[3] App Target" to "3",
                "[4] GAID/SSAID" to "4",
                "⚡ 2,4,8 (Combo)" to "2,4,8",
                "[9] Repair+Reboot" to "9"
            )
            scriptPath.endsWith("backup.sh") -> listOf(
                "✓ [1] Default Otomatis" to "1",
                "✏️ [2] Nama Sendiri" to "2",
                "[0] Batal" to "0"
            )
            freeShell -> listOf(
                "sh spoofer_menu.sh" to "sh spoofer_menu.sh",
                "sh cleaner_menu.sh" to "sh cleaner_menu.sh",
                "sh backup.sh" to "sh backup.sh",
                "sh list_backup.sh" to "sh list_backup.sh"
            )
            else -> listOf(
                "1" to "1",
                "2" to "2",
                "0" to "0",
                "ENTER" to ""
            )
        }
    }

    fun handleSubmitInput() {
        val current = stdinInput
        stdinInput = ""
        if (!isRunning && current.isBlank()) {
            onClose()
            return
        }
        sendInputToStdin(current, true)
    }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF06090E))) {
        // Header Cyber-Dark
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0C121B))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    Box(Modifier.size(8.dp).background(Color(0xFFF43F5E), CircleShape))
                    Box(Modifier.size(8.dp).background(Color(0xFFFBBF24), CircleShape))
                    Box(Modifier.size(8.dp).background(Color(0xFF00E676), CircleShape))
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = "root@kimtool:~/sapu_jagat",
                        color = Color(0xFF00E676),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = if (isRunning) Color(0xFF38BDF8).copy(alpha = 0.16f) else Color(0xFF10B981).copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, if (isRunning) Color(0xFF38BDF8).copy(alpha = 0.4f) else Color(0xFF10B981).copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = if (isRunning) "● AKTIF" else "● EXIT ${exitCodeState ?: 0}",
                            color = if (isRunning) Color(0xFF7DD3FC) else Color(0xFF6EE7B7),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }

                    if (!freeShell) {
                        Surface(
                            color = Color(0xFF1E293B),
                            shape = RoundedCornerShape(7.dp),
                            modifier = Modifier.clickable {
                                if (!isEditorMode) {
                                    scope.launch(Dispatchers.IO) {
                                        val latest = BuiltinScriptsRepository.readRootFile(scriptPath)
                                        withContext(Dispatchers.Main) {
                                            if (latest.isNotBlank()) scriptContent = latest
                                            isEditorMode = true
                                        }
                                    }
                                } else isEditorMode = false
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit",
                                tint = Color(0xFF94A3B8),
                                modifier = Modifier.padding(5.dp).size(14.dp)
                            )
                        }
                    }

                    Surface(
                        color = Color(0xFF1E293B),
                        shape = RoundedCornerShape(7.dp),
                        modifier = Modifier.clickable { stopProcess(); onClose() }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup",
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.padding(5.dp).size(14.dp)
                        )
                    }
                }
            }

            // Sub-bar Command & Timer
            Surface(
                color = Color(0xFF070B10),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, Color(0xFF1E293B)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (freeShell) "su -mm (Root Shell)" else initialTitle,
                        color = Color(0xFF38BDF8),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "NS:PID1 • ${String.format(Locale.US, "%.1fs", elapsedTenths / 10.0)}",
                        color = Color(0xFF34D399),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                }
            }
        }

        if (isEditorMode) {
            OutlinedTextField(
                value = scriptContent,
                onValueChange = { scriptContent = it },
                modifier = Modifier.weight(1f).fillMaxWidth().padding(10.dp),
                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = Color(0xFFE6EDF3))
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                OutlinedButton(
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            BuiltinScriptsRepository.writeRootFile(scriptPath, scriptContent)
                            withContext(Dispatchers.Main) { isEditorMode = false }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Simpan")
                }
                Button(
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            BuiltinScriptsRepository.writeRootFile(scriptPath, scriptContent)
                            withContext(Dispatchers.Main) { startInteractiveSession(false) }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Simpan & Run", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        } else {
            // Area Output Terminal
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .verticalScroll(scrollState)
            ) {
                Text(
                    text = terminalText,
                    color = Color(0xFFE2E8F0),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.5.sp,
                    lineHeight = 17.sp
                )
            }

            // Bar Tap Cepat Pilihan Nomor
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF090E16))
                    .border(BorderStroke(1.dp, Color(0xFF1E293B)))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Tap Cepat:", color = Color(0xFF94A3B8), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                quickChips.forEach { (label, sendVal) ->
                    Surface(
                        color = Color(0xFF151F2E),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, Color(0xFF334155)),
                        modifier = Modifier.clickable {
                            if (isRunning) sendInputToStdin(sendVal, true)
                            else {
                                stdinInput = sendVal
                                handleSubmitInput()
                            }
                        }
                    ) {
                        Text(
                            text = label,
                            color = Color(0xFF6EE7B7),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Baris Input Interaktif
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0A0F16))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(">", color = Color(0xFF00E676), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                OutlinedTextField(
                    value = stdinInput,
                    onValueChange = { stdinInput = it },
                    placeholder = {
                        Text(
                            text = if (isRunning) "Ketik nomor / nama lalu Enter..." else "Tekan Enter untuk keluar...",
                            fontSize = 11.sp,
                            color = Color(0xFF64748B)
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = Color.White),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { handleSubmitInput() })
                )
                Button(
                    onClick = { handleSubmitInput() },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981).copy(alpha = 0.25f))
                ) {
                    Text("Kirim", color = Color(0xFF6EE7B7), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }

            // Bottom Cyber Keybar (2 Baris)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0B1018))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val row1 = listOf("Esc", "All", "PgUp", "Home", "▲", "End", "Clr")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row1.forEach { key ->
                        Surface(
                            color = Color(0xFF141C27),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color(0xFF1E293B)),
                            modifier = Modifier.weight(1f).height(30.dp).clickable {
                                when (key) {
                                    "Esc" -> { stopProcess(); onClose() }
                                    "All" -> sendInputToStdin("all", true)
                                    "PgUp" -> scope.launch { scrollState.scrollTo((scrollState.value - 350).coerceAtLeast(0)) }
                                    "Home" -> scope.launch { scrollState.scrollTo(0) }
                                    "▲" -> scope.launch { scrollState.scrollTo((scrollState.value - 120).coerceAtLeast(0)) }
                                    "End" -> scope.launch { scrollState.scrollTo(scrollState.maxValue) }
                                    "Clr" -> terminalText = ""
                                }
                            }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = key,
                                    color = when (key) {
                                        "Clr" -> Color(0xFFF87171)
                                        "▲" -> Color(0xFF38BDF8)
                                        else -> Color(0xFFCBD5E1)
                                    },
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }

                val row2 = listOf("Ctrl+C", "Menu", "PgDn", "0", "▼", "1", "Enter")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row2.forEach { key ->
                        val isEnter = key == "Enter"
                        Surface(
                            color = if (isEnter) Color(0xFF10B981) else Color(0xFF141C27),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (isEnter) Color(0xFF10B981) else Color(0xFF1E293B)),
                            modifier = Modifier.weight(1f).height(30.dp).clickable {
                                when (key) {
                                    "Ctrl+C" -> { stopProcess(); appendTerminal("\n^C [Dihentikan]\n") }
                                    "Menu" -> startInteractiveSession(freeShell)
                                    "PgDn" -> scope.launch { scrollState.scrollTo((scrollState.value + 350).coerceAtMost(scrollState.maxValue)) }
                                    "0" -> sendInputToStdin("0", true)
                                    "▼" -> scope.launch { scrollState.scrollTo((scrollState.value + 120).coerceAtMost(scrollState.maxValue)) }
                                    "1" -> sendInputToStdin("1", true)
                                    "Enter" -> handleSubmitInput()
                                }
                            }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = key,
                                    color = when (key) {
                                        "Enter" -> Color(0xFF05080B)
                                        "Ctrl+C" -> Color(0xFFFBBF24)
                                        "Menu" -> Color(0xFF7DD3FC)
                                        "0" -> Color(0xFFC084FC)
                                        "▼" -> Color(0xFF38BDF8)
                                        "1" -> Color(0xFF6EE7B7)
                                        else -> Color(0xFFCBD5E1)
                                    },
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = if (isEnter) FontWeight.ExtraBold else FontWeight.Normal,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}