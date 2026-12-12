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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
        val scriptTitle = intent.getStringExtra(EXTRA_SCRIPT_TITLE) ?: "Interactive Terminal"
        val scriptPath = intent.getStringExtra(EXTRA_SCRIPT_PATH) ?: "/data/adb/sapu_jagat/sapu.sh"
        val autoRun = intent.getBooleanExtra(EXTRA_AUTO_RUN, true)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF090D12)
                ) {
                    InteractiveConsoleScreen(
                        initialTitle = scriptTitle,
                        scriptPath = scriptPath,
                        autoRun = autoRun,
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
    autoRun: Boolean,
    onClose: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    var isEditorMode by remember { mutableStateOf(false) }
    var scriptContent by remember { mutableStateOf("") }
    var terminalText by remember { mutableStateOf("") }
    var stdinInput by remember { mutableStateOf("") }
    var isRunning by remember { mutableStateOf(false) }

    var activeProcess by remember { mutableStateOf<Process?>(null) }
    var processWriter by remember { mutableStateOf<BufferedWriter?>(null) }

    fun stripAnsi(raw: String): String {
        return raw.replace(Regex("\u001B\\[[;\\d]*[ -/]*[@-~]"), "")
    }

    fun appendTerminal(chunk: String) {
        terminalText += stripAnsi(chunk)
        if (terminalText.length > 35000) {
            terminalText = terminalText.takeLast(28000)
        }
    }

    fun stopProcess() {
        try {
            processWriter?.close()
        } catch (_: Exception) {}
        try {
            activeProcess?.destroyForcibly()
        } catch (_: Exception) {}
        activeProcess = null
        processWriter = null
        isRunning = false
        appendTerminal("\n[!] Proses dihentikan oleh pengguna.\n")
    }

    fun sendInputToStdin(text: String, appendNewline: Boolean = true) {
        val writer = processWriter
        if (writer == null || !isRunning) {
            appendTerminal("\n$ $text\n[INFO] Tidak ada proses aktif. Jalankan skrip atau ketik di editor.\n")
            return
        }
        scope.launch(Dispatchers.IO) {
            try {
                if (appendNewline) {
                    appendTerminal("$text\n")
                    writer.write(text)
                    writer.newLine()
                } else {
                    writer.write(text)
                }
                writer.flush()
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    appendTerminal("\n[ERR] Gagal mengirim input: ${e.message}\n")
                }
            }
        }
    }

    fun runInteractiveScript() {
        if (isRunning) stopProcess()
        isEditorMode = false
        terminalText = "kimtool@root:~$ su -mm -c sh $scriptPath\n----------------------------------------\n"
        isRunning = true

        scope.launch(Dispatchers.IO) {
            try {
                BuiltinScriptsRepository.syncToWorkDir()
                val pb = ProcessBuilder("su", "-mm", "-c", "sh \"$scriptPath\"")
                pb.redirectErrorStream(true)
                val proc = pb.start()
                val writer = BufferedWriter(OutputStreamWriter(proc.outputStream, Charsets.UTF_8))

                withContext(Dispatchers.Main) {
                    activeProcess = proc
                    processWriter = writer
                }

                val reader = InputStreamReader(proc.inputStream, Charsets.UTF_8)
                val buffer = CharArray(256)
                while (true) {
                    val readCount = reader.read(buffer)
                    if (readCount == -1) break
                    val chunk = String(buffer, 0, readCount)
                    withContext(Dispatchers.Main) {
                        appendTerminal(chunk)
                    }
                }

                val exitCode = proc.waitFor()
                withContext(Dispatchers.Main) {
                    appendTerminal("\n----------------------------------------\n[SELESAI] Exit Code: $exitCode\n")
                    isRunning = false
                    activeProcess = null
                    processWriter = null
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    appendTerminal("\n[ERROR] ${e.message}\n")
                    isRunning = false
                    activeProcess = null
                    processWriter = null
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
                if (autoRun) {
                    runInteractiveScript()
                } else {
                    terminalText = "Siap menjalankan: $scriptPath\nKlik tombol Run atau Edit Script di atas.\n"
                }
            }
        }
    }

    LaunchedEffect(terminalText) {
        scrollState.scrollTo(scrollState.maxValue)
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                activeProcess?.destroyForcibly()
            } catch (_: Exception) {}
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF090D12))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            color = Color(0xFF131922),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, Color(0xFF263241))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = initialTitle,
                        color = Color(0xFF00E676),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1
                    )
                    Text(
                        text = scriptPath,
                        color = Color(0xFF8B949E),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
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
                            } else {
                                isEditorMode = false
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (isEditorMode) Color(0xFF1F6FEB) else Color(0xFF21262D)
                        )
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.White)
                        Spacer(Modifier.width(4.dp))
                        Text(if (isEditorMode) "Console" else "Edit", fontSize = 11.sp, color = Color.White)
                    }

                    if (isRunning) {
                        Button(
                            onClick = { stopProcess() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDA3633))
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Stop", fontSize = 11.sp)
                        }
                    } else {
                        Button(
                            onClick = { runInteractiveScript() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Run", fontSize = 11.sp)
                        }
                    }

                    IconButton(
                        onClick = {
                            stopProcess()
                            onClose()
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup", tint = Color(0xFF8B949E))
                    }
                }
            }
        }

        if (isEditorMode) {
            Text(
                text = "Edit isi skrip (misal ubah variabel PKG=\"...\" atau parameter) lalu tekan Simpan & Jalankan:",
                color = Color(0xFF58A6FF),
                fontSize = 11.sp
            )

            OutlinedTextField(
                value = scriptContent,
                onValueChange = { scriptContent = it },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                textStyle = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = Color(0xFFE6EDF3),
                    lineHeight = 17.sp
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color(0xFF0D1117),
                    unfocusedContainerColor = Color(0xFF0D1117),
                    focusedBorderColor = Color(0xFF00E676),
                    unfocusedBorderColor = Color(0xFF30363D)
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            BuiltinScriptsRepository.writeRootFile(scriptPath, scriptContent)
                            withContext(Dispatchers.Main) {
                                appendTerminal("\n[OK] Perubahan skrip disimpan ke $scriptPath\n")
                                isEditorMode = false
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Simpan Saja")
                }

                Button(
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            BuiltinScriptsRepository.writeRootFile(scriptPath, scriptContent)
                            withContext(Dispatchers.Main) {
                                runInteractiveScript()
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Simpan & Jalankan")
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFF05080B), RoundedCornerShape(10.dp))
                    .border(1.dp, Color(0xFF21262D), RoundedCornerShape(10.dp))
                    .padding(10.dp)
                    .verticalScroll(scrollState)
            ) {
                Text(
                    text = terminalText,
                    color = Color(0xFF00E676),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("1", "2", "3", "4", "y", "n", "ENTER").forEach { key ->
                    OutlinedButton(
                        onClick = {
                            if (key == "ENTER") sendInputToStdin("", true)
                            else sendInputToStdin(key, true)
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp),
                        border = BorderStroke(1.dp, Color(0xFF30363D))
                    ) {
                        Text(key, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = Color(0xFFE6EDF3))
                    }
                }
                OutlinedButton(
                    onClick = { stopProcess() },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.height(30.dp),
                    border = BorderStroke(1.dp, Color(0xFFDA3633))
                ) {
                    Text("Ctrl+C", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = Color(0xFFFF7B72))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = stdinInput,
                    onValueChange = { stdinInput = it },
                    placeholder = {
                        Text(
                            "Ketik input interaktif (misal nomor profil / jawaban)...",
                            fontSize = 11.sp,
                            color = Color(0xFF6E7681)
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    textStyle = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        color = Color.White
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            val toSend = stdinInput
                            stdinInput = ""
                            sendInputToStdin(toSend, true)
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF0D1117),
                        unfocusedContainerColor = Color(0xFF0D1117),
                        focusedBorderColor = Color(0xFF00E676),
                        unfocusedBorderColor = Color(0xFF30363D)
                    )
                )

                Button(
                    onClick = {
                        val toSend = stdinInput
                        stdinInput = ""
                        sendInputToStdin(toSend, true)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E676))
                ) {
                    Icon(Icons.Default.Send, contentDescription = "Kirim", tint = Color.Black, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}