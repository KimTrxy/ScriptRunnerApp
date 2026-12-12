package com.example.scriptrunner

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class VisitQuickActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                VisitQuickPopupScreen(onClose = { finish() })
            }
        }
    }
}

@Composable
private fun VisitQuickPopupScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var keyword by remember { mutableStateOf("kuliner jakarta") }
    var onlineTxtFiles by remember { mutableStateOf<List<String>>(emptyList()) }
    var urlsText by remember { mutableStateOf("https://id.wikipedia.org/wiki/Kuliner\nhttps://www.google.com") }
    var isSearching by remember { mutableStateOf(false) }
    var isVisiting by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf("") }

    val txtPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                    val links = Regex("https?://[^\\s\"'<>]+").findAll(raw).map { it.value.trim() }.distinct().toList()
                    val resultText = if (links.isNotEmpty()) links.joinToString("\n") else raw.trim()
                    withContext(Dispatchers.Main) {
                        if (resultText.isNotBlank()) {
                            urlsText = resultText
                            Toast.makeText(context, "Impor TXT (${links.size.coerceAtLeast(1)} link)", Toast.LENGTH_SHORT).show()
                        }
                    }
                } catch (_: Exception) {}
            }
        }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            BuiltinScriptsRepository.syncToWorkDir()
            val files = BuiltinScriptsRepository.listOnlineTxtFiles()
            withContext(Dispatchers.Main) { onlineTxtFiles = files }
        }
    }

    fun searchOnlineKeyword(q: String) {
        if (q.isBlank() || isSearching) return
        isSearching = true
        scope.launch(Dispatchers.IO) {
            val found = linkedSetOf<String>()
            try {
                val enc = URLEncoder.encode(q.trim(), "UTF-8")
                try {
                    val conn = (URL("https://www.bing.com/search?q=$enc&format=rss").openConnection() as HttpURLConnection).apply {
                        connectTimeout = 7000
                        readTimeout = 7000
                        setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) KimTool/2.7")
                    }
                    val xml = conn.inputStream.bufferedReader().use { it.readText() }
                    conn.disconnect()
                    Regex("<link>(https?://[^<]+)</link>").findAll(xml).forEach { m ->
                        val u = m.groupValues[1].trim()
                        if (!u.contains("bing.com/search")) found.add(u)
                    }
                } catch (_: Exception) {}

                val wikiUrl = "https://id.wikipedia.org/w/api.php?action=opensearch&search=$enc&limit=8&namespace=0&format=json"
                try {
                    val wConn = (URL(wikiUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 7000
                        readTimeout = 7000
                        setRequestProperty("User-Agent", "KimTool/2.7")
                    }
                    val body = wConn.inputStream.bufferedReader().use { it.readText() }
                    wConn.disconnect()
                    val arr = JSONArray(body)
                    if (arr.length() >= 4) {
                        val uArr = arr.getJSONArray(3)
                        for (i in 0 until uArr.length()) found.add(uArr.optString(i))
                    }
                } catch (_: Exception) {}

                val slug = q.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "online" }
                val savePath = "${BuiltinScriptsRepository.ONLINE_TXT_DIR}/online_${slug}.txt"
                if (found.isNotEmpty()) {
                    BuiltinScriptsRepository.writeRootFile(savePath, found.joinToString("\n"))
                }
                val refreshed = BuiltinScriptsRepository.listOnlineTxtFiles()
                withContext(Dispatchers.Main) {
                    onlineTxtFiles = refreshed
                    if (found.isNotEmpty()) {
                        urlsText = found.joinToString("\n")
                        Toast.makeText(context, "Disimpan ke online_${slug}.txt", Toast.LENGTH_SHORT).show()
                    }
                    isSearching = false
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) { isSearching = false }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable { if (!isVisiting) onClose() },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xFF0E141E),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, Color(0xFF334155)),
            modifier = Modifier
                .widthIn(max = 320.dp)
                .fillMaxWidth(0.88f)
                .clickable(enabled = false) {}
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF122229))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Auto Visit External", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Impor TXT & Search Online", color = Color(0xFF22D3EE), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    }
                    IconButton(onClick = { isVisiting = false; onClose() }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup", tint = Color(0xFF94A3B8), modifier = Modifier.size(16.dp))
                    }
                }

                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Cari Link sesuai Kosakata Online:", color = Color(0xFF94A3B8), fontSize = 10.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = keyword,
                            onValueChange = { keyword = it },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = Color.White)
                        )
                        Button(
                            onClick = { searchOnlineKeyword(keyword) },
                            enabled = !isSearching,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))
                        ) {
                            Text(if (isSearching) "..." else "Cari", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Opsi List TXT Online:", color = Color(0xFF94A3B8), fontSize = 10.sp)
                        Text(
                            text = "+ Impor File .TXT",
                            color = Color(0xFF34D399),
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            modifier = Modifier.clickable { txtPicker.launch("text/*") }
                        )
                    }

                    if (onlineTxtFiles.isNotEmpty()) {
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            onlineTxtFiles.forEach { path ->
                                val fname = path.substringAfterLast('/')
                                OutlinedButton(
                                    onClick = {
                                        scope.launch(Dispatchers.IO) {
                                            val content = BuiltinScriptsRepository.readRootFile(path)
                                            withContext(Dispatchers.Main) {
                                                if (content.isNotBlank()) urlsText = content
                                            }
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(26.dp)
                                ) {
                                    Text(fname, fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = Color(0xFF67E8F9))
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = urlsText,
                        onValueChange = { urlsText = it },
                        modifier = Modifier.fillMaxWidth().height(105.dp),
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = Color(0xFF6EE7B7))
                    )

                    if (statusBanner.isNotBlank()) {
                        Text(statusBanner, color = Color(0xFF34D399), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    }

                    Button(
                        onClick = {
                            if (isVisiting) return@Button
                            val urls = urlsText.lines().map { it.trim() }.filter { it.startsWith("http://") || it.startsWith("https://") }
                            if (urls.isEmpty()) return@Button
                            isVisiting = true
                            scope.launch {
                                urls.forEachIndexed { i, u ->
                                    if (!isVisiting) return@forEachIndexed
                                    statusBanner = "Membuka (${i + 1}/${urls.size}): $u"
                                    try {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        })
                                    } catch (_: Exception) {}
                                    delay(5000L)
                                }
                                isVisiting = false
                                statusBanner = "Selesai mengunjungi ${urls.size} link."
                            }
                        },
                        enabled = !isVisiting,
                        modifier = Modifier.fillMaxWidth().height(36.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                    ) {
                        Text("▶ Mulai Visit (Browser Eksternal)", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}