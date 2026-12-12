package com.example.scriptrunner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Send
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter

class ConsoleTerminalActivity : ComponentActivity() {
    companion object {
        const val EXTRA_SCRIPT_TITLE = "extra_script_title"
        const val EXTRA_SCRIPT_PATH = "extra_script_path"
        const val EXTRA_AUTO_RUN = "extra_auto_run"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val title = intent.getStringExtra(EXTRA_SCRIPT_TITLE) ?: "Full Terminal"
        val path = intent.getStringExtra(EXTRA_SCRIPT_PATH) ?: "/data/adb/sapu_jagat/sapu.sh"
        val autoRun = intent.getBooleanExtra(EXTRA_AUTO_RUN, true)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF090D12)) {
                    InteractiveConsoleScreen(initialTitle = title, scriptPath = path, autoRun = autoRun, onClose = { finish() })
                }
            }
        }
    }
}

@Composable
fun InteractiveConsoleScreen(
    initialTitle: String,
    scriptPath: String,
    autoRun: Boolean,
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
    var activeProcess by remember { mutableStateOf<Process?>(null) }
    var processWriter by remember { mutableStateOf<BufferedWriter?>(null) }

    fun stripAnsi(raw: String): String = raw.replace(Regex("\u001B\\[[;\\d]*[ -/]*[@-~]"), "")

    fun appendTerminal(chunk: String) {
        terminalText += stripAnsi(chunk)
        if (terminalText.length > 30000) terminalText = terminalText.takeLast(24000)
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
                } else writer.write(text)
                writer.flush()
            } catch (_: Exception) {}
        }
    }

    fun runInteractiveScript() {
        if (isRunning) stopProcess()
        isEditorMode = false
        terminalText = "kimtool@root:~$ sh $scriptPath\n----------------------------------------\n"
        isRunning = true

        scope.launch(Dispatchers.IO) {
            try {
                BuiltinScriptsRepository.syncToWorkDir()
                val launchCmd = "if command -v nsenter >/dev/null 2>&1; then exec nsenter -t 1 -m -- /system/bin/sh \"$scriptPath\"; else exec /system/bin/sh \"$scriptPath\"; fi"
                val pb = ProcessBuilder("su", "-c", launchCmd)
                pb.redirectErrorStream(true)
                val proc = pb.start()
                val writer = BufferedWriter(OutputStreamWriter(proc.outputStream, Charsets.UTF_8))
                withContext(Dispatchers.Main) {
                    activeProcess = proc
                    processWriter = writer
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
                    appendTerminal("\n----------------------------------------\n[SELESAI] Exit: $code\n")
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

    LaunchedEffect(scriptPath) {
        withContext(Dispatchers.IO) {
            BuiltinScriptsRepository.syncToWorkDir()
            val loaded = BuiltinScriptsRepository.readRootFile(scriptPath)
            withContext(Dispatchers.Main) {
                scriptContent = loaded
                if (autoRun) runInteractiveScript()
            }
        }
    }

    LaunchedEffect(terminalText) {
        scrollState.scrollTo(scrollState.maxValue)
    }

    DisposableEffect(Unit) {
        onDispose { try { activeProcess?.destroyForcibly() } catch (_: Exception) {} }
    }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF090D12)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(color = Color(0xFF131922), shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, Color(0xFF263241))) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(initialTitle, color = Color(0xFF00E676), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
                    Text(scriptPath, color = Color(0xFF8B949E), fontFamily = FontFamily.Monospace, fontSize = 10.sp, maxLines = 1)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilledTonalButton(
                        onClick = {
                            if (!isEditorMode) {
                                scope.launch(Dispatchers.IO) {
                                    val latest = BuiltinScriptsRepository.readRootFile(scriptPath)
                                    withContext(Dispatchers.Main) {
                                        if (latest.isNotBlank()) scriptContent = latest
                                        isEditorMode = true
                                    }
                                }
                            } else isEditorMode = false
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isEditorMode) "Shell" else "Edit", fontSize = 11.sp)
                    }
                    if (isRunning) {
                        Button(onClick = { stopProcess() }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDA3633))) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Stop", fontSize = 11.sp)
                        }
                    } else {
                        Button(onClick = { runInteractiveScript() }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Run", fontSize = 11.sp)
                        }
                    }
                    IconButton(onClick = { stopProcess(); onClose() }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup", tint = Color(0xFF8B949E))
                    }
                }
            }
        }

        if (isEditorMode) {
            OutlinedTextField(
                value = scriptContent,
                onValueChange = { scriptContent = it },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = Color(0xFFE6EDF3))
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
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
                            withContext(Dispatchers.Main) { runInteractiveScript() }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Simpan & Run")
                }
            }
        } else {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().background(Color(0xFF05080B), RoundedCornerShape(10.dp)).border(1.dp, Color(0xFF21262D), RoundedCornerShape(10.dp)).padding(10.dp).verticalScroll(scrollState)
            ) {
                Text(terminalText, color = Color(0xFF00E676), fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 16.sp)
            }

            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("1", "2", "3", "4", "y", "n", "ENTER").forEach { key ->
                    OutlinedButton(
                        onClick = { sendInputToStdin(if (key == "ENTER") "" else key, true) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text(key, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = stdinInput,
                    onValueChange = { stdinInput = it },
                    placeholder = { Text("Ketik input interaktif...", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = Color.White),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        val v = stdinInput
                        stdinInput = ""
                        sendInputToStdin(v, true)
                    })
                )
                Button(
                    onClick = {
                        val v = stdinInput
                        stdinInput = ""
                        sendInputToStdin(v, true)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E676))
                ) {
                    Icon(Icons.Default.Send, contentDescription = "Kirim", tint = Color.Black, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}