package com.example.scriptrunner

import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import android.util.LruCache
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

const val VAULT_ROOT_PATH = "/storage/emulated/0/AppVault"
const val SAPU_WORK_DIR = "/data/adb/sapu_jagat"
const val SAPU_MOD_DIR = "/data/adb/modules/sapu_jagat_spoofer"

object KimPalette {
    val BgCanvas = Color(0xFF0E0E12)
    val SurfaceCard = Color(0xFF17171E)
    val SurfaceElevated = Color(0xFF20202A)
    val BorderHairline = Color(0xFF2B2A35)
    val AccentGold = Color(0xFFF5B73B)
    val AccentGoldSoft = Color(0x24F5B73B)
    val AccentEmerald = Color(0xFF34D399)
    val AccentEmeraldSoft = Color(0x2234D399)
    val AccentCoral = Color(0xFFF87171)
    val AccentCoralSoft = Color(0x22F87171)
    val AccentSky = Color(0xFF60A5FA)
    val TextPrimary = Color(0xFFF4F4F6)
    val TextSecondary = Color(0xFF9CA3AF)
    val TextMuted = Color(0xFF6B7280)
}

object AppIconCache {
    private val cache = LruCache<String, ImageBitmap>(140)

    fun get(context: Context, packageName: String): ImageBitmap? {
        cache.get(packageName)?.let { return it }
        return try {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            val bmp = if (drawable is BitmapDrawable && drawable.bitmap != null) {
                Bitmap.createScaledBitmap(drawable.bitmap, 72, 72, true)
            } else {
                val created = Bitmap.createBitmap(72, 72, Bitmap.Config.ARGB_8888)
                val canvas = AndroidCanvas(created)
                drawable.setBounds(0, 0, 72, 72)
                drawable.draw(canvas)
                created
            }
            val img = bmp.asImageBitmap()
            cache.put(packageName, img)
            img
        } catch (_: Exception) {
            null
        }
    }
}

@Composable
fun AppIconAvatar(
    packageName: String,
    appLabel: String,
    size: Dp = 42.dp
) {
    val context = LocalContext.current
    val iconBitmap by produceState<ImageBitmap?>(initialValue = null, packageName) {
        value = withContext(Dispatchers.IO) {
            AppIconCache.get(context, packageName)
        }
    }

    val initial = appLabel.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(KimPalette.SurfaceElevated)
            .border(1.dp, KimPalette.BorderHairline, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (iconBitmap != null) {
            Image(
                bitmap = iconBitmap!!,
                contentDescription = appLabel,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = initial,
                color = KimPalette.AccentGold,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        }
    }
}

@Composable
fun TagChip(text: String, accent: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            color = accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
fun WidgetGridIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(17.dp)) {
        val gap = size.width * 0.15f
        val boxSize = (size.width - gap) / 2f
        val r = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())
        drawRoundRect(color = tint, topLeft = Offset(0f, 0f), size = Size(boxSize, boxSize), cornerRadius = r)
        drawRoundRect(color = tint, topLeft = Offset(boxSize + gap, 0f), size = Size(boxSize, boxSize), cornerRadius = r)
        drawRoundRect(color = tint, topLeft = Offset(0f, boxSize + gap), size = Size(boxSize, boxSize), cornerRadius = r)
        drawRoundRect(color = tint.copy(alpha = 0.65f), topLeft = Offset(boxSize + gap, boxSize + gap), size = Size(boxSize, boxSize), cornerRadius = r)
    }
}

@Composable
fun StopSquareIcon(tint: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(12.dp)
            .clip(RoundedCornerShape(2.5.dp))
            .background(tint)
    )
}

@Composable
fun ClearDataBroomIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round)
        drawLine(
            color = tint,
            start = Offset(w * 0.72f, h * 0.14f),
            end = Offset(w * 0.44f, h * 0.48f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
        val path = Path().apply {
            moveTo(w * 0.26f, h * 0.46f)
            lineTo(w * 0.62f, h * 0.54f)
            lineTo(w * 0.54f, h * 0.86f)
            lineTo(w * 0.14f, h * 0.76f)
            close()
        }
        drawPath(path = path, color = tint, style = stroke)
        drawCircle(color = tint, radius = 1.2.dp.toPx(), center = Offset(w * 0.82f, h * 0.44f))
        drawCircle(color = tint, radius = 1.1.dp.toPx(), center = Offset(w * 0.76f, h * 0.68f))
    }
}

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
    val sizeKb: Long,
    val sizeText: String,
    val hasApk: Boolean,
    val hasInternal: Boolean,
    val hasExternal: Boolean,
    val hasIdentity: Boolean
) {
    val uniqueKey: String get() = "$packageName/$profileName"
}

@Immutable
data class AppVaultGroup(
    val packageName: String,
    val appLabel: String,
    val snapshots: List<VaultSnapshot>,
    val totalSizeText: String,
    val latestDate: String
)

@Immutable
data class DeviceSpoofProfile(
    val name: String,
    val model: String,
    val brand: String,
    val device: String,
    val board: String,
    val buildId: String,
    val fingerprint: String,
    val securityPatch: String,
    val androidRelease: String,
    val sdk: String
)

@Immutable
data class SpooferStatusInfo(
    val currentModel: String,
    val currentBrand: String,
    val currentDevice: String,
    val currentSerial: String,
    val currentFingerprint: String,
    val currentSpl: String,
    val activeModuleDesc: String,
    val rootEngine: String,
    val targetPackages: List<String>
)

object SpooferEngine {
    private val rng = SecureRandom()

    val builtInProfiles = listOf(
        DeviceSpoofProfile(
            name = "Samsung Galaxy S24 Ultra",
            model = "SM-S928B",
            brand = "samsung",
            device = "e3q",
            board = "pineapple",
            buildId = "UP1A.231005.007",
            fingerprint = "samsung/e3qxxx/e3q:14/UP1A.231005.007/S928BXXU2AXE4:user/release-keys",
            securityPatch = "2024-06-01",
            androidRelease = "14",
            sdk = "34"
        ),
        DeviceSpoofProfile(
            name = "Samsung Galaxy A55 5G",
            model = "SM-A556E",
            brand = "samsung",
            device = "a55x",
            board = "s5e8845",
            buildId = "UP1A.231005.007",
            fingerprint = "samsung/a55xnsxx/a55x:14/UP1A.231005.007/A556EXXU3AXF2:user/release-keys",
            securityPatch = "2024-06-01",
            androidRelease = "14",
            sdk = "34"
        ),
        DeviceSpoofProfile(
            name = "Xiaomi 14 Pro",
            model = "23116PN5BC",
            brand = "Xiaomi",
            device = "shennong",
            board = "pineapple",
            buildId = "UKQ1.230804.001",
            fingerprint = "Xiaomi/shennong/shennong:14/UKQ1.230804.001/V816.0.36.0.UNBCNXM:user/release-keys",
            securityPatch = "2024-05-01",
            androidRelease = "14",
            sdk = "34"
        ),
        DeviceSpoofProfile(
            name = "POCO F6 Pro / Redmi K70",
            model = "23113RKC6G",
            brand = "POCO",
            device = "vermeer",
            board = "kalama",
            buildId = "UKQ1.230804.001",
            fingerprint = "POCO/vermeer_global/vermeer:14/UKQ1.230804.001/V816.0.4.0.UNKMIXM:user/release-keys",
            securityPatch = "2024-05-01",
            androidRelease = "14",
            sdk = "34"
        ),
        DeviceSpoofProfile(
            name = "Redmi Note 13 Pro+ 5G",
            model = "23090RA98G",
            brand = "Redmi",
            device = "zircon",
            board = "zircon",
            buildId = "UP1A.231005.007",
            fingerprint = "Redmi/zircon_global/zircon:14/UP1A.231005.007/V816.0.6.0.UNOMIXM:user/release-keys",
            securityPatch = "2024-05-01",
            androidRelease = "14",
            sdk = "34"
        ),
        DeviceSpoofProfile(
            name = "OPPO Find X7 Ultra",
            model = "PHY110",
            brand = "OPPO",
            device = "OP5929L1",
            board = "pineapple",
            buildId = "UKQ1.230924.001",
            fingerprint = "OPPO/PHY110/OP5929L1:14/UKQ1.230924.001/U.16a218d-1-2:user/release-keys",
            securityPatch = "2024-05-05",
            androidRelease = "14",
            sdk = "34"
        ),
        DeviceSpoofProfile(
            name = "OnePlus 12",
            model = "CPH2581",
            brand = "OnePlus",
            device = "OP594DL1",
            board = "pineapple",
            buildId = "UKQ1.230924.001",
            fingerprint = "OnePlus/CPH2581/OP594DL1:14/UKQ1.230924.001/T.17e3191-1:user/release-keys",
            securityPatch = "2024-06-05",
            androidRelease = "14",
            sdk = "34"
        ),
        DeviceSpoofProfile(
            name = "Vivo X100 Pro",
            model = "V2309",
            brand = "vivo",
            device = "PD2309",
            board = "mt6989",
            buildId = "UP1A.231005.007",
            fingerprint = "vivo/PD2309/PD2309:14/UP1A.231005.007/compiler05171832:user/release-keys",
            securityPatch = "2024-05-01",
            androidRelease = "14",
            sdk = "34"
        ),
        DeviceSpoofProfile(
            name = "Realme GT5 Pro",
            model = "RMX3888",
            brand = "realme",
            device = "RE5C4FL1",
            board = "pineapple",
            buildId = "UKQ1.230924.001",
            fingerprint = "realme/RMX3888/RE5C4FL1:14/UKQ1.230924.001/U.R4T2.181e42c:user/release-keys",
            securityPatch = "2024-05-05",
            androidRelease = "14",
            sdk = "34"
        ),
        DeviceSpoofProfile(
            name = "ASUS ROG Phone 8 Pro",
            model = "ASUS_AI2401_A",
            brand = "asus",
            device = "AI2401",
            board = "pineapple",
            buildId = "UKQ1.231003.002",
            fingerprint = "asus/WW_AI2401/ASUS_AI2401:14/UKQ1.231003.002/34.1420.1420.382:user/release-keys",
            securityPatch = "2024-05-01",
            androidRelease = "14",
            sdk = "34"
        ),
        DeviceSpoofProfile(
            name = "Sony Xperia 1 V",
            model = "XQ-DQ72",
            brand = "Sony",
            device = "pdx234",
            board = "kalama",
            buildId = "67.1.A.2.256",
            fingerprint = "Sony/XQ-DQ72/XQ-DQ72:14/67.1.A.2.256/067001A002025600200698765:user/release-keys",
            securityPatch = "2024-05-01",
            androidRelease = "14",
            sdk = "34"
        ),
        DeviceSpoofProfile(
            name = "Nothing Phone (2)",
            model = "A065",
            brand = "Nothing",
            device = "Pong",
            board = "taro",
            buildId = "UP1A.231005.007",
            fingerprint = "Nothing/Pong/Pong:14/UP1A.231005.007/2405141918:user/release-keys",
            securityPatch = "2024-05-01",
            androidRelease = "14",
            sdk = "34"
        )
    )

    fun generateSerial(): String {
        val chars = "0123456789ABCDEFGHJKLMNPQRSTUVWXYZ"
        return buildString(12) {
            repeat(12) { append(chars[rng.nextInt(chars.length)]) }
        }
    }

    fun generateMac(): String {
        val bytes = ByteArray(6)
        rng.nextBytes(bytes)
        val b0 = ((bytes[0].toInt() and 0xFF) and 254) or 2
        return String.format(
            Locale.US,
            "%02x:%02x:%02x:%02x:%02x:%02x",
            b0,
            bytes[1].toInt() and 0xFF,
            bytes[2].toInt() and 0xFF,
            bytes[3].toInt() and 0xFF,
            bytes[4].toInt() and 0xFF,
            bytes[5].toInt() and 0xFF
        )
    }

    fun generateGsfDec(): String {
        val first = 1 + rng.nextInt(8)
        return buildString(19) {
            append(first)
            repeat(18) { append(rng.nextInt(10)) }
        }
    }

    fun generateUserKey(): String {
        val hex = "0123456789ABCDEF"
        return buildString(64) {
            repeat(64) { append(hex[rng.nextInt(16)]) }
        }
    }

    fun readCurrentStatus(): SpooferStatusInfo {
        val queryCmd = """
            echo "MOD|${'$'}(getprop ro.product.model)"
            echo "BRD|${'$'}(getprop ro.product.brand)"
            echo "DEV|${'$'}(getprop ro.product.device)"
            echo "SER|${'$'}(getprop ro.serialno)"
            echo "FGR|${'$'}(getprop ro.build.fingerprint)"
            echo "SPL|${'$'}(getprop ro.build.version.security_patch)"
            if [ -f "$SAPU_MOD_DIR/module.prop" ]; then
                echo "ACT|${'$'}(grep '^description=' "$SAPU_MOD_DIR/module.prop" | head -n1 | cut -d'=' -f2-)"
            else
                echo "ACT|Belum terpasang"
            fi
            if [ -f "/data/adb/ap/bin/resetprop" ]; then
                echo "ENG|APatch (/data/adb/ap/bin/resetprop)"
            elif [ -f "/data/adb/ksu/bin/resetprop" ]; then
                echo "ENG|KernelSU (/data/adb/ksu/bin/resetprop)"
            else
                echo "ENG|Magisk / System (resetprop)"
            fi
        """.trimIndent()

        val out = Shell.cmd(queryCmd).exec().out
        var mod = "-"
        var brd = "-"
        var dev = "-"
        var ser = "-"
        var fgr = "-"
        var spl = "-"
        var act = "Belum terpasang"
        var eng = "resetprop"

        for (line in out) {
            when {
                line.startsWith("MOD|") -> mod = line.removePrefix("MOD|").ifBlank { "-" }
                line.startsWith("BRD|") -> brd = line.removePrefix("BRD|").ifBlank { "-" }
                line.startsWith("DEV|") -> dev = line.removePrefix("DEV|").ifBlank { "-" }
                line.startsWith("SER|") -> ser = line.removePrefix("SER|").ifBlank { "-" }
                line.startsWith("FGR|") -> fgr = line.removePrefix("FGR|").ifBlank { "-" }
                line.startsWith("SPL|") -> spl = line.removePrefix("SPL|").ifBlank { "-" }
                line.startsWith("ACT|") -> act = line.removePrefix("ACT|").ifBlank { "Belum terpasang" }
                line.startsWith("ENG|") -> eng = line.removePrefix("ENG|").ifBlank { "resetprop" }
            }
        }

        val targetsOut = Shell.cmd("cat \"$SAPU_WORK_DIR/targets.txt\" 2>/dev/null").exec().out
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }

        return SpooferStatusInfo(
            currentModel = mod,
            currentBrand = brd,
            currentDevice = dev,
            currentSerial = ser,
            currentFingerprint = fgr,
            currentSpl = spl,
            activeModuleDesc = act,
            rootEngine = eng,
            targetPackages = targetsOut
        )
    }

    fun saveTargets(packages: List<String>) {
        val clean = packages.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val content = clean.joinToString("\n")
        Shell.cmd(
            "mkdir -p \"$SAPU_WORK_DIR\"",
            "cat << 'EOF' > \"$SAPU_WORK_DIR/targets.txt\"\n$content\nEOF"
        ).exec()
    }

    suspend fun buildAndApplySpooferModule(
        profile: DeviceSpoofProfile,
        modeLabel: String,
        serial: String,
        gsfDec: String,
        macAddr: String,
        userKey: String,
        spoofWifiMac: Boolean,
        clearTargetsNow: Boolean,
        applyLiveResetprop: Boolean,
        onStatus: suspend (String) -> Unit
    ) {
        val newMod = profile.model.trim()
        val newBrd = profile.brand.trim()
        val newDev = profile.device.trim()
        val newBoard = profile.board.trim().ifEmpty { newDev }
        val newBid = profile.buildId.trim()
        val newFgr = profile.fingerprint.trim()
        val newSpl = profile.securityPatch.trim()
        val newRel = profile.androidRelease.trim().ifEmpty { "14" }
        val newSdk = profile.sdk.trim().ifEmpty { "34" }
        val newUtc = (System.currentTimeMillis() / 1000L - (86400L * (7 + rng.nextInt(60)))).toString()
        val brandLower = newBrd.lowercase(Locale.US)

        onStatus("Menyiapkan direktori modul & deteksi resetprop...")

        val builderScript = """
mkdir -p "$SAPU_WORK_DIR" "$SAPU_WORK_DIR/vaults" "$SAPU_WORK_DIR/backup"
LOG_FILE="$SAPU_WORK_DIR/genti_hp.log"
log_ok() { echo "[${'$'}(date '+%Y%m%d %H:%M:%S')] [OK]   ${'$'}1" >> "${'$'}LOG_FILE"; }

if [ -f "/data/adb/ap/bin/resetprop" ]; then
    RP_BIN="/data/adb/ap/bin/resetprop"
elif [ -f "/data/adb/ksu/bin/resetprop" ]; then
    RP_BIN="/data/adb/ksu/bin/resetprop"
else
    RP_BIN="resetprop"
fi

rm -rf "$SAPU_MOD_DIR"
mkdir -p "$SAPU_MOD_DIR"

cat > "$SAPU_MOD_DIR/module.prop" << 'MODEOF'
id=sapu_jagat_spoofer
name=Sapu Jagat Spoofer
version=v8.2
versionCode=82
author=KimTool
description=[$modeLabel] $newMod ($newBrd) | SDK $newSdk | SPL $newSpl
MODEOF

SYS_PROP="$SAPU_MOD_DIR/system.prop"
{
    echo "# === Injeksi Identitas ($modeLabel) ==="
    for P in "" "system." "vendor." "product." "odm." "system_ext." "vendor_dlkm."; do
        echo "ro.product.${'$'}{P}model=$newMod"
        echo "ro.product.${'$'}{P}brand=$newBrd"
        echo "ro.product.${'$'}{P}manufacturer=$newBrd"
        echo "ro.product.${'$'}{P}name=$newDev"
        echo "ro.product.${'$'}{P}device=$newDev"
        echo "ro.${'$'}{P}product.model=$newMod"
        echo "ro.${'$'}{P}product.brand=$newBrd"
        echo "ro.${'$'}{P}product.manufacturer=$newBrd"
        echo "ro.${'$'}{P}product.name=$newDev"
        echo "ro.${'$'}{P}product.device=$newDev"
        echo "ro.${'$'}{P}build.fingerprint=$newFgr"
    done

    echo "ro.system.product.model=$newMod"
    echo "ro.system.product.brand=$newBrd"
    echo "ro.system_ext.product.model=$newMod"
    echo "ro.system_ext.product.brand=$newBrd"

    echo "ro.build.id=$newBid"
    echo "ro.build.display.id=$newBid"
    echo "ro.build.fingerprint=$newFgr"
    echo "ro.bootimage.build.fingerprint=$newFgr"
    echo "ro.odm.build.fingerprint=$newFgr"
    echo "ro.system.build.fingerprint=$newFgr"
    echo "ro.vendor.build.fingerprint=$newFgr"
    echo "ro.product.build.fingerprint=$newFgr"

    echo "ro.build.version.security_patch=$newSpl"
    echo "ro.vendor.build.security_patch=$newSpl"
    echo "ro.odm.build.security_patch=$newSpl"
    echo "ro.system.build.security_patch=$newSpl"

    echo "ro.build.version.release=$newRel"
    echo "ro.build.version.incremental=$newBid"
    echo "ro.build.version.real_security_patch=$newSpl"
    echo "ro.build.datetime=$newUtc"
    echo "ro.build.flavor=$newDev-user"
    echo "ro.build.description=$newDev-user $newRel $newBid $newBid release-keys"
    echo "ro.build.product=$newDev"
    echo "ro.bootimage.build.date.utc=$newUtc"
    echo "ro.product.board=$newBoard"

    for PART in product vendor system system_ext odm; do
        echo "ro.${'$'}{PART}.build.id=$newBid"
        echo "ro.${'$'}{PART}.build.type=user"
        echo "ro.${'$'}{PART}.build.tags=release-keys"
        echo "ro.${'$'}{PART}.build.date.utc=$newUtc"
        echo "ro.${'$'}{PART}.build.version.incremental=$newBid"
        echo "ro.${'$'}{PART}.build.version.release=$newRel"
        echo "ro.${'$'}{PART}.build.version.release_or_codename=$newRel"
    done

    echo "ro.runtime.firstboot=$newUtc"
    echo "net.bt.name=$newMod"
    echo "vendor.boot.vbmeta.device_state=locked"
    echo "ro.serialno=$serial"
    echo "ro.boot.serialno=$serial"
    echo "ro.com.google.clientidbase=android-$brandLower"
    echo "persist.vendor.camera.exif.model=$newMod"
    echo "persist.vendor.camera.exif.make=$newBrd"
    echo "persist.vendor.camera.sensor.deviceName=s5khm2_ofilm_i"
} > "${'$'}SYS_PROP"
chmod 0644 "${'$'}SYS_PROP"
log_ok "system.prop ditulis ($modeLabel)"

for part in system vendor product odm system_ext; do
    if [ -f "/${'$'}part/build.prop" ]; then
        mkdir -p "$SAPU_MOD_DIR/${'$'}part"
        cp "/${'$'}part/build.prop" "$SAPU_MOD_DIR/${'$'}part/build.prop"
        sed -i "s|^ro.product.model=.*|ro.product.model=$newMod|g" "$SAPU_MOD_DIR/${'$'}part/build.prop"
        sed -i "s|^ro.product.brand=.*|ro.product.brand=$newBrd|g" "$SAPU_MOD_DIR/${'$'}part/build.prop"
        sed -i "s|^ro.product.manufacturer=.*|ro.product.manufacturer=$newBrd|g" "$SAPU_MOD_DIR/${'$'}part/build.prop"
        sed -i "s|^ro.product.name=.*|ro.product.name=$newDev|g" "$SAPU_MOD_DIR/${'$'}part/build.prop"
        sed -i "s|^ro.product.device=.*|ro.product.device=$newDev|g" "$SAPU_MOD_DIR/${'$'}part/build.prop"
        sed -i "s|^ro.build.fingerprint=.*|ro.build.fingerprint=$newFgr|g" "$SAPU_MOD_DIR/${'$'}part/build.prop"
        sed -i "s|^ro.build.id=.*|ro.build.id=$newBid|g" "$SAPU_MOD_DIR/${'$'}part/build.prop"
        sed -i "s|^ro.build.version.security_patch=.*|ro.build.version.security_patch=$newSpl|g" "$SAPU_MOD_DIR/${'$'}part/build.prop"
        sed -i "s|^ro.build.version.release=.*|ro.build.version.release=$newRel|g" "$SAPU_MOD_DIR/${'$'}part/build.prop"
        sed -i "s|^ro.build.tags=.*|ro.build.tags=release-keys|g" "$SAPU_MOD_DIR/${'$'}part/build.prop"
        sed -i "s|^ro.build.type=.*|ro.build.type=user|g" "$SAPU_MOD_DIR/${'$'}part/build.prop"
        chmod 0644 "$SAPU_MOD_DIR/${'$'}part/build.prop"
    fi
done

for xml in /system/product/etc/sysconfig/*pixel*.xml \
           /system/product/etc/sysconfig/*nexus*.xml \
           /product/etc/sysconfig/*pixel*.xml \
           /product/etc/sysconfig/*nexus*.xml; do
    if [ -f "${'$'}xml" ]; then
        TARGET_XML="$SAPU_MOD_DIR${'$'}xml"
        case "${'$'}xml" in
            /product/*|/system_ext/*|/vendor/*)
                TARGET_XML="$SAPU_MOD_DIR/system${'$'}xml"
                ;;
        esac
        mkdir -p "${'$'}(dirname "${'$'}TARGET_XML")"
        cat > "${'$'}TARGET_XML" << 'XMLEOF'
<?xml version="1.0" encoding="utf-8"?>
<config>
</config>
XMLEOF
        chmod 0644 "${'$'}TARGET_XML"
    fi
done

BOOT_SCRIPT="$SAPU_MOD_DIR/post-fs-data.sh"
cat > "${'$'}BOOT_SCRIPT" << POSTEOF
#!/system/bin/sh
RP="${'$'}RP_BIN"

${'$'}RP -n ro.build.date.utc "$newUtc"
${'$'}RP -n ro.build.host "android-build"
${'$'}RP -n ro.build.user "android-build"
${'$'}RP -n ro.build.type "user"
${'$'}RP -n ro.build.tags "release-keys"
${'$'}RP -n ro.build.id "$newBid"
${'$'}RP -n ro.build.display.id "$newBid"
${'$'}RP -n ro.build.fingerprint "$newFgr"
${'$'}RP -n ro.build.version.security_patch "$newSpl"
${'$'}RP -n ro.build.version.release "$newRel"
${'$'}RP -n ro.build.version.incremental "$newBid"
${'$'}RP -n ro.build.version.real_security_patch "$newSpl"
${'$'}RP -n ro.build.datetime "$newUtc"
${'$'}RP -n ro.build.flavor "$newDev-user"
${'$'}RP -n ro.build.product "$newDev"
${'$'}RP -n ro.build.description "$newDev-user $newRel $newBid $newBid release-keys"

for PROP in ro.product.model ro.product.odm.model ro.product.product.model ro.product.system.model ro.product.system_ext.model ro.product.vendor.model ro.system.product.model ro.system_ext.product.model ro.odm.product.model ro.vendor.product.model; do
    ${'$'}RP -n ${'$'}PROP "$newMod"
done

for PROP in ro.product.brand ro.product.system.brand ro.product.vendor.brand ro.product.odm.brand ro.product.manufacturer ro.product.system.manufacturer ro.product.vendor.manufacturer; do
    ${'$'}RP -n ${'$'}PROP "$newBrd"
done

for PROP in ro.product.device ro.product.system.device ro.product.vendor.device ro.product.name ro.product.system.name ro.product.vendor.name; do
    ${'$'}RP -n ${'$'}PROP "$newDev"
done

for PROP in ro.build.fingerprint ro.system.build.fingerprint ro.vendor.build.fingerprint ro.product.build.fingerprint ro.odm.build.fingerprint ro.system_ext.build.fingerprint ro.bootimage.build.fingerprint; do
    ${'$'}RP -n ${'$'}PROP "$newFgr"
done

for PROP in ro.vendor.build.security_patch ro.odm.build.security_patch ro.system.build.security_patch ro.product.build.security_patch; do
    ${'$'}RP -n ${'$'}PROP "$newSpl"
done

${'$'}RP -n ro.serialno "$serial"
${'$'}RP -n ro.boot.serialno "$serial"
${'$'}RP -n ro.product.board "$newBoard"
${'$'}RP -n ro.bootimage.build.date.utc "$newUtc"
${'$'}RP -n ro.runtime.firstboot "$newUtc"
${'$'}RP -n net.hostname "$newMod"
${'$'}RP -n net.bt.name "$newMod"
${'$'}RP -n ro.com.google.clientidbase "android-$brandLower"
${'$'}RP -n persist.vendor.camera.sensor.deviceName "s5khm2_ofilm_i"

i=0
while [ ${'$'}i -lt 10 ]; do
    ${'$'}RP -n ro.product.vendor_dlkm.model "$newMod"
    ${'$'}RP -n ro.product.vendor_dlkm.brand "$newBrd"
    ${'$'}RP -n ro.product.vendor_dlkm.device "$newDev"
    sleep 1
    i=${'$'}((i+1))
done

${'$'}RP -n ro.boot.verifiedbootstate "green"
${'$'}RP -n ro.boot.flash.locked "1"
${'$'}RP -n ro.boot.vbmeta.device_state "locked"
${'$'}RP -n ro.secure "1"
${'$'}RP -n ro.debuggable "0"
${'$'}RP -n ro.kernel.qemu "0"
${'$'}RP -n ro.boot.qemu "0"

${'$'}RP --delete setupwizard.feature.show_pixel_tos 2>/dev/null
for R_PROP in ${'$'}(getprop | grep -iE "pixelexperience|lineage|crdroid|evolution|derpfest|havoc|corvus|nusantara|arrow|ancient|syberia|superior|cherish" | cut -d'[' -f2 | cut -d']' -f1); do
    ${'$'}RP --delete "${'$'}R_PROP" 2>/dev/null
done

SSAID_FILE="/data/system/users/0/settings_ssaid.xml"
if [ -f "${'$'}SSAID_FILE" ]; then
    cp "${'$'}SSAID_FILE" "/data/adb/sapu_jagat/backup/ssaid_${'$'}(date +%Y%m%d_%H%M%S).xml"
    sed -i "s|name=\"userkey\" value=\"[^\"]*\" package=\"android\" defaultValue=\"[^\"]*\"|name=\"userkey\" value=\"$userKey\" package=\"android\" defaultValue=\"$userKey\"|g" "${'$'}SSAID_FILE"
fi
POSTEOF
chmod 755 "${'$'}BOOT_SCRIPT"

cat > "$SAPU_MOD_DIR/service.sh" << SERVICEEOF
#!/system/bin/sh
RP="${'$'}RP_BIN"
LOG="/data/adb/sapu_jagat/genti_hp.log"
TARGETS_FILE="/data/adb/sapu_jagat/targets.txt"
SSAID_FILE="/data/system/users/0/settings_ssaid.xml"

log_svc() { echo "[${'$'}(date '+%Y%m%d %H:%M:%S')] [SVC]  ${'$'}1" >> "${'$'}LOG"; }

until [ "${'$'}(getprop sys.boot_completed)" -eq 1 ]; do sleep 1; done
until cmd package list packages >/dev/null 2>&1; do sleep 1; done
sleep 2

settings put global device_name "$newMod"
settings put secure bluetooth_name "$newMod"
settings put system bluetooth_name "$newMod"
settings put global development_settings_enabled 0
settings put global captive_portal_mode 0
settings put global private_dns_mode off
settings put global captive_portal_server "connectivitycheck.gstatic.com"
settings put global captive_portal_https_url "https://connectivitycheck.gstatic.com/generate_204"
log_svc "Settings identitas selesai"

${'$'}RP -n persist.vendor.camera.exif.model "$newMod"
${'$'}RP -n persist.vendor.camera.exif.make "$newBrd"
${'$'}RP -n persist.vendor.camera.sensor.deviceName "s5khm2_ofilm_i"
${'$'}RP -n persist.sys.device_name "$newMod"
${'$'}RP -n persist.sys.timezone "Asia/Jakarta"

GSF_DB="/data/data/com.google.android.gsf/databases/gservices.db"
if [ -f "${'$'}GSF_DB" ]; then
    cp "${'$'}GSF_DB" "/data/adb/sapu_jagat/backup/gservices_${'$'}(date +%Y%m%d_%H%M%S).db"
    sqlite3 "${'$'}GSF_DB" "UPDATE main SET value='$gsfDec' WHERE name='android_id';" 2>/dev/null
    log_svc "GSF ID -> $gsfDec"
fi

if [ "$spoofWifiMac" = "1" ]; then
    ip link set wlan0 down 2>/dev/null
    ip link set wlan0 address "$macAddr" 2>/dev/null
    ip link set wlan0 up 2>/dev/null
    log_svc "Wi-Fi MAC -> $macAddr"
fi

if [ -f "${'$'}TARGETS_FILE" ] && [ -f "${'$'}SSAID_FILE" ]; then
    while IFS= read -r T_PKG || [ -n "${'$'}T_PKG" ]; do
        [ -z "${'$'}T_PKG" ] && continue
        NEW_SSAID=${'$'}(cat /proc/sys/kernel/random/uuid | tr -d '-' | cut -c1-16)
        if grep -q "package=\"${'$'}T_PKG\"" "${'$'}SSAID_FILE"; then
            sed -i "s|value=\"[^\"]*\" package=\"${'$'}T_PKG\" defaultValue=\"[^\"]*\"|value=\"${'$'}NEW_SSAID\" package=\"${'$'}T_PKG\" defaultValue=\"${'$'}NEW_SSAID\"|g" "${'$'}SSAID_FILE"
            log_svc "SSAID ${'$'}T_PKG -> ${'$'}NEW_SSAID"
        fi
    done < "${'$'}TARGETS_FILE"
fi
SERVICEEOF
chmod 755 "$SAPU_MOD_DIR/service.sh"
        """.trimIndent()

        onStatus("Menulis system.prop, bind-mount build.prop & whiteout XML...")
        Shell.cmd(builderScript).exec()

        if (clearTargetsNow) {
            onStatus("Membersihkan data aplikasi target di targets.txt...")
            Shell.cmd(
                """
                if [ -f "$SAPU_WORK_DIR/targets.txt" ]; then
                    while IFS= read -r T_PKG || [ -n "${'$'}T_PKG" ]; do
                        [ -z "${'$'}T_PKG" ] && continue
                        pm clear "${'$'}T_PKG" >/dev/null 2>&1
                    done < "$SAPU_WORK_DIR/targets.txt"
                fi
                """.trimIndent()
            ).exec()
        }

        if (applyLiveResetprop) {
            onStatus("Menerapkan live resetprop & settings langsung...")
            Shell.cmd("sh \"$SAPU_MOD_DIR/post-fs-data.sh\" >/dev/null 2>&1 &").exec()
            delay(600)
            Shell.cmd(
                "settings put global device_name \"$newMod\"",
                "settings put secure bluetooth_name \"$newMod\"",
                "settings put system bluetooth_name \"$newMod\""
            ).exec()
            if (spoofWifiMac) {
                Shell.cmd("ip link set wlan0 down; ip link set wlan0 address \"$macAddr\"; ip link set wlan0 up").exec()
            }
        }
    }

    suspend fun removeSpooferModule() {
        Shell.cmd("rm -rf \"$SAPU_MOD_DIR\"").exec()
    }
}

object VaultEngine {

    suspend fun backupApp(
        app: AppEntry,
        cleanProfileName: String,
        includeApk: Boolean,
        includeInternal: Boolean,
        includeExternal: Boolean,
        includeIdentity: Boolean,
        onStatus: suspend (String) -> Unit
    ) {
        val dest = "$VAULT_ROOT_PATH/${app.packageName}/$cleanProfileName"
        val nowStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())

        onStatus("[${app.label}] Menghentikan proses & menyiapkan folder...")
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
            onStatus("[${app.label}] Menyalin Base & Split APK...")
            Shell.cmd(
                "for p in ${'$'}(pm path \"${app.packageName}\" | cut -d':' -f2); do cp \"${'$'}p\" \"$dest/\"; done"
            ).exec()
        }

        if (includeInternal) {
            onStatus("[${app.label}] Mengarsipkan data internal (/data/data & user_de)...")
            Shell.cmd(
                "if [ -d \"/data/data/${app.packageName}\" ]; then tar -czf \"$dest/internal.tar.gz\" --exclude=\"./cache\" --exclude=\"./code_cache\" --exclude=\"./no_backup\" -C \"/data/data/${app.packageName}\" . 2>/dev/null; fi",
                "if [ -d \"/data/user_de/0/${app.packageName}\" ]; then tar -czf \"$dest/user_de.tar.gz\" --exclude=\"./cache\" --exclude=\"./code_cache\" --exclude=\"./no_backup\" -C \"/data/user_de/0/${app.packageName}\" . 2>/dev/null; fi"
            ).exec()
        }

        if (includeExternal) {
            onStatus("[${app.label}] Mengarsipkan data eksternal (Android/data & obb)...")
            Shell.cmd(
                "if [ -d \"/storage/emulated/0/Android/data/${app.packageName}\" ]; then tar -czf \"$dest/external.tar.gz\" --exclude=\"./cache\" -C \"/storage/emulated/0/Android/data/${app.packageName}\" . 2>/dev/null; fi",
                "if [ -d \"/storage/emulated/0/Android/obb/${app.packageName}\" ]; then tar -czf \"$dest/obb.tar.gz\" -C \"/storage/emulated/0/Android/obb/${app.packageName}\" . 2>/dev/null; fi"
            ).exec()
        }

        if (includeIdentity) {
            onStatus("[${app.label}] Mengekstrak App SSAID, ADID & snapshot prop...")
            val ssaidCmd = """
                mkdir -p "$dest/identity"
                SSAID_FILE="/data/system/users/0/settings_ssaid.xml"
                if [ -f "${'$'}SSAID_FILE" ]; then
                    APP_SSAID=${'$'}(grep "package=\"${app.packageName}\"" "${'$'}SSAID_FILE" | sed -n 's/.*value="\([^"]*\)".*/\1/p' | head -n1)
                    if [ -n "${'$'}APP_SSAID" ]; then
                        echo "BACKUP_APP_SSAID=\"${'$'}APP_SSAID\"" > "$dest/app_ssaid.env"
                    fi
                fi
                ADID_FILE="/data/system/users/0/adid_settings.xml"
                if [ -f "${'$'}ADID_FILE" ]; then
                    cp "${'$'}ADID_FILE" "$dest/identity/adid_settings.xml" 2>/dev/null
                fi
                getprop > "$dest/identity/system.prop" 2>/dev/null
                [ -f "/system/build.prop" ] && cp "/system/build.prop" "$dest/identity/build.prop" 2>/dev/null
            """.trimIndent()
            Shell.cmd(ssaidCmd).exec()
        }
    }

    suspend fun restoreSnapshot(
        context: Context,
        snap: VaultSnapshot,
        onStatus: suspend (String) -> Unit
    ) {
        val src = "$VAULT_ROOT_PATH/${snap.packageName}/${snap.profileName}"
        val pkg = snap.packageName

        if (snap.hasApk) {
            onStatus("[${snap.appLabel}] Memeriksa versi APK...")
            val smartInstallCmd = """
                BACKUP_VER=${'$'}(grep '^VERSION_CODE=' "$src/meta.env" 2>/dev/null | head -n1 | cut -d'=' -f2- | tr -d '"')
                INSTALLED_VER=${'$'}(dumpsys package "$pkg" 2>/dev/null | grep -m1 "versionCode=" | sed 's/.*versionCode=\([0-9]*\).*/\1/')
                if [ -z "${'$'}INSTALLED_VER" ] || [ -z "${'$'}BACKUP_VER" ] || [ "${'$'}INSTALLED_VER" != "${'$'}BACKUP_VER" ]; then
                    pm install-multiple -r -g "$src"/*.apk >/dev/null 2>&1 || pm install -r -g "$src/base.apk" >/dev/null 2>&1
                fi
            """.trimIndent()
            Shell.cmd(smartInstallCmd).exec()
            delay(800)
        }

        Shell.cmd("am force-stop \"$pkg\" 2>/dev/null").exec()

        if (snap.hasInternal) {
            onStatus("[${snap.appLabel}] Memulihkan data internal & izin UID...")
            val pmUid = try {
                context.packageManager.getApplicationInfo(pkg, 0).uid
            } catch (_: Exception) {
                -1
            }
            val restoreIntCmd = """
                APP_UID="$pmUid"
                if [ "${'$'}APP_UID" -le 0 ] 2>/dev/null; then
                    APP_UID=${'$'}(grep "^$pkg " /data/system/packages.list 2>/dev/null | awk '{print ${'$'}2}')
                fi
                if [ -f "$src/internal.tar.gz" ] && [ -d "/data/data/$pkg" ]; then
                    rm -rf "/data/data/$pkg"/*
                    tar -xzf "$src/internal.tar.gz" -C "/data/data/$pkg"
                    if [ -n "${'$'}APP_UID" ] && [ "${'$'}APP_UID" -gt 0 ] 2>/dev/null; then
                        chown -R "${'$'}APP_UID:${'$'}APP_UID" "/data/data/$pkg"
                    fi
                    restorecon -R "/data/data/$pkg" 2>/dev/null
                fi
                if [ -f "$src/user_de.tar.gz" ] && [ -d "/data/user_de/0/$pkg" ]; then
                    rm -rf "/data/user_de/0/$pkg"/*
                    tar -xzf "$src/user_de.tar.gz" -C "/data/user_de/0/$pkg"
                    if [ -n "${'$'}APP_UID" ] && [ "${'$'}APP_UID" -gt 0 ] 2>/dev/null; then
                        chown -R "${'$'}APP_UID:${'$'}APP_UID" "/data/user_de/0/$pkg"
                    fi
                    restorecon -R "/data/user_de/0/$pkg" 2>/dev/null
                fi
            """.trimIndent()
            Shell.cmd(restoreIntCmd).exec()
        }

        if (snap.hasExternal) {
            onStatus("[${snap.appLabel}] Memulihkan data eksternal & OBB...")
            Shell.cmd(
                """
                if [ -f "$src/external.tar.gz" ]; then
                    mkdir -p "/storage/emulated/0/Android/data/$pkg"
                    rm -rf "/storage/emulated/0/Android/data/$pkg"/*
                    tar -xzf "$src/external.tar.gz" -C "/storage/emulated/0/Android/data/$pkg"
                fi
                if [ -f "$src/obb.tar.gz" ]; then
                    mkdir -p "/storage/emulated/0/Android/obb/$pkg"
                    rm -rf "/storage/emulated/0/Android/obb/$pkg"/*
                    tar -xzf "$src/obb.tar.gz" -C "/storage/emulated/0/Android/obb/$pkg"
                fi
                """.trimIndent()
            ).exec()
        }

        if (snap.hasIdentity) {
            onStatus("[${snap.appLabel}] Memulihkan App SSAID & ADID XML...")
            val restoreSsaidCmd = """
                SSAID_FILE="/data/system/users/0/settings_ssaid.xml"
                if [ -f "$src/app_ssaid.env" ] && [ -f "${'$'}SSAID_FILE" ]; then
                    BACKUP_APP_SSAID=${'$'}(grep '^BACKUP_APP_SSAID=' "$src/app_ssaid.env" | head -n1 | cut -d'=' -f2- | tr -d '"')
                    if [ -n "${'$'}BACKUP_APP_SSAID" ]; then
                        if ! grep -q "package=\"$pkg\"" "${'$'}SSAID_FILE"; then
                            monkey -p "$pkg" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
                            sleep 2
                            am force-stop "$pkg" 2>/dev/null
                        fi
                        if grep -q "package=\"$pkg\"" "${'$'}SSAID_FILE"; then
                            sed -i "s|value=\"[^\"]*\" package=\"$pkg\" defaultValue=\"[^\"]*\"|value=\"${'$'}BACKUP_APP_SSAID\" package=\"$pkg\" defaultValue=\"${'$'}BACKUP_APP_SSAID\"|g" "${'$'}SSAID_FILE"
                            chown system:system "${'$'}SSAID_FILE" 2>/dev/null
                            chmod 600 "${'$'}SSAID_FILE" 2>/dev/null
                            restorecon "${'$'}SSAID_FILE" 2>/dev/null
                        fi
                    fi
                fi
                if [ -f "$src/identity/adid_settings.xml" ] && [ -d "/data/system/users/0" ]; then
                    cp "$src/identity/adid_settings.xml" "/data/system/users/0/adid_settings.xml" 2>/dev/null
                    chown system:system "/data/system/users/0/adid_settings.xml" 2>/dev/null
                    chmod 600 "/data/system/users/0/adid_settings.xml" 2>/dev/null
                    restorecon "/data/system/users/0/adid_settings.xml" 2>/dev/null
                fi
            """.trimIndent()
            Shell.cmd(restoreSsaidCmd).exec()
        }
    }
}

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
                    "VISITING" -> LinkVisitStatus.VISITING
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
            obj.put("status", item.status.name)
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
        if (intent?.getBooleanExtra(ScriptWidgetProvider.EXTRA_OPEN_CONSOLE, false) == true) {
            ConsoleOutputBus.requestOpenConsole()
        }

        val darkScheme = darkColorScheme(
            primary = KimPalette.AccentGold,
            onPrimary = Color(0xFF111115),
            secondary = KimPalette.AccentEmerald,
            background = KimPalette.BgCanvas,
            surface = KimPalette.SurfaceCard,
            surfaceVariant = KimPalette.SurfaceElevated,
            onBackground = KimPalette.TextPrimary,
            onSurface = KimPalette.TextPrimary,
            error = KimPalette.AccentCoral
        )
        setContent {
            MaterialTheme(colorScheme = darkScheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = KimPalette.BgCanvas
                ) {
                    KimToolMainScreen()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(ScriptWidgetProvider.EXTRA_OPEN_CONSOLE, false)) {
            ConsoleOutputBus.requestOpenConsole()
        }
    }
}

@Composable
fun KimToolMainScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    var isRootAvailable by remember { mutableStateOf(false) }

    var cachedApps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var isScanningApps by remember { mutableStateOf(false) }

    var cachedSnapshots by remember { mutableStateOf<List<VaultSnapshot>>(emptyList()) }
    var isScanningVault by remember { mutableStateOf(false) }

    // Jika widget diklik saat app sudah berjalan, otomatis berpindah ke tab Skrip (Console Terminal)
    LaunchedEffect(Unit) {
        var lastSignal = ConsoleOutputBus.openConsoleSignal
        while (isActive) {
            val sig = ConsoleOutputBus.openConsoleSignal
            if (sig != lastSignal) {
                lastSignal = sig
                selectedTab = 0
            }
            delay(200)
        }
    }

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
                    has_int=0; { [ -f "${'$'}d/internal.tar.gz" ] || [ -f "${'$'}d/user_de.tar.gz" ]; } && has_int=1
                    has_ext=0; { [ -f "${'$'}d/external.tar.gz" ] || [ -f "${'$'}d/obb.tar.gz" ]; } && has_ext=1
                    has_id=0; { [ -f "${'$'}d/app_ssaid.env" ] || [ -d "${'$'}d/identity" ]; } && has_id=1
                    echo "ITEM|${'$'}pkg|${'$'}lbl|${'$'}prof|${'$'}crt|${'$'}sz_kb|${'$'}has_apk|${'$'}has_int|${'$'}has_ext|${'$'}has_id"
                done
            """.trimIndent()

            val lines = Shell.cmd(scanScript).exec().out
            val list = lines.mapNotNull { line ->
                if (!line.startsWith("ITEM|")) return@mapNotNull null
                val parts = line.split("|")
                if (parts.size < 10) return@mapNotNull null
                val kb = parts[5].toLongOrNull() ?: 0L
                val sizeMb = String.format(Locale.US, "%.2f MB", kb / 1024.0)
                VaultSnapshot(
                    packageName = parts[1],
                    appLabel = parts[2],
                    profileName = parts[3],
                    createdAt = parts[4],
                    sizeKb = kb,
                    sizeText = sizeMb,
                    hasApk = parts[6] == "1",
                    hasInternal = parts[7] == "1",
                    hasExternal = parts[8] == "1",
                    hasIdentity = parts[9] == "1"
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
            // Sinkronisasi modul sapu_jagat ke /data/adb/sapu_jagat/ agar siap dipanggil via skrip & widget
            val seededList = BuiltinScriptsRepository.ensureDefaultModulesSeeded(context)
            if (root) {
                val sapuItem = seededList.find { it.id == "builtin_sapu_jagat" }
                val devText = BuiltinScriptsRepository.DEFAULT_DEVICES_TXT
                Shell.cmd(
                    "mkdir -p \"$SAPU_WORK_DIR\" \"$SAPU_WORK_DIR/vaults\" \"$SAPU_WORK_DIR/backup\"",
                    if (sapuItem != null) "cp \"${sapuItem.path}\" \"$SAPU_WORK_DIR/sapu.sh\" && chmod 755 \"$SAPU_WORK_DIR/sapu.sh\"" else "true",
                    "if [ ! -f \"$SAPU_WORK_DIR/devices.txt\" ]; then cat << 'EOF' > \"$SAPU_WORK_DIR/devices.txt\"\n$devText\nEOF\nfi"
                ).exec()
            }
            withContext(Dispatchers.Main) {
                isRootAvailable = root
                refreshApps()
                refreshVault()
            }
        }
    }

    val tabs = listOf("Skrip", "Visit", "Backup", "Restore", "Spoofer")

    Scaffold(
        containerColor = KimPalette.BgCanvas,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF16151C), KimPalette.BgCanvas)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, KimPalette.AccentGold, CircleShape)
                                .padding(2.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.logo_header),
                                contentDescription = "KimTool Logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        }
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "KimTool",
                                    color = KimPalette.TextPrimary,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(KimPalette.AccentGoldSoft)
                                        .padding(horizontal = 6.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = "v2.4",
                                        color = KimPalette.AccentGold,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                            Text(
                                text = "Root Terminal • Sapu Jagat • Vault • Spoofer",
                                color = KimPalette.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    val statusColor = if (isRootAvailable) KimPalette.AccentEmerald else KimPalette.AccentCoral
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(statusColor.copy(alpha = 0.14f))
                            .border(1.dp, statusColor.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Text(
                            text = if (isRootAvailable) "ROOT" else "NO ROOT",
                            color = statusColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(KimPalette.SurfaceCard)
                        .border(1.dp, KimPalette.BorderHairline, RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    tabs.forEachIndexed { index, title ->
                        val active = selectedTab == index
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) KimPalette.AccentGold else Color.Transparent)
                                .clickable { selectedTab = index }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = title,
                                color = if (active) Color(0xFF111115) else KimPalette.TextSecondary,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(KimPalette.BgCanvas)
                .padding(padding)
        ) {
            when (selectedTab) {
                0 -> ManualScriptRunnerTab(isRootAvailable = isRootAvailable)
                1 -> AutoVisitTab(isRootAvailable = isRootAvailable)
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
                    onRefresh = {
                        refreshVault()
                        refreshApps()
                    }
                )
                4 -> DeviceSpooferTab(
                    isRootAvailable = isRootAvailable,
                    installedApps = cachedApps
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

    var savedScripts by remember {
        mutableStateOf(BuiltinScriptsRepository.ensureDefaultModulesSeeded(context))
    }
    var activeScriptName by remember { mutableStateOf<String?>(ConsoleOutputBus.activeScriptName) }
    var activeScriptPath by remember { mutableStateOf<String?>(ConsoleOutputBus.activeScriptPath) }
    var activePid by remember { mutableStateOf<String?>(ConsoleOutputBus.activePid) }
    var activeWidgetId by remember { mutableIntStateOf(ConsoleOutputBus.activeWidgetId) }
    var showScriptListDialog by remember { mutableStateOf(false) }

    var logsText by remember { mutableStateOf(ConsoleOutputBus.snapshot()) }

    // Sinkronisasi real-time dengan ConsoleOutputBus (menangkap output baik dari UI maupun Widget)
    LaunchedEffect(Unit) {
        var lastVersion = -1
        while (isActive) {
            activeScriptName = ConsoleOutputBus.activeScriptName
            activeScriptPath = ConsoleOutputBus.activeScriptPath
            activePid = ConsoleOutputBus.activePid
            activeWidgetId = ConsoleOutputBus.activeWidgetId

            val v = ConsoleOutputBus.version
            if (v != lastVersion) {
                lastVersion = v
                logsText = ConsoleOutputBus.snapshot()
                delay(35)
                logScrollState.scrollTo(logScrollState.maxValue)
            }
            delay(80)
        }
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
                        ConsoleOutputBus.appendLine("[+] Ditambahkan: $displayName")
                        Toast.makeText(context, "✔ $displayName ditambahkan", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        ConsoleOutputBus.appendLine("[ERROR] Gagal mengimpor file: ${e.message}")
                    }
                }
            }
        }
    }

    fun startScript(item: SavedScriptItem) {
        if (ConsoleOutputBus.activeScriptName != null) return
        val fullPath = item.path
        val pidFile = "/data/local/tmp/kimtool_active.pid"
        ConsoleOutputBus.activeScriptName = item.name
        ConsoleOutputBus.activeScriptPath = fullPath
        ConsoleOutputBus.activeWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        ConsoleOutputBus.appendLine("\n▶ [MULAI] ${item.name}")

        val liveCallback = object : CallbackList<String>() {
            override fun onAddElement(line: String?) {
                line?.let { ConsoleOutputBus.appendLine(it) }
            }
        }

        scope.launch(Dispatchers.IO) {
            val sapuManaged = File(ScriptRepository.getManagedScriptsDir(context), "builtin_sapu_jagat.sh")
            if (sapuManaged.exists()) {
                Shell.cmd(
                    "mkdir -p \"$SAPU_WORK_DIR\" \"$SAPU_WORK_DIR/vaults\" \"$SAPU_WORK_DIR/backup\"",
                    "cp \"${sapuManaged.absolutePath}\" \"$SAPU_WORK_DIR/sapu.sh\"",
                    "chmod 755 \"$SAPU_WORK_DIR/sapu.sh\""
                ).exec()
            }

            val cmd = """
                sh "$fullPath" &
                CHILD_PID=${'$'}!
                echo ${'$'}CHILD_PID > "$pidFile"
                wait ${'$'}CHILD_PID
                EXIT_CODE=${'$'}?
                rm -f "$pidFile"
                exit ${'$'}EXIT_CODE
            """.trimIndent()

            launch {
                delay(280)
                val pid = Shell.cmd("cat \"$pidFile\" 2>/dev/null").exec().out.firstOrNull()?.trim()
                if (!pid.isNullOrEmpty()) {
                    ConsoleOutputBus.activePid = pid
                }
            }

            val execResult = Shell.cmd(cmd).to(liveCallback).exec()
            ConsoleOutputBus.appendLine("■ [SELESAI] ${item.name} (Exit Code: ${execResult.code})")
            ConsoleOutputBus.activeScriptName = null
            ConsoleOutputBus.activeScriptPath = null
            ConsoleOutputBus.activePid = null
        }
    }

    fun stopActiveScript() {
        val pid = ConsoleOutputBus.activePid
        val name = ConsoleOutputBus.activeScriptName ?: return
        val path = ConsoleOutputBus.activeScriptPath
        val wId = ConsoleOutputBus.activeWidgetId

        scope.launch(Dispatchers.IO) {
            if (wId != AppWidgetManager.INVALID_APPWIDGET_ID && path != null) {
                val stopIntent = Intent(context, ScriptWidgetService::class.java).apply {
                    action = ScriptWidgetProvider.ACTION_STOP_WIDGET_SCRIPT
                    putExtra(ScriptWidgetProvider.EXTRA_SCRIPT_PATH, path)
                    putExtra(ScriptWidgetProvider.EXTRA_SCRIPT_NAME, name)
                    putExtra(ScriptWidgetProvider.EXTRA_WIDGET_ID, wId)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(stopIntent)
                } else {
                    context.startService(stopIntent)
                }
            } else {
                if (!pid.isNullOrEmpty()) {
                    Shell.cmd("pkill -9 -P $pid 2>/dev/null; kill -9 $pid 2>/dev/null; rm -f /data/local/tmp/kimtool_active.pid").exec()
                }
                if (!path.isNullOrEmpty()) {
                    Shell.cmd("pkill -9 -f \"$path\" 2>/dev/null").exec()
                }
                ConsoleOutputBus.appendLine("✖ [DIHENTIKAN PAKSA] $name")
                ConsoleOutputBus.activeScriptName = null
                ConsoleOutputBus.activeScriptPath = null
                ConsoleOutputBus.activePid = null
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
        ConsoleOutputBus.appendLine("[-] Dihapus: ${item.name}")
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
            .background(KimPalette.BgCanvas)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            color = KimPalette.SurfaceCard,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, KimPalette.BorderHairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { showScriptListDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KimPalette.AccentGold,
                        contentColor = Color(0xFF111115)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Daftar Skrip & Modul (${savedScripts.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, KimPalette.BorderHairline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = KimPalette.TextPrimary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("+ Pilih File .sh", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            addMode = 0
                            inputName = ""
                            inputContent = "#!/system/bin/sh\n"
                            inputPath = "/storage/emulated/0/"
                            showAddDialog = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, KimPalette.BorderHairline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = KimPalette.TextPrimary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("+ Buat / Path", fontSize = 12.sp)
                    }
                }
            }
        }

        if (activeScriptName != null) {
            Surface(
                color = KimPalette.AccentEmeraldSoft,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, KimPalette.AccentEmerald.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (activeWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) "WIDGET SEDANG BERJALAN" else "SEDANG BERJALAN",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = KimPalette.AccentEmerald
                        )
                        Text(
                            text = activeScriptName ?: "",
                            fontWeight = FontWeight.Bold,
                            color = KimPalette.TextPrimary,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    FilledIconButton(
                        onClick = { stopActiveScript() },
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = KimPalette.AccentCoral)
                    ) {
                        StopSquareIcon(tint = Color.White)
                    }
                }
            }
        }

        Surface(
            color = Color(0xFF09090C),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, KimPalette.BorderHairline),
            modifier = Modifier.fillMaxSize()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(KimPalette.SurfaceCard)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(KimPalette.AccentCoral))
                        Box(Modifier.size(8.dp).clip(CircleShape).background(KimPalette.AccentGold))
                        Box(Modifier.size(8.dp).clip(CircleShape).background(KimPalette.AccentEmerald))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "root@kimtool:~# CONSOLE OUTPUT",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = KimPalette.TextSecondary
                        )
                    }
                    TextButton(
                        onClick = {
                            ConsoleOutputBus.clear()
                            logsText = ""
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("Clear", fontSize = 11.sp, color = KimPalette.AccentGold)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                        .verticalScroll(logScrollState)
                ) {
                    Text(
                        text = logsText,
                        color = KimPalette.AccentEmerald,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            }
        }
    }

    if (showScriptListDialog) {
        Dialog(
            onDismissRequest = { showScriptListDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                color = KimPalette.SurfaceCard,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, KimPalette.BorderHairline),
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .heightIn(max = 560.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Daftar Skrip & Modul (${savedScripts.size})",
                                color = KimPalette.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "Ketuk ikon kotak 4-titik untuk membuat Widget Home Screen",
                                color = KimPalette.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        IconButton(
                            onClick = { showScriptListDialog = false },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Tutup", tint = KimPalette.TextSecondary)
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(savedScripts, key = { it.id }) { item ->
                            val isThisRunning = activeScriptPath == item.path
                            val isBuiltin = item.id.startsWith("builtin_")
                            Surface(
                                color = KimPalette.SurfaceElevated,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, KimPalette.BorderHairline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.name,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = KimPalette.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (isBuiltin) "Modul Terintegrasi • Widget Ready" else if (item.isManaged) "Internal • Managed" else item.path,
                                            fontSize = 11.sp,
                                            color = if (isBuiltin) KimPalette.AccentGold else KimPalette.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    if (isThisRunning) {
                                        FilledIconButton(
                                            onClick = { stopActiveScript() },
                                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = KimPalette.AccentCoral),
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            StopSquareIcon(tint = Color.White)
                                        }
                                    } else {
                                        FilledIconButton(
                                            onClick = {
                                                showScriptListDialog = false
                                                startScript(item)
                                            },
                                            enabled = isRootAvailable && activeScriptName == null,
                                            colors = IconButtonDefaults.filledIconButtonColors(
                                                containerColor = KimPalette.AccentEmerald,
                                                contentColor = Color(0xFF111115)
                                            ),
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = "Mulai", modifier = Modifier.size(19.dp))
                                        }
                                    }

                                    OutlinedIconButton(
                                        onClick = { pinScriptWidget(item) },
                                        border = BorderStroke(1.dp, KimPalette.AccentGold.copy(alpha = 0.5f)),
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        WidgetGridIcon(tint = KimPalette.AccentGold)
                                    }

                                    if (item.isManaged) {
                                        OutlinedIconButton(
                                            onClick = { openEditDialog(item) },
                                            enabled = !isThisRunning,
                                            border = BorderStroke(1.dp, KimPalette.BorderHairline),
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit", tint = KimPalette.AccentSky, modifier = Modifier.size(16.dp))
                                        }
                                    }

                                    if (!isBuiltin) {
                                        IconButton(
                                            onClick = { deleteScript(item) },
                                            enabled = !isThisRunning,
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = KimPalette.AccentCoral, modifier = Modifier.size(18.dp))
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

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = KimPalette.SurfaceCard,
            title = { Text("Tambah Skrip Manual", color = KimPalette.TextPrimary, fontWeight = FontWeight.Bold) },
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
                            ConsoleOutputBus.appendLine("[+] Skrip dibuat: $finalName")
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
                                ConsoleOutputBus.appendLine("[+] Path ditambahkan: $finalName ($cleanPath)")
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
            containerColor = KimPalette.SurfaceCard,
            title = { Text("Edit ${target.name}", color = KimPalette.TextPrimary, fontWeight = FontWeight.Bold) },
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
                        label = { Text("Isi Kode Shell (Ubah PKG di sini jika perlu)") },
                        minLines = 6,
                        maxLines = 12,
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
                        ConsoleOutputBus.appendLine("[*] Skrip diperbarui: $finalName")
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
fun AutoVisitTab(isRootAvailable: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var linkList by remember { mutableStateOf(LinkRepository.loadLinks(context)) }
    var delaySecondsText by remember { mutableStateOf(LinkRepository.loadDelay(context).toString()) }
    var useHeadlessWebView by remember { mutableStateOf(LinkRepository.loadHeadless(context)) }
    var loopEnabled by remember { mutableStateOf(LinkRepository.loadLoop(context)) }
    var autoDeleteVisited by remember { mutableStateOf(LinkRepository.loadAutoDelete(context)) }
    var showWebPreview by remember { mutableStateOf(false) }

    var isHeadlessVisiting by remember { mutableStateOf(false) }
    var headlessCurrentUrl by remember { mutableStateOf<String?>(null) }
    var headlessCountdown by remember { mutableIntStateOf(0) }
    var headlessVisitedCount by remember { mutableIntStateOf(0) }

    var serviceRunning by remember { mutableStateOf(AutoVisitStateHolder.isRunning) }
    var serviceUrl by remember { mutableStateOf(AutoVisitStateHolder.currentUrl) }
    var serviceCountdown by remember { mutableIntStateOf(AutoVisitStateHolder.countdownSec) }

    var canDrawOverlays by remember { mutableStateOf(Settings.canDrawOverlays(context)) }

    var showAddLinksDialog by remember { mutableStateOf(false) }
    var rawLinksInput by remember { mutableStateOf("") }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pageLoadedSignal by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        var lastTick = -1
        while (isActive) {
            canDrawOverlays = Settings.canDrawOverlays(context)
            serviceRunning = AutoVisitStateHolder.isRunning
            serviceUrl = AutoVisitStateHolder.currentUrl
            serviceCountdown = AutoVisitStateHolder.countdownSec
            val tick = AutoVisitStateHolder.syncTick
            if (tick != lastTick) {
                lastTick = tick
                linkList = LinkRepository.loadLinks(context)
            }
            delay(400)
        }
    }

    val isAnyVisiting = isHeadlessVisiting || serviceRunning
    val activeUrlDisplay = if (serviceRunning) serviceUrl else headlessCurrentUrl
    val activeCountdownDisplay = if (serviceRunning) serviceCountdown else headlessCountdown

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
                            Toast.makeText(context, "✔ ${added.size} link diimpor", Toast.LENGTH_SHORT).show()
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

    LaunchedEffect(isHeadlessVisiting) {
        if (!isHeadlessVisiting) {
            headlessCurrentUrl = null
            headlessCountdown = 0
            return@LaunchedEffect
        }

        while (isActive && isHeadlessVisiting) {
            var targetIndex = linkList.indexOfFirst { it.status == LinkVisitStatus.PENDING }

            if (targetIndex == -1) {
                if (loopEnabled && linkList.isNotEmpty()) {
                    val resetList = linkList.map { it.copy(status = LinkVisitStatus.PENDING) }
                    updateLinks(resetList)
                    targetIndex = 0
                } else {
                    isHeadlessVisiting = false
                    Toast.makeText(context, "✔ Semua link selesai dikunjungi!", Toast.LENGTH_SHORT).show()
                    break
                }
            }

            val currentItem = linkList[targetIndex]
            headlessCurrentUrl = currentItem.url
            headlessCountdown = 0

            updateLinks(
                linkList.map {
                    if (it.id == currentItem.id) it.copy(status = LinkVisitStatus.VISITING) else it
                }
            )

            pageLoadedSignal = false
            webViewRef?.let { wv ->
                wv.settings.blockNetworkImage = !showWebPreview
                wv.loadUrl(currentItem.url)
            }
            var elapsedMs = 0
            while (isActive && isHeadlessVisiting && !pageLoadedSignal && elapsedMs < 12000) {
                delay(250)
                elapsedMs += 250
            }
            webViewRef?.stopLoading()

            if (!isHeadlessVisiting) break

            headlessVisitedCount++
            if (autoDeleteVisited) {
                updateLinks(linkList.filterNot { it.id == currentItem.id })
            } else {
                updateLinks(
                    linkList.map {
                        if (it.id == currentItem.id) it.copy(status = LinkVisitStatus.DONE) else it
                    }
                )
            }

            val hasNext = linkList.any { it.status == LinkVisitStatus.PENDING } || (loopEnabled && linkList.isNotEmpty())
            if (!hasNext) {
                isHeadlessVisiting = false
                Toast.makeText(context, "✔ Auto Visit selesai ($headlessVisitedCount link)", Toast.LENGTH_SHORT).show()
                break
            }

            val delaySec = (delaySecondsText.toIntOrNull() ?: 5).coerceIn(1, 3600)
            for (rem in delaySec downTo 1) {
                if (!isActive || !isHeadlessVisiting) break
                headlessCountdown = rem
                delay(1000)
            }
            headlessCountdown = 0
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
            .background(KimPalette.BgCanvas)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    rawLinksInput = ""
                    showAddLinksDialog = true
                },
                enabled = !isAnyVisiting,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = KimPalette.AccentGold,
                    contentColor = Color(0xFF111115)
                ),
                modifier = Modifier.weight(1f)
            ) {
                Text("+ Tambah Link", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = { txtPickerLauncher.launch(arrayOf("text/plain", "*/*")) },
                enabled = !isAnyVisiting,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, KimPalette.BorderHairline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = KimPalette.TextPrimary),
                modifier = Modifier.weight(1f)
            ) {
                Text("+ Impor .txt", fontSize = 13.sp)
            }
        }

        if (!useHeadlessWebView && !isRootAvailable && !canDrawOverlays) {
            Surface(
                color = KimPalette.AccentGoldSoft,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, KimPalette.AccentGold.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Aktifkan izin Overlay agar Chrome otomatis membuka link berikutnya dari background.",
                        color = KimPalette.TextPrimary,
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                            context.startActivity(intent)
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Izinkan", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Surface(
            color = KimPalette.SurfaceCard,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, KimPalette.BorderHairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                        enabled = !isAnyVisiting,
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
                                enabled = !isAnyVisiting,
                                label = { Text("${preset}d", fontSize = 11.sp) }
                            )
                        }
                    }
                }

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
                        enabled = !isAnyVisiting,
                        label = { Text("Headless WebView", fontSize = 11.sp) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = !useHeadlessWebView,
                        onClick = {
                            useHeadlessWebView = false
                            LinkRepository.saveHeadless(context, false)
                        },
                        enabled = !isAnyVisiting,
                        label = { Text("Browser Luar (Auto)", fontSize = 11.sp) },
                        modifier = Modifier.weight(1f)
                    )
                }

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
                        Text("Loop", fontSize = 12.sp, color = KimPalette.TextPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = autoDeleteVisited,
                            onCheckedChange = {
                                autoDeleteVisited = it
                                LinkRepository.saveAutoDelete(context, it)
                            }
                        )
                        Text("Auto Hapus", fontSize = 12.sp, color = KimPalette.TextPrimary)
                    }
                    if (useHeadlessWebView) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = showWebPreview,
                                onCheckedChange = { showWebPreview = it }
                            )
                            Text("Preview", fontSize = 12.sp, color = KimPalette.TextPrimary)
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isAnyVisiting) {
                Button(
                    onClick = {
                        isHeadlessVisiting = false
                        webViewRef?.stopLoading()
                        val stopSvc = Intent(context, AutoVisitService::class.java).apply {
                            action = AutoVisitService.ACTION_STOP
                        }
                        context.startService(stopSvc)
                        updateLinks(
                            linkList.map {
                                if (it.status == LinkVisitStatus.VISITING) it.copy(status = LinkVisitStatus.PENDING) else it
                            }
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = KimPalette.AccentCoral),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("■ Stop Auto Visit", fontWeight = FontWeight.Bold, color = Color.White)
                }
            } else {
                Button(
                    onClick = {
                        if (linkList.isEmpty()) {
                            Toast.makeText(context, "Tambahkan link terlebih dahulu!", Toast.LENGTH_SHORT).show()
                        } else if (useHeadlessWebView) {
                            headlessVisitedCount = 0
                            isHeadlessVisiting = true
                        } else {
                            val startSvc = Intent(context, AutoVisitService::class.java).apply {
                                action = AutoVisitService.ACTION_START
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                context.startForegroundService(startSvc)
                            } else {
                                context.startService(startSvc)
                            }
                        }
                    },
                    enabled = linkList.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KimPalette.AccentEmerald,
                        contentColor = Color(0xFF111115)
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("▶ Mulai Auto Visit (${linkList.size})", fontWeight = FontWeight.Bold)
                }
            }

            OutlinedButton(
                onClick = {
                    updateLinks(linkList.map { it.copy(status = LinkVisitStatus.PENDING) })
                },
                enabled = !isAnyVisiting && doneCount > 0,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, KimPalette.BorderHairline)
            ) {
                Text("Reset", fontSize = 12.sp)
            }

            TextButton(
                onClick = { updateLinks(emptyList()) },
                enabled = !isAnyVisiting && linkList.isNotEmpty(),
                colors = ButtonDefaults.textButtonColors(contentColor = KimPalette.AccentCoral)
            ) {
                Text("Clear", fontSize = 12.sp)
            }
        }

        if (isAnyVisiting) {
            Surface(
                color = KimPalette.AccentEmeraldSoft,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, KimPalette.AccentEmerald.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (activeCountdownDisplay > 0) "Jeda link berikutnya: ${activeCountdownDisplay}d..." else "Mengunjungi link...",
                            color = KimPalette.AccentEmerald,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "Selesai: $doneCount/${linkList.size}",
                            color = KimPalette.TextPrimary,
                            fontSize = 12.sp
                        )
                    }
                    Text(
                        text = activeUrlDisplay ?: "",
                        color = KimPalette.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (useHeadlessWebView) {
            Box(
                modifier = if (showWebPreview) {
                    Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black)
                } else {
                    Modifier.size(1.dp)
                }
            ) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            setBackgroundColor(android.graphics.Color.TRANSPARENT)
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

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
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
                            "Daftar link kosong.\nKetuk '+ Tambah Link' untuk menempel daftar URL.",
                            color = KimPalette.TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                itemsIndexed(linkList, key = { _, item -> item.id }) { index, item ->
                    val statusBadge = when (item.status) {
                        LinkVisitStatus.PENDING -> "MENUNGGU" to KimPalette.TextSecondary
                        LinkVisitStatus.VISITING -> "VISIT..." to KimPalette.AccentGold
                        LinkVisitStatus.DONE -> "SELESAI" to KimPalette.AccentEmerald
                        LinkVisitStatus.ERROR -> "GAGAL" to KimPalette.AccentCoral
                    }
                    Surface(
                        color = KimPalette.SurfaceCard,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, KimPalette.BorderHairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = String.format(Locale.US, "%02d", index + 1),
                                fontSize = 11.sp,
                                color = KimPalette.TextMuted,
                                fontFamily = FontFamily.Monospace
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.url,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    color = KimPalette.TextPrimary,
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
                            if (!isAnyVisiting) {
                                IconButton(
                                    onClick = { updateLinks(linkList.filterNot { it.id == item.id }) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Hapus", tint = KimPalette.AccentCoral, modifier = Modifier.size(16.dp))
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
            containerColor = KimPalette.SurfaceCard,
            title = { Text("Tambah Daftar Link", color = KimPalette.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Masukkan 1 link per baris. Otomatis menambahkan https:// jika belum ada.",
                        fontSize = 12.sp,
                        color = KimPalette.TextSecondary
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
                            Toast.makeText(context, "✔ ${parsed.size} link ditambahkan", Toast.LENGTH_SHORT).show()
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

    var selectedBatchPkgs by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBatchDialog by remember { mutableStateOf(false) }
    var batchTagInput by remember { mutableStateOf("batch") }

    var selectedApp by remember { mutableStateOf<AppEntry?>(null) }
    var profileName by remember { mutableStateOf("") }
    var includeApk by remember { mutableStateOf(true) }
    var includeInternal by remember { mutableStateOf(true) }
    var includeExternal by remember { mutableStateOf(true) }
    var includeIdentity by remember { mutableStateOf(true) }
    var isBackingUp by remember { mutableStateOf(false) }
    var backupStatus by remember { mutableStateOf("") }

    fun openBackupDialog(app: AppEntry) {
        val nextNum = String.format(Locale.US, "%02d", app.backupCount + 1)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        profileName = "backup_${nextNum}_$stamp"
        includeApk = true
        includeInternal = true
        includeExternal = true
        includeIdentity = true
        backupStatus = ""
        selectedApp = app
    }

    fun executeSingleBackup() {
        val app = selectedApp ?: return
        val cleanName = profileName.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_")
        if (cleanName.isEmpty()) return

        isBackingUp = true
        backupStatus = "Memulai backup ${app.label}..."

        scope.launch(Dispatchers.IO) {
            VaultEngine.backupApp(
                app = app,
                cleanProfileName = cleanName,
                includeApk = includeApk,
                includeInternal = includeInternal,
                includeExternal = includeExternal,
                includeIdentity = includeIdentity
            ) { msg ->
                withContext(Dispatchers.Main) { backupStatus = msg }
            }

            withContext(Dispatchers.Main) {
                isBackingUp = false
                selectedApp = null
                Toast.makeText(context, "✔ Backup selesai: ${app.label} ($cleanName)", Toast.LENGTH_LONG).show()
                onBackupComplete()
            }
        }
    }

    fun executeBatchBackup() {
        val targets = appList.filter { selectedBatchPkgs.contains(it.packageName) }
        if (targets.isEmpty()) return
        val prefix = batchTagInput.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_").ifEmpty { "batch" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())

        isBackingUp = true
        backupStatus = "Menyiapkan Batch Backup (${targets.size} aplikasi)..."

        scope.launch(Dispatchers.IO) {
            targets.forEachIndexed { idx, app ->
                val nextNum = String.format(Locale.US, "%02d", app.backupCount + 1)
                val cleanName = "${prefix}_${nextNum}_$stamp"
                VaultEngine.backupApp(
                    app = app,
                    cleanProfileName = cleanName,
                    includeApk = includeApk,
                    includeInternal = includeInternal,
                    includeExternal = includeExternal,
                    includeIdentity = includeIdentity
                ) { msg ->
                    withContext(Dispatchers.Main) {
                        backupStatus = "(${idx + 1}/${targets.size}) $msg"
                    }
                }
            }

            withContext(Dispatchers.Main) {
                isBackingUp = false
                showBatchDialog = false
                selectedBatchPkgs = emptySet()
                Toast.makeText(context, "✔ Batch Backup selesai (${targets.size} aplikasi)", Toast.LENGTH_LONG).show()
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
            .background(KimPalette.BgCanvas)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = KimPalette.TextSecondary) },
                placeholder = { Text("Cari aplikasi / package...", fontSize = 13.sp) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            )
            FilledIconButton(
                onClick = onScan,
                enabled = !isScanning,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = KimPalette.SurfaceElevated,
                    contentColor = KimPalette.AccentGold
                ),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Scan")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("${filteredApps.size} aplikasi terpasang", fontSize = 12.sp, color = KimPalette.TextSecondary)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = showSystemApps, onCheckedChange = { showSystemApps = it })
                Text("Aplikasi Sistem", fontSize = 12.sp, color = KimPalette.TextPrimary)
            }
        }

        if (selectedBatchPkgs.isNotEmpty()) {
            Surface(
                color = KimPalette.AccentGoldSoft,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, KimPalette.AccentGold.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${selectedBatchPkgs.size} aplikasi dipilih",
                        color = KimPalette.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(
                            onClick = { selectedBatchPkgs = emptySet() },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Batal", fontSize = 11.sp, color = KimPalette.TextSecondary)
                        }
                        Button(
                            onClick = {
                                includeApk = true
                                includeInternal = true
                                includeExternal = true
                                includeIdentity = true
                                backupStatus = ""
                                showBatchDialog = true
                            },
                            enabled = isRootAvailable,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = KimPalette.AccentGold,
                                contentColor = Color(0xFF111115)
                            )
                        ) {
                            Text("Batch Backup", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filteredApps, key = { it.packageName }) { app ->
                val isChecked = selectedBatchPkgs.contains(app.packageName)
                Surface(
                    color = if (isChecked) Color(0xFF1E1D27) else KimPalette.SurfaceCard,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, if (isChecked) KimPalette.AccentGold.copy(alpha = 0.5f) else KimPalette.BorderHairline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = isRootAvailable) { openBackupDialog(app) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { checked ->
                                selectedBatchPkgs = if (checked) {
                                    selectedBatchPkgs + app.packageName
                                } else {
                                    selectedBatchPkgs - app.packageName
                                }
                            }
                        )

                        AppIconAvatar(packageName = app.packageName, appLabel = app.label, size = 42.dp)

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.label,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = KimPalette.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = app.packageName,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = KimPalette.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "v${app.versionName} (${app.versionCode})",
                                fontSize = 10.sp,
                                color = KimPalette.TextMuted
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (app.backupCount > 0) {
                                TagChip(text = "${app.backupCount} BACKUP", accent = KimPalette.AccentEmerald)
                            }
                            Button(
                                onClick = { openBackupDialog(app) },
                                enabled = isRootAvailable,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = KimPalette.AccentGold,
                                    contentColor = Color(0xFF111115)
                                )
                            ) {
                                Text("Backup", fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
            containerColor = KimPalette.SurfaceCard,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AppIconAvatar(packageName = app.packageName, appLabel = app.label, size = 38.dp)
                    Column {
                        Text(app.label, color = KimPalette.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(app.packageName, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = KimPalette.TextSecondary)
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                        Text("File APK (Base + Split)", fontSize = 13.sp, color = KimPalette.TextPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeInternal, onCheckedChange = { includeInternal = it }, enabled = !isBackingUp)
                        Text("Internal (/data/data + user_de)", fontSize = 13.sp, color = KimPalette.TextPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeExternal, onCheckedChange = { includeExternal = it }, enabled = !isBackingUp)
                        Text("External (Android/data + obb)", fontSize = 13.sp, color = KimPalette.TextPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeIdentity, onCheckedChange = { includeIdentity = it }, enabled = !isBackingUp)
                        Column {
                            Text("App SSAID, ADID & Prop Snapshot", fontSize = 13.sp, color = KimPalette.AccentGold, fontWeight = FontWeight.SemiBold)
                            Text("settings_ssaid, adid_settings.xml & system.prop", fontSize = 11.sp, color = KimPalette.TextSecondary)
                        }
                    }
                    if (isBackingUp) {
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            color = KimPalette.AccentGold,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(backupStatus, fontSize = 12.sp, color = KimPalette.AccentEmerald)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { executeSingleBackup() },
                    enabled = !isBackingUp && (includeApk || includeInternal || includeExternal || includeIdentity),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KimPalette.AccentGold,
                        contentColor = Color(0xFF111115)
                    )
                ) {
                    Text(if (isBackingUp) "Memproses..." else "Mulai Backup", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedApp = null }, enabled = !isBackingUp) {
                    Text("Batal", color = KimPalette.TextSecondary)
                }
            }
        )
    }

    if (showBatchDialog) {
        AlertDialog(
            onDismissRequest = { if (!isBackingUp) showBatchDialog = false },
            containerColor = KimPalette.SurfaceCard,
            title = {
                Text(
                    text = "Batch Backup (${selectedBatchPkgs.size} Aplikasi)",
                    color = KimPalette.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = batchTagInput,
                        onValueChange = { batchTagInput = it },
                        label = { Text("Prefix Nama Profil") },
                        singleLine = true,
                        enabled = !isBackingUp,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeApk, onCheckedChange = { includeApk = it }, enabled = !isBackingUp)
                        Text("File APK (Base + Split)", fontSize = 13.sp, color = KimPalette.TextPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeInternal, onCheckedChange = { includeInternal = it }, enabled = !isBackingUp)
                        Text("Internal (/data/data + user_de)", fontSize = 13.sp, color = KimPalette.TextPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeExternal, onCheckedChange = { includeExternal = it }, enabled = !isBackingUp)
                        Text("External (Android/data + obb)", fontSize = 13.sp, color = KimPalette.TextPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeIdentity, onCheckedChange = { includeIdentity = it }, enabled = !isBackingUp)
                        Text("App SSAID, ADID & Prop Snapshot", fontSize = 13.sp, color = KimPalette.AccentGold, fontWeight = FontWeight.SemiBold)
                    }
                    if (isBackingUp) {
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(color = KimPalette.AccentGold, modifier = Modifier.fillMaxWidth())
                        Text(backupStatus, fontSize = 12.sp, color = KimPalette.AccentEmerald)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { executeBatchBackup() },
                    enabled = !isBackingUp && (includeApk || includeInternal || includeExternal || includeIdentity),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KimPalette.AccentGold,
                        contentColor = Color(0xFF111115)
                    )
                ) {
                    Text(if (isBackingUp) "Memproses..." else "Mulai Batch", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBatchDialog = false }, enabled = !isBackingUp) {
                    Text("Batal", color = KimPalette.TextSecondary)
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

    var searchQuery by remember { mutableStateOf("") }
    var selectedGroupPkg by remember { mutableStateOf<String?>(null) }
    var confirmClearData by remember { mutableStateOf(false) }
    var autoLaunchAfterRestore by remember { mutableStateOf(false) }
    var queuedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var busyMessage by remember { mutableStateOf<String?>(null) }

    val groupedApps = remember(snapshots, searchQuery) {
        snapshots
            .groupBy { it.packageName }
            .map { (pkg, items) ->
                val sorted = items.sortedByDescending { it.createdAt }
                val totalKb = sorted.sumOf { it.sizeKb }
                val totalMb = String.format(Locale.US, "%.2f MB", totalKb / 1024.0)
                AppVaultGroup(
                    packageName = pkg,
                    appLabel = sorted.first().appLabel,
                    snapshots = sorted,
                    totalSizeText = totalMb,
                    latestDate = sorted.first().createdAt
                )
            }
            .filter { grp ->
                searchQuery.isBlank() ||
                    grp.appLabel.contains(searchQuery, ignoreCase = true) ||
                    grp.packageName.contains(searchQuery, ignoreCase = true)
            }
            .sortedByDescending { it.latestDate }
    }

    val activeGroup = remember(groupedApps, selectedGroupPkg) {
        groupedApps.find { it.packageName == selectedGroupPkg }
    }

    LaunchedEffect(activeGroup) {
        if (activeGroup == null) {
            selectedGroupPkg = null
            confirmClearData = false
        }
    }

    fun clearAppData(pkg: String, label: String) {
        if (busyMessage != null) return
        busyMessage = "Menghapus data aplikasi $label..."
        confirmClearData = false
        scope.launch(Dispatchers.IO) {
            Shell.cmd("pm clear \"$pkg\" >/dev/null 2>&1").exec()
            withContext(Dispatchers.Main) {
                busyMessage = null
                Toast.makeText(context, "✔ Data aplikasi $label berhasil dihapus", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun restoreSingleSnapshot(snap: VaultSnapshot) {
        if (busyMessage != null) return
        busyMessage = "Memulihkan ${snap.appLabel} (${snap.profileName})..."

        scope.launch(Dispatchers.IO) {
            VaultEngine.restoreSnapshot(context, snap) { msg ->
                withContext(Dispatchers.Main) { busyMessage = msg }
            }
            if (autoLaunchAfterRestore) {
                Shell.cmd("monkey -p \"${snap.packageName}\" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1").exec()
            }
            withContext(Dispatchers.Main) {
                busyMessage = null
                Toast.makeText(context, "✔ Restore selesai: ${snap.appLabel}", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun executeRestoreQueue() {
        if (busyMessage != null) return
        val targets = snapshots.filter { queuedKeys.contains(it.uniqueKey) }
        if (targets.isEmpty()) return

        busyMessage = "Menjalankan Restore Queue (${targets.size} profil)..."
        scope.launch(Dispatchers.IO) {
            targets.forEachIndexed { idx, snap ->
                VaultEngine.restoreSnapshot(context, snap) { msg ->
                    withContext(Dispatchers.Main) {
                        busyMessage = "(${idx + 1}/${targets.size}) $msg"
                    }
                }
            }
            withContext(Dispatchers.Main) {
                busyMessage = null
                queuedKeys = emptySet()
                Toast.makeText(context, "✔ Restore Queue selesai (${targets.size} profil)", Toast.LENGTH_LONG).show()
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
                queuedKeys = queuedKeys - snap.uniqueKey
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
            .background(KimPalette.BgCanvas)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = KimPalette.TextSecondary) },
                placeholder = { Text("Cari backup aplikasi...", fontSize = 13.sp) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            )
            FilledIconButton(
                onClick = onRefresh,
                enabled = !isLoading && busyMessage == null,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = KimPalette.SurfaceElevated,
                    contentColor = KimPalette.AccentGold
                ),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh")
            }
        }

        Text(
            text = "${groupedApps.size} aplikasi (${snapshots.size} total profil) di Internal/AppVault",
            fontSize = 12.sp,
            color = KimPalette.TextSecondary
        )

        if (queuedKeys.isNotEmpty()) {
            Surface(
                color = KimPalette.AccentEmeraldSoft,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, KimPalette.AccentEmerald.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Antrean Restore: ${queuedKeys.size} profil",
                        color = KimPalette.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(
                            onClick = { queuedKeys = emptySet() },
                            enabled = busyMessage == null,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Batal", fontSize = 11.sp, color = KimPalette.TextSecondary)
                        }
                        Button(
                            onClick = { executeRestoreQueue() },
                            enabled = isRootAvailable && busyMessage == null,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = KimPalette.AccentEmerald,
                                contentColor = Color(0xFF111115)
                            )
                        ) {
                            Text("Restore Semua", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (busyMessage != null && activeGroup == null) {
            Surface(
                color = KimPalette.AccentGoldSoft,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, KimPalette.AccentGold.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(busyMessage ?: "", color = KimPalette.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    LinearProgressIndicator(color = KimPalette.AccentGold, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        if (groupedApps.isEmpty() && !isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Belum ada backup tersimpan.\nPilih aplikasi di tab 'Backup' untuk membuat cadangan.",
                    color = KimPalette.TextSecondary,
                    fontSize = 13.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(groupedApps, key = { it.packageName }) { group ->
                    Surface(
                        color = KimPalette.SurfaceCard,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, KimPalette.BorderHairline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                confirmClearData = false
                                selectedGroupPkg = group.packageName
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIconAvatar(packageName = group.packageName, appLabel = group.appLabel, size = 46.dp)

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = group.appLabel,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = KimPalette.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = group.packageName,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = KimPalette.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Terakhir: ${group.latestDate}",
                                    fontSize = 10.sp,
                                    color = KimPalette.TextMuted
                                )
                            }

                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                TagChip(text = "${group.snapshots.size} FILE", accent = KimPalette.AccentGold)
                                Text(
                                    text = group.totalSizeText,
                                    color = KimPalette.AccentEmerald,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (activeGroup != null) {
        val group = activeGroup!!
        Dialog(
            onDismissRequest = {
                if (busyMessage == null) {
                    selectedGroupPkg = null
                    confirmClearData = false
                }
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                color = KimPalette.SurfaceCard,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, KimPalette.BorderHairline),
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .heightIn(max = 600.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AppIconAvatar(packageName = group.packageName, appLabel = group.appLabel, size = 42.dp)

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = group.appLabel,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = KimPalette.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = group.packageName,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = KimPalette.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            color = KimPalette.AccentCoralSoft,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, KimPalette.AccentCoral.copy(alpha = 0.45f)),
                            modifier = Modifier.clickable(enabled = isRootAvailable && busyMessage == null) {
                                confirmClearData = !confirmClearData
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                ClearDataBroomIcon(tint = KimPalette.AccentCoral)
                                Text(
                                    text = "Hapus Data",
                                    color = KimPalette.AccentCoral,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                if (busyMessage == null) {
                                    selectedGroupPkg = null
                                    confirmClearData = false
                                }
                            },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Tutup", tint = KimPalette.TextSecondary)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = autoLaunchAfterRestore,
                                onCheckedChange = { autoLaunchAfterRestore = it },
                                enabled = busyMessage == null
                            )
                            Text("Buka aplikasi otomatis setelah restore", fontSize = 11.sp, color = KimPalette.TextSecondary)
                        }
                    }

                    if (confirmClearData) {
                        Surface(
                            color = KimPalette.AccentCoralSoft,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, KimPalette.AccentCoral.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Reset data aplikasi (${group.appLabel}) sekarang?",
                                    color = KimPalette.TextPrimary,
                                    fontSize = 11.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(
                                        onClick = { confirmClearData = false },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text("Batal", fontSize = 11.sp, color = KimPalette.TextSecondary)
                                    }
                                    Button(
                                        onClick = { clearAppData(group.packageName, group.appLabel) },
                                        colors = ButtonDefaults.buttonColors(containerColor = KimPalette.AccentCoral),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("Ya, Hapus", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                }
                            }
                        }
                    }

                    if (busyMessage != null) {
                        Surface(
                            color = KimPalette.AccentGoldSoft,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, KimPalette.AccentGold.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(busyMessage ?: "", color = KimPalette.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                LinearProgressIndicator(color = KimPalette.AccentGold, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(group.snapshots, key = { it.profileName }) { snap ->
                            val isQueued = queuedKeys.contains(snap.uniqueKey)
                            Surface(
                                color = KimPalette.SurfaceElevated,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, if (isQueued) KimPalette.AccentEmerald.copy(alpha = 0.5f) else KimPalette.BorderHairline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = snap.profileName,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = KimPalette.TextPrimary
                                        )
                                        Text(
                                            text = snap.sizeText,
                                            color = KimPalette.AccentEmerald,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (snap.hasApk) TagChip("APK", KimPalette.AccentSky)
                                        if (snap.hasInternal) TagChip("DATA+DE", KimPalette.AccentEmerald)
                                        if (snap.hasExternal) TagChip("EXT+OBB", KimPalette.TextSecondary)
                                        if (snap.hasIdentity) TagChip("SSAID/ADID", KimPalette.AccentGold)
                                    }

                                    Text(
                                        text = "Dibuat: ${snap.createdAt}",
                                        fontSize = 10.sp,
                                        color = KimPalette.TextMuted
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Button(
                                            onClick = { restoreSingleSnapshot(snap) },
                                            enabled = isRootAvailable && busyMessage == null,
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = KimPalette.AccentGold,
                                                contentColor = Color(0xFF111115)
                                            ),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Restore", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                queuedKeys = if (isQueued) {
                                                    queuedKeys - snap.uniqueKey
                                                } else {
                                                    queuedKeys + snap.uniqueKey
                                                }
                                            },
                                            enabled = isRootAvailable && busyMessage == null,
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, if (isQueued) KimPalette.AccentEmerald else KimPalette.BorderHairline)
                                        ) {
                                            Text(
                                                text = if (isQueued) "✓ Antre" else "+ Antre",
                                                fontSize = 11.sp,
                                                color = if (isQueued) KimPalette.AccentEmerald else KimPalette.TextPrimary
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { launchApp(snap.packageName) },
                                            enabled = isRootAvailable && busyMessage == null,
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, KimPalette.BorderHairline)
                                        ) {
                                            Text("Buka", fontSize = 11.sp)
                                        }
                                        IconButton(
                                            onClick = { deleteSnapshot(snap) },
                                            enabled = isRootAvailable && busyMessage == null,
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = KimPalette.AccentCoral, modifier = Modifier.size(18.dp))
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
}

@Composable
fun DeviceSpooferTab(
    isRootAvailable: Boolean,
    installedApps: List<AppEntry>
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    var statusInfo by remember {
        mutableStateOf(
            SpooferStatusInfo(
                currentModel = "Memuat...",
                currentBrand = "-",
                currentDevice = "-",
                currentSerial = "-",
                currentFingerprint = "-",
                currentSpl = "-",
                activeModuleDesc = "Memeriksa...",
                rootEngine = "-",
                targetPackages = emptyList()
            )
        )
    }

    var selectedProfile by remember { mutableStateOf(SpooferEngine.builtInProfiles.first()) }
    var customModel by remember { mutableStateOf(selectedProfile.model) }
    var customBrand by remember { mutableStateOf(selectedProfile.brand) }
    var customDevice by remember { mutableStateOf(selectedProfile.device) }
    var customBoard by remember { mutableStateOf(selectedProfile.board) }
    var customBuildId by remember { mutableStateOf(selectedProfile.buildId) }
    var customFingerprint by remember { mutableStateOf(selectedProfile.fingerprint) }
    var customSpl by remember { mutableStateOf(selectedProfile.securityPatch) }
    var customRel by remember { mutableStateOf(selectedProfile.androidRelease) }
    var customSdk by remember { mutableStateOf(selectedProfile.sdk) }

    var serialInput by remember { mutableStateOf(SpooferEngine.generateSerial()) }
    var macInput by remember { mutableStateOf(SpooferEngine.generateMac()) }
    var gsfInput by remember { mutableStateOf(SpooferEngine.generateGsfDec()) }
    var userKeyInput by remember { mutableStateOf(SpooferEngine.generateUserKey()) }

    var spoofWifiMac by remember { mutableStateOf(true) }
    var clearTargetsOnApply by remember { mutableStateOf(false) }
    var liveResetpropNow by remember { mutableStateOf(true) }

    var showProfileDialog by remember { mutableStateOf(false) }
    var showTargetAppsDialog by remember { mutableStateOf(false) }
    var showRebootPrompt by remember { mutableStateOf(false) }
    var targetSearch by remember { mutableStateOf("") }

    var isApplying by remember { mutableStateOf(false) }
    var applyStatus by remember { mutableStateOf("") }

    fun loadProfileIntoFields(p: DeviceSpoofProfile) {
        selectedProfile = p
        customModel = p.model
        customBrand = p.brand
        customDevice = p.device
        customBoard = p.board
        customBuildId = p.buildId
        customFingerprint = p.fingerprint
        customSpl = p.securityPatch
        customRel = p.androidRelease
        customSdk = p.sdk
    }

    fun randomizeAll() {
        val pick = SpooferEngine.builtInProfiles.random()
        loadProfileIntoFields(pick)
        serialInput = SpooferEngine.generateSerial()
        macInput = SpooferEngine.generateMac()
        gsfInput = SpooferEngine.generateGsfDec()
        userKeyInput = SpooferEngine.generateUserKey()
    }

    fun refreshSpooferStatus() {
        scope.launch(Dispatchers.IO) {
            val info = SpooferEngine.readCurrentStatus()
            withContext(Dispatchers.Main) {
                statusInfo = info
            }
        }
    }

    LaunchedEffect(isRootAvailable) {
        if (isRootAvailable) {
            refreshSpooferStatus()
        }
    }

    fun executeApplySpoof(modeLabel: String) {
        if (isApplying) return
        isApplying = true
        applyStatus = "Membangun modul sapu_jagat_spoofer..."

        val profileToApply = DeviceSpoofProfile(
            name = selectedProfile.name,
            model = customModel,
            brand = customBrand,
            device = customDevice,
            board = customBoard,
            buildId = customBuildId,
            fingerprint = customFingerprint,
            securityPatch = customSpl,
            androidRelease = customRel,
            sdk = customSdk
        )

        scope.launch(Dispatchers.IO) {
            SpooferEngine.buildAndApplySpooferModule(
                profile = profileToApply,
                modeLabel = modeLabel,
                serial = serialInput.trim(),
                gsfDec = gsfInput.trim(),
                macAddr = macInput.trim(),
                userKey = userKeyInput.trim(),
                spoofWifiMac = spoofWifiMac,
                clearTargetsNow = clearTargetsOnApply,
                applyLiveResetprop = liveResetpropNow
            ) { msg ->
                withContext(Dispatchers.Main) { applyStatus = msg }
            }

            val updated = SpooferEngine.readCurrentStatus()
            withContext(Dispatchers.Main) {
                statusInfo = updated
                isApplying = false
                applyStatus = ""
                showRebootPrompt = true
                Toast.makeText(context, "✔ Modul Spoofer v8.2 berhasil dipasang!", Toast.LENGTH_LONG).show()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KimPalette.BgCanvas)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            color = KimPalette.SurfaceCard,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, KimPalette.BorderHairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "IDENTITAS PERANGKAT AKTIF",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = KimPalette.AccentGold
                    )
                    IconButton(
                        onClick = { refreshSpooferStatus() },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = KimPalette.TextSecondary, modifier = Modifier.size(16.dp))
                    }
                }

                Text(
                    text = "${statusInfo.currentModel} (${statusInfo.currentBrand})",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    color = KimPalette.TextPrimary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TagChip("DEV: ${statusInfo.currentDevice}", KimPalette.AccentSky)
                    TagChip("SPL: ${statusInfo.currentSpl}", KimPalette.AccentEmerald)
                    TagChip("SN: ${statusInfo.currentSerial}", KimPalette.TextSecondary)
                }

                Text(
                    text = statusInfo.currentFingerprint,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = KimPalette.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                HorizontalDivider(color = KimPalette.BorderHairline, modifier = Modifier.padding(vertical = 2.dp))

                Text(
                    text = "Engine: ${statusInfo.rootEngine}",
                    fontSize = 11.sp,
                    color = KimPalette.TextSecondary
                )
                Text(
                    text = "Modul: ${statusInfo.activeModuleDesc}",
                    fontSize = 11.sp,
                    color = if (statusInfo.activeModuleDesc == "Belum terpasang") KimPalette.TextMuted else KimPalette.AccentEmerald,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    randomizeAll()
                    executeApplySpoof("GANTI HP")
                },
                enabled = isRootAvailable && !isApplying,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = KimPalette.AccentGold,
                    contentColor = Color(0xFF111115)
                ),
                modifier = Modifier.weight(1f)
            ) {
                Text("⚡ Ganti HP (Acak)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }

            OutlinedButton(
                onClick = { showProfileDialog = true },
                enabled = !isApplying,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, KimPalette.BorderHairline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = KimPalette.TextPrimary),
                modifier = Modifier.weight(1f)
            ) {
                Text("Pilih Preset (${SpooferEngine.builtInProfiles.size})", fontSize = 12.sp)
            }
        }

        if (isApplying) {
            Surface(
                color = KimPalette.AccentGoldSoft,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, KimPalette.AccentGold.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(applyStatus, color = KimPalette.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    LinearProgressIndicator(color = KimPalette.AccentGold, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        Surface(
            color = KimPalette.SurfaceCard,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, KimPalette.BorderHairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "KONFIGURASI SPOOFER (v8.2)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = KimPalette.TextSecondary
                    )
                    TextButton(
                        onClick = { randomizeAll() },
                        enabled = !isApplying,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("Acak Parameter", fontSize = 11.sp, color = KimPalette.AccentGold)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customModel,
                        onValueChange = { customModel = it },
                        label = { Text("Model", fontSize = 11.sp) },
                        singleLine = true,
                        enabled = !isApplying,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = customBrand,
                        onValueChange = { customBrand = it },
                        label = { Text("Brand", fontSize = 11.sp) },
                        singleLine = true,
                        enabled = !isApplying,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customDevice,
                        onValueChange = { customDevice = it },
                        label = { Text("Device", fontSize = 11.sp) },
                        singleLine = true,
                        enabled = !isApplying,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = customSpl,
                        onValueChange = { customSpl = it },
                        label = { Text("Security Patch", fontSize = 11.sp) },
                        singleLine = true,
                        enabled = !isApplying,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = customFingerprint,
                    onValueChange = { customFingerprint = it },
                    label = { Text("Build Fingerprint", fontSize = 11.sp) },
                    singleLine = true,
                    enabled = !isApplying,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = serialInput,
                        onValueChange = { serialInput = it },
                        label = { Text("Serial No", fontSize = 11.sp) },
                        singleLine = true,
                        enabled = !isApplying,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = macInput,
                        onValueChange = { macInput = it },
                        label = { Text("Wi-Fi MAC", fontSize = 11.sp) },
                        singleLine = true,
                        enabled = !isApplying,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = gsfInput,
                    onValueChange = { gsfInput = it },
                    label = { Text("GSF Android ID (Decimal)", fontSize = 11.sp) },
                    singleLine = true,
                    enabled = !isApplying,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = spoofWifiMac, onCheckedChange = { spoofWifiMac = it }, enabled = !isApplying)
                        Text("Spoof MAC", fontSize = 12.sp, color = KimPalette.TextPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = liveResetpropNow, onCheckedChange = { liveResetpropNow = it }, enabled = !isApplying)
                        Text("Live Resetprop", fontSize = 12.sp, color = KimPalette.TextPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = clearTargetsOnApply, onCheckedChange = { clearTargetsOnApply = it }, enabled = !isApplying)
                        Text("Clear Target", fontSize = 12.sp, color = KimPalette.TextPrimary)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showTargetAppsDialog = true },
                        enabled = isRootAvailable && !isApplying,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, KimPalette.BorderHairline),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Target SSAID (${statusInfo.targetPackages.size})", fontSize = 12.sp)
                    }

                    Button(
                        onClick = { executeApplySpoof("MANUAL") },
                        enabled = isRootAvailable && !isApplying,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KimPalette.AccentEmerald,
                            contentColor = Color(0xFF111115)
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Pasang Modul", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    scope.launch(Dispatchers.IO) {
                        SpooferEngine.removeSpooferModule()
                        val updated = SpooferEngine.readCurrentStatus()
                        withContext(Dispatchers.Main) {
                            statusInfo = updated
                            Toast.makeText(context, "Modul sapu_jagat_spoofer dihapus (reboot untuk efek penuh)", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                enabled = isRootAvailable && !isApplying,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, KimPalette.AccentCoral.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = KimPalette.AccentCoral),
                modifier = Modifier.weight(1f)
            ) {
                Text("Hapus Modul", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = {
                    scope.launch(Dispatchers.IO) {
                        Shell.cmd("svc power reboot || reboot").exec()
                    }
                },
                enabled = isRootAvailable && !isApplying,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = KimPalette.AccentCoral),
                modifier = Modifier.weight(1f)
            ) {
                Text("Reboot HP", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }

    if (showProfileDialog) {
        Dialog(
            onDismissRequest = { showProfileDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                color = KimPalette.SurfaceCard,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, KimPalette.BorderHairline),
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .heightIn(max = 540.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Pilih Preset Perangkat", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = KimPalette.TextPrimary)
                        IconButton(onClick = { showProfileDialog = false }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Tutup", tint = KimPalette.TextSecondary)
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(SpooferEngine.builtInProfiles, key = { it.name }) { item ->
                            Surface(
                                color = KimPalette.SurfaceElevated,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, KimPalette.BorderHairline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        loadProfileIntoFields(item)
                                        showProfileDialog = false
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(item.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = KimPalette.TextPrimary)
                                    Text(
                                        "${item.model} • ${item.brand} • ${item.device} • SPL ${item.securityPatch}",
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = KimPalette.AccentGold
                                    )
                                    Text(
                                        item.fingerprint,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = KimPalette.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTargetAppsDialog) {
        var selectedTargets by remember { mutableStateOf(statusInfo.targetPackages.toSet()) }
        val userApps = remember(installedApps, targetSearch) {
            installedApps.filter {
                !it.isSystem && (targetSearch.isBlank() ||
                    it.label.contains(targetSearch, ignoreCase = true) ||
                    it.packageName.contains(targetSearch, ignoreCase = true))
            }
        }

        Dialog(
            onDismissRequest = { showTargetAppsDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                color = KimPalette.SurfaceCard,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, KimPalette.BorderHairline),
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .heightIn(max = 560.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Aplikasi Target (${selectedTargets.size})", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = KimPalette.TextPrimary)
                        IconButton(onClick = { showTargetAppsDialog = false }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Tutup", tint = KimPalette.TextSecondary)
                        }
                    }

                    OutlinedTextField(
                        value = targetSearch,
                        onValueChange = { targetSearch = it },
                        placeholder = { Text("Cari aplikasi target...", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(userApps, key = { it.packageName }) { app ->
                            val checked = selectedTargets.contains(app.packageName)
                            Surface(
                                color = KimPalette.SurfaceElevated,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedTargets = if (checked) selectedTargets - app.packageName else selectedTargets + app.packageName
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = {
                                            selectedTargets = if (it) selectedTargets + app.packageName else selectedTargets - app.packageName
                                        }
                                    )
                                    AppIconAvatar(packageName = app.packageName, appLabel = app.label, size = 34.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(app.label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = KimPalette.TextPrimary, maxLines = 1)
                                        Text(app.packageName, fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = KimPalette.TextSecondary, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            scope.launch(Dispatchers.IO) {
                                SpooferEngine.saveTargets(selectedTargets.toList())
                                val updated = SpooferEngine.readCurrentStatus()
                                withContext(Dispatchers.Main) {
                                    statusInfo = updated
                                    showTargetAppsDialog = false
                                    Toast.makeText(context, "✔ targets.txt disimpan (${selectedTargets.size} aplikasi)", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = KimPalette.AccentGold, contentColor = Color(0xFF111115)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Simpan Target", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showRebootPrompt) {
        AlertDialog(
            onDismissRequest = { showRebootPrompt = false },
            containerColor = KimPalette.SurfaceCard,
            title = { Text("Modul Spoofer Terpasang", color = KimPalette.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Modul sapu_jagat_spoofer telah diperbarui di /data/adb/modules/sapu_jagat_spoofer. Reboot perangkat sekarang agar seluruh bind-mount build.prop, whiteout XML, dan SSAID userkey aktif sepenuhnya?",
                    fontSize = 13.sp,
                    color = KimPalette.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRebootPrompt = false
                        scope.launch(Dispatchers.IO) {
                            Shell.cmd("svc power reboot || reboot").exec()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = KimPalette.AccentCoral)
                ) {
                    Text("Reboot Sekarang", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRebootPrompt = false }) {
                    Text("Nanti Saja", color = KimPalette.TextSecondary)
                }
            }
        )
    }
}