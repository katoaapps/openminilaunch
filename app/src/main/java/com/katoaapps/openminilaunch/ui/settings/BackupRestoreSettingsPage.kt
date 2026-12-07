package com.katoaapps.openminilaunch.ui.settings

import android.text.format.DateFormat
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.katoaapps.minkboard.core.LauncherBackupApplyResult
import com.katoaapps.minkboard.ui.R as MinkBoardUiR
import com.katoaapps.openminilaunch.BuildConfig
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.todoBoardBackupBridge
import com.katoaapps.openminilaunch.todoFeatureRuntime
import com.katoaapps.minklauncher.todos.home.TodoInitializationState
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.backup.LauncherBackup
import com.katoaapps.openminilaunch.features.backup.LauncherBackupFile
import com.katoaapps.openminilaunch.features.backup.OpenMinkBoardRestorePreparationResult
import com.katoaapps.openminilaunch.features.backup.OpenMinkEncryptedBoardBackupResult
import com.katoaapps.openminilaunch.features.backup.createPortableBackup
import com.katoaapps.openminilaunch.features.backup.restorePortableBackup
import com.katoaapps.openminilaunch.features.profile.ProfileState
import com.katoaapps.openminilaunch.ui.components.SettingsRow
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.Muted
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun BackupRestoreSettingsPage(
    store: LauncherStore,
    goBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingImport by remember { mutableStateOf<LauncherBackup?>(null) }
    var confirmSensitiveExport by remember { mutableStateOf(false) }
    var showExportPassphrase by remember { mutableStateOf(false) }
    var exportPassphrase by remember { mutableStateOf("") }
    var exportPassphraseConfirmation by remember { mutableStateOf("") }
    var pendingExportSecret by remember { mutableStateOf<CharArray?>(null) }
    var importPassphrase by remember { mutableStateOf("") }
    val includesMinkFavoriteContacts by produceState(
        initialValue = false,
        key1 = store.favoriteIntegratedContactStore,
    ) {
        value = withContext(Dispatchers.IO) {
            store.favoriteIntegratedContactStore.contacts().isNotEmpty()
        }
    }
    val includesFavoriteAttentionColors by produceState(
        initialValue = false,
        key1 = store.favoriteAttentionColorStore,
    ) {
        value = withContext(Dispatchers.IO) {
            store.favoriteAttentionColorStore.hasColorsForBackup()
        }
    }
    val exportSuccess = stringResource(R.string.backup_exported)
    val exportFailure = stringResource(R.string.backup_export_failed)
    val importFailure = stringResource(R.string.backup_import_failed)
    val importSuccess = stringResource(R.string.backup_imported)

    DisposableEffect(Unit) {
        onDispose {
            pendingExportSecret?.fill('\u0000')
            pendingExportSecret = null
            exportPassphrase = ""
            exportPassphraseConfirmation = ""
            importPassphrase = ""
        }
    }

    val createBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val succeeded = withContext(Dispatchers.IO) {
                    val secret = pendingExportSecret ?: return@withContext false
                    try {
                        val runtime = context.todoFeatureRuntime
                        if (runtime.launcherController.initialize() !=
                            TodoInitializationState.Ready
                        ) {
                            return@withContext false
                        }
                        when (
                            val result = context.todoBoardBackupBridge.coordinator.createEncryptedBackup(
                                sourceApp = "Mink Launcher Open Source",
                                secret = secret,
                            )
                        ) {
                            is OpenMinkEncryptedBoardBackupResult.Ready -> {
                                val backup = store.createPortableBackup(
                                    BuildConfig.VERSION_NAME,
                                    minkBoardEnvelope = result.boardEnvelope,
                                    minkBoardHomeEnvelope = result.homeEnvelope,
                                )
                                LauncherBackupFile.write(context, uri, backup).isSuccess
                            }
                            OpenMinkEncryptedBoardBackupResult.UnboundWorkspace,
                            OpenMinkEncryptedBoardBackupResult.BrokenBinding,
                            OpenMinkEncryptedBoardBackupResult.EncryptionFailed,
                            -> false
                        }
                    } finally {
                        secret.fill('\u0000')
                    }
                }
                pendingExportSecret = null
                val message = if (succeeded) exportSuccess else exportFailure
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        } else {
            pendingExportSecret?.fill('\u0000')
            pendingExportSecret = null
        }
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) { LauncherBackupFile.read(context, uri) }
                result
                    .onSuccess { pendingImport = it }
                    .onFailure { Toast.makeText(context, importFailure, Toast.LENGTH_LONG).show() }
            }
        }
    }
    val beginExportFile = {
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        createBackup.launch(context.getString(R.string.backup_filename, date))
    }
    val beginProtectedExport = { showExportPassphrase = true }

    SettingsPage(stringResource(R.string.backup_and_restore), goBack) {
        Text(
            stringResource(R.string.backup_restore_description),
            color = Muted,
            fontSize = Dimens.sp13,
        )
        SettingsRow(
            title = stringResource(R.string.export_backup),
            subtitle = stringResource(R.string.export_backup_description),
            icon = Icons.Default.FileUpload,
            onClick = {
                if (
                    store.profileRepository.state is ProfileState.Ready ||
                    includesMinkFavoriteContacts ||
                    includesFavoriteAttentionColors
                ) {
                    confirmSensitiveExport = true
                } else {
                    beginProtectedExport()
                }
            },
        )
        SettingsRow(
            title = stringResource(R.string.import_backup),
            subtitle = stringResource(R.string.import_backup_description),
            icon = Icons.Default.FileDownload,
            onClick = { openBackup.launch(arrayOf("application/json", "text/plain")) },
        )
        Text(
            stringResource(R.string.backup_not_included_description),
            color = Muted,
            fontSize = Dimens.sp11,
            modifier = Modifier.padding(top = Dimens.dp4),
        )
        Text(
            stringResource(R.string.backup_minkspace_description),
            color = Muted,
            fontSize = Dimens.sp11,
            modifier = Modifier.padding(top = Dimens.dp4),
        )
        Text(
            stringResource(R.string.profile_backup_privacy_warning),
            color = Muted,
            fontSize = Dimens.sp11,
            modifier = Modifier.padding(top = Dimens.dp4),
        )
    }

    if (confirmSensitiveExport) {
        AlertDialog(
            onDismissRequest = { confirmSensitiveExport = false },
            title = { Text(stringResource(R.string.sensitive_backup_export_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.dp8)) {
                    Text(stringResource(R.string.profile_backup_privacy_warning))
                    if (includesFavoriteAttentionColors) {
                        Text(stringResource(R.string.favorite_attention_colors_backup_privacy_warning))
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmSensitiveExport = false
                        beginProtectedExport()
                    },
                ) { Text(stringResource(R.string.continue_action)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmSensitiveExport = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showExportPassphrase) {
        val passphrasesMatch = exportPassphrase == exportPassphraseConfirmation
        val passphraseValid = exportPassphrase.length >= 8 && passphrasesMatch
        AlertDialog(
            onDismissRequest = {
                exportPassphrase = ""
                exportPassphraseConfirmation = ""
                showExportPassphrase = false
            },
            title = { Text(stringResource(R.string.backup_passphrase_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.dp8)) {
                    Text(stringResource(R.string.backup_passphrase_description))
                    BackupPassphraseField(
                        value = exportPassphrase,
                        onValueChange = { exportPassphrase = it },
                        label = stringResource(R.string.backup_passphrase),
                    )
                    BackupPassphraseField(
                        value = exportPassphraseConfirmation,
                        onValueChange = { exportPassphraseConfirmation = it },
                        label = stringResource(R.string.backup_passphrase_confirm),
                        isError = exportPassphraseConfirmation.isNotEmpty() && !passphrasesMatch,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = passphraseValid,
                    onClick = {
                        pendingExportSecret?.fill('\u0000')
                        pendingExportSecret = exportPassphrase.toCharArray()
                        exportPassphrase = ""
                        exportPassphraseConfirmation = ""
                        showExportPassphrase = false
                        beginExportFile()
                    },
                ) { Text(stringResource(R.string.export_backup)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    exportPassphrase = ""
                    exportPassphraseConfirmation = ""
                    showExportPassphrase = false
                }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    pendingImport?.let { backup ->
        var restoreWidgetPlaceholders by remember(backup) { mutableStateOf(true) }
        val sourceVersion = backup.sourceAppVersion.ifBlank {
            context.getString(R.string.unknown_version)
        }
        val exportedAt = backup.exportedAtMillis.takeIf { it > 0L }?.let { timestamp ->
            DateFormat.getMediumDateFormat(context).format(Date(timestamp))
        } ?: stringResource(R.string.unknown_date)
        AlertDialog(
            onDismissRequest = { pendingImport = null; importPassphrase = "" },
            title = { Text(stringResource(R.string.confirm_backup_import)) },
            text = {
                Column {
                    if (backup.minkBoardEnvelope != null) {
                        Text(
                            stringResource(
                                R.string.confirm_minkboard_backup_import_description,
                                sourceVersion,
                                exportedAt,
                            ),
                        )
                        BackupPassphraseField(
                            value = importPassphrase,
                            onValueChange = { importPassphrase = it },
                            label = stringResource(R.string.backup_passphrase),
                            modifier = Modifier.padding(top = Dimens.dp8),
                        )
                    } else {
                        Text(
                            stringResource(
                                R.string.confirm_backup_import_description,
                                sourceVersion,
                                exportedAt,
                                backup.todos.size,
                            ),
                        )
                    }
                    if (backup.integratedContacts != null) {
                        Text(
                            stringResource(R.string.favorite_contacts_backup_import_description),
                            color = Muted,
                            fontSize = Dimens.sp11,
                            modifier = Modifier.padding(top = Dimens.dp8),
                        )
                    }
                    if (
                        backup.favoriteAttentionColors?.isNotEmpty() == true ||
                        backup.androidFavoriteAttention != null
                    ) {
                        Text(
                            stringResource(R.string.favorite_attention_colors_backup_import_description),
                            color = Muted,
                            fontSize = Dimens.sp11,
                            modifier = Modifier.padding(top = Dimens.dp8),
                        )
                    }
                    if (
                        backup.androidFavoriteMessaging != null ||
                        backup.settings.conversationShortcutVisibility != null
                    ) {
                        Text(
                            stringResource(R.string.favorite_messaging_backup_import_description),
                            color = Muted,
                            fontSize = Dimens.sp11,
                            modifier = Modifier.padding(top = Dimens.dp8),
                        )
                    }
                    if (backup.widgetRecipes.isNotEmpty()) {
                        Row(
                            Modifier.fillMaxWidth().padding(top = Dimens.dp12),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = restoreWidgetPlaceholders,
                                onCheckedChange = { restoreWidgetPlaceholders = it },
                            )
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.restore_widget_placeholders))
                                Text(
                                    stringResource(
                                        R.string.restore_widget_placeholders_description,
                                        backup.widgetRecipes.size,
                                    ),
                                    color = Muted,
                                    fontSize = Dimens.sp11,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = backup.minkBoardEnvelope == null || importPassphrase.length >= 8,
                    onClick = {
                        val secret = importPassphrase.takeIf { backup.minkBoardEnvelope != null }
                            ?.toCharArray()
                        scope.launch {
                            val boardRestored = withContext(Dispatchers.IO) {
                                try {
                                    val coordinator = context.todoBoardBackupBridge.coordinator
                                    when (val prepared = coordinator.prepareRestore(backup, secret)) {
                                        is OpenMinkBoardRestorePreparationResult.Prepared -> when (
                                            coordinator.applyPrepared(prepared)
                                        ) {
                                            LauncherBackupApplyResult.LeftDestinationUntouched,
                                            LauncherBackupApplyResult.ExplicitlyEmptyWorkspace,
                                            is LauncherBackupApplyResult.LegacyNormalized,
                                            is LauncherBackupApplyResult.WorkspaceImported,
                                            -> true
                                            LauncherBackupApplyResult.MissingLegacySchemaVersion,
                                            LauncherBackupApplyResult.RejectedInvalidRichBackup,
                                            LauncherBackupApplyResult.RejectedCorruptLegacyData,
                                            -> {
                                                Log.w(
                                                    BACKUP_LOG_TAG,
                                                    "Restore apply rejected after successful decryption",
                                                )
                                                false
                                            }
                                        }
                                        is OpenMinkBoardRestorePreparationResult.UnsupportedEnvelope -> {
                                            Log.w(
                                                BACKUP_LOG_TAG,
                                                "Restore rejected: unsupported ${prepared.field} envelope",
                                            )
                                            false
                                        }
                                        is OpenMinkBoardRestorePreparationResult.CorruptEnvelope -> {
                                            Log.w(
                                                BACKUP_LOG_TAG,
                                                "Restore rejected: passphrase mismatch or damaged " +
                                                    "${prepared.field} envelope",
                                            )
                                            false
                                        }
                                        OpenMinkBoardRestorePreparationResult.MissingSecret -> {
                                            Log.w(BACKUP_LOG_TAG, "Restore rejected: missing passphrase")
                                            false
                                        }
                                        OpenMinkBoardRestorePreparationResult.InvalidRichBackup -> {
                                            Log.w(BACKUP_LOG_TAG, "Restore rejected: invalid board payload")
                                            false
                                        }
                                        OpenMinkBoardRestorePreparationResult.CorruptLegacyData -> {
                                            Log.w(BACKUP_LOG_TAG, "Restore rejected: corrupt legacy data")
                                            false
                                        }
                                    }
                                } finally {
                                    secret?.fill('\u0000')
                                }
                            }
                            if (!boardRestored) {
                                Toast.makeText(context, importFailure, Toast.LENGTH_LONG).show()
                                return@launch
                            }
                            val widgetResult = store.restorePortableBackup(
                                backup,
                                restoreWidgetPlaceholders = restoreWidgetPlaceholders,
                            )
                            pendingImport = null
                            importPassphrase = ""
                            val message = if (widgetResult.skippedAtLimit > 0) {
                                context.getString(
                                    R.string.backup_imported_widget_limit,
                                    widgetResult.skippedAtLimit,
                                )
                            } else {
                                importSuccess
                            }
                            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                        }
                    },
                ) { Text(stringResource(R.string.import_backup)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingImport = null; importPassphrase = "" }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

private const val BACKUP_LOG_TAG = "OpenMinkBackup"

@Composable
private fun BackupPassphraseField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
) {
    var visible by remember { mutableStateOf(false) }
    val visibilityLabel = stringResource(
        if (visible) {
            MinkBoardUiR.string.archive_hide_passphrase
        } else {
            MinkBoardUiR.string.archive_show_passphrase
        },
    )
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = modifier.fillMaxWidth(),
        visualTransformation = if (visible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        keyboardOptions = BACKUP_PASSPHRASE_KEYBOARD_OPTIONS,
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    imageVector = if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = visibilityLabel,
                )
            }
        },
        singleLine = true,
        isError = isError,
    )
}

private val BACKUP_PASSPHRASE_KEYBOARD_OPTIONS = KeyboardOptions(
    keyboardType = KeyboardType.Password,
)
