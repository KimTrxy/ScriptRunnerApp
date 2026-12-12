package com.example.scriptrunner

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Build
import android.widget.RemoteViews
import com.topjohnwu.superuser.Shell
import java.util.concurrent.Executors

class VaultWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_WIDGET_CYCLE_TARGET -> {
                val step = intent.getIntExtra(EXTRA_STEP, 1)
                val prefs = context.getSharedPreferences(PREFS_VAULT_WIDGET, Context.MODE_PRIVATE)
                var rawList = prefs.getString(KEY_TARGET_LIST, "") ?: ""
                if (rawList.isBlank()) {
                    val userPkgs = try {
                        context.packageManager.getInstalledApplications(0)
                            .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }
                            .map { it.packageName }
                            .take(25)
                    } catch (_: Exception) { emptyList() }
                    syncCandidatesToPrefs(context, userPkgs)
                    rawList = prefs.getString(KEY_TARGET_LIST, BuiltinScriptsRepository.DEFAULT_TARGET_PKG) ?: BuiltinScriptsRepository.DEFAULT_TARGET_PKG
                }
                val candidates = rawList.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct()
                val cur = prefs.getString(KEY_CACHED_PKG, BuiltinScriptsRepository.DEFAULT_TARGET_PKG)
                    ?: BuiltinScriptsRepository.DEFAULT_TARGET_PKG
                val nextPkg = if (candidates.isNotEmpty()) {
                    val idx = candidates.indexOf(cur)
                    val nextIdx = if (idx == -1) 0 else ((idx + step) % candidates.size + candidates.size) % candidates.size
                    candidates[nextIdx]
                } else cur

                prefs.edit().putString(KEY_CACHED_PKG, nextPkg).apply()
                refreshAllWidgetsNow(context)

                bgExecutor.execute {
                    try {
                        if (Shell.getShell().isRoot) {
                            BuiltinScriptsRepository.setActiveWidgetTarget(nextPkg)
                            val count = BuiltinScriptsRepository.countVaultProfilesForPkg(nextPkg)
                            updateCachedStateAndRefresh(context.applicationContext, nextPkg, count)
                        }
                    } catch (_: Exception) {}
                }
            }
            ACTION_VAULT_WIDGET_PINNED,
            ACTION_VAULT_WIDGET_REFRESH -> triggerAsyncRefresh(context)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) renderVaultWidget(context, appWidgetManager, id)
        triggerAsyncRefresh(context)
    }

    companion object {
        const val PREFS_VAULT_WIDGET = "kimtool_vault_widget_prefs"
        const val KEY_CACHED_PKG = "cached_target_pkg"
        const val KEY_CACHED_COUNT = "cached_vault_count"
        const val KEY_TARGET_LIST = "target_candidates_csv"
        const val KEY_AUTO_ONE_TAP_BACKUP = "auto_one_tap_backup"

        const val ACTION_VAULT_WIDGET_PINNED = "com.example.scriptrunner.ACTION_VAULT_WIDGET_PINNED"
        const val ACTION_VAULT_WIDGET_REFRESH = "com.example.scriptrunner.ACTION_VAULT_WIDGET_REFRESH"
        const val ACTION_WIDGET_CYCLE_TARGET = "com.example.scriptrunner.ACTION_WIDGET_CYCLE_TARGET"
        const val EXTRA_STEP = "extra_cycle_step"

        private val bgExecutor = Executors.newSingleThreadExecutor()

        private fun bcastFlags(): Int {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else PendingIntent.FLAG_UPDATE_CURRENT
        }

        private fun actFlags(): Int {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else PendingIntent.FLAG_UPDATE_CURRENT
        }

        fun syncCandidatesToPrefs(context: Context, pkgs: List<String>) {
            val cleanCsv = (listOf(BuiltinScriptsRepository.DEFAULT_TARGET_PKG) + pkgs)
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .take(40)
                .joinToString(",")
            context.getSharedPreferences(PREFS_VAULT_WIDGET, Context.MODE_PRIVATE)
                .edit().putString(KEY_TARGET_LIST, cleanCsv).apply()
        }

        fun renderVaultWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
            val prefs = context.getSharedPreferences(PREFS_VAULT_WIDGET, Context.MODE_PRIVATE)
            val targetPkg = prefs.getString(KEY_CACHED_PKG, BuiltinScriptsRepository.DEFAULT_TARGET_PKG)
                ?: BuiltinScriptsRepository.DEFAULT_TARGET_PKG
            val count = prefs.getInt(KEY_CACHED_COUNT, 0)

            val views = RemoteViews(context.packageName, R.layout.widget_vault_panel)
            views.setTextViewText(R.id.vault_widget_pkg, "$targetPkg ($count)")

            val prevIntent = Intent(context, VaultWidgetProvider::class.java).apply {
                action = ACTION_WIDGET_CYCLE_TARGET
                putExtra(EXTRA_STEP, -1)
            }
            views.setOnClickPendingIntent(
                R.id.vault_btn_prev_target,
                PendingIntent.getBroadcast(context, appWidgetId * 100 + 11, prevIntent, bcastFlags())
            )

            val nextIntent = Intent(context, VaultWidgetProvider::class.java).apply {
                action = ACTION_WIDGET_CYCLE_TARGET
                putExtra(EXTRA_STEP, 1)
            }
            views.setOnClickPendingIntent(
                R.id.vault_btn_next_target,
                PendingIntent.getBroadcast(context, appWidgetId * 100 + 12, nextIntent, bcastFlags())
            )
            views.setOnClickPendingIntent(
                R.id.vault_widget_pkg,
                PendingIntent.getBroadcast(context, appWidgetId * 100 + 15, nextIntent, bcastFlags())
            )

            // Tombol BACKUP pada Widget langsung membuka Terminal Interaktif untuk pilih Nama Default (Enter) atau Ketik Nama Sendiri
            val backupIntent = Intent(context, ConsoleTerminalActivity::class.java).apply {
                action = "com.example.scriptrunner.VAULT_BACKUP_$appWidgetId"
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(ConsoleTerminalActivity.EXTRA_SCRIPT_TITLE, "Backup Snapshot")
                putExtra(ConsoleTerminalActivity.EXTRA_SCRIPT_PATH, "/data/adb/sapu_jagat/backup.sh")
                putExtra(ConsoleTerminalActivity.EXTRA_AUTO_RUN, true)
            }
            views.setOnClickPendingIntent(
                R.id.vault_btn_backup,
                PendingIntent.getActivity(context, appWidgetId * 100 + 13, backupIntent, actFlags())
            )

            // Tombol RESTORE pada Widget membuka popup Vault Restore ramping
            val restoreIntent = Intent(context, VaultQuickActivity::class.java).apply {
                action = "com.example.scriptrunner.VAULT_RESTORE_$appWidgetId"
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(VaultQuickActivity.EXTRA_MODE, VaultQuickActivity.MODE_RESTORE)
            }
            views.setOnClickPendingIntent(
                R.id.vault_btn_restore,
                PendingIntent.getActivity(context, appWidgetId * 100 + 14, restoreIntent, actFlags())
            )

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        fun refreshAllWidgetsNow(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, VaultWidgetProvider::class.java))
            for (id in ids) renderVaultWidget(context, mgr, id)
        }

        fun updateCachedStateAndRefresh(context: Context, targetPkg: String, count: Int) {
            context.getSharedPreferences(PREFS_VAULT_WIDGET, Context.MODE_PRIVATE)
                .edit().putString(KEY_CACHED_PKG, targetPkg).putInt(KEY_CACHED_COUNT, count).apply()
            refreshAllWidgetsNow(context)
        }

        fun triggerAsyncRefresh(context: Context) {
            val appCtx = context.applicationContext
            bgExecutor.execute {
                try {
                    val userPkgs = try {
                        appCtx.packageManager.getInstalledApplications(0)
                            .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }
                            .map { it.packageName }
                    } catch (_: Exception) { emptyList() }
                    if (Shell.getShell().isRoot) {
                        val pkg = BuiltinScriptsRepository.getActiveWidgetTarget()
                        val count = BuiltinScriptsRepository.countVaultProfilesForPkg(pkg)
                        val cands = BuiltinScriptsRepository.getTargetCandidates(userPkgs)
                        syncCandidatesToPrefs(appCtx, cands)
                        updateCachedStateAndRefresh(appCtx, pkg, count)
                    }
                } catch (_: Exception) {}
            }
        }

        fun requestPinVaultWidget(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            val mgr = AppWidgetManager.getInstance(context)
            val provider = ComponentName(context, VaultWidgetProvider::class.java)
            if (!mgr.isRequestPinAppWidgetSupported) return false
            val cbIntent = Intent(context, VaultWidgetProvider::class.java).apply { action = ACTION_VAULT_WIDGET_PINNED }
            return mgr.requestPinAppWidget(provider, null, PendingIntent.getBroadcast(context, 901, cbIntent, bcastFlags()))
        }
    }
}