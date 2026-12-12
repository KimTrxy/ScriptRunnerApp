package com.example.scriptrunner

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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

private data class QuickVaultProfile(
    val packageName: String,
    val profileName: String,
    val deviceModel: String,
    val internalTarSize: String,
    val hasInternalTar: Boolean
)

class VaultQuickActivity : ComponentActivity() {
    companion object {
        const val EXTRA_MODE = "extra_vault_quick_mode"
        const val EXTRA_FROM_WIDGET_BUTTON = "extra_from_widget_button"
        const val MODE_BACKUP = "BACKUP"
        const val MODE_RESTORE = "RESTORE"
    }

    private var modeState by mutableStateOf(MODE_BACKUP)
    private var autoFromBtn by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        modeState = intent.getStringExtra(EXTRA_MODE) ?: MODE_BACKUP
        autoFromBtn = intent.getBooleanExtra(EXTRA_FROM_WIDGET_BUTTON, false)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF090D12)) {
                    VaultQuickScreen(
                        initialMode = modeState,
                        triggerAuto = autoFromBtn,
                        onConsume = { autoFromBtn = false },
                        onClose = { finish() }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        modeState = intent.getStringExtra(EXTRA_MODE) ?: MODE_BACKUP
        autoFromBtn = intent.getBooleanExtra(EXTRA_FROM_WIDGET_BUTTON, false)
    }
}

@Composable
private fun VaultQuickScreen(
    initialMode: String,
    triggerAuto: Boolean,
    onConsume: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences(VaultWidgetProvider.PREFS_VAULT_WIDGET, Context.MODE_PRIVATE) }

    var activeMode by remember(initialMode) { mutableStateOf(initialMode) }
    var targetPkg by remember {
        mutableStateOf(prefs.getString(VaultWidgetProvider.KEY_CACHED_PKG, BuiltinScriptsRepository.DEFAULT_TARGET_PKG) ?: BuiltinScriptsRepository.DEFAULT_TARGET_PKG)
    }
    var autoOneTap by remember { mutableStateOf(prefs.getBoolean(VaultWidgetProvider.KEY_AUTO_ONE_TAP_BACKUP, false)) }
    var profileName by remember { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Siap.") }
    var profiles by remember { mutableStateOf<List<QuickVaultProfile>>(emptyList()) }

    fun nextProf(pkg: String, list: List<QuickVaultProfile>): String {
        val n = list.count { it.packageName == pkg } + 1
        val ts = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
        return "akun_${String.format(Locale.US, "%02d", n)}_$ts"
    }

    suspend fun reloadProfiles(): List<QuickVaultProfile> = withContext(Dispatchers.IO) {
        BuiltinScriptsRepository.syncToWorkDir()
        val activePkg = BuiltinScriptsRepository.getActiveWidgetTarget()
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
                    if [ -s "§prof_dir/internal.tar.gz" ]; then
                        P_SZ=§(du -h "§prof_dir/internal.tar.gz" 2>/dev/null | cut -f1)
                        P_OK="1"
                    else
                        P_SZ="KOSONG"
                        P_OK="0"
                    fi
                    echo "§P_PKG|§P_PROF|§P_DEV|§P_SZ|§P_OK"
                done
            done
            """.trimIndent().replace("§", "$")
        ).exec().out

        val parsed = rows.mapNotNull { r ->
            val p = r.split("|")
            if (p.size >= 5) QuickVaultProfile(p[0], p[1], p[2].ifBlank { "Device" }, p[3], p[4] == "1") else null
        }.sortedByDescending { it.profileName }

        withContext(Dispatchers.Main) {
            targetPkg = activePkg
            profiles = parsed
            if (profileName.isBlank()) profileName = nextProf(activePkg, parsed)
            VaultWidgetProvider.updateCachedStateAndRefresh(context, activePkg, parsed.count { it.packageName == activePkg })
        }
        parsed
    }

    fun runBackup(pkg: String, prof: String) {
        if (isBusy) return
        val sPkg = pkg.trim()
        val sProf = prof.trim().ifBlank { nextProf(sPkg, profiles) }
        isBusy = true
        statusText = "Mengarsipkan $sPkg -> $sProf..."
        val cb = object : CallbackList<String>() {
            override fun onAddElement(s: String?) {
                s?.let { statusText = it.replace(Regex("\u001B\\[[;\\d]*[ -/]*[@-~]"), "").trim() }
            }
        }
        scope.launch(Dispatchers.IO) {
            BuiltinScriptsRepository.setActiveWidgetTarget(sPkg)
            val res = Shell.cmd("sh /data/adb/sapu_jagat/sapu.sh backup \"$sPkg\" \"$sProf\"").to(cb).exec()
            val list = reloadProfiles()
            withContext(Dispatchers.Main) {
                profileName = nextProf(sPkg, list)
                statusText = if (res.code == 0) "Backup $sProf berhasil!" else "Backup gagal (exit ${res.code})"
                Toast.makeText(context, statusText, Toast.LENGTH_SHORT).show()
                isBusy = false
            }
        }
    }

    fun runRestore(item: QuickVaultProfile, noReboot: Boolean) {
        if (isBusy) return
        isBusy = true
        val cmdName = if (noReboot) "restore_data" else "restore"
        statusText = "Memulihkan ${item.profileName}..."
        val cb = object : CallbackList<String>() {
            override fun onAddElement(s: String?) {
                s?.let { statusText = it.replace(Regex("\u001B\\[[;\\d]*[ -/]*[@-~]"), "").trim() }
            }
        }
        scope.launch(Dispatchers.IO) {
            val res = Shell.cmd("sh /data/adb/sapu_jagat/sapu.sh $cmdName \"${item.packageName}\" \"${item.profileName}\"").to(cb).exec()
            withContext(Dispatchers.Main) {
                statusText = "Restore selesai (exit ${res.code})"
                isBusy = false
            }
        }
    }

    LaunchedEffect(Unit) {
        val loaded = reloadProfiles()
        if (triggerAuto && initialMode == VaultQuickActivity.MODE_BACKUP && autoOneTap) {
            onConsume()
            val active = BuiltinScriptsRepository.getActiveWidgetTarget()
            val pName = nextProf(active, loaded)
            profileName = pName
            runBackup(active, pName)
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF090D12)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(color = Color(0xFF131922), shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, Color(0xFF263241))) {
            Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("VAULT QUICK v2.7.0", color = Color(0xFF00E676), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("Target: $targetPkg", color = Color(0xFF58A6FF), fontFamily = FontFamily.Monospace, fontSize = 11.sp, maxLines = 1)
                }
                IconButton(onClick = { if (!isBusy) onClose() }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Tutup", tint = Color(0xFF8B949E))
                }
            }
        }

        val quickModeTabs = listOf(
            Pair(VaultQuickActivity.MODE_BACKUP, "⬆ Backup"),
            Pair(VaultQuickActivity.MODE_RESTORE, "⬇ Restore")
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            quickModeTabs.forEach { tabPair ->
                val m = tabPair.first
                val lbl = tabPair.second
                val sel = activeMode == m
                Surface(
                    color = if (sel) Color(0xFF00E676) else Color(0xFF131922),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f).clickable(enabled = !isBusy) { activeMode = m }
                ) {
                    Text(
                        text = lbl,
                        color = if (sel) Color.Black else Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(8.dp).wrapContentWidth(Alignment.CenterHorizontally)
                    )
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (activeMode == VaultQuickActivity.MODE_BACKUP) {
                Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = targetPkg, onValueChange = { targetPkg = it }, label = { Text("Package Target", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = profileName, onValueChange = { profileName = it }, label = { Text("Nama Profil", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                        IconButton(onClick = { profileName = nextProf(targetPkg, profiles) }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Auto", tint = Color(0xFF58A6FF))
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("1-Tap Auto Backup dari Widget", color = Color(0xFFE6EDF3), fontSize = 12.sp)
                        Switch(checked = autoOneTap, onCheckedChange = {
                            autoOneTap = it
                            prefs.edit().putBoolean(VaultWidgetProvider.KEY_AUTO_ONE_TAP_BACKUP, it).apply()
                        })
                    }
                    Button(
                        onClick = { runBackup(targetPkg, profileName) },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBusy) "MEMPROSES..." else "BACKUP SEKARANG (INTERNAL.TAR.GZ)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                val filtered = profiles.filter { it.packageName == targetPkg }
                if (filtered.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Belum ada backup untuk $targetPkg", color = Color(0xFF8B949E), fontSize = 12.sp)
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(filtered, key = { "${it.packageName}/${it.profileName}" }) { item ->
                            Surface(color = Color(0xFF131922), shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, Color(0xFF263241))) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.profileName, color = Color(0xFF00E676), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            Text("Model: ${item.deviceModel}", color = Color(0xFF8B949E), fontSize = 10.sp)
                                        }
                                        Text(if (item.hasInternalTar) "TAR ${item.internalTarSize}" else "NO TAR", color = if (item.hasInternalTar) Color(0xFF00E676) else Color(0xFFFF7B72), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Button(
                                            onClick = { runRestore(item, true) },
                                            enabled = !isBusy,
                                            modifier = Modifier.weight(1f),
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF238636))
                                        ) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Fast (No Reboot)", fontSize = 11.sp)
                                        }
                                        Button(
                                            onClick = { runRestore(item, false) },
                                            enabled = !isBusy,
                                            modifier = Modifier.weight(1f),
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F6FEB))
                                        ) {
                                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Full + Reboot", fontSize = 11.sp)
                                        }
                                        IconButton(onClick = {
                                            scope.launch(Dispatchers.IO) {
                                                Shell.cmd("rm -rf \"/data/adb/sapu_jagat/vaults/${item.packageName}/${item.profileName}\"").exec()
                                                reloadProfiles()
                                            }
                                        }, modifier = Modifier.size(32.dp)) {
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

        Surface(color = Color(0xFF131922), shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, Color(0xFF263241)), modifier = Modifier.fillMaxWidth()) {
            Text(statusText, color = Color(0xFF00E676), fontFamily = FontFamily.Monospace, fontSize = 11.sp, maxLines = 2, modifier = Modifier.padding(8.dp))
        }
    }
}