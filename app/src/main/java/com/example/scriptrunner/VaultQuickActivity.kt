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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class QuickVaultProfile(
    val packageName: String,
    val profileName: String,
    val deviceModel: String,
    val appSsaid: String,
    val internalTarSize: String,
    val hasInternalTar: Boolean
)

class VaultQuickActivity : ComponentActivity() {
    companion object {
        const val EXTRA_MODE = "extra_vault_quick_mode"
        const val MODE_BACKUP = "BACKUP"
        const val MODE_RESTORE = "RESTORE"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                VaultQuickPopupScreen(onClose = { finish() })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }
}

@Composable
private fun VaultQuickPopupScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences(VaultWidgetProvider.PREFS_VAULT_WIDGET, Context.MODE_PRIVATE) }

    var targetPkg by remember {
        mutableStateOf(prefs.getString(VaultWidgetProvider.KEY_CACHED_PKG, BuiltinScriptsRepository.DEFAULT_TARGET_PKG) ?: BuiltinScriptsRepository.DEFAULT_TARGET_PKG)
    }
    var isBusy by remember { mutableStateOf(false) }
    var profiles by remember { mutableStateOf<List<QuickVaultProfile>>(emptyList()) }

    suspend fun reloadProfiles() = withContext(Dispatchers.IO) {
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
                    P_ID=§(grep '^BACKUP_APP_SSAID=' "§prof_dir/identity.env" 2>/dev/null | cut -d'"' -f2 | cut -c1-8)
                    if [ -s "§prof_dir/internal.tar.gz" ]; then
                        P_SZ=§(du -h "§prof_dir/internal.tar.gz" 2>/dev/null | cut -f1)
                        P_OK="1"
                    else
                        P_SZ="KOSONG"
                        P_OK="0"
                    fi
                    echo "§P_PKG|§P_PROF|§P_DEV|§P_ID|§P_SZ|§P_OK"
                done
            done
            """.trimIndent().replace("§", "$")
        ).exec().out

        val parsed = rows.mapNotNull { r ->
            val p = r.split("|")
            if (p.size >= 6) QuickVaultProfile(p[0], p[1], p[2].ifBlank { "Device" }, p[3].ifBlank { "-" }, p[4], p[5] == "1") else null
        }.sortedByDescending { it.profileName }

        withContext(Dispatchers.Main) {
            targetPkg = activePkg
            profiles = parsed
            VaultWidgetProvider.updateCachedStateAndRefresh(context, activePkg, parsed.count { it.packageName == activePkg })
        }
    }

    fun launchRestoreInTerminal(item: QuickVaultProfile, fastMode: Boolean) {
        val subCmd = if (fastMode) "restore_data" else "restore"
        val title = "${if (fastMode) "Fast Restore" else "Full Restore"} • ${item.profileName}"
        context.startActivity(Intent(context, ConsoleTerminalActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ConsoleTerminalActivity.EXTRA_SCRIPT_TITLE, title)
            putExtra(ConsoleTerminalActivity.EXTRA_SCRIPT_PATH, "/data/adb/sapu_jagat/sapu.sh")
            putExtra(ConsoleTerminalActivity.EXTRA_SCRIPT_ARGS, "$subCmd \"${item.packageName}\" \"${item.profileName}\"")
            putExtra(ConsoleTerminalActivity.EXTRA_AUTO_RUN, true)
        })
        onClose()
    }

    LaunchedEffect(Unit) { reloadProfiles() }

    val filtered = profiles.filter { it.packageName == targetPkg }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable { if (!isBusy) onClose() },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xFF0E141E),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, Color(0xFF334155)),
            modifier = Modifier
                .widthIn(max = 315.dp)
                .fillMaxWidth(0.86f)
                .heightIn(max = 510.dp)
                .clickable(enabled = false) {}
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF131C2B))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Vault Restore", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Surface(color = Color(0xFF10B981).copy(alpha = 0.18f), shape = RoundedCornerShape(50)) {
                                Text(
                                    text = "${filtered.size}",
                                    color = Color(0xFF34D399),
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Text(targetPkg, color = Color(0xFF38BDF8), fontFamily = FontFamily.Monospace, fontSize = 11.sp, maxLines = 1)
                    }
                    IconButton(onClick = { onClose() }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup", tint = Color(0xFF94A3B8), modifier = Modifier.size(16.dp))
                    }
                }

                HorizontalDivider(color = Color(0xFF1E293B))

                // List Profil Ramping
                if (filtered.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                        Text("Belum ada backup untuk $targetPkg", color = Color(0xFF94A3B8), fontSize = 12.sp)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtered, key = { "${it.packageName}/${it.profileName}" }) { item ->
                            Surface(
                                color = Color(0xFF141C29),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, Color(0xFF293548))
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                                            Text(item.profileName, color = Color(0xFF34D399), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                                            Text("${item.deviceModel} • ID:${item.appSsaid}", color = Color(0xFF94A3B8), fontSize = 10.sp, maxLines = 1)
                                        }
                                        Surface(
                                            color = if (item.hasInternalTar) Color(0xFF10B981).copy(alpha = 0.16f) else Color(0xFFEF4444).copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = item.internalTarSize,
                                                color = if (item.hasInternalTar) Color(0xFF6EE7B7) else Color(0xFFFCA5A5),
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Button(
                                            onClick = { launchRestoreInTerminal(item, true) },
                                            modifier = Modifier.weight(1f).height(32.dp),
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                                        ) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(3.dp))
                                            Text("Fast", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                        }

                                        Button(
                                            onClick = { launchRestoreInTerminal(item, false) },
                                            modifier = Modifier.weight(1f).height(32.dp),
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB))
                                        ) {
                                            Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(3.dp))
                                            Text("Reboot", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                        }

                                        IconButton(
                                            onClick = {
                                                isBusy = true
                                                scope.launch(Dispatchers.IO) {
                                                    Shell.cmd("rm -rf \"/data/adb/sapu_jagat/vaults/${item.packageName}/${item.profileName}\"").exec()
                                                    reloadProfiles()
                                                    withContext(Dispatchers.Main) {
                                                        isBusy = false
                                                        Toast.makeText(context, "Dihapus: ${item.profileName}", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = Color(0xFFF87171), modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = Color(0xFF1E293B))

                // Footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0A0F17))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Fast = Tanpa Reboot", color = Color(0xFF94A3B8), fontSize = 10.sp)
                    Text(
                        text = "Terminal →",
                        color = Color(0xFF34D399),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        modifier = Modifier.clickable {
                            context.startActivity(Intent(context, ConsoleTerminalActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                putExtra(ConsoleTerminalActivity.EXTRA_SCRIPT_TITLE, "List Vault")
                                putExtra(ConsoleTerminalActivity.EXTRA_SCRIPT_PATH, "/data/adb/sapu_jagat/list_backup.sh")
                                putExtra(ConsoleTerminalActivity.EXTRA_AUTO_RUN, true)
                            })
                            onClose()
                        }
                    )
                }
            }
        }
    }
}