package com.example.scriptrunner

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.topjohnwu.superuser.CallbackList
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

val KtBgPrimary = Color(0xFF090D12)
val KtBgCard = Color(0xFF131922)
val KtBorderSubtle = Color(0xFF263241)
val KtAccentGreen = Color(0xFF00E676)
val KtAccentBlue = Color(0xFF58A6FF)
val KtTextPrimary = Color(0xFFE6EDF3)
val KtTextMuted = Color(0xFF8B949E)

private data class MainAppEntry(
    val packageName: String,
    val appName: String
)

private data class MainVaultProfile(
    val packageName: String,
    val profileName: String,
    val deviceModel: String,
    val androidId: String,
    val tarSize: String,
    val hasInternalTar: Boolean
)

private data class DevicePreset(
    val brand: String,
    val model: String,
    val device: String,
    val fingerprint: String,
    val buildId: String,
    val sdk: String,
    val spl: String
)

class MainActivity : ComponentActivity() {
    init {
        try {
            Shell.enableVerboseLogging = false
            Shell.setDefaultBuilder(
                Shell.Builder.create()
                    .setFlags(Shell.FLAG_MOUNT_MASTER or Shell.FLAG_REDIRECT_STDERR)
                    .setTimeout(60)
            )
        } catch (_: Exception) {
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize(), color = KtBgPrimary) {
                    KimToolApp()
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun KimToolApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isRooted by remember { mutableStateOf<Boolean?>(null) }
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Sapu", "Cleaner", "Skrip", "Backup", "Restore", "Spoofer", "Visit")

    var globalLogs by remember { mutableStateOf("KimTool v2.6.0 Siap (Engine internal.tar.gz Fixed + Vault Widgets).\n") }
    val logScrollState = rememberScrollState()

    var installedApps by remember { mutableStateOf<List<MainAppEntry>>(emptyList()) }
    var vaultProfiles by remember { mutableStateOf<List<MainVaultProfile>>(emptyList()) }
    var targetsText by remember { mutableStateOf("") }
    var activeWidgetPkg by remember { mutableStateOf(BuiltinScriptsRepository.DEFAULT_TARGET_PKG) }

    fun appendLog(msg: String) {
        globalLogs += "$msg\n"
        if (globalLogs.length > 25000) {
            globalLogs = globalLogs.takeLast(20000)
        }
    }

    fun openInteractiveConsole(title: String, path: String, autoRun: Boolean = true) {
        val intent = Intent(context, ConsoleTerminalActivity::class.java).apply {
            putExtra(ConsoleTerminalActivity.EXTRA_SCRIPT_TITLE, title)
            putExtra(ConsoleTerminalActivity.EXTRA_SCRIPT_PATH, path)
            putExtra(ConsoleTerminalActivity.EXTRA_AUTO_RUN, autoRun)
        }
        context.startActivity(intent)
    }

    fun openVaultQuickPopup(mode: String) {
        val intent = Intent(context, VaultQuickActivity::class.java).apply {
            putExtra(VaultQuickActivity.EXTRA_MODE, mode)
        }
        context.startActivity(intent)
    }

    fun pinVaultPanelWidget() {
        val ok = VaultWidgetProvider.requestPinVaultWidget(context)
        Toast.makeText(
            context,
            if (ok) "Konfirmasi penyematan Widget Panel Backup & Restore di layar utama"
            else "Tambahkan 'KimTool Backup & Restore' lewat menu Widget HP",
            Toast.LENGTH_LONG
        ).show()
    }

    fun pinMiniBackupWidget() {
        val ok = ScriptWidgetProvider.requestPinScriptWidget(
            context,
            "Backup",
            ScriptWidgetProvider.SPECIAL_PATH_BACKUP
        )
        Toast.makeText(
            context,
            if (ok) "Konfirmasi Widget 1x1 Backup di layar utama"
            else "Tambahkan widget lewat menu Widget HP",
            Toast.LENGTH_LONG
        ).show()
    }

    fun pinMiniRestoreWidget() {
        val ok = ScriptWidgetProvider.requestPinScriptWidget(
            context,
            "Restore",
            ScriptWidgetProvider.SPECIAL_PATH_RESTORE
        )
        Toast.makeText(
            context,
            if (ok) "Konfirmasi Widget 1x1 Restore di layar utama"
            else "Tambahkan widget lewat menu Widget HP",
            Toast.LENGTH_LONG
        ).show()
    }

    fun runLiveShell(title: String, cmd: String, onFinished: (() -> Unit)? = null) {
        appendLog("\n▶ [$title]")
        val cb = object : CallbackList<String>() {
            override fun onAddElement(line: String?) {
                line?.let {
                    val clean = it.replace(Regex("\u001B\\[[;\\d]*[ -/]*[@-~]"), "")
                    appendLog(clean)
                }
            }
        }
        scope.launch(Dispatchers.IO) {
            val res = Shell.cmd(cmd).to(cb).exec()
            withContext(Dispatchers.Main) {
                appendLog("■ Selesai ($title) | Exit: ${res.code}")
                onFinished?.invoke()
            }
        }
    }

    fun loadInstalledApps() {
        scope.launch(Dispatchers.IO) {
            val pm = context.packageManager
            val packages = pm.getInstalledApplications(0)
                .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }
                .map {
                    MainAppEntry(
                        packageName = it.packageName,
                        appName = pm.getApplicationLabel(it).toString()
                    )
                }
                .sortedBy { it.appName.lowercase() }
            withContext(Dispatchers.Main) {
                installedApps = packages
            }
        }
    }

    fun loadVaultProfiles() {
        scope.launch(Dispatchers.IO) {
            val rawRows = Shell.cmd(
                """
                for pkg_dir in /data/adb/sapu_jagat/vaults/*; do
                    [ -d "§pkg_dir" ] || continue
                    P_PKG=§(basename "§pkg_dir")
                    for prof_dir in "§pkg_dir"/*; do
                        [ -d "§prof_dir" ] || continue
                        [ -f "§prof_dir/identity.env" ] || continue
                        P_PROF=§(basename "§prof_dir")
                        P_MOD=§(grep '^NEW_MOD=' "§prof_dir/identity.env" 2>/dev/null | cut -d'"' -f2)
                        P_AID=§(grep '^BACKUP_APP_SSAID=' "§prof_dir/identity.env" 2>/dev/null | cut -d'"' -f2)
                        if [ -s "§prof_dir/internal.tar.gz" ]; then
                            P_SZ=§(du -h "§prof_dir/internal.tar.gz" 2>/dev/null | cut -f1)
                            P_OK="1"
                        else
                            P_SZ="KOSONG"
                            P_OK="0"
                        fi
                        echo "§P_PKG|§P_PROF|§P_MOD|§P_AID|§P_SZ|§P_OK"
                    done
                done
                """.trimIndent().replace("§", "$")
            ).exec().out

            val list = rawRows.mapNotNull { row ->
                val parts = row.split("|")
                if (parts.size >= 6) {
                    MainVaultProfile(
                        packageName = parts[0],
                        profileName = parts[1],
                        deviceModel = parts[2].ifBlank { "Unknown" },
                        androidId = parts[3].ifBlank { "-" },
                        tarSize = parts[4],
                        hasInternalTar = parts[5] == "1"
                    )
                } else null
            }.sortedByDescending { it.profileName }

            val confPkg = BuiltinScriptsRepository.getActiveWidgetTarget()
            val countForConf = list.count { it.packageName == confPkg }

            withContext(Dispatchers.Main) {
                vaultProfiles = list
                activeWidgetPkg = confPkg
                VaultWidgetProvider.updateCachedStateAndRefresh(context, confPkg, countForConf)
            }
        }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val root = Shell.getShell().isRoot
            if (root) {
                BuiltinScriptsRepository.syncToWorkDir()
            }
            val tgt = if (root) BuiltinScriptsRepository.readRootFile("/data/adb/sapu_jagat/targets.txt") else ""
            val wPkg = if (root) BuiltinScriptsRepository.getActiveWidgetTarget() else BuiltinScriptsRepository.DEFAULT_TARGET_PKG
            withContext(Dispatchers.Main) {
                isRooted = root
                targetsText = tgt
                activeWidgetPkg = wPkg
                appendLog(
                    if (root) "[OK] Root Global Mount Namespace aktif & Sapu Jagat v8.5 tersinkronisasi."
                    else "[WARN] Akses Root belum diberikan."
                )
                loadInstalledApps()
                if (root) loadVaultProfiles()
            }
        }
    }

    LaunchedEffect(globalLogs) {
        logScrollState.scrollTo(logScrollState.maxValue)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KtBgPrimary)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            color = KtBgCard,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, KtBorderSubtle)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "KIMTOOL v2.6.0",
                        color = KtAccentGreen,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Text(
                        text = "Sapu Jagat v8.5 • Fixed internal.tar.gz • Vault Widgets",
                        color = KtTextMuted,
                        fontSize = 10.sp
                    )
                }
                Surface(
                    color = if (isRooted == true) Color(0xFF143D24) else Color(0xFF49191E),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (isRooted == true) "ROOT OK" else "NO ROOT",
                        color = if (isRooted == true) KtAccentGreen else Color(0xFFFF7B72),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tabs.forEachIndexed { index, title ->
                val active = selectedTab == index
                Surface(
                    color = if (active) KtAccentGreen else KtBgCard,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (active) KtAccentGreen else KtBorderSubtle),
                    modifier = Modifier.clickable { selectedTab = index }
                ) {
                    Text(
                        text = title,
                        color = if (active) Color.Black else KtTextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when (selectedTab) {
                0 -> {
                    var sapuPkg by remember(activeWidgetPkg) { mutableStateOf(activeWidgetPkg) }
                    var sapuProfile by remember {
                        val ts = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                        mutableStateOf("akun_01_$ts")
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = KtBgCard,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, KtAccentGreen.copy(alpha = 0.5f))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Widget Layar Utama (Backup & Restore)",
                                            color = KtAccentGreen,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                        Text(
                                            text = "Target Widget Aktif: $activeWidgetPkg",
                                            color = KtAccentBlue,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { openVaultQuickPopup(VaultQuickActivity.MODE_BACKUP) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text("Buka Popup", fontSize = 11.sp)
                                    }
                                }

                                Button(
                                    onClick = { pinVaultPanelWidget() },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))
                                ) {
                                    Icon(Icons.Default.Widgets, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Pasang Widget Panel Backup & Restore (3x1)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { pinMiniBackupWidget() },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Widgets, contentDescription = null, modifier = Modifier.size(14.dp), tint = KtAccentGreen)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Widget Backup 1x1", fontSize = 11.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { pinMiniRestoreWidget() },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Widgets, contentDescription = null, modifier = Modifier.size(14.dp), tint = KtAccentBlue)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Widget Restore 1x1", fontSize = 11.sp)
                                    }
                                }
                            }
                        }

                        Surface(color = KtBgCard, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, KtBorderSubtle)) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Sapu Jagat v8.5 - Quick Actions", color = KtAccentGreen, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { openInteractiveConsole("ganti_device.sh", "/data/adb/sapu_jagat/ganti_device.sh", true) },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))
                                    ) {
                                        Text("Ganti HP (Acak)", fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            runLiveShell("List Vault", "sh /data/adb/sapu_jagat/sapu.sh list") {
                                                loadVaultProfiles()
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("List Vault & Tar", fontSize = 12.sp)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { openInteractiveConsole("backup.sh", "/data/adb/sapu_jagat/backup.sh", true) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Terminal backup.sh", fontSize = 11.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { openInteractiveConsole("restore.sh", "/data/adb/sapu_jagat/restore.sh", true) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Terminal restore.sh", fontSize = 11.sp)
                                    }
                                }
                            }
                        }

                        Surface(color = KtBgCard, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, KtBorderSubtle)) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Backup & Restore Snapshot Langsung", color = KtAccentBlue, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                OutlinedTextField(
                                    value = sapuPkg,
                                    onValueChange = { sapuPkg = it },
                                    label = { Text("Package Name Target", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = sapuProfile,
                                        onValueChange = { sapuProfile = it },
                                        label = { Text("Nama Profil Akun", fontSize = 11.sp) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            val nextNum = String.format(Locale.US, "%02d", vaultProfiles.count { it.packageName == sapuPkg } + 1)
                                            val ts = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                                            sapuProfile = "akun_${nextNum}_$ts"
                                        }
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = "Auto Nama", modifier = Modifier.size(16.dp))
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            scope.launch(Dispatchers.IO) {
                                                BuiltinScriptsRepository.setActiveWidgetTarget(sapuPkg)
                                            }
                                            runLiveShell("Sapu Backup", "sh /data/adb/sapu_jagat/sapu.sh backup \"$sapuPkg\" \"$sapuProfile\"") {
                                                loadVaultProfiles()
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))
                                    ) {
                                        Text("Backup (Tar.gz)", fontSize = 11.sp)
                                    }
                                    Button(
                                        onClick = {
                                            runLiveShell("Fast Restore (No Reboot)", "sh /data/adb/sapu_jagat/sapu.sh restore_data \"$sapuPkg\" \"$sapuProfile\"")
                                        },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F6FEB))
                                    ) {
                                        Text("Fast Restore", fontSize = 11.sp)
                                    }
                                    Button(
                                        onClick = {
                                            runLiveShell("Full Restore + Reboot", "sh /data/adb/sapu_jagat/sapu.sh restore \"$sapuPkg\" \"$sapuProfile\"")
                                        },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD29922))
                                    ) {
                                        Text("Full + Reboot", fontSize = 11.sp, color = Color.Black)
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(color = KtBgCard, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, KtBorderSubtle)) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Modular Cleaner v2.3 & Repair", color = KtAccentGreen, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { openInteractiveConsole("crottt_v3_noreboot.sh", "/data/adb/sapu_jagat/crottt_v3_noreboot.sh", true) },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))
                                    ) {
                                        Text("Full Deep Wipe", fontSize = 12.sp)
                                    }
                                    Button(
                                        onClick = { openInteractiveConsole("repair.sh", "/data/adb/sapu_jagat/repair.sh", true) },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDA3633))
                                    ) {
                                        Text("Repair & Reboot", fontSize = 12.sp)
                                    }
                                }

                                Text("Modul Parsial Cleaner:", color = KtTextMuted, fontSize = 11.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = { runLiveShell("Wipe Core & WebView", "sh /data/adb/sapu_jagat/crottt_v3_noreboot.sh core") }, modifier = Modifier.weight(1f)) {
                                        Text("Core/WebView", fontSize = 10.sp)
                                    }
                                    OutlinedButton(onClick = { runLiveShell("Wipe Targets", "sh /data/adb/sapu_jagat/crottt_v3_noreboot.sh targets") }, modifier = Modifier.weight(1f)) {
                                        Text("Targets.txt", fontSize = 10.sp)
                                    }
                                    OutlinedButton(onClick = { runLiveShell("Reset GAID/DRM", "sh /data/adb/sapu_jagat/crottt_v3_noreboot.sh gaid") }, modifier = Modifier.weight(1f)) {
                                        Text("GAID/DRM", fontSize = 10.sp)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = { runLiveShell("Wipe Analytics", "sh /data/adb/sapu_jagat/crottt_v3_noreboot.sh analytics") }, modifier = Modifier.weight(1f)) {
                                        Text("Analytics", fontSize = 10.sp)
                                    }
                                    OutlinedButton(onClick = { runLiveShell("Storage Junk", "sh /data/adb/sapu_jagat/crottt_v3_noreboot.sh storage") }, modifier = Modifier.weight(1f)) {
                                        Text("Hidden Junk", fontSize = 10.sp)
                                    }
                                    OutlinedButton(onClick = { runLiveShell("Flush DNS/Net", "sh /data/adb/sapu_jagat/crottt_v3_noreboot.sh network") }, modifier = Modifier.weight(1f)) {
                                        Text("Network/DNS", fontSize = 10.sp)
                                    }
                                }
                            }
                        }

                        Surface(color = KtBgCard, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, KtBorderSubtle)) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Editor targets.txt", color = KtAccentBlue, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Button(
                                        onClick = {
                                            scope.launch(Dispatchers.IO) {
                                                BuiltinScriptsRepository.writeRootFile("/data/adb/sapu_jagat/targets.txt", targetsText)
                                                withContext(Dispatchers.Main) {
                                                    appendLog("[OK] targets.txt berhasil disimpan.")
                                                    Toast.makeText(context, "targets.txt tersimpan", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Simpan", fontSize = 11.sp)
                                    }
                                }
                                OutlinedTextField(
                                    value = targetsText,
                                    onValueChange = { targetsText = it },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(110.dp),
                                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = KtTextPrimary)
                                )
                            }
                        }
                    }
                }

                2 -> {
                    var customFolder by remember { mutableStateOf("/data/adb/sapu_jagat") }
                    var scannedFiles by remember { mutableStateOf<List<String>>(emptyList()) }

                    fun scanFolder() {
                        scope.launch(Dispatchers.IO) {
                            val out = Shell.cmd("ls -1 \"$customFolder\"/*.sh 2>/dev/null").exec().out
                            val names = out.mapNotNull { it.substringAfterLast('/').takeIf { n -> n.isNotBlank() } }
                            withContext(Dispatchers.Main) {
                                scannedFiles = names
                            }
                        }
                    }

                    LaunchedEffect(customFolder) {
                        scanFolder()
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = customFolder,
                                    onValueChange = { customFolder = it },
                                    label = { Text("Direktori Skrip (.sh)", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(onClick = {
                                    scope.launch(Dispatchers.IO) {
                                        BuiltinScriptsRepository.syncToWorkDir()
                                        scanFolder()
                                    }
                                }) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Scan")
                                }
                            }
                        }

                        items(BuiltinScriptsRepository.allBuiltinScripts) { item ->
                            val fullPath = "/data/adb/sapu_jagat/${item.fileName}"
                            Surface(color = KtBgCard, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, KtBorderSubtle)) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.title, color = KtAccentGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            Text(item.fileName, color = KtAccentBlue, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                                            Text(item.description, color = KtTextMuted, fontSize = 11.sp)
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            IconButton(
                                                onClick = {
                                                    val ok = ScriptWidgetProvider.requestPinScriptWidget(context, item.fileName, fullPath)
                                                    Toast.makeText(
                                                        context,
                                                        if (ok) "Konfirmasi widget ${item.fileName} di layar utama"
                                                        else "Tambahkan lewat menu Widget HP",
                                                        Toast.LENGTH_LONG
                                                    ).show()
                                                }
                                            ) {
                                                Icon(Icons.Default.Widgets, contentDescription = "Pin Widget", tint = KtAccentBlue)
                                            }
                                            IconButton(
                                                onClick = { openInteractiveConsole(item.fileName, fullPath, false) }
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = "Edit Script", tint = Color(0xFFD29922))
                                            }
                                            Button(
                                                onClick = { openInteractiveConsole(item.fileName, fullPath, true) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))
                                            ) {
                                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        val extraFiles = scannedFiles.filter { f -> BuiltinScriptsRepository.allBuiltinScripts.none { it.fileName == f } }
                        items(extraFiles) { file ->
                            val fullPath = "$customFolder/$file"
                            Surface(color = KtBgCard, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, KtBorderSubtle)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(file, color = KtTextPrimary, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        IconButton(onClick = {
                                            ScriptWidgetProvider.requestPinScriptWidget(context, file, fullPath)
                                        }) {
                                            Icon(Icons.Default.Widgets, contentDescription = "Widget", tint = KtAccentBlue)
                                        }
                                        Button(onClick = { openInteractiveConsole(file, fullPath, true) }) {
                                            Text("Console", fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    var searchQuery by remember { mutableStateOf("") }
                    var selectedPkg by remember(activeWidgetPkg) { mutableStateOf(activeWidgetPkg) }
                    var profileTag by remember {
                        val ts = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                        mutableStateOf("akun_01_$ts")
                    }

                    val filteredApps = installedApps.filter {
                        it.appName.contains(searchQuery, ignoreCase = true) ||
                            it.packageName.contains(searchQuery, ignoreCase = true)
                    }

                    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(color = KtBgCard, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, KtBorderSubtle)) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Backup Snapshot (APK + internal.tar.gz)", color = KtAccentGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(
                                            onClick = { pinVaultPanelWidget() },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Icon(Icons.Default.Widgets, contentDescription = null, modifier = Modifier.size(13.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Pin Panel", fontSize = 10.sp)
                                        }
                                        OutlinedButton(
                                            onClick = { pinMiniBackupWidget() },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text("+1x1", fontSize = 10.sp)
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = selectedPkg,
                                    onValueChange = { selectedPkg = it },
                                    label = { Text("Package Aplikasi Target (Otomatis Sinkron ke Widget)", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = profileTag,
                                        onValueChange = { profileTag = it },
                                        label = { Text("Nama Profil Vault", fontSize = 11.sp) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        onClick = {
                                            scope.launch(Dispatchers.IO) {
                                                BuiltinScriptsRepository.setActiveWidgetTarget(selectedPkg)
                                            }
                                            runLiveShell("Backup App + internal.tar.gz", "sh /data/adb/sapu_jagat/sapu.sh backup \"$selectedPkg\" \"$profileTag\"") {
                                                loadVaultProfiles()
                                                val nextNum = String.format(Locale.US, "%02d", vaultProfiles.count { it.packageName == selectedPkg } + 2)
                                                val ts = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                                                profileTag = "akun_${nextNum}_$ts"
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))
                                    ) {
                                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Backup", fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Cari aplikasi terinstal untuk dipilih...", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(filteredApps) { app ->
                                Surface(
                                    color = if (selectedPkg == app.packageName) Color(0xFF1A2B3C) else KtBgCard,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, if (selectedPkg == app.packageName) KtAccentGreen else KtBorderSubtle),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedPkg = app.packageName
                                            val nextNum = String.format(Locale.US, "%02d", vaultProfiles.count { it.packageName == app.packageName } + 1)
                                            val ts = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                                            profileTag = "akun_${nextNum}_$ts"
                                            scope.launch(Dispatchers.IO) {
                                                BuiltinScriptsRepository.setActiveWidgetTarget(app.packageName)
                                                val cnt = BuiltinScriptsRepository.countVaultProfilesForPkg(app.packageName)
                                                withContext(Dispatchers.Main) {
                                                    activeWidgetPkg = app.packageName
                                                    VaultWidgetProvider.updateCachedStateAndRefresh(context, app.packageName, cnt)
                                                }
                                            }
                                        }
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(app.appName, color = KtTextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text(app.packageName, color = KtTextMuted, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                4 -> {
                    var confirmDeleteVaultKey by remember { mutableStateOf<String?>(null) }

                    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Vault Tersimpan (${vaultProfiles.size})", color = KtAccentGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = { pinMiniRestoreWidget() },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.Widgets, contentDescription = null, modifier = Modifier.size(14.dp), tint = KtAccentBlue)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Widget Restore", fontSize = 11.sp)
                                }
                                OutlinedButton(
                                    onClick = { loadVaultProfiles() },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Refresh", fontSize = 11.sp)
                                }
                            }
                        }

                        if (vaultProfiles.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Belum ada profil backup di /data/adb/sapu_jagat/vaults", color = KtTextMuted, fontSize = 12.sp)
                            }
                        } else {
                            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(vaultProfiles) { vp ->
                                    val vKey = "${vp.packageName}/${vp.profileName}"
                                    Surface(color = KtBgCard, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, KtBorderSubtle)) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(vp.profileName, color = KtAccentGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                    Text(vp.packageName, color = KtAccentBlue, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                                                    Text("Model: ${vp.deviceModel} | SSAID: ${vp.androidId}", color = KtTextMuted, fontSize = 10.sp)
                                                }
                                                Surface(
                                                    color = if (vp.hasInternalTar) Color(0xFF143D24) else Color(0xFF49191E),
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = if (vp.hasInternalTar) "TAR: ${vp.tarSize}" else "NO TAR",
                                                        color = if (vp.hasInternalTar) KtAccentGreen else Color(0xFFFF7B72),
                                                        fontFamily = FontFamily.Monospace,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 10.sp,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Button(
                                                    onClick = {
                                                        runLiveShell(
                                                            "Fast Restore (Tanpa Reboot)",
                                                            "sh /data/adb/sapu_jagat/sapu.sh restore_data \"${vp.packageName}\" \"${vp.profileName}\""
                                                        )
                                                    },
                                                    modifier = Modifier.weight(1f),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))
                                                ) {
                                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Fast (No Reboot)", fontSize = 11.sp)
                                                }

                                                Button(
                                                    onClick = {
                                                        runLiveShell(
                                                            "Full Restore + Reboot",
                                                            "sh /data/adb/sapu_jagat/sapu.sh restore \"${vp.packageName}\" \"${vp.profileName}\""
                                                        )
                                                    },
                                                    modifier = Modifier.weight(1f),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F6FEB))
                                                ) {
                                                    Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Full + Reboot", fontSize = 11.sp)
                                                }

                                                if (confirmDeleteVaultKey == vKey) {
                                                    Button(
                                                        onClick = {
                                                            confirmDeleteVaultKey = null
                                                            runLiveShell(
                                                                "Hapus Vault",
                                                                "rm -rf \"/data/adb/sapu_jagat/vaults/${vp.packageName}/${vp.profileName}\""
                                                            ) {
                                                                loadVaultProfiles()
                                                            }
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDA3633))
                                                    ) {
                                                        Text("Ya, Hapus", fontSize = 10.sp)
                                                    }
                                                } else {
                                                    IconButton(
                                                        onClick = { confirmDeleteVaultKey = vKey },
                                                        modifier = Modifier.size(34.dp)
                                                    ) {
                                                        Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = Color(0xFFFF7B72))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                5 -> {
                    val presets = listOf(
                        DevicePreset("Xiaomi", "Redmi Note 8", "ginkgo", "xiaomi/ginkgo/ginkgo:11/RKQ1.201004.002/V12.5.2.0.RCOMIXM:user/release-keys", "RKQ1.201004.002", "30", "2021-10-01"),
                        DevicePreset("Xiaomi", "Redmi Note 10 Pro", "sweet", "Redmi/sweet_global/sweet:12/SKQ1.210908.001/V13.0.14.0.SKFMIXM:user/release-keys", "SKQ1.210908.001", "31", "2022-09-01"),
                        DevicePreset("Xiaomi", "POCO X3 Pro", "vayu", "POCO/vayu_global/vayu:12/SKQ1.211006.001/V13.0.5.0.SJUMIXM:user/release-keys", "SKQ1.211006.001", "31", "2022-08-01"),
                        DevicePreset("Samsung", "SM-A528B", "a52sxq", "samsung/a52sxqxx/a52sxq:13/TP1A.220624.014/A528BXXS4EWH1:user/release-keys", "TP1A.220624.014", "33", "2023-08-01"),
                        DevicePreset("Samsung", "SM-G991B", "o1s", "samsung/o1sxxx/o1s:13/TP1A.220624.014/G991BXXS9EWH3:user/release-keys", "TP1A.220624.014", "33", "2023-08-01"),
                        DevicePreset("OPPO", "CPH2219", "OP4F2F", "OPPO/CPH2219/OP4F2F:11/RP1A.200720.011/1638862598916:user/release-keys", "RP1A.200720.011", "30", "2021-12-05"),
                        DevicePreset("Vivo", "V2050", "PD2061F_EX", "vivo/PD2061F_EX/PD2061F_EX:12/SP1A.210812.003/compiler08121632:user/release-keys", "SP1A.210812.003", "31", "2022-08-01"),
                        DevicePreset("Realme", "RMX3085", "RMX3085L1", "realme/RMX3085/RMX3085L1:12/SP1A.210812.016/Q.202207261745:user/release-keys", "SP1A.210812.016", "31", "2022-07-05")
                    )

                    var spBrand by remember { mutableStateOf(presets[0].brand) }
                    var spModel by remember { mutableStateOf(presets[0].model) }
                    var spDevice by remember { mutableStateOf(presets[0].device) }
                    var spFgr by remember { mutableStateOf(presets[0].fingerprint) }
                    var spBid by remember { mutableStateOf(presets[0].buildId) }
                    var spSpl by remember { mutableStateOf(presets[0].spl) }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            presets.forEach { p ->
                                OutlinedButton(
                                    onClick = {
                                        spBrand = p.brand
                                        spModel = p.model
                                        spDevice = p.device
                                        spFgr = p.fingerprint
                                        spBid = p.buildId
                                        spSpl = p.spl
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(p.model, fontSize = 11.sp)
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = spBrand, onValueChange = { spBrand = it }, label = { Text("Brand", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = spModel, onValueChange = { spModel = it }, label = { Text("Model", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = spDevice, onValueChange = { spDevice = it }, label = { Text("Device", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = spBid, onValueChange = { spBid = it }, label = { Text("Build ID", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = spSpl, onValueChange = { spSpl = it }, label = { Text("SPL", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(value = spFgr, onValueChange = { spFgr = it }, label = { Text("Fingerprint", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val cmd = """
                                        RP="resetprop"
                                        [ -f /data/adb/ap/bin/resetprop ] && RP="/data/adb/ap/bin/resetprop"
                                        [ -f /data/adb/ksu/bin/resetprop ] && RP="/data/adb/ksu/bin/resetprop"
                                        §RP -n ro.product.brand "$spBrand"
                                        §RP -n ro.product.manufacturer "$spBrand"
                                        §RP -n ro.product.model "$spModel"
                                        §RP -n ro.product.device "$spDevice"
                                        §RP -n ro.product.name "$spDevice"
                                        §RP -n ro.build.fingerprint "$spFgr"
                                        §RP -n ro.build.id "$spBid"
                                        §RP -n ro.build.version.security_patch "$spSpl"
                                        settings put global device_name "$spModel"
                                        echo "[OK] Spoof Live diterapkan: $spModel ($spBrand)"
                                    """.trimIndent().replace("§", "$")
                                    runLiveShell("Apply Live Spoof", cmd)
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F6FEB))
                            ) {
                                Text("Terapkan Live", fontSize = 12.sp)
                            }
                            Button(
                                onClick = {
                                    openInteractiveConsole("ganti_device.sh", "/data/adb/sapu_jagat/ganti_device.sh", true)
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))
                            ) {
                                Text("Acak & Reboot", fontSize = 12.sp)
                            }
                        }
                    }
                }

                6 -> {
                    var targetUrl by remember { mutableStateOf("https://www.google.com") }
                    var loopCount by remember { mutableStateOf("5") }
                    var delaySec by remember { mutableStateOf("6") }
                    var useExternalBrowser by remember { mutableStateOf(false) }
                    var isVisiting by remember { mutableStateOf(false) }
                    var activeWebUrl by remember { mutableStateOf<String?>(null) }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = targetUrl,
                            onValueChange = { targetUrl = it },
                            label = { Text("URL Target Auto Visit", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = loopCount,
                                onValueChange = { loopCount = it },
                                label = { Text("Jumlah Loop", fontSize = 11.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = delaySec,
                                onValueChange = { delaySec = it },
                                label = { Text("Jeda (Detik)", fontSize = 11.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Switch(checked = useExternalBrowser, onCheckedChange = { useExternalBrowser = it })
                            Text("Gunakan Browser Eksternal (Intent)", color = KtTextPrimary, fontSize = 12.sp)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    if (isVisiting) return@Button
                                    isVisiting = true
                                    val total = loopCount.toIntOrNull() ?: 3
                                    val waitMs = (delaySec.toLongOrNull() ?: 5L) * 1000L
                                    scope.launch {
                                        for (i in 1..total) {
                                            if (!isVisiting) break
                                            val sep = if (targetUrl.contains("?")) "&" else "?"
                                            val finalUrl = "$targetUrl${sep}_t=${System.currentTimeMillis()}_${Random.nextInt(1000, 9999)}"
                                            appendLog("[VISIT $i/$total] Membuka: $finalUrl")
                                            if (useExternalBrowser) {
                                                try {
                                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(finalUrl))
                                                    context.startActivity(intent)
                                                } catch (e: Exception) {
                                                    appendLog("[ERR] ${e.message}")
                                                }
                                            } else {
                                                activeWebUrl = finalUrl
                                            }
                                            delay(waitMs)
                                        }
                                        isVisiting = false
                                        appendLog("[SELESAI] Auto Visit selesai.")
                                    }
                                },
                                enabled = !isVisiting,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))
                            ) {
                                Text("Mulai Visit", fontSize = 12.sp)
                            }

                            Button(
                                onClick = {
                                    isVisiting = false
                                    activeWebUrl = null
                                    appendLog("[STOP] Auto Visit dihentikan.")
                                },
                                enabled = isVisiting,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDA3633))
                            ) {
                                Text("Stop", fontSize = 12.sp)
                            }
                        }

                        if (!useExternalBrowser && activeWebUrl != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(120.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, KtBorderSubtle, RoundedCornerShape(10.dp))
                            ) {
                                AndroidView(
                                    factory = { ctx ->
                                        WebView(ctx).apply {
                                            settings.javaScriptEnabled = true
                                            settings.domStorageEnabled = true
                                            webViewClient = WebViewClient()
                                            loadUrl(activeWebUrl ?: targetUrl)
                                        }
                                    },
                                    update = { webView ->
                                        activeWebUrl?.let { webView.loadUrl(it) }
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color = Color(0xFF05080B),
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, KtBorderSubtle),
            modifier = Modifier
                .fillMaxWidth()
                .height(125.dp)
        ) {
            Column(modifier = Modifier.padding(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("OUTPUT LOG", color = KtTextMuted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    Text(
                        text = "CLEAR",
                        color = KtAccentBlue,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        modifier = Modifier.clickable { globalLogs = "" }
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(logScrollState)
                ) {
                    Text(
                        text = globalLogs,
                        color = KtAccentGreen,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 14.sp
                    )
                }
            }
        }
    }
}