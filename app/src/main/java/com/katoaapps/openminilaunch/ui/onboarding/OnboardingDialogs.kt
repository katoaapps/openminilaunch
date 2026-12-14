package com.katoaapps.openminilaunch.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.ui.components.MinkDialogDefaults
import com.katoaapps.openminilaunch.ui.components.minkDialogWidth
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.Muted
import com.katoaapps.openminilaunch.ui.theme.Rust

@Composable
internal fun FeatureUpdateDialog(
    onOpenConversationCenter: () -> Unit,
    onReviewTutorial: () -> Unit,
    onNotNow: () -> Unit,
) {
    AlertDialog(
        modifier = Modifier.minkDialogWidth(),
        onDismissRequest = onNotNow,
        properties = MinkDialogDefaults.properties,
        icon = { Icon(Icons.Default.Pets, null, tint = Rust) },
        title = { Text(stringResource(R.string.update_402_title)) },
        text = {
            Column(
                Modifier.heightIn(max = Dimens.dp560).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Dimens.dp14),
            ) {
                UpdatePoint(
                    Icons.Default.Forum,
                    stringResource(R.string.update_402_conversation_center_title),
                    stringResource(R.string.update_402_conversation_center_description),
                )
                UpdatePoint(
                    Icons.Default.AutoAwesome,
                    stringResource(R.string.update_402_smart_compose_title),
                    stringResource(R.string.update_402_smart_compose_description),
                )
                UpdatePoint(
                    Icons.Default.Favorite,
                    stringResource(R.string.update_402_favorites_title),
                    stringResource(R.string.update_402_favorites_description),
                )
                UpdatePoint(
                    Icons.Default.Keyboard,
                    stringResource(R.string.update_402_keyboard_title),
                    stringResource(R.string.update_402_keyboard_description),
                )
                UpdatePoint(
                    Icons.Default.Home,
                    stringResource(R.string.update_402_home_title),
                    stringResource(R.string.update_402_home_description),
                )
                UpdateDisclosure(stringResource(R.string.update_402_privacy_note))
                TextButton(onClick = onReviewTutorial, contentPadding = PaddingValues(Dimens.dp0)) {
                    Text(stringResource(R.string.review_updated_tutorial))
                }
            }
        },
        confirmButton = {
            Button(onClick = onOpenConversationCenter) {
                Text(stringResource(R.string.open_conversation_center))
            }
        },
        dismissButton = { TextButton(onClick = onNotNow) { Text(stringResource(R.string.not_now)) } },
    )
}

@Composable
private fun UpdateDisclosure(text: String) {
    Surface(
        shape = RoundedCornerShape(Dimens.dp14),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            Modifier.padding(Dimens.dp12),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                Icons.Default.Security,
                contentDescription = null,
                modifier = Modifier.size(Dimens.dp20),
                tint = Rust,
            )
            Text(
                text,
                Modifier.padding(start = Dimens.dp10),
                color = Muted,
                fontSize = Dimens.sp12,
            )
        }
    }
}

@Composable
internal fun FileSearchScopeDialog(
    onChooseFolder: () -> Unit,
    onSkip: () -> Unit,
) {
    val appName = stringResource(R.string.app_name)
    AlertDialog(
        modifier = Modifier.minkDialogWidth(),
        onDismissRequest = onSkip,
        properties = MinkDialogDefaults.properties,
        icon = { Icon(Icons.Default.FolderOpen, null, tint = Rust) },
        title = { Text(stringResource(R.string.file_scope_title, appName)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.dp14)) {
                Text(stringResource(R.string.file_scope_description))
                Surface(
                    onClick = onChooseFolder,
                    shape = RoundedCornerShape(Dimens.dp16),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Box(Modifier.padding(Dimens.dp14)) {
                        UpdatePoint(
                            Icons.Default.Folder,
                            stringResource(R.string.choose_folder),
                            stringResource(R.string.choose_folder_description, appName),
                        )
                    }
                }
                Text(
                    stringResource(R.string.queries_files_stay_local),
                    color = Muted,
                    fontSize = Dimens.sp12,
                )
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onSkip) { Text(stringResource(R.string.skip_for_now)) } },
    )
}

@Composable
private fun UpdatePoint(icon: ImageVector, title: String, description: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, null, Modifier.size(Dimens.dp22), tint = Rust)
        Column(Modifier.padding(start = Dimens.dp10)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(description, color = Muted, fontSize = Dimens.sp13)
        }
    }
}

@Composable
internal fun UsageAccessDisclosureDialog(onContinue: () -> Unit, onDismiss: () -> Unit) {
    val appName = stringResource(R.string.app_name)
    AlertDialog(
        modifier = Modifier.minkDialogWidth(),
        onDismissRequest = onDismiss,
        properties = MinkDialogDefaults.properties,
        icon = { Icon(Icons.Default.Pets, null, tint = Rust) },
        title = { Text(stringResource(R.string.usage_disclosure_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.dp10)) {
                Text(stringResource(R.string.usage_disclosure_body_one, appName))
                Text(stringResource(R.string.usage_disclosure_body_two, appName))
                Text(stringResource(R.string.usage_disclosure_body_three))
            }
        },
        confirmButton = { Button(onClick = onContinue) { Text(stringResource(R.string.continue_action)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.not_now)) } },
    )
}
