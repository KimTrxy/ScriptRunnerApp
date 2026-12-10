package com.example.scriptrunner

import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.topjohnwu.superuser.CallbackList
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale
import java.util.UUID

const val VAULT_ROOT_PATH = "/storage/emulated/0/AppVault"

@Immutable
data class SavedScriptItem(
    val id: String,
    val name: String,
    val path: String,
    val isManaged: Boolean
)

enum class LinkVisitStatus {
    PENDING, VISITING, DONE, ERROR
}

@Immutable
data class VisitLinkItem(
    val id: String,
    val url: String,
    val status: LinkVisitStatus = LinkVisitStatus.PENDING
)

@Immutable
data class AppEntry(
    val label: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val isSystem: Boolean,
    val backupCount: Int
)

@Immutable
data class VaultSnapshot(
    val packageName: String,
    val appLabel: String,
    val profileName: String,
    val createdAt: String,
    val sizeText: String,
    val hasApk: Boolean,
    val hasInternal: Boolean,
    val hasExternal: Boolean
)

object ScriptRepository {
    private const val PREFS_NAME = "kimtool_manual_scripts"
    private const val KEY_LIST = "saved_scripts_json"

    fun loadScripts(context: Context): List<SavedScriptItem> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_LIST, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val result = ArrayList<SavedScriptItem>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                result.add(
                    SavedScriptItem(
                        id = obj.getString("id"),
                        name = obj.getString("name"),
                        path = obj.getString("path"),
                        isManaged = obj.optBoolean("isManaged", false)
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveScripts(context: Context, list: List<SavedScriptItem>) {
        val arr = JSONArray()
        list.forEach { item ->
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("name", item.name)
            obj.put("path", item.path)
            obj.put("isManaged", item.isManaged)
            arr.put(obj)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LIST, arr.toString())
            .apply()
    }

    fun getManagedScriptsDir(context: Context): File {
        val dir = File(context.filesDir, "scripts")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun resolveDisplayName(context: Context, uri: Uri): String {
        var name: String? = null
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) {
                    name = cursor.getString(idx)
                }
            }
        }
        if (name.isNullOrBlank()) {
            name = uri.path?.substringAfterLast('/')
        }
        val clean = (name ?: "script_${System.currentTimeMillis()}.sh").trim()
        return if (clean.endsWith(".sh", ignoreCase = true)) clean else "$clean.sh"
    }
}

object LinkRepository {
    private const val PREFS_NAME = "kimtool_autovisit"
    private const val KEY_LINKS = "visit_links_json"
    private const val KEY_DELAY = "visit_delay_sec"
    private const val KEY_HEADLESS = "visit_use_headless"
    private const val KEY_LOOP = "visit_loop"
    private const val KEY_AUTODEL = "visit_autodelete"

    fun loadLinks(context: Context): List<VisitLinkItem> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LINKS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<VisitLinkItem>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val st = when (obj.optString("status", "PENDING")) {
                    "DONE" -> LinkVisitStatus.DONE
                    "ERROR" -> LinkVisitStatus.ERROR
                    else -> LinkVisitStatus.PENDING
                }
                list.add(
                    VisitLinkItem(
                        id = obj.getString("id"),
                        url = obj.getString("url"),
                        status = st
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveLinks(context: Context, list: List<VisitLinkItem>) {
        val arr = JSONArray()
        list.forEach { item ->
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("url", item.url)
            obj.put(
                "status",
                if (item.status == LinkVisitStatus.VISITING) "PENDING" else item.status.name
            )
            arr.put(obj)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LINKS, arr.toString())
            .apply()
    }

    fun loadDelay(context: Context): Int =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getInt(KEY_DELAY, 5)

    fun saveDelay(context: Context, sec: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putInt(KEY_DELAY, sec.coerceIn(1, 3600)).apply()
    }

    fun loadHeadless(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_HEADLESS, true)

    fun saveHeadless(context: Context, value: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_HEADLESS, value).apply()
    }

    fun loadLoop(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_LOOP, false)

    fun saveLoop(context: Context, value: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_LOOP, value).apply()
    }

    fun loadAutoDelete(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_AUTODEL, false)

    fun saveAutoDelete(context: Context, value: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AUTODEL, value).apply()
    }

    fun normalizeUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("#")) return null
        return if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else if (trimmed.contains("://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }
}

class MainActivity : ComponentActivity() {

    init {
        Shell.enableVerboseLogging = false
        Shell.setDefaultBuilder(
            Shell.Builder.create()
                .setFlags(Shell.FLAG_REDIRECT_STDERR)
                .setTimeout(30)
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
                    KimToolMainScreen()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KimToolMainScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    var isRootAvailable by remember { mutableStateOf(false) }

    // Cached lists across tabs for instant, smooth tab switching
    var cachedApps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var isScanningApps by remember { mutableStateOf(false) }

    var cachedSnapshots by remember { mutableStateOf<List<VaultSnapshot>>(emptyList()) }
    var isScanningVault by remember { mutableStateOf(false) }

    fun refreshApps() {
        if (isScanningApps) return
        isScanningApps = true
        scope.launch(Dispatchers.IO) {
            val countMap = mutableMapOf<String, Int>()
            val existingDirs = Shell.cmd("ls -1d \"$VAULT_ROOT_PATH\"/*/*/ 2>/dev/null").exec().out
            for (dirLine in existingDirs) {
                val trimmed = dirLine.trimEnd('/')
                val pkg = trimmed.substringBeforeLast('/').substringAfterLast('/')
                if (pkg.isNotEmpty()) {
                    countMap[pkg] = (countMap[pkg] ?: 0) + 1
                }
            }

            val pm = context.packageManager
            val packages = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            val entries = packages.mapNotNull { appInfo ->
                if (appInfo.packageName == context.packageName) return@mapNotNull null
                val isSys = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val pInfo = try {
                    pm.getPackageInfo(appInfo.packageName, 0)
                } catch (_: Exception) {
                    null
                }
                val vName = pInfo?.versionName ?: "1.0"
                val vCode = if (pInfo != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pInfo.longVersionCode
                    else @Suppress("DEPRECATION") pInfo.versionCode.toLong()
                } else 1L

                AppEntry(
                    label = pm.getApplicationLabel(appInfo).toString(),
                    packageName = appInfo.packageName,
                    versionName = vName,
                    versionCode = vCode,
                    isSystem = isSys,
                    backupCount = countMap[appInfo.packageName] ?: 0
                )
            }.sortedBy { it.label.lowercase(Locale.getDefault()) }

            withContext(Dispatchers.Main) {
                cachedApps = entries
                isScanningApps = false
            }
        }
    }

    fun refreshVault() {
        if (isScanningVault) return
        isScanningVault = true
        scope.launch(Dispatchers.IO) {
            val scanScript = """
                for d in "$VAULT_ROOT_PATH"/*/*; do
                    [ -d "${'$'}d" ] || continue
                    pkg=${'$'}(basename "${'$'}(dirname "${'$'}d")")
                    prof=${'$'}(basename "${'$'}d")
                    lbl="${'$'}pkg"
                    crt=""
                    if [ -f "${'$'}d/meta.env" ]; then
                        lbl=${'$'}(grep '^APP_LABEL=' "${'$'}d/meta.env" | head -n1 | cut -d'=' -f2- | tr -d '"')
                        crt=${'$'}(grep '^CREATED_AT=' "${'$'}d/meta.env" | head -n1 | cut -d'=' -f2- | tr -d '"')
                    fi
                    [ -z "${'$'}lbl" ] && lbl="${'$'}pkg"
                    sz_kb=${'$'}(du -sk "${'$'}d" 2>/dev/null | awk '{print ${'$'}1}')
                    [ -z "${'$'}sz_kb" ] && sz_kb=0
                    has_apk=0; ls "${'$'}d"/*.apk >/dev/null 2>&1 && has_apk=1
                    has_int=0; [ -f "${'$'}d/internal.tar.gz" ] && has_int=1
                    has_ext=0; [ -f "${'$'}d/external.tar.gz" ] && has_ext=1
                    echo "ITEM|${'$'}pkg|${'$'}lbl|${'$'}prof|${'$'}crt|${'$'}sz_kb|${'$'}has_apk|${'$'}has_int|${'$'}has_ext"
                done
            """.trimIndent()

            val lines = Shell.cmd(scanScript).exec().out
            val list = lines.mapNotNull { line ->
                if (!line.startsWith("ITEM|")) return@mapNotNull null
                val parts = line.split("|")
                if (parts.size < 9) return@mapNotNull null
                val kb = parts[5].toLongOrNull() ?: 0L
                val sizeMb = String.format(Locale.US, "%.2f MB", kb / 1024.0)
                VaultSnapshot(
                    packageName = parts[1],
                    appLabel = parts[2],
                    profileName = parts[3],
                    createdAt = parts[4],
                    sizeText = sizeMb,
                    hasApk = parts[6] == "1",
                    hasInternal = parts[7] == "1",
                    hasExternal = parts[8] == "1"
                )
            }.sortedByDescending { it.createdAt }

            withContext(Dispatchers.Main) {
                cachedSnapshots = list
                isScanningVault = false
            }
        }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val root = Shell.getShell().isRoot
            withContext(Dispatchers.Main) {
                isRootAvailable = root
                refreshApps()
                refreshVault()
            }
        }
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.logo_header),
                                contentDescription = "KimTool Logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                            )
                            Text("KimTool", fontWeight = FontWeight.Bold)
                        }
                    },
                    actions = {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isRootAvailable) Color(0xFF1B5E20) else Color(0xFFB71C1C),
                            modifier = Modifier.padding(end = 12.dp)
                        ) {
                            Text(
                                text = if (isRootAvailable) "ROOT OK" else "NO ROOT",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                )
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Skrip", fontSize = 13.sp, maxLines = 1) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Auto Visit", fontSize = 13.sp, maxLines = 1) }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("Backup", fontSize = 13.sp, maxLines = 1) }
                    )
                    Tab(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        text = { Text("Restore", fontSize = 13.sp, maxLines = 1) }
                    )
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (selectedTab) {
                0 -> ManualScriptRunnerTab(isRootAvailable = isRootAvailable)
                1 -> AutoVisitTab()
                2 -> AppBackupTab(
                    isRootAvailable = isRootAvailable,
                    appList = cachedApps,
                    isScanning = isScanningApps,
                    onScan = { refreshApps() },
                    onBackupComplete = {
                        refreshApps()
                        refreshVault()
                    }
                )
                3 -> VaultRestoreTab(
                    isRootAvailable = isRootAvailable,
                    snapshots = cachedSnapshots,
                    isLoading = isScanningVault,
                    onRefresh = { refreshVault() }
                )
            }
        }
    }
}

@Composable
fun ManualScriptRunnerTab(isRootAvailable: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val logScrollState = rememberScrollState()

    var savedScripts by remember { mutableStateOf(ScriptRepository.loadScripts(context)) }
    var activeScript by remember { mutableStateOf<SavedScriptItem?>(null) }
    var activePid by remember { mutableStateOf<String?>(null) }

    // Bounded ring buffer for smooth, lag-free terminal logging
    val logBuffer = remember {
        ArrayDeque<String>(260).apply {
            add("Tambahkan file .sh secara manual lalu tekan Mulai.")
        }
    }
    var logVersion by remember { mutableIntStateOf(1) }
    var logsText by remember { mutableStateOf("Tambahkan file .sh secara manual lalu tekan Mulai.\n") }

    fun appendLog(line: String) {
        synchronized(logBuffer) {
            if (logBuffer.size >= 250) logBuffer.removeFirst()
            logBuffer.addLast(line)
        }
        logVersion++
    }

    LaunchedEffect(logVersion) {
        delay(80)
        val snapshot = synchronized(logBuffer) { logBuffer.joinToString("\n") + "\n" }
        logsText = snapshot
        delay(30)
        logScrollState.scrollTo(logScrollState.maxValue)
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var addMode by remember { mutableIntStateOf(0) }
    var inputName by remember { mutableStateOf("") }
    var inputContent by remember { mutableStateOf("#!/system/bin/sh\n") }
    var inputPath by remember { mutableStateOf("/storage/emulated/0/") }
    var editingScript by remember { mutableStateOf<SavedScriptItem?>(null) }

    fun refreshList(newList: List<SavedScriptItem>) {
        ScriptRepository.saveScripts(context, newList)
        savedScripts = newList
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    val displayName = ScriptRepository.resolveDisplayName(context, uri)
                    val safeFileName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    val destFile = File(
                        ScriptRepository.getManagedScriptsDir(context),
                        "${System.currentTimeMillis()}_$safeFileName"
                    )
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val rawBytes = input.readBytes()
                        val normalized = String(rawBytes, Charsets.UTF_8).replace("\r\n", "\n")
                        destFile.writeText(normalized, Charsets.UTF_8)
                    }
                    destFile.setExecutable(true)

                    val newItem = SavedScriptItem(
                        id = UUID.randomUUID().toString(),
                        name = displayName,
                        path = destFile.absolutePath,
                        isManaged = true
                    )
                    withContext(Dispatchers.Main) {
                        refreshList(savedScripts + newItem)
                        appendLog("[+] Ditambahkan dari file: $displayName")
                        Toast.makeText(context, "âœ” $displayName ditambahkan", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        appendLog("[ERROR] Gagal mengimpor file: ${e.message}")
                    }
                }
            }
        }
    }

    fun startScript(item: SavedScriptItem) {
        if (activeScript != null) return
        val fullPath = item.path
        val pidFile = "/data/local/tmp/kimtool_active.pid"
        activeScript = item
        appendLog("\nâ–¶ [MULAI] ${item.name}")

        val liveCallback = object : CallbackList<String>() {
            override fun onAddElement(line: String?) {
                line?.let { appendLog(it) }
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
                delay(300)
                val pid = Shell.cmd("cat \"$pidFile\" 2>/dev/null").exec().out.firstOrNull()?.trim()
                if (!pid.isNullOrEmpty()) {
                    withContext(Dispatchers.Main) { activePid = pid }
                }
            }

            val execResult = Shell.cmd(cmd).to(liveCallback).exec()
            withContext(Dispatchers.Main) {
                appendLog("â–  [SELESAI] ${item.name} (Exit Code: ${execResult.code})")
                activeScript = null
                activePid = null
            }
        }
    }

    fun stopActiveScript() {
        val pid = activePid
        val current = activeScript ?: return
        scope.launch(Dispatchers.IO) {
            if (!pid.isNullOrEmpty()) {
                Shell.cmd("pkill -9 -P $pid 2>/dev/null; kill -9 $pid 2>/dev/null; rm -f /data/local/tmp/kimtool_active.pid").exec()
            } else {
                Shell.cmd("pkill -9 -f \"${current.path}\" 2>/dev/null").exec()
            }
            withContext(Dispatchers.Main) {
                appendLog("âœ– [DIHENTIKAN PAKSA] ${current.name}")
                activeScript = null
                activePid = null
            }
        }
    }

    fun deleteScript(item: SavedScriptItem) {
        if (item.isManaged) {
            try {
                File(item.path).delete()
            } catch (_: Exception) {
            }
        }
        refreshList(savedScripts.filterNot { it.id == item.id })
        appendLog("[-] Dihapus dari daftar: ${item.name}")
    }

    fun openEditDialog(item: SavedScriptItem) {
        editingScript = item
        inputName = item.name
        inputContent = try {
            File(item.path).readText(Charsets.UTF_8)
        } catch (_: Exception) {
            "#!/system/bin/sh\n"
        }
    }

    fun pinScriptWidget(item: SavedScriptItem) {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        if (appWidgetManager.isRequestPinAppWidgetSupported) {
            context.getSharedPreferences(ScriptWidgetProvider.PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("pending_path", item.path)
                .putString("pending_name", item.name)
                .apply()
            val provider = ComponentName(context, ScriptWidgetProvider::class.java)
            appWidgetManager.requestPinAppWidget(provider, null, null)
        } else {
            Toast.makeText(context, "Launcher tidak mendukung pin widget otomatis.", Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                modifier = Modifier.weight(1f)
            ) {
                Text("+ Pilih File .sh", fontSize = 13.sp)
            }
            OutlinedButton(
                onClick = {
                    addMode = 0
                    inputName = ""
                    inputContent = "#!/system/bin/sh\n"
                    inputPath = "/storage/emulated/0/"
                    showAddDialog = true
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("+ Buat / Path", fontSize = 13.sp)
            }
        }

        if (activeScript != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E3A5F)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sedang Berjalan:", fontSize = 11.sp, color = Color.LightGray)
                        Text(activeScript?.name ?: "", fontWeight = FontWeight.Bold, color = Color.White)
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

        Text("Daftar Skrip Tersimpan (${savedScripts.size}):", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 230.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (savedScripts.isEmpty()) {
                item(key = "empty_scripts") {
                    Text(
                        "Belum ada skrip ditambahkan. Ketuk '+ Pilih File .sh' untuk memilih file dari HP atau '+ Buat / Path' untuk menempel kode.",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                }
            } else {
                items(savedScripts, key = { it.id }) { item ->
                    val isThisRunning = activeScript?.id == item.id
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = item.name,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (item.isManaged) "Tersimpan di aplikasi" else item.path,
                                fontSize = 11.sp,
                                color = Color.Gray,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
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
                                        onClick = { startScript(item) },
                                        enabled = isRootAvailable && activeScript == null,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                    ) {
                                        Text("Mulai", fontSize = 12.sp)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { pinScriptWidget(item) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("Widget", fontSize = 11.sp)
                                }
                                if (item.isManaged) {
                                    OutlinedButton(
                                        onClick = { openEditDialog(item) },
                                        enabled = !isThisRunning,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text("Edit", fontSize = 11.sp)
                                    }
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                TextButton(
                                    onClick = { deleteScript(item) },
                                    enabled = !isThisRunning,
                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                ) {
                                    Text("Hapus", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Log Output:", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            TextButton(onClick = {
                synchronized(logBuffer) { logBuffer.clear() }
                logsText = ""
            }) {
                Text("Clear")
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF121212), RoundedCornerShape(8.dp))
                .padding(10.dp)
                .verticalScroll(logScrollState)
        ) {
            Text(
                text = logsText,
                color = Color(0xFF00E676),
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Tambah Skrip Manual") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (addMode == 0) {
                            Button(onClick = { addMode = 0 }, modifier = Modifier.weight(1f)) {
                                Text("Tulis / Paste", fontSize = 12.sp)
                            }
                            OutlinedButton(onClick = { addMode = 1 }, modifier = Modifier.weight(1f)) {
                                Text("Path Lokal", fontSize = 12.sp)
                            }
                        } else {
                            OutlinedButton(onClick = { addMode = 0 }, modifier = Modifier.weight(1f)) {
                                Text("Tulis / Paste", fontSize = 12.sp)
                            }
                            Button(onClick = { addMode = 1 }, modifier = Modifier.weight(1f)) {
                                Text("Path Lokal", fontSize = 12.sp)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = inputName,
                        onValueChange = { inputName = it },
                        label = { Text("Nama Skrip (misal: run.sh)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (addMode == 0) {
                        OutlinedTextField(
                            value = inputContent,
                            onValueChange = { inputContent = it },
                            label = { Text("Isi Kode Shell (.sh)") },
                            minLines = 5,
                            maxLines = 9,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        OutlinedTextField(
                            value = inputPath,
                            onValueChange = { inputPath = it },
                            label = { Text("Path File (misal: /storage/emulated/0/tes.sh)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val rawName = inputName.trim().ifEmpty { "custom_${System.currentTimeMillis()}.sh" }
                        val finalName = if (rawName.endsWith(".sh", ignoreCase = true)) rawName else "$rawName.sh"
                        if (addMode == 0) {
                            val safeFile = finalName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                            val destFile = File(
                                ScriptRepository.getManagedScriptsDir(context),
                                "${System.currentTimeMillis()}_$safeFile"
                            )
                            destFile.writeText(inputContent.replace("\r\n", "\n"), Charsets.UTF_8)
                            destFile.setExecutable(true)
                            val newItem = SavedScriptItem(
                                id = UUID.randomUUID().toString(),
                                name = finalName,
                                path = destFile.absolutePath,
                                isManaged = true
                            )
                            refreshList(savedScripts + newItem)
                            appendLog("[+] Skrip dibuat: $finalName")
                        } else {
                            val cleanPath = inputPath.trim()
                            if (cleanPath.isNotEmpty()) {
                                val newItem = SavedScriptItem(
                                    id = UUID.randomUUID().toString(),
                                    name = finalName,
                                    path = cleanPath,
                                    isManaged = false
                                )
                                refreshList(savedScripts + newItem)
                                appendLog("[+] Path ditambahkan: $finalName ($cleanPath)")
                            }
                        }
                        showAddDialog = false
                    }
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (editingScript != null) {
        val target = editingScript!!
        AlertDialog(
            onDismissRequest = { editingScript = null },
            title = { Text("Edit ${target.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = inputName,
                        onValueChange = { inputName = it },
                        label = { Text("Nama Skrip") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = inputContent,
                        onValueChange = { inputContent = it },
                        label = { Text("Isi Kode Shell") },
                        minLines = 6,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val rawName = inputName.trim().ifEmpty { target.name }
                        val finalName = if (rawName.endsWith(".sh", ignoreCase = true)) rawName else "$rawName.sh"
                        File(target.path).writeText(inputContent.replace("\r\n", "\n"), Charsets.UTF_8)
                        val updated = savedScripts.map {
                            if (it.id == target.id) it.copy(name = finalName) else it
                        }
                        refreshList(updated)
                        appendLog("[*] Skrip diperbarui: $finalName")
                        editingScript = null
                    }
                ) {
                    Text("Simpan Perubahan")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingScript = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AutoVisitTab() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var linkList by remember { mutableStateOf(LinkRepository.loadLinks(context)) }
    var delaySecondsText by remember { mutableStateOf(LinkRepository.loadDelay(context).toString()) }
    var useHeadlessWebView by remember { mutableStateOf(LinkRepository.loadHeadless(context)) }
    var loopEnabled by remember { mutableStateOf(LinkRepository.loadLoop(context)) }
    var autoDeleteVisited by remember { mutableStateOf(LinkRepository.loadAutoDelete(context)) }
    var showWebPreview by remember { mutableStateOf(false) }

    var isVisiting by remember { mutableStateOf(false) }
    var currentVisitingUrl by remember { mutableStateOf<String?>(null) }
    var countdownSec by remember { mutableIntStateOf(0) }
    var visitedCounter by remember { mutableIntStateOf(0) }

    var showAddLinksDialog by remember { mutableStateOf(false) }
    var rawLinksInput by remember { mutableStateOf("") }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pageLoadedSignal by remember { mutableStateOf(false) }

    fun updateLinks(newList: List<VisitLinkItem>) {
        linkList = newList
        LinkRepository.saveLinks(context, newList)
    }

    val txtPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    val added = mutableListOf<VisitLinkItem>()
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        BufferedReader(InputStreamReader(input, Charsets.UTF_8)).forEachLine { line ->
                            val clean = LinkRepository.normalizeUrl(line)
                            if (clean != null) {
                                added.add(VisitLinkItem(id = UUID.randomUUID().toString(), url = clean))
                            }
                        }
                    }
                    withContext(Dispatchers.Main) {
                        if (added.isNotEmpty()) {
                            updateLinks(linkList + added)
                            Toast.makeText(context, "âœ” ${added.size} link diimpor", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Tidak ada link valid di file", Toast.LENGTH_SHORT).show()
                        }
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Gagal membaca file: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    // Core efficient Auto-Visit engine coroutine
    LaunchedEffect(isVisiting) {
        if (!isVisiting) {
            currentVisitingUrl = null
            countdownSec = 0
            return@LaunchedEffect
        }

        while (isActive && isVisiting) {
            var targetIndex = linkList.indexOfFirst { it.status == LinkVisitStatus.PENDING }

            if (targetIndex == -1) {
                if (loopEnabled && linkList.isNotEmpty()) {
                    val resetList = linkList.map { it.copy(status = LinkVisitStatus.PENDING) }
                    updateLinks(resetList)
                    targetIndex = 0
                } else {
                    isVisiting = false
                    Toast.makeText(context, "âœ” Semua link selesai dikunjungi!", Toast.LENGTH_SHORT).show()
                    break
                }
            }

            val currentItem = linkList[targetIndex]
            currentVisitingUrl = currentItem.url
            countdownSec = 0

            // Mark VISITING
            updateLinks(
                linkList.map {
                    if (it.id == currentItem.id) it.copy(status = LinkVisitStatus.VISITING) else it
                }
            )

            var visitSuccess = true
            if (useHeadlessWebView) {
                pageLoadedSignal = false
                webViewRef?.let { wv ->
                    wv.settings.blockNetworkImage = !showWebPreview
                    wv.loadUrl(currentItem.url)
                }
                // Wait up to 12 seconds for page finish, whichever comes first
                var elapsedMs = 0
                while (isActive && isVisiting && !pageLoadedSignal && elapsedMs < 12000) {
                    delay(250)
                    elapsedMs += 250
                }
                webViewRef?.stopLoading()
            } else {
                try {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(currentItem.url)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                } catch (_: Exception) {
                    visitSuccess = false
                }
            }

            if (!isVisiting) break

            visitedCounter++
            if (autoDeleteVisited) {
                updateLinks(linkList.filterNot { it.id == currentItem.id })
            } else {
                updateLinks(
                    linkList.map {
                        if (it.id == currentItem.id) {
                            it.copy(status = if (visitSuccess) LinkVisitStatus.DONE else LinkVisitStatus.ERROR)
                        } else it
                    }
                )
            }

            val hasNext = linkList.any { it.status == LinkVisitStatus.PENDING } || (loopEnabled && linkList.isNotEmpty())
            if (!hasNext) {
                isVisiting = false
                Toast.makeText(context, "âœ” Auto Visit selesai ($visitedCounter link)", Toast.LENGTH_SHORT).show()
                break
            }

            // Countdown delay before visiting next link
            val delaySec = (delaySecondsText.toIntOrNull() ?: 5).coerceIn(1, 3600)
            for (rem in delaySec downTo 1) {
                if (!isActive || !isVisiting) break
                countdownSec = rem
                delay(1000)
            }
            countdownSec = 0
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    val doneCount = remember(linkList) { linkList.count { it.status == LinkVisitStatus.DONE } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Action buttons: Add links & Import .txt
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    rawLinksInput = ""
                    showAddLinksDialog = true
                },
                enabled = !isVisiting,
                modifier = Modifier.weight(1f)
            ) {
                Text("+ Tambah Link", fontSize = 13.sp)
            }
            OutlinedButton(
                onClick = { txtPickerLauncher.launch(arrayOf("text/plain", "*/*")) },
                enabled = !isVisiting,
                modifier = Modifier.weight(1f)
            ) {
                Text("+ Impor .txt", fontSize = 13.sp)
            }
        }

        // Delay & Mode Configuration Card
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = delaySecondsText,
                        onValueChange = { v ->
                            val digits = v.filter { it.isDigit() }.take(4)
                            delaySecondsText = digits
                            digits.toIntOrNull()?.let { LinkRepository.saveDelay(context, it) }
                        },
                        label = { Text("Jeda (detik)", fontSize = 11.sp) },
                        singleLine = true,
                        enabled = !isVisiting,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(105.dp)
                    )

                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(2, 5, 10, 30).forEach { preset ->
                            FilterChip(
                                selected = delaySecondsText == preset.toString(),
                                onClick = {
                                    delaySecondsText = preset.toString()
                                    LinkRepository.saveDelay(context, preset)
                                },
                                enabled = !isVisiting,
                                label = { Text("${preset}d", fontSize = 11.sp) }
                            )
                        }
                    }
                }

                // Engine Mode Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = useHeadlessWebView,
                        onClick = {
                            useHeadlessWebView = true
                            LinkRepository.saveHeadless(context, true)
                        },
                        enabled = !isVisiting,
                        label = { Text("Headless WebView (Hemat)", fontSize = 11.sp) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = !useHeadlessWebView,
                        onClick = {
                            useHeadlessWebView = false
                            LinkRepository.saveHeadless(context, false)
                        },
                        enabled = !isVisiting,
                        label = { Text("Browser Luar", fontSize = 11.sp) },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Options Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = loopEnabled,
                            onCheckedChange = {
                                loopEnabled = it
                                LinkRepository.saveLoop(context, it)
                            }
                        )
                        Text("Loop", fontSize = 12.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = autoDeleteVisited,
                            onCheckedChange = {
                                autoDeleteVisited = it
                                LinkRepository.saveAutoDelete(context, it)
                            }
                        )
                        Text("Auto Hapus", fontSize = 12.sp)
                    }
                    if (useHeadlessWebView) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = showWebPreview,
                                onCheckedChange = { showWebPreview = it }
                            )
                            Text("Preview", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Start / Stop & Reset Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isVisiting) {
                Button(
                    onClick = {
                        isVisiting = false
                        webViewRef?.stopLoading()
                        updateLinks(
                            linkList.map {
                                if (it.status == LinkVisitStatus.VISITING) it.copy(status = LinkVisitStatus.PENDING) else it
                            }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("â–  Stop Auto Visit", fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = {
                        if (linkList.isEmpty()) {
                            Toast.makeText(context, "Tambahkan link terlebih dahulu!", Toast.LENGTH_SHORT).show()
                        } else {
                            visitedCounter = 0
                            isVisiting = true
                        }
                    },
                    enabled = linkList.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("â–¶ Mulai Auto Visit (${linkList.size})", fontWeight = FontWeight.Bold)
                }
            }

            OutlinedButton(
                onClick = {
                    updateLinks(linkList.map { it.copy(status = LinkVisitStatus.PENDING) })
                },
                enabled = !isVisiting && doneCount > 0
            ) {
                Text("Reset", fontSize = 12.sp)
            }

            TextButton(
                onClick = { updateLinks(emptyList()) },
                enabled = !isVisiting && linkList.isNotEmpty(),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Clear", fontSize = 12.sp)
            }
        }

        // Live Progress Banner
        if (isVisiting) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E3A5F)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (countdownSec > 0) "Jeda link berikutnya: ${countdownSec}d..." else "Mengunjungi link...",
                            color = Color(0xFF00E676),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "Selesai: $doneCount/${linkList.size}",
                            color = Color.White,
                            fontSize = 12.sp
                        )
                    }
                    Text(
                        text = currentVisitingUrl ?: "",
                        color = Color.LightGray,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Embedded Lightweight Headless WebView (1dp when hidden so it stays alive & fast)
        if (useHeadlessWebView) {
            Box(
                modifier = if (showWebPreview) {
                    Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black)
                } else {
                    Modifier.size(1.dp)
                }
            ) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.cacheMode = WebSettings.LOAD_NO_CACHE
                            settings.blockNetworkImage = true
                            settings.loadsImagesAutomatically = false
                            webChromeClient = WebChromeClient()
                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    pageLoadedSignal = false
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    pageLoadedSignal = true
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        pageLoadedSignal = true
                                    }
                                }
                            }
                            webViewRef = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Link Queue List
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (linkList.isEmpty()) {
                item(key = "empty_links") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Daftar link kosong.\nKetuk '+ Tambah Link' untuk menempel daftar URL (1 link per baris).",
                            color = Color.Gray,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                itemsIndexed(linkList, key = { _, item -> item.id }) { index, item ->
                    val statusBadge = when (item.status) {
                        LinkVisitStatus.PENDING -> "MENUNGGU" to Color.Gray
                        LinkVisitStatus.VISITING -> "VISIT..." to Color(0xFFFFC107)
                        LinkVisitStatus.DONE -> "SELESAI" to Color(0xFF00E676)
                        LinkVisitStatus.ERROR -> "GAGAL" to Color(0xFFFF5252)
                    }
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${index + 1}.",
                                fontSize = 11.sp,
                                color = Color.Gray,
                                fontFamily = FontFamily.Monospace
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.url,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = statusBadge.first,
                                    color = statusBadge.second,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (!isVisiting) {
                                TextButton(
                                    onClick = { updateLinks(linkList.filterNot { it.id == item.id }) },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                ) {
                                    Text("âœ•", fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddLinksDialog) {
        AlertDialog(
            onDismissRequest = { showAddLinksDialog = false },
            title = { Text("Tambah Daftar Link") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Masukkan 1 link per baris. Otomatis menambahkan https:// jika belum ada.",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                    OutlinedTextField(
                        value = rawLinksInput,
                        onValueChange = { rawLinksInput = it },
                        label = { Text("Paste Daftar Link di Sini") },
                        minLines = 6,
                        maxLines = 12,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = rawLinksInput
                            .lineSequence()
                            .mapNotNull { LinkRepository.normalizeUrl(it) }
                            .map { VisitLinkItem(id = UUID.randomUUID().toString(), url = it) }
                            .toList()
                        if (parsed.isNotEmpty()) {
                            updateLinks(linkList + parsed)
                            Toast.makeText(context, "âœ” ${parsed.size} link ditambahkan", Toast.LENGTH_SHORT).show()
                        }
                        showAddLinksDialog = false
                    }
                ) {
                    Text("Tambahkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddLinksDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
fun AppBackupTab(
    isRootAvailable: Boolean,
    appList: List<AppEntry>,
    isScanning: Boolean,
    onScan: () -> Unit,
    onBackupComplete: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var showSystemApps by remember { mutableStateOf(false) }

    var selectedApp by remember { mutableStateOf<AppEntry?>(null) }
    var profileName by remember { mutableStateOf("") }
    var includeApk by remember { mutableStateOf(true) }
    var includeInternal by remember { mutableStateOf(true) }
    var includeExternal by remember { mutableStateOf(true) }
    var isBackingUp by remember { mutableStateOf(false) }
    var backupStatus by remember { mutableStateOf("") }

    fun openBackupDialog(app: AppEntry) {
        val nextNum = String.format(Locale.US, "%02d", app.backupCount + 1)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        profileName = "backup_${nextNum}_$stamp"
        includeApk = true
        includeInternal = true
        includeExternal = true
        backupStatus = ""
        selectedApp = app
    }

    fun executeBackup() {
        val app = selectedApp ?: return
        val cleanName = profileName.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_")
        if (cleanName.isEmpty()) return

        isBackingUp = true
        backupStatus = "Menghentikan aplikasi & menyiapkan folder..."

        scope.launch(Dispatchers.IO) {
            val dest = "$VAULT_ROOT_PATH/${app.packageName}/$cleanName"
            val nowStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())

            Shell.cmd(
                "am force-stop \"${app.packageName}\" 2>/dev/null",
                "mkdir -p \"$dest\""
            ).exec()

            val safeLabel = app.label.replace("\"", "").replace("|", "-")
            val meta = """
                APP_LABEL="$safeLabel"
                PKG_NAME="${app.packageName}"
                VERSION_NAME="${app.versionName}"
                VERSION_CODE="${app.versionCode}"
                CREATED_AT="$nowStr"
            """.trimIndent()
            Shell.cmd("cat << 'EOF' > \"$dest/meta.env\"\n$meta\nEOF").exec()

            if (includeApk) {
                withContext(Dispatchers.Main) { backupStatus = "Menyalin file APK..." }
                Shell.cmd(
                    "for p in \$(pm path \"${app.packageName}\" | cut -d':' -f2); do cp \"\$p\" \"$dest/\"; done"
                ).exec()
            }

            if (includeInternal) {
                withContext(Dispatchers.Main) { backupStatus = "Mengarsipkan data internal (/data/data)..." }
                Shell.cmd(
                    "if [ -d \"/data/data/${app.packageName}\" ]; then tar -czf \"$dest/internal.tar.gz\" --exclude=\"./cache\" --exclude=\"./code_cache\" --exclude=\"./no_backup\" -C \"/data/data/${app.packageName}\" . 2>/dev/null; fi"
                ).exec()
            }

            if (includeExternal) {
                withContext(Dispatchers.Main) { backupStatus = "Mengarsipkan data eksternal (Android/data)..." }
                Shell.cmd(
                    "if [ -d \"/storage/emulated/0/Android/data/${app.packageName}\" ]; then tar -czf \"$dest/external.tar.gz\" --exclude=\"./cache\" -C \"/storage/emulated/0/Android/data/${app.packageName}\" . 2>/dev/null; fi"
                ).exec()
            }

            withContext(Dispatchers.Main) {
                isBackingUp = false
                selectedApp = null
                Toast.makeText(context, "âœ” Backup selesai: ${app.label} ($cleanName)", Toast.LENGTH_LONG).show()
                onBackupComplete()
            }
        }
    }

    val filteredApps = remember(appList, searchQuery, showSystemApps) {
        appList.filter { app ->
            (showSystemApps || !app.isSystem) &&
                (searchQuery.isBlank() ||
                    app.label.contains(searchQuery, ignoreCase = true) ||
                    app.packageName.contains(searchQuery, ignoreCase = true))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Cari aplikasi / package") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = onScan, enabled = !isScanning) {
                Text(if (isScanning) "..." else "Scan")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Ditemukan: ${filteredApps.size} aplikasi", fontSize = 12.sp, color = Color.Gray)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = showSystemApps, onCheckedChange = { showSystemApps = it })
                Text("Tampilkan Sistem", fontSize = 12.sp)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(filteredApps, key = { it.packageName }) { app ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = isRootAvailable) { openBackupDialog(app) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.label, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(
                                app.packageName,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = Color.LightGray
                            )
                            Text(
                                "v${app.versionName} (${app.versionCode})",
                                fontSize = 11.sp,
                                color = Color.Gray
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            if (app.backupCount > 0) {
                                Text(
                                    "${app.backupCount} Backup",
                                    color = Color(0xFF00E676),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = { openBackupDialog(app) },
                                enabled = isRootAvailable,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text("Backup", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (selectedApp != null) {
        val app = selectedApp!!
        AlertDialog(
            onDismissRequest = { if (!isBackingUp) selectedApp = null },
            title = { Text("Backup ${app.label}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(app.packageName, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = Color.Gray)
                    OutlinedTextField(
                        value = profileName,
                        onValueChange = { profileName = it },
                        label = { Text("Nama Profil Backup") },
                        singleLine = true,
                        enabled = !isBackingUp,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeApk, onCheckedChange = { includeApk = it }, enabled = !isBackingUp)
                        Text("File APK (Base + Split)", fontSize = 13.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeInternal, onCheckedChange = { includeInternal = it }, enabled = !isBackingUp)
                        Text("Internal Data (/data/data)", fontSize = 13.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeExternal, onCheckedChange = { includeExternal = it }, enabled = !isBackingUp)
                        Text("External Data (Android/data)", fontSize = 13.sp)
                    }
                    if (isBackingUp) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(backupStatus, fontSize = 12.sp, color = Color(0xFF00E676))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { executeBackup() },
                    enabled = !isBackingUp && (includeApk || includeInternal || includeExternal)
                ) {
                    Text(if (isBackingUp) "Memproses..." else "Mulai Backup")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedApp = null }, enabled = !isBackingUp) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
fun VaultRestoreTab(
    isRootAvailable: Boolean,
    snapshots: List<VaultSnapshot>,
    isLoading: Boolean,
    onRefresh: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var busyMessage by remember { mutableStateOf<String?>(null) }

    fun restoreSnapshot(snap: VaultSnapshot) {
        if (busyMessage != null) return
        busyMessage = "Memulihkan ${snap.appLabel} (${snap.profileName})..."

        scope.launch(Dispatchers.IO) {
            val src = "$VAULT_ROOT_PATH/${snap.packageName}/${snap.profileName}"
            val pkg = snap.packageName

            Shell.cmd("am force-stop \"$pkg\" 2>/dev/null").exec()

            if (snap.hasApk) {
                withContext(Dispatchers.Main) { busyMessage = "Menginstal APK ${snap.appLabel}..." }
                Shell.cmd(
                    "pm install-multiple -r -g \"$src\"/*.apk >/dev/null 2>&1 || pm install -r -g \"$src/base.apk\" >/dev/null 2>&1"
                ).exec()
                delay(1000)
            }

            if (snap.hasInternal) {
                withContext(Dispatchers.Main) { busyMessage = "Memulihkan data internal & izin UID..." }
                val pmUid = try {
                    context.packageManager.getApplicationInfo(pkg, 0).uid
                } catch (_: Exception) {
                    -1
                }
                Shell.cmd(
                    """
                    APP_UID="$pmUid"
                    if [ "${'$'}APP_UID" -le 0 ] 2>/dev/null; then
                        APP_UID=${'$'}(grep "^$pkg " /data/system/packages.list 2>/dev/null | awk '{print ${'$'}2}')
                    fi
                    if [ -d "/data/data/$pkg" ]; then
                        rm -rf "/data/data/$pkg"/*
                        tar -xzf "$src/internal.tar.gz" -C "/data/data/$pkg"
                        if [ -n "${'$'}APP_UID" ] && [ "${'$'}APP_UID" -gt 0 ] 2>/dev/null; then
                            chown -R "${'$'}APP_UID:${'$'}APP_UID" "/data/data/$pkg"
                        fi
                        restorecon -R "/data/data/$pkg" 2>/dev/null
                    fi
                    """.trimIndent()
                ).exec()
            }

            if (snap.hasExternal) {
                withContext(Dispatchers.Main) { busyMessage = "Memulihkan data eksternal..." }
                Shell.cmd(
                    """
                    mkdir -p "/storage/emulated/0/Android/data/$pkg"
                    rm -rf "/storage/emulated/0/Android/data/$pkg"/*
                    tar -xzf "$src/external.tar.gz" -C "/storage/emulated/0/Android/data/$pkg"
                    """.trimIndent()
                ).exec()
            }

            withContext(Dispatchers.Main) {
                busyMessage = null
                Toast.makeText(context, "âœ” Restore selesai: ${snap.appLabel}", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun deleteSnapshot(snap: VaultSnapshot) {
        scope.launch(Dispatchers.IO) {
            Shell.cmd(
                "rm -rf \"$VAULT_ROOT_PATH/${snap.packageName}/${snap.profileName}\"",
                "rmdir \"$VAULT_ROOT_PATH/${snap.packageName}\" 2>/dev/null"
            ).exec()
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "Backup dihapus: ${snap.profileName}", Toast.LENGTH_SHORT).show()
                onRefresh()
            }
        }
    }

    fun launchApp(pkg: String) {
        scope.launch(Dispatchers.IO) {
            Shell.cmd("monkey -p \"$pkg\" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1").exec()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Lokasi: Internal/AppVault (${snapshots.size} backup)", fontSize = 12.sp, color = Color.Gray)
            Button(onClick = onRefresh, enabled = !isLoading && busyMessage == null) {
                Text("Refresh")
            }
        }

        if (busyMessage != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E3A5F)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(busyMessage ?: "", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }

        if (snapshots.isEmpty() && !isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Belum ada backup tersimpan.\nPilih aplikasi di tab 'Backup' untuk membuat cadangan.",
                    color = Color.Gray,
                    fontSize = 13.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(snapshots, key = { "${it.packageName}/${it.profileName}" }) { snap ->
                    val tags = buildList {
                        if (snap.hasApk) add("APK")
                        if (snap.hasInternal) add("Internal")
                        if (snap.hasExternal) add("External")
                    }.joinToString(" + ")

                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(snap.appLabel, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(snap.sizeText, color = Color(0xFF00E676), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Text(snap.packageName, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = Color.LightGray)
                            Text("Profil: ${snap.profileName}", fontSize = 12.sp, color = Color.White)
                            Text("Isi: $tags  |  ${snap.createdAt}", fontSize = 11.sp, color = Color.Gray)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { restoreSnapshot(snap) },
                                    enabled = isRootAvailable && busyMessage == null,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Restore", fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = { launchApp(snap.packageName) },
                                    enabled = isRootAvailable && busyMessage == null
                                ) {
                                    Text("Buka", fontSize = 12.sp)
                                }
                                TextButton(
                                    onClick = { deleteSnapshot(snap) },
                                    enabled = isRootAvailable && busyMessage == null,
                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                ) {
                                    Text("Hapus", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}