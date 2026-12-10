package com.example.scriptrunner

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class WidgetConfigActivity : ComponentActivity() {

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val prefs = getSharedPreferences(ScriptWidgetProvider.PREFS_NAME, Context.MODE_PRIVATE)
        val savedFolder = prefs.getString("folder_path", "/sdcard/scripts") ?: "/sdcard/scripts"

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    WidgetPickerScreen(
                        initialFolder = savedFolder,
                        onSelectScript = { folder, fileName ->
                            prefs.edit()
                                .putString("folder_path", folder)
                                .putString("widget_name_$appWidgetId", fileName)
                                .putString("widget_path_$appWidgetId", "$folder/$fileName")
                                .apply()

                            val manager = AppWidgetManager.getInstance(this)
                            ScriptWidgetProvider.updateWidgetUi(this, manager, appWidgetId)

                            val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                            setResult(Activity.RESULT_OK, resultValue)
                            finish()
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetPickerScreen(
    initialFolder: String,
    onSelectScript: (String, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var folderPath by remember { mutableStateOf(initialFolder) }
    var scripts by remember { mutableStateOf<List<String>>(emptyList()) }

    fun scan() {
        scope.launch(Dispatchers.IO) {
            Shell.getShell()
            val res = Shell.cmd("ls -1 \"$folderPath\"/*.sh 2>/dev/null").exec()
            val list = res.out.mapNotNull { it.substringAfterLast('/').takeIf { n -> n.isNotBlank() } }
            withContext(Dispatchers.Main) { scripts = list }
        }
    }

    LaunchedEffect(Unit) { scan() }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Pilih Skrip untuk Widget", fontWeight = FontWeight.Bold) }) }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = folderPath,
                    onValueChange = { folderPath = it },
                    label = { Text("Folder Skrip") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = { scan() }) { Text("Scan") }
            }

            Text("Ketuk skrip di bawah untuk dijadikan tombol widget:", style = MaterialTheme.typography.bodyMedium)

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(scripts) { file ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectScript(folderPath, file) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = file, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
                            Text(text = "Pilih â†’", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}