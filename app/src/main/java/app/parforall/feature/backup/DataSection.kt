package app.parforall.feature.backup

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.parforall.BuildConfig
import app.parforall.data.backup.Backup
import app.parforall.data.backup.BackupCodec
import app.parforall.data.backup.BackupException
import app.parforall.data.backup.BackupRepository
import app.parforall.data.backup.ImportPlan
import app.parforall.ui.LocalAppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Settings → "Your data": back up, restore and export to CSV, through the system file picker. */
@Composable
fun DataSection() {
    val c = LocalAppContainer.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { BackupRepository(c.database) }
    var message by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<Pair<Backup, ImportPlan>?>(null) }
    val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            message = runCatching {
                val text = BackupCodec.encode(repo.export(BuildConfig.VERSION_NAME))
                write(context, uri, text)
                "Backup saved. Keep it somewhere safe, like cloud storage or your computer."
            }.getOrElse { "Couldn't save the backup: ${it.message ?: "unknown error"}" }
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val backup = BackupCodec.decode(read(context, uri))
                pending = backup to repo.plan(backup)
            } catch (e: BackupException) {
                message = e.message
            } catch (e: IOException) {
                message = "Couldn't open the file."
            }
        }
    }
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            message = runCatching {
                write(context, uri, RoundsCsv.export(c.database.rounds().allDetails()))
                "Rounds exported."
            }.getOrElse { "Couldn't export: ${it.message ?: "unknown error"}" }
        }
    }

    ListItem(
        headlineContent = { Text("Back up everything") },
        supportingContent = { Text("Rounds, courses, players and clubs in one file") },
        modifier = Modifier.clickable { backupLauncher.launch("parforall-backup-$stamp.json") },
    )
    ListItem(
        headlineContent = { Text("Restore from a backup") },
        supportingContent = { Text("Shows what will change before anything is imported") },
        modifier = Modifier.clickable { restoreLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
    )
    ListItem(
        headlineContent = { Text("Export rounds as CSV") },
        supportingContent = { Text("For spreadsheets") },
        modifier = Modifier.clickable { csvLauncher.launch("parforall-rounds-$stamp.csv") },
    )

    pending?.let { (backup, plan) ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Restore this backup?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    plan.lines().forEach { Text("• $it") }
                    Text(
                        "Nothing else on this phone is deleted.",
                        Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = !plan.empty, onClick = {
                    pending = null
                    scope.launch {
                        message = runCatching { repo.apply(backup); "Backup restored." }
                            .getOrElse { "Couldn't restore: ${it.message ?: "unknown error"}. Nothing was changed." }
                    }
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel") } },
        )
    }
    message?.let { m ->
        AlertDialog(
            onDismissRequest = { message = null },
            text = { Text(m) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } },
        )
    }
}

private suspend fun write(context: Context, uri: Uri, text: String) = withContext(Dispatchers.IO) {
    context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) } ?: throw IOException("can't write")
}

private suspend fun read(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
    context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } ?: throw IOException("can't read")
}
