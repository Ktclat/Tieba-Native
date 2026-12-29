@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.huanchengfly.tieba.post.ui.page.settings.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.ui.widgets.compose.BackNavigationIcon
import com.huanchengfly.tieba.post.utils.AccountUtil.LocalAccount
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Destination
@Composable
fun LocalBackupPage(navigator: DestinationsNavigator) {
    val context = LocalContext.current
    val account = LocalAccount.current?.uid
    val scope = rememberCoroutineScope()
    val feedback = remember { SnackbarHostState() }
    var operation by remember { mutableStateOf<Int?>(null) }
    var pending by remember(account) { mutableStateOf<BackupContents?>(null) }

    fun runBackup(progress: Int, failure: Int, block: suspend () -> Int?) {
        if (operation != null) return
        operation = progress
        scope.launch {
            val message = try {
                block()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                failure
            } finally {
                operation = null
            }
            if (message != null) feedback.showSnackbar(context.getString(message))
        }
    }

    val available = BackupSection.entries.filter { !it.requiresAccount || account != null }
    var exportMask by androidx.compose.runtime.saveable.rememberSaveable(account) {
        mutableStateOf(available.sumOf { 1 shl it.ordinal })
    }
    val exportSections = available.filter { exportMask and (1 shl it.ordinal) != 0 }.toSet()
    val exportDocument = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runBackup(R.string.backup_exporting, R.string.backup_export_failed) {
            LocalBackup.export(context, uri, account, exportSections)
            R.string.backup_exported
        }
    }
    val importDocument = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runBackup(R.string.backup_reading, R.string.backup_read_failed) {
            val backup = LocalBackup.read(context, uri)
            if (backup.sections().isEmpty()) {
                R.string.backup_empty
            } else {
                pending = backup
                null
            }
        }
    }

    pending?.let { backup ->
        BackupRestoreDialog(
            backup = backup,
            signedIn = account != null,
            onDismiss = { pending = null },
            onRestore = { sections ->
                pending = null
                runBackup(R.string.backup_restoring, R.string.backup_import_failed) {
                    LocalBackup.restore(context, backup, account, sections)
                    R.string.backup_imported
                }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.backup_title)) },
                navigationIcon = { BackNavigationIcon { navigator.navigateUp() } },
            )
        },
        snackbarHost = { SnackbarHost(feedback) },
    ) { insets ->
        Column(
            Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.backup_summary), style = MaterialTheme.typography.bodyMedium)
            operation?.let {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(it), style = MaterialTheme.typography.labelLarge)
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
            BackupActionCard(
                title = stringResource(R.string.backup_export),
                info = stringResource(R.string.backup_export_summary),
                icon = R.drawable.ms_download,
            ) {
                available.forEach { section ->
                    val selected = section in exportSections
                    Row(
                        Modifier.fillMaxWidth().toggleable(selected, enabled = operation == null, role = Role.Checkbox) {
                            exportMask = exportMask xor (1 shl section.ordinal)
                        }.heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(selected, onCheckedChange = null)
                        Text(when (section) {
                            BackupSection.Appearance -> "外观与使用习惯"
                            BackupSection.Filters -> "屏蔽规则"
                            BackupSection.History -> "浏览记录"
                            BackupSection.Drafts -> "文字草稿（不含图片）"
                            BackupSection.Groups -> "自定义吧组"
                        }, Modifier.padding(start = 12.dp))
                    }
                }
                Button(
                    onClick = {
                        val date = java.time.LocalDate.now().toString()
                        exportDocument.launch("Tieba-Native-backup-$date.json")
                    },
                    enabled = operation == null && exportSections.isNotEmpty(),
                ) { Text(stringResource(R.string.backup_choose_save_location)) }
            }
            BackupActionCard(
                title = stringResource(R.string.backup_import),
                info = stringResource(R.string.backup_import_summary),
                icon = R.drawable.ms_history,
            ) {
                OutlinedButton(
                    onClick = { importDocument.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
                    enabled = operation == null,
                ) { Text(stringResource(R.string.backup_choose_file)) }
            }
            Text(stringResource(R.string.backup_scope_title), style = MaterialTheme.typography.titleSmall)
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.backup_scope_shared)) },
                    supportingContent = { Text(stringResource(R.string.backup_scope_shared_summary)) },
                )
                ListItem(
                    headlineContent = { Text(stringResource(R.string.backup_scope_account)) },
                    supportingContent = { Text(stringResource(R.string.backup_scope_account_summary)) },
                )
            }
            Text(
                stringResource(R.string.backup_privacy),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun BackupActionCard(title: String, info: String, @DrawableRes icon: Int, action: @Composable () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(ImageVector.vectorResource(icon), null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Text(info, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            action()
        }
    }
}

@Composable
internal fun BackupRestoreDialog(
    backup: BackupContents,
    signedIn: Boolean,
    onDismiss: () -> Unit,
    onRestore: (Set<BackupSection>) -> Unit,
) {
    val sections = remember(backup) { backup.sections() }
    var selected by remember(backup, signedIn) {
        mutableStateOf(sections.filterTo(mutableSetOf()) { !it.requiresAccount || signedIn }.toSet())
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_restore_review)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                backup.createdAt?.let { timestamp ->
                    val date = remember(timestamp) { DateFormat.getDateTimeInstance().format(Date(timestamp)) }
                    Text(stringResource(R.string.backup_created_at, date))
                }
                Text(stringResource(R.string.backup_confirm))
                if (!signedIn && sections.any { it.requiresAccount }) Text(stringResource(R.string.backup_login_required))
                for (section in sections) {
                    val checked = section in selected
                    val enabled = !section.requiresAccount || signedIn
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, enabled = enabled, role = Role.Checkbox) { check ->
                            selected = if (check) selected + section else selected - section
                        }.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = checked, enabled = enabled, onCheckedChange = null)
                        Text(
                            when (section) {
                                BackupSection.Appearance -> stringResource(R.string.backup_appearance)
                                BackupSection.Filters -> stringResource(R.string.backup_filters)
                                BackupSection.History -> stringResource(R.string.backup_history, backup.visits.size)
                                BackupSection.Drafts -> stringResource(R.string.backup_drafts, backup.drafts.size)
                                BackupSection.Groups -> stringResource(R.string.backup_groups, backup.forumGroups.size)
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else .38f),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onRestore(selected) }, enabled = selected.isNotEmpty()) {
                Text(stringResource(R.string.backup_restore_selected))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.button_cancel)) } },
    )
}
