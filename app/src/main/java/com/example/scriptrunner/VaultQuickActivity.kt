package com.example.scriptrunner

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class QuickAppOption(
    val packageName: String,
    val appName: String
)

private data class QuickVaultProfile(
    val packageName: String,
    val profileName: String,
    val deviceModel: String,
    val ssaid: String,
    val internalTarSize: String,
    val hasInternalTar: Boolean
)

class VaultQuickActivity : ComponentActivity() {

    companion object {
        const val EXTRA_MODE = "extra_vault_quick_mode"
        const val EXTRA_FROM_WIDGET_BUTTON = "extra_from_widget_button"
        const val MODE_BACKUP = "BACKUP"
        const val MODE_RESTORE = "RESTORE"
        const val MODE_TARGET = "TARGET"
    }

    private var currentModeState by mutableStateOf(MODE_BACKUP)
    private var launchedFromWidgetBtn by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        currentModeState = intent.getStringExtra(EXTRA_MODE) ?: MODE_BACKUP
        launchedFromWidgetBtn = intent.getBooleanExtra(EXTRA_FROM_WIDGET_BUTTON, false)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF090D12)) {
                    VaultQuickScreen(
                        initialMode = currentModeState,
                        triggerFromWidgetBtn = launchedFromWidgetBtn,
                        onConsumeWidgetTrigger = { launchedFromWidgetBtn = false },
                        onClose = { finish() }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        currentModeState = intent.getStringExtra(EXTRA_MODE) ?: MODE_BACKUP
        launchedFromWidgetBtn = intent.getBooleanExtra(EXTRA_FROM_WIDGET_BUTTON, false)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VaultQuickScreen(
    initialMode: String,
    triggerFromWidgetBtn: Boolean,
    onConsumeWidgetTrigger: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember {
        context.getSharedPreferences(VaultWidgetProvider.PREFS_VAULT_WIDGET, Context.MODE_PRIVATE)
    }

    var activeMode by remember(initialMode) { mutableStateOf(initialMode) }
    var targetPkg by remember {
        mutableStateOf(
            prefs.getString(VaultWidgetProvider.KEY_CACHED_PKG, BuiltinScriptsRepository.DEFAULT_TARGET_PKG)
                ?: BuiltinScriptsRepository.DEFAULT_TARGET_PKG
        )
    }
    var autoOneTapBackup by remember {
        mutableStateOf(prefs.getBoolean(VaultWidgetProvider.KEY_AUTO_ONE_TAP_BACKUP, false))
    }

    var profileName by remember { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }
    var consoleLog by remember { mutableStateOf("KimTool Vault Widget siap.\n") }
    val logScroll = rememberScrollState()

    var installedApps by remember { mutableStateOf<List<QuickAppOption>>(emptyList()) }
    var quickTargets by remember { mutableStateOf<List<String>>(emptyList()) }
    var vaultProfiles by remember { mutableStateOf<List<QuickVaultProfile>>(emptyList()) }
    var filterOnlyTargetApp by remember { mutableStateOf(true) }
    var appSearchQuery by remember { mutableStateOf("") }
    var confirmDeleteKey by remember { mutableStateOf<String?>(null) }

    fun appendLog(line: String) {
        val clean = line.replace(Regex("\u001B\\[[;\\d]*[ -/]*[@-~]"), "")
        consoleLog += "$clean\n"
        if (consoleLog.length > 20000) {
            consoleLog = consoleLog.takeLast(15000)
        }
    }

    fun generateNextProfileName(pkg: String, existing: List<QuickVaultProfile>): String {
        val nextIdx = existing.count { it.packageName == pkg } + 1
        val numStr = String.format(Locale.US, "%02d", nextIdx)
        val ts = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
        return "akun_${numStr}_$ts"
    }

    suspend fun reloadVaultData(updateProfileInput: Boolean = true): List<QuickVaultProfile> {
        return withContext(Dispatchers.IO) {
            BuiltinScriptsRepository.syncToWorkDir()
            val confPkg = BuiltinScriptsRepository.getActiveWidgetTarget()
            val tgtLines = BuiltinScriptsRepository.readRootFile("/data/adb/sapu_jagat/targets.txt")
                .lines()
                .map { it.trim() }
                .filter { it.isNotBlank() && !it.startsWith("#") }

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

            val parsed = rawRows.mapNotNull { row ->
                val parts = row.split("|")
                if (parts.size >= 6) {
                    QuickVaultProfile(
                        packageName = parts[0],
                        profileName = parts[1],
                        deviceModel = parts[2].ifBlank { "Unknown" },
                        ssaid = parts[3].ifBlank { "-" },
                        internalTarSize = parts[4],
                        hasInternalTar = parts[5] == "1"
                    )
                } else null
            }.sortedByDescending { it.profileName }

            val countForActive = parsed.count { it.packageName == confPkg }

            withContext(Dispatchers.Main) {
                targetPkg = confPkg
                quickTargets = tgtLines
                vaultProfiles = parsed
                if (updateProfileInput || profileName.isBlank()) {
                    profileName = generateNextProfileName(confPkg, parsed)
                }
                VaultWidgetProvider.updateCachedStateAndRefresh(context, confPkg, countForActive)
            }
            parsed
        }
    }

    fun executeBackupNow(pkgToBackup: String, profToBackup: String) {
        if (isBusy) return
        val safePkg = pkgToBackup.trim()
        val safeProf = profToBackup.trim().ifBlank { generateNextProfileName(safePkg, vaultProfiles) }
        if (safePkg.isBlank()) {
            appendLog("[-] Package target tidak boleh kosong!")
            return
        }

        isBusy = true
        consoleLog = "▶ Memulai Backup Snapshot...\nTarget : $safePkg\nProfil : $safeProf\n----------------------------------------\n"

        val cb = object : CallbackList<String>() {
            override fun onAddElement(s: String?) {
                s?.let { appendLog(it) }
            }
        }

        scope.launch(Dispatchers.IO) {
            BuiltinScriptsRepository.setActiveWidgetTarget(safePkg)
            val res = Shell.cmd("sh /data/adb/sapu_jagat/sapu.sh backup \"$safePkg\" \"$safeProf\"")
                .to(cb)
                .exec()
            val tarCheck = Shell.cmd(
                "[ -s \"/data/adb/sapu_jagat/vaults/$safePkg/$safeProf/internal.tar.gz\" ] && du -h \"/data/adb/sapu_jagat/vaults/$safePkg/$safeProf/internal.tar.gz\" | cut -f1 || echo MISSING"
            ).exec().out.firstOrNull()?.trim() ?: "MISSING"

            withContext(Dispatchers.Main) {
                if (res.code == 0 && tarCheck != "MISSING") {
                    appendLog("----------------------------------------")
                    appendLog("[✓] SUKSES! internal.tar.gz terverifikasi ($tarCheck)")
                    Toast.makeText(context, "Backup sukses! internal.tar.gz: $tarCheck", Toast.LENGTH_LONG).show()
                } else {
                    appendLog("----------------------------------------")
                    appendLog("[!] Proses selesai dengan kode ${res.code} (Status tar: $tarCheck)")
                }
                isBusy = false
            }
            reloadVaultData(updateProfileInput = true)
        }
    }

    fun executeRestoreNow(item: QuickVaultProfile, fastNoReboot: Boolean) {
        if (isBusy) return
        isBusy = true
        val subCmd = if (fastNoReboot) "restore_data" else "restore"
        val modeLabel = if (fastNoReboot) "FAST RESTORE (TANPA REBOOT)" else "FULL RESTORE + REBOOT"
        consoleLog = "▶ Memulai $modeLabel...\nApp    : ${item.packageName}\nProfil : ${item.profileName}\n----------------------------------------\n"

        val cb = object : CallbackList<String>() {
            override fun onAddElement(s: String?) {
                s?.let { appendLog(it) }
            }
        }

        scope.launch(Dispatchers.IO) {
            val res = Shell.cmd("sh /data/adb/sapu_jagat/sapu.sh $subCmd \"${item.packageName}\" \"${item.profileName}\"")
                .to(cb)
                .exec()
            withContext(Dispatchers.Main) {
                appendLog("----------------------------------------")
                appendLog("■ Selesai ($modeLabel) | Exit: ${res.code}")
                if (fastNoReboot && res.code == 0) {
                    Toast.makeText(context, "Data ${item.profileName} berhasil dipulihkan!", Toast.LENGTH_LONG).show()
                }
                isBusy = false
            }
        }
    }

    LaunchedEffect(Unit) {
        launch(Dispatchers.IO) {
            val pm = context.packageManager
            val apps = pm.getInstalledApplications(0)
                .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }
                .map { QuickAppOption(it.packageName, pm.getApplicationLabel(it).toString()) }
                .sortedBy { it.appName.lowercase() }
            withContext(Dispatchers.Main) { installedApps = apps }
        }

        val loadedProfiles = reloadVaultData(updateProfileInput = true)
        if (triggerFromWidgetBtn && initialMode == VaultQuickActivity.MODE_BACKUP && autoOneTapBackup) {
            onConsumeWidgetTrigger()
            val currentTarget = BuiltinScriptsRepository.getActiveWidgetTarget()
            val autoProf = generateNextProfileName(currentTarget, loadedProfiles)
            profileName = autoProf
            executeBackupNow(currentTarget, autoProf)
        }
    }

    LaunchedEffect(consoleLog) {
        logScroll.scrollTo(logScroll.maxValue)
    }

    val targetAppLabel = remember(targetPkg, installedApps) {
        installedApps.firstOrNull { it.packageName == targetPkg }?.appName ?: targetPkg
    }

    val displayedProfiles = remember(vaultProfiles, filterOnlyTargetApp, targetPkg) {
        if (filterOnlyTargetApp) vaultProfiles.filter { it.packageName == targetPkg } else vaultProfiles
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFF090D12)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            color = Color(0xFF131922),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Color(0xFF263241))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("KIMTOOL VAULT WIDGET", color = Color(0xFF00E676), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("Target: $targetAppLabel ($targetPkg)", color = Color(0xFF58A6FF), fontFamily = FontFamily.Monospace, fontSize = 11.sp, maxLines = 1)
                }
                IconButton(onClick = { if (!isBusy) onClose() }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Tutup", tint = Color(0xFF8B949E))
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val modeTabs = listOf(
                VaultQuickActivity.MODE_BACKUP to "⬆ Backup",
                VaultQuickActivity.MODE_RESTORE to "⬇ Restore (${vaultProfiles.count { it.packageName == targetPkg }})",
                VaultQuickActivity.MODE_TARGET to "⚙ Pilih App"
            )
            modeTabs.forEach { (modeKey, label) ->
                val selected = activeMode == modeKey
                Surface(
                    color = if (selected) Color(0xFF00E676) else Color(0xFF131922),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (selected) Color(0xFF00E676) else Color(0xFF263241)),
                    modifier = Modifier.weight(1f).clickable(enabled = !isBusy) { activeMode = modeKey }
                ) {
                    Text(
                        text = label,
                        color = if (selected) Color.Black else Color(0xFFE6EDF3),
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(vertical = 8.dp).wrapContentWidth(Alignment.CenterHorizontally)
                    )
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (activeMode) {
                VaultQuickActivity.MODE_BACKUP -> {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = Color(0xFF131922),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFF263241))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Backup Snapshot Lengkap (APK + internal.tar.gz + SSAID + Identitas)",
                                    color = Color(0xFFE6EDF3),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )

                                OutlinedTextField(
                                    value = targetPkg,
                                    onValueChange = { targetPkg = it },
                                    label = { Text("Package Aplikasi Target", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = profileName,
                                        onValueChange = { profileName = it },
                                        label = { Text("Nama Profil Backup", fontSize = 11.sp) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = { profileName = generateNextProfileName(targetPkg, vaultProfiles) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = "Auto Nama", modifier = Modifier.size(18.dp))
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("1-Tap Auto Backup dari Widget", color = Color(0xFF00E676), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text("Langsung jalankan backup otomatis saat tombol BACKUP widget ditekan", color = Color(0xFF8B949E), fontSize = 10.sp)
                                    }
                                    Switch(
                                        checked = autoOneTapBackup,
                                        onCheckedChange = { enabled ->
                                            autoOneTapBackup = enabled
                                            prefs.edit().putBoolean(VaultWidgetProvider.KEY_AUTO_ONE_TAP_BACKUP, enabled).apply()
                                        }
                                    )
                                }

                                Button(
                                    onClick = { executeBackupNow(targetPkg, profileName) },
                                    enabled = !isBusy,
                                    modifier = Modifier.fillMaxWidth().height(46.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))
                                ) {
                                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (isBusy) "SEDANG MENGARSIPKAN DATA..." else "BACKUP SEKARANG (INTERNAL.TAR.GZ)",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }

                VaultQuickActivity.MODE_RESTORE -> {
                    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = filterOnlyTargetApp,
                                    onClick = { filterOnlyTargetApp = true },
                                    label = { Text("App Target Saja", fontSize = 11.sp) }
                                )
                                FilterChip(
                                    selected = !filterOnlyTargetApp,
                                    onClick = { filterOnlyTargetApp = false },
                                    label = { Text("Semua (${vaultProfiles.size})", fontSize = 11.sp) }
                                )
                            }
                            IconButton(onClick = { scope.launch { reloadVaultData(updateProfileInput = false) } }) {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = Color(0xFF58A6FF))
                            }
                        }

                        if (displayedProfiles.isEmpty()) {
                            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                                Text("Belum ada backup untuk filter ini.\nSilakan buat backup terlebih dahulu.", color = Color(0xFF8B949E), fontSize = 12.sp)
                            }
                        } else {
                            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(displayedProfiles) { item ->
                                    val itemKey = "${item.packageName}/${item.profileName}"
                                    Surface(
                                        color = Color(0xFF131922),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, Color(0xFF263241))
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(item.profileName, color = Color(0xFF00E676), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                    Text(item.packageName, color = Color(0xFF58A6FF), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                                                    Text("HP: ${item.deviceModel} | SSAID: ${item.ssaid}", color = Color(0xFF8B949E), fontSize = 10.sp)
                                                }
                                                Surface(
                                                    color = if (item.hasInternalTar) Color(0xFF143D24) else Color(0xFF49191E),
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = if (item.hasInternalTar) "TAR: ${item.internalTarSize}" else "NO TAR",
                                                        color = if (item.hasInternalTar) Color(0xFF00E676) else Color(0xFFFF7B72),
                                                        fontFamily = FontFamily.Monospace,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 10.sp,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Button(
                                                    onClick = { executeRestoreNow(item, fastNoReboot = true) },
                                                    enabled = !isBusy,
                                                    modifier = Modifier.weight(1f),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))
                                                ) {
                                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Fast (No Reboot)", fontSize = 11.sp)
                                                }

                                                Button(
                                                    onClick = { executeRestoreNow(item, fastNoReboot = false) },
                                                    enabled = !isBusy,
                                                    modifier = Modifier.weight(1f),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F6FEB))
                                                ) {
                                                    Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Full + Reboot", fontSize = 11.sp)
                                                }

                                                if (confirmDeleteKey == itemKey) {
                                                    Button(
                                                        onClick = {
                                                            confirmDeleteKey = null
                                                            scope.launch(Dispatchers.IO) {
                                                                Shell.cmd("rm -rf \"/data/adb/sapu_jagat/vaults/${item.packageName}/${item.profileName}\"").exec()
                                                                withContext(Dispatchers.Main) { appendLog("[OK] Profil dihapus: $itemKey") }
                                                                reloadVaultData(updateProfileInput = false)
                                                            }
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDA3633))
                                                    ) {
                                                        Text("Ya, Hapus", fontSize = 10.sp)
                                                    }
                                                } else {
                                                    IconButton(onClick = { confirmDeleteKey = itemKey }, modifier = Modifier.size(34.dp)) {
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

                VaultQuickActivity.MODE_TARGET -> {
                    val filteredApps = remember(installedApps, appSearchQuery) {
                        installedApps.filter {
                            it.appName.contains(appSearchQuery, ignoreCase = true) ||
                                it.packageName.contains(appSearchQuery, ignoreCase = true)
                        }
                    }

                    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (quickTargets.isNotEmpty()) {
                            Text("Target Cepat (dari targets.txt):", color = Color(0xFF8B949E), fontSize = 11.sp)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                quickTargets.forEach { presetPkg ->
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch(Dispatchers.IO) {
                                                BuiltinScriptsRepository.setActiveWidgetTarget(presetPkg)
                                                reloadVaultData(updateProfileInput = true)
                                                withContext(Dispatchers.Main) {
                                                    Toast.makeText(context, "Target Widget: $presetPkg", Toast.LENGTH_SHORT).show()
                                                    activeMode = VaultQuickActivity.MODE_BACKUP
                                                }
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(presetPkg, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = appSearchQuery,
                            onValueChange = { appSearchQuery = it },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            placeholder = { Text("Cari aplikasi terinstal...", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(filteredApps) { app ->
                                val isCurrent = app.packageName == targetPkg
                                Surface(
                                    color = if (isCurrent) Color(0xFF16283A) else Color(0xFF131922),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, if (isCurrent) Color(0xFF00E676) else Color(0xFF263241)),
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        scope.launch(Dispatchers.IO) {
                                            BuiltinScriptsRepository.setActiveWidgetTarget(app.packageName)
                                            reloadVaultData(updateProfileInput = true)
                                            withContext(Dispatchers.Main) {
                                                Toast.makeText(context, "Target aktif: ${app.appName}", Toast.LENGTH_SHORT).show()
                                                activeMode = VaultQuickActivity.MODE_BACKUP
                                            }
                                        }
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(app.appName, color = Color(0xFFE6EDF3), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            Text(app.packageName, color = Color(0xFF8B949E), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                                        }
                                        if (isCurrent) {
                                            Icon(Icons.Default.Check, contentDescription = "Aktif", tint = Color(0xFF00E676))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color = Color(0xFF05080B),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, Color(0xFF263241)),
            modifier = Modifier.fillMaxWidth().height(130.dp)
        ) {
            Column(modifier = Modifier.padding(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("LIVE VAULT LOG", color = Color(0xFF8B949E), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    Text("CLEAR", color = Color(0xFF58A6FF), fontFamily = FontFamily.Monospace, fontSize = 10.sp, modifier = Modifier.clickable { consoleLog = "" })
                }
                Box(modifier = Modifier.fillMaxSize().verticalScroll(logScroll)) {
                    Text(consoleLog, color = Color(0xFF00E676), fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 15.sp)
                }
            }
        }
    }
}