@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.huanchengfly.tieba.post.ui.page.settings.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.toastShort
import com.huanchengfly.tieba.post.ui.widgets.compose.BackNavigationIcon
import com.huanchengfly.tieba.post.utils.AccountUtil.LocalAccount
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Destination
@Composable
fun LocalBackupPage(navigator: DestinationsNavigator) {
    val context = LocalContext.current
    val account = LocalAccount.current?.uid
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var pending by remember(account) { mutableStateOf<BackupContents?>(null) }

    fun runBackup(failure: Int, block: suspend () -> Unit) {
        busy = true
        scope.launch {
            try {
                block()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                context.toastShort(failure)
            } finally {
                busy = false
            }
        }
    }

    val exportDocument = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runBackup(R.string.backup_export_failed) {
            LocalBackup.export(context, uri, account)
            context.toastShort(R.string.backup_exported)
        }
    }
    val importDocument = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runBackup(R.string.backup_read_failed) {
            val backup = LocalBackup.read(context, uri)
            if (backup.drafts.isNotEmpty() && account == null) context.toastShort(R.string.backup_login_required)
            else pending = backup
        }
    }
    pending?.let { backup ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(stringResource(R.string.backup_import)) },
            text = { Text(stringResource(R.string.backup_confirm, backup.visits.size, backup.drafts.size)) },
            confirmButton = { TextButton(onClick = {
                pending = null
                runBackup(R.string.backup_import_failed) {
                    LocalBackup.restore(context, backup, account)
                    context.toastShort(R.string.backup_imported)
                }
            }) { Text(stringResource(R.string.backup_import)) } },
            dismissButton = { TextButton(onClick = { pending = null }) { Text(stringResource(R.string.button_cancel)) } },
        )
    }
    Scaffold(topBar = {
        TopAppBar(title = { Text(stringResource(R.string.backup_title)) },
            navigationIcon = { BackNavigationIcon { navigator.navigateUp() } })
    }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Text(stringResource(R.string.backup_summary), Modifier.padding(16.dp))
            if (busy) LinearProgressIndicator(Modifier.padding(horizontal = 16.dp))
            ListItem(
                modifier = Modifier.clickable(enabled = !busy) { exportDocument.launch("Tieba-Native-backup.json") },
                headlineContent = { Text(stringResource(R.string.backup_export)) },
            )
            ListItem(
                modifier = Modifier.clickable(enabled = !busy) { importDocument.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
                headlineContent = { Text(stringResource(R.string.backup_import)) },
            )
        }
    }
}
