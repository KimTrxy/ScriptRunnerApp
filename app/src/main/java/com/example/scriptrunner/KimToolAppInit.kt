package com.example.scriptrunner

import android.app.Application
import com.topjohnwu.superuser.Shell

/**
 * Menginisialisasi libsu dengan FLAG_MOUNT_MASTER agar akses ke /data/data/<pkg>
 * dan /data/user/0/<pkg> tetap terbuka di Global Mount Namespace.
 */
class KimToolAppInit : Application() {
    companion object {
        init {
            Shell.enableVerboseLogging = false
            Shell.setDefaultBuilder(
                Shell.Builder.create()
                    .setFlags(Shell.FLAG_MOUNT_MASTER or Shell.FLAG_REDIRECT_STDERR)
                    .setTimeout(60)
            )
        }
    }
}