package com.example.scriptrunner

import android.content.Intent
import android.content.pm.ApplicationInfo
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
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
import com.topjohnwu.superuser.CallbackList
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val KtBgPrimary = Color(0xFF090D12)
val KtBgCard = Color(0xFF131922)
val KtBorderSubtle = Color(0xFF263241)
val KtAccentGreen = Color(0xFF00E676)
val KtAccentBlue = Color(0xFF58A6FF)
val KtTextPrimary = Color(0xFFE6EDF3)
val KtTextMuted = Color(0xFF8B949E)

data class AppEntry(val packageName: String, val appName: String)

data class VaultProfileEntry(
    val packageName: String,
    val profileName: String,
    val deviceModel: String,
    val androidId: String,
    val tarSize: String,
    val hasInternalTar: Boolean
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
        } catch (_: Exception) {}
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize(), color = KtBgPrimary) {
                    KimToolAppV27()
                }
            }
        }
    }
}

@Composable
fun KimToolAppV27() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isRooted by remember { mutableStateOf<Boolean?>(null) }
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Backup", "Restore", "Cleaner", "Spoofer", "Visit", "Terminal")

    var installedApps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var vaultProfiles by remember { mutableStateOf<List<VaultProfileEntry>>(emptyList()) }
    var targetsText by remember { mutableStateOf("") }
    var activeWidgetPkg by remember { mutableStateOf(BuiltinScriptsRepository.DEFAULT_TARGET_PKG) }
    var onlineTxtFiles by remember { mutableStateOf<List<String>>(emptyList()) }

    var isCommandBusy by remember { mutableStateOf(false) }
    var lastActionBadge by remember { mutableStateOf("Siap") }
    var terminalOutput by remember { mutableStateOf("KimTool v2.7.0 Full Terminal siap.\n") }
    var terminalCmdInput by remember { mutableStateOf("") }
    val termScroll = rememberScrollState()

    fun appendTerm(msg: String) {
        val clean = msg.replace(Regex("\u001B\\[[;\\d]*[ -/]*[@-~]"), "")
        terminalOutput += "$clean\n"
        if (terminalOutput.length > 24000) terminalOutput = terminalOutput.takeLast(18000)
    }

    fun openConsoleScript(title: String, path: String, autoRun: Boolean = true, freeShell: Boolean = false) {
        context.startActivity(Intent(context, ConsoleTerminalActivity::class.java).apply {
            putExtra(ConsoleTerminalActivity.EXTRA_SCRIPT_TITLE, title)
            putExtra(ConsoleTerminalActivity.EXTRA_SCRIPT_PATH, path)
            putExtra(ConsoleTerminalActivity.EXTRA_AUTO_RUN, autoRun)
            putExtra(ConsoleTerminalActivity.EXTRA_FREE_SHELL, freeShell)
        })
    }

    fun pin1x1TabWidget(title: String, path: String) {
        val ok = ScriptWidgetProvider.requestPinScriptWidget(context, title, path)
        Toast.makeText(
            context,
            if (ok) "Konfirmasi pemasangan Widget '$title' di layar utama" else "Tambahkan Widget 1x1 lewat menu Widget HP",
            Toast.LENGTH_SHORT
        ).show()
    }

    fun execRootToTerminal(label: String, cmd: String, switchTabToTerminal: Boolean = false, onDone: (() -> Unit)? = null) {
        isCommandBusy = true
        lastActionBadge = "Proses: $label..."
        if (switchTabToTerminal) selectedTab = 5
        appendTerm("\n▶ [$label]\n$ $cmd")
        val cb = object : CallbackList<String>() {
            override fun onAddElement(line: String?) { line?.let { appendTerm(it) } }
        }
        scope.launch(Dispatchers.IO) {
            val res = Shell.cmd(cmd).to(cb).exec()
            withContext(Dispatchers.Main) {
                appendTerm("■ Selesai ($label) | Exit: ${res.code}")
                isCommandBusy = false
                lastActionBadge = "$label (${if (res.code == 0) "OK" else "Exit ${res.code}"})"
                Toast.makeText(context, lastActionBadge, Toast.LENGTH_SHORT).show()
                onDone?.invoke()
            }
        }
    }

    fun refreshVaultAndApps() {
        scope.launch(Dispatchers.IO) {
            val pm = context.packageManager
            val apps = pm.getInstalledApplications(0)
                .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }
                .map { AppEntry(it.packageName, pm.getApplicationLabel(it).toString()) }
                .sortedBy { it.appName.lowercase() }

            val rows = Shell.cmd(
                """
                for pkg_dir in /data/adb/sapu_jagat/vaults/*; do
                    [ -d "§pkg_dir" ] || continue
                    P_PKG=§(basename "§pkg_dir")
                    for prof_dir in "§pkg_dir"/*; do
                        [ -d "§prof_dir" ] || continue
                        [ -f "§prof_dir/identity.env" ] || continue
                        P_PROF=§(basename "§prof_dir")
                        P_DEV=§(grep '^NEW_MOD=' "§prof_dir/identity.env" 2>/dev/null | cut -d'"' -f2)
                        P_AID=§(grep '^BACKUP_APP_SSAID=' "§prof_dir/identity.env" 2>/dev/null | cut -d'"' -f2)
                        if [ -s "§prof_dir/internal.tar.gz" ]; then
                            P_SZ=§(du -h "§prof_dir/internal.tar.gz" 2>/dev/null | cut -f1)
                            P_OK="1"
                        else
                            P_SZ="KOSONG"
                            P_OK="0"
                        fi
                        echo "§P_PKG|§P_PROF|§P_DEV|§P_AID|§P_SZ|§P_OK"
                    done
                done
                """.trimIndent().replace("§", "$")
            ).exec().out

            val parsed = rows.mapNotNull { r ->
                val p = r.split("|")
                if (p.size >= 6) VaultProfileEntry(p[0], p[1], p[2].ifBlank { "Unknown" }, p[3].ifBlank { "-" }, p[4], p[5] == "1") else null
            }.sortedByDescending { it.profileName }

            val curTarget = BuiltinScriptsRepository.getActiveWidgetTarget()
            val cands = BuiltinScriptsRepository.getTargetCandidates(apps.map { it.packageName })
            val savedOnline = BuiltinScriptsRepository.listOnlineTxtFiles()
            VaultWidgetProvider.syncCandidatesToPrefs(context, cands)
            VaultWidgetProvider.updateCachedStateAndRefresh(context, curTarget, parsed.count { it.packageName == curTarget })

            withContext(Dispatchers.Main) {
                installedApps = apps
                vaultProfiles = parsed
                activeWidgetPkg = curTarget
                onlineTxtFiles = savedOnline
            }
        }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val root = Shell.getShell().isRoot
            if (root) BuiltinScriptsRepository.syncToWorkDir()
            val tgt = if (root) BuiltinScriptsRepository.readRootFile("/data/adb/sapu_jagat/targets.txt") else ""
            withContext(Dispatchers.Main) {
                isRooted = root
                targetsText = tgt
                appendTerm(if (root) "[OK] Root aktif (Global Mount Namespace)." else "[WARN] Belum ada akses Root.")
                if (root) refreshVaultAndApps()
            }
        }
    }

    LaunchedEffect(terminalOutput, selectedTab) {
        if (selectedTab == 5) {
            termScroll.scrollTo(termScroll.maxValue)
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(KtBgPrimary).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Header Status Bar
        Surface(color = KtBgCard, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, KtBorderSubtle)) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("KIMTOOL v2.7.0", color = KtAccentGreen, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Status: $lastActionBadge", color = KtTextMuted, fontSize = 10.sp, maxLines = 1)
                }
                Surface(
                    color = if (isRooted == true) Color(0xFF143D24) else Color(0xFF49191E),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.clickable { selectedTab = 5 }
                ) {
                    Text(
                        text = if (isRooted == true) "ROOT OK" else "NO ROOT",
                        color = if (isRooted == true) KtAccentGreen else Color(0xFFFF7B72),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Navigasi 6 Tab
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            tabs.forEachIndexed { i, title ->
                val active = selectedTab == i
                Surface(
                    color = if (active) KtAccentGreen else KtBgCard,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (active) KtAccentGreen else KtBorderSubtle),
                    modifier = Modifier.clickable { selectedTab = i }
                ) {
                    Text(title, color = if (active) Color.Black else KtTextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (selectedTab) {
                // ==========================================================
                // TAB 0: BACKUP (PIN WIDGET 3x1 & 1x1 + PILIH NAMA DEFAULT/CUSTOM)
                // ==========================================================
                0 -> {
                    var searchQuery by remember { mutableStateOf("") }
                    var selectedPkg by remember(activeWidgetPkg) { mutableStateOf(activeWidgetPkg) }
                    var profileTag by remember {
                        val ts = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                        mutableStateOf("akun_01_$ts")
                    }

                    val filteredApps = remember(installedApps, searchQuery) {
                        if (searchQuery.isBlank()) installedApps
                        else installedApps.filter {
                            it.appName.contains(searchQuery, ignoreCase = true) ||
                                it.packageName.contains(searchQuery, ignoreCase = true)
                        }
                    }

                    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(color = KtBgCard, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, KtBorderSubtle)) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Backup Snapshot (APK + internal.tar.gz)", color = KtAccentGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text("Ganti target langsung di widget dgn tombol ◀ ▶", color = KtTextMuted, fontSize = 10.sp)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        OutlinedButton(
                                            onClick = { pin1x1TabWidget("Backup", ScriptWidgetProvider.SPECIAL_PATH_BACKUP) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text("+1x1", fontSize = 10.sp)
                                        }
                                        Button(
                                            onClick = {
                                                val ok = VaultWidgetProvider.requestPinVaultWidget(context)
                                                Toast.makeText(context, if (ok) "Konfirmasi Widget 3x1 di layar utama" else "Tambahkan lewat menu Widget HP", Toast.LENGTH_SHORT).show()
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(13.dp))
                                            Spacer(Modifier.width(2.dp))
                                            Text("Widget 3x1", fontSize = 10.sp)
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = selectedPkg,
                                    onValueChange = { selectedPkg = it },
                                    label = { Text("Package Aplikasi Target", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = profileTag,
                                        onValueChange = { profileTag = it },
                                        label = { Text("Nama Profil (Kosongkan = Default)", fontSize = 11.sp) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        onClick = {
                                            scope.launch(Dispatchers.IO) { BuiltinScriptsRepository.setActiveWidgetTarget(selectedPkg) }
                                            if (profileTag.isBlank()) {
                                                openConsoleScript("Backup Snapshot", "/data/adb/sapu_jagat/backup.sh", true)
                                            } else {
                                                execRootToTerminal("Backup $selectedPkg", "sh /data/adb/sapu_jagat/sapu.sh backup \"$selectedPkg\" \"$profileTag\"") {
                                                    refreshVaultAndApps()
                                                    val nextNum = String.format(Locale.US, "%02d", vaultProfiles.count { it.packageName == selectedPkg } + 2)
                                                    val ts = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                                                    profileTag = "akun_${nextNum}_$ts"
                                                }
                                            }
                                        },
                                        enabled = !isCommandBusy,
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Backup", fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Cari aplikasi terinstal...", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(filteredApps, key = { it.packageName }) { app ->
                                val isSel = selectedPkg == app.packageName
                                Surface(
                                    color = if (isSel) Color(0xFF1A2B3C) else KtBgCard,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, if (isSel) KtAccentGreen else KtBorderSubtle),
                                    modifier = Modifier.fillMaxWidth().clickable {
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

                // ==========================================================
                // TAB 1: RESTORE (PIN WIDGET 1x1 + DAFTAR PROFIL VAULT)
                // ==========================================================
                1 -> {
                    var confirmDeleteVaultKey by remember { mutableStateOf<String?>(null) }

                    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Vault Tersimpan (${vaultProfiles.size})", color = KtAccentGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = { pin1x1TabWidget("Restore", ScriptWidgetProvider.SPECIAL_PATH_RESTORE) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp), tint = KtAccentBlue)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Widget 1x1", fontSize = 11.sp)
                                }
                                OutlinedButton(
                                    onClick = { refreshVaultAndApps() },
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
                                items(vaultProfiles, key = { "${it.packageName}/${it.profileName}" }) { vp ->
                                    val vKey = "${vp.packageName}/${vp.profileName}"
                                    Surface(color = KtBgCard, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, KtBorderSubtle)) {
                                        Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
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

                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Button(
                                                    onClick = {
                                                        execRootToTerminal("Fast Restore ${vp.profileName}", "sh /data/adb/sapu_jagat/sapu.sh restore_data \"${vp.packageName}\" \"${vp.profileName}\"")
                                                    },
                                                    enabled = !isCommandBusy,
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
                                                        execRootToTerminal("Full Restore ${vp.profileName}", "sh /data/adb/sapu_jagat/sapu.sh restore \"${vp.packageName}\" \"${vp.profileName}\"", switchTabToTerminal = true)
                                                    },
                                                    enabled = !isCommandBusy,
                                                    modifier = Modifier.weight(1f),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F6FEB))
                                                ) {
                                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Full + Reboot", fontSize = 11.sp)
                                                }

                                                if (confirmDeleteVaultKey == vKey) {
                                                    Button(
                                                        onClick = {
                                                            confirmDeleteVaultKey = null
                                                            execRootToTerminal("Hapus ${vp.profileName}", "rm -rf \"/data/adb/sapu_jagat/vaults/${vp.packageName}/${vp.profileName}\"") {
                                                                refreshVaultAndApps()
                                                            }
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDA3633))
                                                    ) {
                                                        Text("Ya", fontSize = 10.sp)
                                                    }
                                                } else {
                                                    IconButton(onClick = { confirmDeleteVaultKey = vKey }, modifier = Modifier.size(34.dp)) {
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

                // ==========================================================
                // TAB 2: CLEANER (PIN WIDGET 1x1 + MENU TERMINAL 1-9 + PENJELASAN)
                // ==========================================================
                2 -> {
                    val cleanerOptions = remember {
                        listOf(
                            Triple("1. Full Deep Clean", "1", "Menjalankan seluruh pembersihan sekaligus (Google Core, Targets, GAID, Cache, Junk, & DNS) tanpa reboot."),
                            Triple("2. Core Google & WebView", "2", "Menghapus data & cookie WebView, Chrome, Browser, Play Store, serta layanan Google (GMS/GSF) agar jejak sesi web bersih."),
                            Triple("3. Aplikasi di targets.txt", "3", "Menghapus seluruh data login, cache, dan folder Android/data khusus aplikasi yang tertulis di daftar targets.txt."),
                            Triple("4. Reset GAID, SSAID & DRM", "4", "Mereset ID Iklan Google (Advertising ID), Android ID (SSAID), dan ID perangkat MediaDrm agar terdeteksi sebagai perangkat baru."),
                            Triple("5. Lokasi & Telemetry Analytics", "5", "Membersihkan cache titik lokasi Fused Location serta database pelacak analitik bawaan ROM (MIUI/ColorOS/Transsion)."),
                            Triple("6. Cache Sistem & Log Crash", "6", "Menghapus dalvik-cache, /data/cache, log error sistem (ANR/tombstones), dan file sementara di /data/local/tmp."),
                            Triple("7. Sampah Memori Internal", "7", "Menghapus folder sampah tersembunyi, LOST.DIR, sisa cache iklan, dan folder kosong di penyimpanan internal."),
                            Triple("8. Reset Jaringan & Flush DNS", "8", "Menghapus riwayat lease IP DHCP dan melakukan flush cache DNS resolver WiFi maupun data seluler."),
                            Triple("9. Quick Repair & Reboot", "9", "Membersihkan cache seluruh aplikasi, WebView, dan Dalvik/ART cache lalu otomatis me-reboot HP dalam 3 detik.")
                        )
                    }

                    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(color = KtBgCard, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, KtBorderSubtle)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Widget Cleaner (List 1-9 Terminal)", color = KtAccentGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text("Tampilkan daftar 1-9 + penjelasan di Terminal", color = KtTextMuted, fontSize = 10.sp)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = { openConsoleScript("Cleaner Modular (1-9)", "/data/adb/sapu_jagat/cleaner_menu.sh", true) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text("Buka List", fontSize = 10.sp)
                                    }
                                    Button(
                                        onClick = { pin1x1TabWidget("Cleaner", "/data/adb/sapu_jagat/cleaner_menu.sh") },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(13.dp))
                                        Spacer(Modifier.width(2.dp))
                                        Text("Widget 1x1", fontSize = 10.sp)
                                    }
                                }
                            }
                        }

                        cleanerOptions.forEach { (title, mode, desc) ->
                            Surface(color = KtBgCard, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, KtBorderSubtle)) {
                                Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(title, color = if (mode == "9") Color(0xFFFF7B72) else KtAccentGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text(desc, color = KtTextMuted, fontSize = 11.sp, lineHeight = 14.sp)
                                    }
                                    Button(
                                        onClick = {
                                            if (mode == "9") openConsoleScript("repair.sh", "/data/adb/sapu_jagat/repair.sh", true)
                                            else execRootToTerminal(title, "sh /data/adb/sapu_jagat/crottt_v3_noreboot.sh $mode")
                                        },
                                        enabled = !isCommandBusy,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = if (mode == "9") Color(0xFFDA3633) else Color(0xFF238636))
                                    ) {
                                        Text("Jalankan", fontSize = 11.sp)
                                    }
                                }
                            }
                        }

                        Surface(color = KtBgCard, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, KtBorderSubtle)) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Daftar Target (targets.txt)", color = KtAccentBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text("Juga dipakai sebagai daftar putar tombol ◀ ▶ pada Widget", color = KtTextMuted, fontSize = 10.sp)
                                    }
                                    Button(onClick = {
                                        scope.launch(Dispatchers.IO) {
                                            BuiltinScriptsRepository.writeRootFile("/data/adb/sapu_jagat/targets.txt", targetsText)
                                            refreshVaultAndApps()
                                            withContext(Dispatchers.Main) { Toast.makeText(context, "targets.txt disimpan", Toast.LENGTH_SHORT).show() }
                                        }
                                    }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Simpan", fontSize = 11.sp)
                                    }
                                }
                                OutlinedTextField(
                                    value = targetsText,
                                    onValueChange = { targetsText = it },
                                    modifier = Modifier.fillMaxWidth().height(100.dp),
                                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = KtTextPrimary)
                                )
                            }
                        }
                    }
                }

                // ==========================================================
                // TAB 3: SPOOFER (PIN WIDGET 1x1 + LIST 36 HP TERMINAL)
                // ==========================================================
                3 -> {
                    val presets = BuiltinScriptsRepository.spooferPresets
                    var brandFilter by remember { mutableStateOf("Semua") }
                    val brands = remember { listOf("Semua") + presets.map { it.brand }.distinct() }
                    val filteredPresets = remember(brandFilter) {
                        if (brandFilter == "Semua") presets else presets.filter { it.brand == brandFilter }
                    }

                    var spBrand by remember { mutableStateOf(presets[0].brand) }
                    var spModel by remember { mutableStateOf(presets[0].model) }
                    var spDevice by remember { mutableStateOf(presets[0].device) }
                    var spFgr by remember { mutableStateOf(presets[0].fingerprint) }
                    var spBid by remember { mutableStateOf(presets[0].buildId) }
                    var spSpl by remember { mutableStateOf(presets[0].spl) }

                    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(color = KtBgCard, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, KtBorderSubtle)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Widget Spoofer (List 36 HP Terminal)", color = KtAccentGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text("Pilih nomor HP dulu di Terminal (Live / Reboot)", color = KtTextMuted, fontSize = 10.sp)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = { openConsoleScript("Spoofer 36 HP", "/data/adb/sapu_jagat/spoofer_menu.sh", true) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text("Buka List", fontSize = 10.sp)
                                    }
                                    Button(
                                        onClick = { pin1x1TabWidget("Spoofer", "/data/adb/sapu_jagat/spoofer_menu.sh") },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(13.dp))
                                        Spacer(Modifier.width(2.dp))
                                        Text("Widget 1x1", fontSize = 10.sp)
                                    }
                                }
                            }
                        }

                        Text("Filter Merek (${presets.size} Tipe Device):", color = KtTextMuted, fontSize = 11.sp)
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            brands.forEach { b ->
                                val sel = brandFilter == b
                                Surface(
                                    color = if (sel) KtAccentBlue else KtBgCard,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, if (sel) KtAccentBlue else KtBorderSubtle),
                                    modifier = Modifier.clickable { brandFilter = b }
                                ) {
                                    Text(b, color = if (sel) Color.Black else KtTextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                                }
                            }
                        }

                        LazyColumn(modifier = Modifier.height(185.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(filteredPresets, key = { "${it.brand}_${it.model}_${it.device}" }) { item ->
                                val isSel = spModel == item.model && spDevice == item.device
                                Surface(
                                    color = if (isSel) Color(0xFF1A2B3C) else KtBgCard,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, if (isSel) KtAccentGreen else KtBorderSubtle),
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        spBrand = item.brand
                                        spModel = item.model
                                        spDevice = item.device
                                        spFgr = item.fingerprint
                                        spBid = item.buildId
                                        spSpl = item.spl
                                    }
                                ) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${item.brand} • ${item.model}", color = KtTextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            Text("Codename: ${item.device} | SDK ${item.sdk} | SPL ${item.spl}", color = KtTextMuted, fontSize = 10.sp)
                                        }
                                        if (isSel) Text("AKTIF", color = KtAccentGreen, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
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
                            Button(onClick = {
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
                                execRootToTerminal("Spoof Live $spModel", cmd)
                            }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F6FEB))) {
                                Text("Terapkan Live", fontSize = 12.sp)
                            }
                            Button(onClick = { openConsoleScript("Spoofer 36 HP", "/data/adb/sapu_jagat/spoofer_menu.sh", true) }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))) {
                                Text("Menu 36 HP Terminal", fontSize = 12.sp)
                            }
                        }
                    }
                }

                // ==========================================================
                // TAB 4: VISIT (PIN WIDGET 1x1 + SEARCH ONLINE & IMPOR TXT)
                // ==========================================================
                4 -> {
                    var keyword by remember { mutableStateOf("berita teknologi") }
                    var linkListText by remember { mutableStateOf("https://www.google.com\nhttps://id.wikipedia.org") }
                    var delaySec by remember { mutableStateOf("5") }
                    var isSearching by remember { mutableStateOf(false) }
                    var isVisiting by remember { mutableStateOf(false) }
                    var visitProgress by remember { mutableStateOf("") }

                    val txtPickerLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.GetContent()
                    ) { uri: Uri? ->
                        if (uri != null) {
                            scope.launch(Dispatchers.IO) {
                                try {
                                    val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                                    val extracted = Regex("https?://[^\\s\"'<>]+").findAll(raw).map { it.value.trim() }.distinct().toList()
                                    val finalContent = if (extracted.isNotEmpty()) extracted.joinToString("\n") else raw.trim()
                                    withContext(Dispatchers.Main) {
                                        if (finalContent.isNotBlank()) {
                                            linkListText = finalContent
                                            Toast.makeText(context, "Berhasil impor ${extracted.size.coerceAtLeast(1)} baris dari TXT!", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                } catch (e: Exception) {
                                    withContext(Dispatchers.Main) {
                                        Toast.makeText(context, "Gagal membaca file TXT: ${e.message}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        }
                    }

                    fun searchAndSaveOnlineTxt(q: String) {
                        if (q.isBlank() || isSearching) return
                        isSearching = true
                        scope.launch(Dispatchers.IO) {
                            val collected = linkedSetOf<String>()
                            try {
                                val enc = URLEncoder.encode(q.trim(), "UTF-8")
                                try {
                                    val rssConn = (URL("https://www.bing.com/search?q=$enc&format=rss").openConnection() as HttpURLConnection).apply {
                                        connectTimeout = 8000
                                        readTimeout = 8000
                                        setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) KimTool/2.7")
                                    }
                                    val rssXml = rssConn.inputStream.bufferedReader().use { it.readText() }
                                    rssConn.disconnect()
                                    Regex("<link>(https?://[^<]+)</link>").findAll(rssXml).forEach { m ->
                                        val u = m.groupValues[1].trim()
                                        if (!u.contains("bing.com/search")) collected.add(u)
                                    }
                                } catch (_: Exception) {}

                                for (lang in listOf("id", "en")) {
                                    try {
                                        val wikiUrl = "https://$lang.wikipedia.org/w/api.php?action=opensearch&search=$enc&limit=12&namespace=0&format=json"
                                        val conn = (URL(wikiUrl).openConnection() as HttpURLConnection).apply {
                                            connectTimeout = 8000
                                            readTimeout = 8000
                                            setRequestProperty("User-Agent", "KimTool/2.7")
                                        }
                                        val body = conn.inputStream.bufferedReader().use { it.readText() }
                                        conn.disconnect()
                                        val arr = JSONArray(body)
                                        if (arr.length() >= 4) {
                                            val urlsArr = arr.getJSONArray(3)
                                            for (i in 0 until urlsArr.length()) {
                                                val u = urlsArr.optString(i)
                                                if (u.startsWith("http")) collected.add(u)
                                            }
                                        }
                                    } catch (_: Exception) {}
                                }

                                val slug = q.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "online" }
                                val savePath = "${BuiltinScriptsRepository.ONLINE_TXT_DIR}/online_${slug}.txt"
                                if (collected.isNotEmpty()) {
                                    val joined = collected.joinToString("\n")
                                    BuiltinScriptsRepository.writeRootFile(savePath, joined)
                                }
                                val updatedFiles = BuiltinScriptsRepository.listOnlineTxtFiles()

                                withContext(Dispatchers.Main) {
                                    onlineTxtFiles = updatedFiles
                                    if (collected.isNotEmpty()) {
                                        linkListText = collected.joinToString("\n")
                                        Toast.makeText(context, "Ditemukan ${collected.size} link & disimpan ke online_${slug}.txt!", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "Tidak ditemukan link untuk kosakata '$q'", Toast.LENGTH_SHORT).show()
                                    }
                                    isSearching = false
                                }
                            } catch (e: Exception) {
                                withContext(Dispatchers.Main) {
                                    Toast.makeText(context, "Error pencarian online: ${e.message}", Toast.LENGTH_SHORT).show()
                                    isSearching = false
                                }
                            }
                        }
                    }

                    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(color = KtBgCard, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, KtBorderSubtle)) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Auto Visit (Online Search + File TXT)", color = KtAccentGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Button(
                                        onClick = { pin1x1TabWidget("Auto Visit", ScriptWidgetProvider.SPECIAL_PATH_VISIT) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(13.dp))
                                        Spacer(Modifier.width(2.dp))
                                        Text("Widget 1x1", fontSize = 10.sp)
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = keyword,
                                        onValueChange = { keyword = it },
                                        label = { Text("Kosakata (misal: kuliner, kripto, game)", fontSize = 11.sp) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        onClick = { searchAndSaveOnlineTxt(keyword) },
                                        enabled = !isSearching,
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F6FEB))
                                    ) {
                                        Text(if (isSearching) "Cari..." else "Cari & Simpan", fontSize = 11.sp)
                                    }
                                }

                                if (onlineTxtFiles.isNotEmpty()) {
                                    Text("Opsi List TXT Online Tersimpan (Klik untuk muat):", color = KtAccentBlue, fontSize = 11.sp)
                                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        onlineTxtFiles.forEach { filePath ->
                                            val shortName = filePath.substringAfterLast('/')
                                            OutlinedButton(
                                                onClick = {
                                                    scope.launch(Dispatchers.IO) {
                                                        val txt = BuiltinScriptsRepository.readRootFile(filePath)
                                                        withContext(Dispatchers.Main) {
                                                            if (txt.isNotBlank()) {
                                                                linkListText = txt
                                                                Toast.makeText(context, "Dimuat: $shortName", Toast.LENGTH_SHORT).show()
                                                            }
                                                        }
                                                    }
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text(shortName, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                            }
                                        }
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(
                                        onClick = { txtPickerLauncher.launch("text/*") },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))
                                    ) {
                                        Text("Impor File List .TXT", fontSize = 11.sp)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val slug = keyword.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "custom" }
                                            val path = "${BuiltinScriptsRepository.ONLINE_TXT_DIR}/online_${slug}.txt"
                                            scope.launch(Dispatchers.IO) {
                                                BuiltinScriptsRepository.writeRootFile(path, linkListText)
                                                val updated = BuiltinScriptsRepository.listOnlineTxtFiles()
                                                withContext(Dispatchers.Main) {
                                                    onlineTxtFiles = updated
                                                    Toast.makeText(context, "Disimpan ke opsi online_${slug}.txt", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Simpan ke Opsi TXT", fontSize = 11.sp)
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = linkListText,
                            onValueChange = { linkListText = it },
                            label = { Text("Daftar Link Visit (1 URL per baris)", fontSize = 11.sp) },
                            modifier = Modifier.fillMaxWidth().height(130.dp),
                            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = KtTextPrimary)
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = delaySec,
                                onValueChange = { delaySec = it },
                                label = { Text("Jeda Antar Link (Detik)", fontSize = 11.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            if (visitProgress.isNotBlank()) {
                                Text(visitProgress, color = KtAccentGreen, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    if (isVisiting) return@Button
                                    val urls = linkListText.lines().map { it.trim() }.filter { it.startsWith("http://") || it.startsWith("https://") }
                                    if (urls.isEmpty()) {
                                        Toast.makeText(context, "Masukkan minimal 1 URL http/https!", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    isVisiting = true
                                    val waitMs = ((delaySec.toLongOrNull() ?: 5L).coerceAtLeast(1L)) * 1000L
                                    scope.launch {
                                        urls.forEachIndexed { idx, u ->
                                            if (!isVisiting) return@forEachIndexed
                                            visitProgress = "Visit ${idx + 1}/${urls.size}"
                                            appendTerm("[VISIT ${idx + 1}/${urls.size}] External Browser -> $u")
                                            try {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)).apply {
                                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                })
                                            } catch (e: Exception) {
                                                appendTerm("[ERR] ${e.message}")
                                            }
                                            delay(waitMs)
                                        }
                                        isVisiting = false
                                        visitProgress = "Selesai"
                                    }
                                },
                                enabled = !isVisiting,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))
                            ) {
                                Text("Mulai Visit (Browser Eksternal)", fontSize = 12.sp)
                            }
                            Button(
                                onClick = {
                                    isVisiting = false
                                    visitProgress = "Dihentikan"
                                },
                                enabled = isVisiting,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDA3633))
                            ) {
                                Text("Stop", fontSize = 12.sp)
                            }
                        }
                    }
                }

                // ==========================================================
                // TAB 5: TERMINAL (PIN WIDGET 1x1 + FULL ROOT TERMINAL)
                // ==========================================================
                5 -> {
                    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Full Root Terminal (NS:PID1)", color = KtAccentGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = { openConsoleScript("Root Shell", "/data/adb/sapu_jagat/sapu.sh", false, true) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("Full Screen", fontSize = 10.sp)
                                }
                                Button(
                                    onClick = { pin1x1TabWidget("Terminal", ScriptWidgetProvider.SPECIAL_PATH_SHELL) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(2.dp))
                                    Text("Widget 1x1", fontSize = 10.sp)
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            BuiltinScriptsRepository.allBuiltinScripts.forEach { sc ->
                                OutlinedButton(
                                    onClick = { openConsoleScript(sc.fileName, "/data/adb/sapu_jagat/${sc.fileName}", true) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(12.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(sc.fileName, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }

                        Surface(
                            color = Color(0xFF05080B),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, KtBorderSubtle),
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("KIMTOOL FULL ROOT TERMINAL", color = KtTextMuted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                                    Text("CLEAR", color = KtAccentBlue, fontFamily = FontFamily.Monospace, fontSize = 10.sp, modifier = Modifier.clickable { terminalOutput = "" })
                                }
                                Spacer(Modifier.height(4.dp))
                                Box(modifier = Modifier.fillMaxSize().verticalScroll(termScroll)) {
                                    Text(terminalOutput, color = KtAccentGreen, fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 16.sp)
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = terminalCmdInput,
                                onValueChange = { terminalCmdInput = it },
                                placeholder = { Text("Ketik perintah root shell...", fontSize = 11.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = Color.White)
                            )
                            Button(
                                onClick = {
                                    val cmd = terminalCmdInput.trim()
                                    if (cmd.isNotEmpty()) {
                                        terminalCmdInput = ""
                                        execRootToTerminal("Shell", cmd)
                                    }
                                },
                                enabled = !isCommandBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = KtAccentGreen)
                            ) {
                                Text("Run", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}