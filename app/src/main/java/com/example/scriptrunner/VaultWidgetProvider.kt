package com.example.scriptrunner

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import com.topjohnwu.superuser.Shell
import java.util.concurrent.Executors

class VaultWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_VAULT_WIDGET_PINNED,
            ACTION_VAULT_WIDGET_REFRESH -> triggerAsyncRefresh(context)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            renderVaultWidget(context, appWidgetManager, id)
        }
        triggerAsyncRefresh(context)
    }

    companion object {
        const val PREFS_VAULT_WIDGET = "kimtool_vault_widget_prefs"
        const val KEY_CACHED_PKG = "cached_target_pkg"
        const val KEY_CACHED_COUNT = "cached_vault_count"
        const val KEY_AUTO_ONE_TAP_BACKUP = "auto_one_tap_backup"

        const val ACTION_VAULT_WIDGET_PINNED = "com.example.scriptrunner.ACTION_VAULT_WIDGET_PINNED"
        const val ACTION_VAULT_WIDGET_REFRESH = "com.example.scriptrunner.ACTION_VAULT_WIDGET_REFRESH"

        private val bgExecutor = Executors.newSingleThreadExecutor()

        fun renderVaultWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
            val prefs = context.getSharedPreferences(PREFS_VAULT_WIDGET, Context.MODE_PRIVATE)
            val targetPkg = prefs.getString(KEY_CACHED_PKG, BuiltinScriptsRepository.DEFAULT_TARGET_PKG)
                ?: BuiltinScriptsRepository.DEFAULT_TARGET_PKG
            val profileCount = prefs.getInt(KEY_CACHED_COUNT, 0)

            val views = RemoteViews(context.packageName, R.layout.widget_vault_panel)
            views.setTextViewText(R.id.vault_widget_pkg, targetPkg)
            views.setTextViewText(R.id.vault_widget_count, "$profileCount Akun ⚙")

            val pendingFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }

            val targetIntent = Intent(context, VaultQuickActivity::class.java).apply {
                action = "com.example.scriptrunner.VAULT_TARGET_$appWidgetId"
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(VaultQuickActivity.EXTRA_MODE, VaultQuickActivity.MODE_TARGET)
            }
            views.setOnClickPendingIntent(
                R.id.vault_widget_target_box,
                PendingIntent.getActivity(context, appWidgetId * 10 + 1, targetIntent, pendingFlags)
            )

            val backupIntent = Intent(context, VaultQuickActivity::class.java).apply {
                action = "com.example.scriptrunner.VAULT_BACKUP_$appWidgetId"
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(VaultQuickActivity.EXTRA_MODE, VaultQuickActivity.MODE_BACKUP)
                putExtra(VaultQuickActivity.EXTRA_FROM_WIDGET_BUTTON, true)
            }
            views.setOnClickPendingIntent(
                R.id.vault_btn_backup,
                PendingIntent.getActivity(context, appWidgetId * 10 + 2, backupIntent, pendingFlags)
            )

            val restoreIntent = Intent(context, VaultQuickActivity::class.java).apply {
                action = "com.example.scriptrunner.VAULT_RESTORE_$appWidgetId"
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(VaultQuickActivity.EXTRA_MODE, VaultQuickActivity.MODE_RESTORE)
            }
            views.setOnClickPendingIntent(
                R.id.vault_btn_restore,
                PendingIntent.getActivity(context, appWidgetId * 10 + 3, restoreIntent, pendingFlags)
            )

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        fun updateCachedStateAndRefresh(context: Context, targetPkg: String, count: Int) {
            context.getSharedPreferences(PREFS_VAULT_WIDGET, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_CACHED_PKG, targetPkg)
                .putInt(KEY_CACHED_COUNT, count)
                .apply()

            val appWidgetManager = AppWidgetManager.getInstance(context)
            val ids = appWidgetManager.getAppWidgetIds(ComponentName(context, VaultWidgetProvider::class.java))
            for (id in ids) {
                renderVaultWidget(context, appWidgetManager, id)
            }
        }

        fun triggerAsyncRefresh(context: Context) {
            val appCtx = context.applicationContext
            bgExecutor.execute {
                try {
                    if (Shell.getShell().isRoot) {
                        val pkg = BuiltinScriptsRepository.getActiveWidgetTarget()
                        val count = BuiltinScriptsRepository.countVaultProfilesForPkg(pkg)
                        updateCachedStateAndRefresh(appCtx, pkg, count)
                    }
                } catch (_: Exception) {
                }
            }
        }

        fun requestPinVaultWidget(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val provider = ComponentName(context, VaultWidgetProvider::class.java)
            if (!appWidgetManager.isRequestPinAppWidgetSupported) return false

            val callbackIntent = Intent(context, VaultWidgetProvider::class.java).apply {
                action = ACTION_VAULT_WIDGET_PINNED
            }
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val successCallback = PendingIntent.getBroadcast(context, 901, callbackIntent, flags)
            return appWidgetManager.requestPinAppWidget(provider, null, successCallback)
        }
    }
}