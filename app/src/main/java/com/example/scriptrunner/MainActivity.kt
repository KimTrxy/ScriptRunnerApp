package com.example.scriptrunner

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.topjohnwu.superuser.CallbackList
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

const val VAULT_ROOT_PATH = "/storage/emulated/0/AppVault"

data class SavedScriptItem(
    val id: String,
    val name: String,
    val path: String,
    val isManaged: Boolean
)

data class AppEntry(
    val label: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val isSystem: Boolean,
    val backupCount: Int
)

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
            val result = mutableListOf<SavedScriptItem>()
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
    var selectedTab by remember { mutableIntStateOf(0) }
    var isRootAvailable by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val root = Shell.getShell().isRoot
            withContext(Dispatchers.Main) {
                isRootAvailable = root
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
                                    .size(34.dp)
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
                        text = { Text("Skrip (.sh)") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Backup App") }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("Vault Restore") }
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
                1 -> AppBackupTab(isRootAvailable = isRootAvailable)
                2 -> VaultRestoreTab(isRootAvailable = isRootAvailable)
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
    var logs by remember { mutableStateOf("Tambahkan file .sh secara manual lalu tekan Mulai.\n") }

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
                        logs += "[+] Ditambahkan dari file: $displayName\n"
                        Toast.makeText(context, "âœ” $displayName ditambahkan", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        logs += "[ERROR] Gagal mengimpor file: ${e.message}\n"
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
        logs += "\nâ–¶ [MULAI] ${item.name}\n"

        val liveCallback = object : CallbackList<String>() {
            override fun onAddElement(line: String?) {
                line?.let { logs += "$it\n" }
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
                logs += "â–  [SELESAI] ${item.name} (Exit Code: ${execResult.code})\n"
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
                logs += "âœ– [DIHENTIKAN PAKSA] ${current.name}\n"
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
        logs += "[-] Dihapus dari daftar: ${item.name}\n"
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
                item {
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
            TextButton(onClick = { logs = "" }) {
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
                text = logs,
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
                            logs += "[+] Skrip dibuat: $finalName\n"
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
                                logs += "[+] Path ditambahkan: $finalName ($cleanPath)\n"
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
                        logs += "[*] Skrip diperbarui: $finalName\n"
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

@Composable
fun AppBackupTab(isRootAvailable: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var showSystemApps by remember { mutableStateOf(false) }
    var appList by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var isScanning by remember { mutableStateOf(false) }

    var selectedApp by remember { mutableStateOf<AppEntry?>(null) }
    var profileName by remember { mutableStateOf("") }
    var includeApk by remember { mutableStateOf(true) }
    var includeInternal by remember { mutableStateOf(true) }
    var includeExternal by remember { mutableStateOf(true) }
    var isBackingUp by remember { mutableStateOf(false) }
    var backupStatus by remember { mutableStateOf("") }

    fun loadInstalledApps() {
        isScanning = true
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
                appList = entries
                isScanning = false
            }
        }
    }

    LaunchedEffect(Unit) {
        loadInstalledApps()
    }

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
                loadInstalledApps()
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
            Button(onClick = { loadInstalledApps() }, enabled = !isScanning) {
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
fun VaultRestoreTab(isRootAvailable: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var snapshots by remember { mutableStateOf<List<VaultSnapshot>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var busyMessage by remember { mutableStateOf<String?>(null) }

    fun scanVault() {
        isLoading = true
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
                snapshots = list
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        scanVault()
    }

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
                scanVault()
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
            Button(onClick = { scanVault() }, enabled = !isLoading && busyMessage == null) {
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
                    "Belum ada backup tersimpan.\nPilih aplikasi di tab 'Backup App' untuk membuat cadangan.",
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