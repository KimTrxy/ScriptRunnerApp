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
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale
import java.util.UUID

const val VAULT_ROOT_PATH = "/storage/emulated/0/AppVault"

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
)

@Immutable
data class AppVaultGroup(
    val packageName: String,
    val appLabel: String,
    val snapshots: List<VaultSnapshot>,
    val totalSizeText: String,
    val latestDate: String
)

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
                    has_int=0; [ -f "${'$'}d/internal.tar.gz" ] && has_int=1
                    has_ext=0; [ -f "${'$'}d/external.tar.gz" ] && has_ext=1
                    has_id=0; [ -d "${'$'}d/identity" ] && has_id=1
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
            withContext(Dispatchers.Main) {
                isRootAvailable = root
                refreshApps()
                refreshVault()
            }
        }
    }

    val tabs = listOf("Skrip", "Auto Visit", "Backup", "Restore")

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
                    .padding(horizontal = 16.dp, vertical = 10.dp),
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
                                        text = "v2.0",
                                        color = KimPalette.AccentGold,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                            Text(
                                text = "Root Automation & Vault Suite",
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
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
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
                                fontSize = 12.sp,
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
    var showScriptListDialog by remember { mutableStateOf(false) }

    val logBuffer = remember {
        ArrayDeque<String>(260).apply {
            add("Siap. Ketuk 'Daftar Skrip' untuk memilih atau menjalankan skrip.")
        }
    }
    var logVersion by remember { mutableIntStateOf(1) }
    var logsText by remember { mutableStateOf("Siap. Ketuk 'Daftar Skrip' untuk memilih atau menjalankan skrip.\n") }

    fun appendLog(line: String) {
        synchronized(logBuffer) {
            if (logBuffer.size >= 250) logBuffer.removeFirst()
            logBuffer.addLast(line)
        }
        logVersion++
    }

    LaunchedEffect(logVersion) {
        delay(80)
        val snapshot = synchronized(logBuffer) { logBuffer.joinToString("\n") + "\n" }
        logsText = snapshot
        delay(30)
        logScrollState.scrollTo(logScrollState.maxValue)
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
                        appendLog("[+] Ditambahkan: $displayName")
                        Toast.makeText(context, "✔ $displayName ditambahkan", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        appendLog("[ERROR] Gagal mengimpor file: ${e.message}")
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
        appendLog("\n▶ [MULAI] ${item.name}")

        val liveCallback = object : CallbackList<String>() {
            override fun onAddElement(line: String?) {
                line?.let { appendLog(it) }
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
                appendLog("■ [SELESAI] ${item.name} (Exit Code: ${execResult.code})")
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
                appendLog("✖ [DIHENTIKAN PAKSA] ${current.name}")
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
        appendLog("[-] Dihapus: ${item.name}")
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
                        text = "Daftar Skrip (${savedScripts.size})",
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

        if (activeScript != null) {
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
                        Text("SEDANG BERJALAN", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = KimPalette.AccentEmerald)
                        Text(activeScript?.name ?: "", fontWeight = FontWeight.Bold, color = KimPalette.TextPrimary, fontFamily = FontFamily.Monospace)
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
                            text = "CONSOLE OUTPUT",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = KimPalette.TextSecondary
                        )
                    }
                    TextButton(
                        onClick = {
                            synchronized(logBuffer) { logBuffer.clear() }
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
                    .heightIn(max = 520.dp)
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
                        Text(
                            text = "Daftar Skrip (${savedScripts.size})",
                            color = KimPalette.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        IconButton(
                            onClick = { showScriptListDialog = false },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Tutup", tint = KimPalette.TextSecondary)
                        }
                    }

                    if (savedScripts.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "Belum ada skrip ditambahkan.\nKetuk '+ Pilih File .sh' atau '+ Buat / Path'.",
                                fontSize = 13.sp,
                                color = KimPalette.TextSecondary
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f, fill = false),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(savedScripts, key = { it.id }) { item ->
                                val isThisRunning = activeScript?.id == item.id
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
                                                text = if (item.isManaged) "Internal • Managed" else item.path,
                                                fontSize = 11.sp,
                                                color = KimPalette.TextSecondary,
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
                                                enabled = isRootAvailable && activeScript == null,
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
                                            border = BorderStroke(1.dp, KimPalette.BorderHairline),
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            WidgetGridIcon(tint = KimPalette.TextPrimary)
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
                            appendLog("[+] Skrip dibuat: $finalName")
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
                                appendLog("[+] Path ditambahkan: $finalName ($cleanPath)")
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
                        appendLog("[*] Skrip diperbarui: $finalName")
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

            if (includeIdentity) {
                withContext(Dispatchers.Main) { backupStatus = "Mencadangkan SSAID, ADID & system.prop..." }
                Shell.cmd(
                    """
                    mkdir -p "$dest/identity"
                    if [ -f "/data/system/users/0/settings_ssaid.xml" ]; then
                        cp -f "/data/system/users/0/settings_ssaid.xml" "$dest/identity/settings_ssaid.xml" 2>/dev/null
                    fi
                    if [ -f "/data/data/com.google.android.gms/shared_prefs/adid_settings.xml" ]; then
                        cp -f "/data/data/com.google.android.gms/shared_prefs/adid_settings.xml" "$dest/identity/adid_settings.xml" 2>/dev/null
                    fi
                    if [ -f "/data/system/users/0/adid_settings.xml" ]; then
                        cp -f "/data/system/users/0/adid_settings.xml" "$dest/identity/user_adid_settings.xml" 2>/dev/null
                    fi
                    getprop > "$dest/identity/system.prop" 2>/dev/null
                    if [ -f "/system/build.prop" ]; then
                        cp -f "/system/build.prop" "$dest/identity/build.prop" 2>/dev/null
                    fi
                    """.trimIndent()
                ).exec()
            }

            withContext(Dispatchers.Main) {
                isBackingUp = false
                selectedApp = null
                Toast.makeText(context, "✔ Backup selesai: ${app.label} ($cleanName)", Toast.LENGTH_LONG).show()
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

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filteredApps, key = { it.packageName }) { app ->
                Surface(
                    color = KimPalette.SurfaceCard,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, KimPalette.BorderHairline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = isRootAvailable) { openBackupDialog(app) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIconAvatar(packageName = app.packageName, appLabel = app.label, size = 44.dp)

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
                        Text("Internal Data (/data/data)", fontSize = 13.sp, color = KimPalette.TextPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeExternal, onCheckedChange = { includeExternal = it }, enabled = !isBackingUp)
                        Text("External Data (Android/data)", fontSize = 13.sp, color = KimPalette.TextPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeIdentity, onCheckedChange = { includeIdentity = it }, enabled = !isBackingUp)
                        Column {
                            Text("Identity & Prop", fontSize = 13.sp, color = KimPalette.AccentGold, fontWeight = FontWeight.SemiBold)
                            Text("settings_ssaid.xml, adid_settings.xml & system.prop", fontSize = 11.sp, color = KimPalette.TextSecondary)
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
                    onClick = { executeBackup() },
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

            if (snap.hasIdentity) {
                withContext(Dispatchers.Main) { busyMessage = "Memulihkan SSAID & ADID..." }
                Shell.cmd(
                    """
                    if [ -f "$src/identity/settings_ssaid.xml" ]; then
                        cp -f "$src/identity/settings_ssaid.xml" "/data/system/users/0/settings_ssaid.xml"
                        chown system:system "/data/system/users/0/settings_ssaid.xml" 2>/dev/null
                        chmod 600 "/data/system/users/0/settings_ssaid.xml" 2>/dev/null
                        restorecon "/data/system/users/0/settings_ssaid.xml" 2>/dev/null
                    fi
                    if [ -f "$src/identity/adid_settings.xml" ] && [ -d "/data/data/com.google.android.gms/shared_prefs" ]; then
                        GMS_UID=${'$'}(stat -c '%u' "/data/data/com.google.android.gms" 2>/dev/null)
                        cp -f "$src/identity/adid_settings.xml" "/data/data/com.google.android.gms/shared_prefs/adid_settings.xml"
                        if [ -n "${'$'}GMS_UID" ]; then
                            chown "${'$'}GMS_UID:${'$'}GMS_UID" "/data/data/com.google.android.gms/shared_prefs/adid_settings.xml" 2>/dev/null
                        fi
                        chmod 660 "/data/data/com.google.android.gms/shared_prefs/adid_settings.xml" 2>/dev/null
                        restorecon "/data/data/com.google.android.gms/shared_prefs/adid_settings.xml" 2>/dev/null
                    fi
                    if [ -f "$src/identity/user_adid_settings.xml" ]; then
                        cp -f "$src/identity/user_adid_settings.xml" "/data/system/users/0/adid_settings.xml"
                        chown system:system "/data/system/users/0/adid_settings.xml" 2>/dev/null
                        chmod 600 "/data/system/users/0/adid_settings.xml" 2>/dev/null
                        restorecon "/data/system/users/0/adid_settings.xml" 2>/dev/null
                    fi
                    """.trimIndent()
                ).exec()
            }

            withContext(Dispatchers.Main) {
                busyMessage = null
                Toast.makeText(context, "✔ Restore selesai: ${snap.appLabel}", Toast.LENGTH_LONG).show()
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
                    .heightIn(max = 580.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            Surface(
                                color = KimPalette.SurfaceElevated,
                                shape = RoundedCornerShape(14.dp),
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
                                        if (snap.hasInternal) TagChip("DATA", KimPalette.AccentEmerald)
                                        if (snap.hasExternal) TagChip("EXT", KimPalette.TextSecondary)
                                        if (snap.hasIdentity) TagChip("ID/PROP", KimPalette.AccentGold)
                                    }

                                    Text(
                                        text = "Dibuat: ${snap.createdAt}",
                                        fontSize = 10.sp,
                                        color = KimPalette.TextMuted
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Button(
                                            onClick = { restoreSnapshot(snap) },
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
                                            onClick = { launchApp(snap.packageName) },
                                            enabled = isRootAvailable && busyMessage == null,
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, KimPalette.BorderHairline)
                                        ) {
                                            Text("Buka", fontSize = 12.sp)
                                        }
                                        IconButton(
                                            onClick = { deleteSnapshot(snap) },
                                            enabled = isRootAvailable && busyMessage == null,
                                            modifier = Modifier.size(36.dp)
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