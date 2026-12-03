package com.katoaapps.openminilaunch.ui.settings

import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.model.SearchFolder
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.components.SectionLabel
import com.katoaapps.openminilaunch.ui.components.SettingsRow
import com.katoaapps.openminilaunch.ui.components.SettingsSwitchRow
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.Muted
import com.katoaapps.openminilaunch.ui.theme.Rust
import com.katoaapps.openminilaunch.ui.theme.Sage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Assistant
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow

@Composable
internal fun MagicBoxSettingsPage(
    store: LauncherStore,
    actions: DeviceActions,
    mediaGranted: Boolean,
    onPickWeb: () -> Unit,
    onPickAi: () -> Unit,
    onOpenMinkAssistant: () -> Unit,
    onOpenMessaging: () -> Unit,
    onOpenCalling: () -> Unit,
    onOpenKeyboard: () -> Unit,
    onOpenFileSearch: () -> Unit,
    onOpenAppBubbles: () -> Unit,
    goBack: () -> Unit,
) {
    SettingsPage(stringResource(R.string.magic_box), goBack) {
        SettingsRow(
            stringResource(R.string.mink_assistant),
            stringResource(R.string.settings_assistant_summary),
            Icons.Default.Assistant,
            onClick = onOpenMinkAssistant,
        )
        SettingsRow(
            stringResource(R.string.messaging),
            store.preferredMessagingPackage?.let(actions::appLabel)
                ?: actions.defaultMessagingAppLabel(),
            Icons.AutoMirrored.Filled.Chat,
            onClick = onOpenMessaging,
        )
        SettingsRow(
            stringResource(R.string.calling),
            store.preferredCallingPackage?.let(actions::appLabel)
                ?: actions.defaultCallingAppLabel(),
            Icons.Default.Phone,
            onClick = onOpenCalling,
        )
        SettingsRow(
            stringResource(R.string.launcher_keyboard),
            stringResource(R.string.launcher_keyboard_summary),
            Icons.Default.Keyboard,
            onClick = onOpenKeyboard,
        )
        SettingsRow(
            stringResource(R.string.app_bubbles_beta),
            stringResource(
                R.string.selected_count,
                store.automaticAppBubbleTargets.size,
            ),
            Icons.Default.BubbleChart,
            onClick = onOpenAppBubbles,
        )
        HorizontalDivider(color = Sage)
        SectionLabel(stringResource(R.string.search))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.dp8)) {
            SearchAppCard(
                title = stringResource(R.string.web_app),
                value = store.preferredWebPackage?.let(actions::appLabel)
                    ?: stringResource(R.string.system_browser),
                icon = Icons.Default.Public,
                onClick = onPickWeb,
                modifier = Modifier.weight(1f),
            )
            SearchAppCard(
                title = stringResource(R.string.ai_app),
                value = store.preferredAiPackage?.let(actions::appLabel)
                    ?: stringResource(R.string.choose_on_first_use),
                icon = Icons.Default.AutoAwesome,
                onClick = onPickAi,
                modifier = Modifier.weight(1f),
            )
        }
        HorizontalDivider(color = Sage)
        SectionLabel(stringResource(R.string.files_section))
        SettingsRow(
            stringResource(R.string.file_search),
            stringResource(
                R.string.file_search_status,
                folderCountLabel(store.searchFolders.size),
                stringResource(if (mediaGranted) R.string.status_on else R.string.status_off),
            ),
            Icons.Default.FolderOpen,
            onClick = onOpenFileSearch,
        )
    }
}

@Composable
private fun SearchAppCard(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    androidx.compose.material3.Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(Dimens.dp14),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        androidx.compose.foundation.layout.Column(
            Modifier.padding(Dimens.dp12),
            verticalArrangement = Arrangement.spacedBy(Dimens.dp5),
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Text(title, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            Text(value, color = Muted, fontSize = Dimens.sp12, maxLines = 2)
        }
    }
}

@Composable
internal fun MinkAssistantSettingsPage(
    assistantRoleHeld: Boolean,
    showAssistantDisclosure: () -> Unit,
    onOpenQuickApps: () -> Unit,
    goBack: () -> Unit,
) {
    SettingsPage(stringResource(R.string.mink_assistant), goBack) {
        Text(stringResource(R.string.assistant_settings_description), color = Muted, fontSize = Dimens.sp13)
        SettingsRow(
            title = stringResource(
                if (assistantRoleHeld) R.string.manage_mink_assistant else R.string.choose_mink_assistant,
            ),
            subtitle = stringResource(
                if (assistantRoleHeld) R.string.assistant_active_description else R.string.assistant_inactive_description,
            ),
            icon = Icons.Default.Assistant,
            onClick = showAssistantDisclosure,
        )
        SettingsRow(
            title = stringResource(R.string.quick_apps),
            subtitle = stringResource(R.string.quick_apps_assistant_description),
            icon = Icons.Default.GridView,
            onClick = onOpenQuickApps,
        )
    }
}

@Composable
internal fun MessagingSettingsPage(
    store: LauncherStore,
    actions: DeviceActions,
    onPickMessagingApp: () -> Unit,
    goBack: () -> Unit,
) {
    SettingsPage(stringResource(R.string.messaging), goBack) {
        SettingsRow(
            stringResource(R.string.preferred_messaging_app),
            store.preferredMessagingPackage?.let(actions::appLabel) ?: actions.defaultMessagingAppLabel(),
            Icons.AutoMirrored.Filled.Chat,
            onClick = onPickMessagingApp,
        )
        SettingsSwitchRow(
            title = stringResource(R.string.send_messages_automatically),
            subtitle = stringResource(R.string.send_messages_automatically_description),
            checked = store.sendMessagesAutomatically,
            onCheckedChange = store::updateSendMessagesAutomatically,
        )
        Text(stringResource(R.string.messaging_behavior_description), color = Muted, fontSize = Dimens.sp13)
    }
}

@Composable
internal fun CallingSettingsPage(
    store: LauncherStore,
    actions: DeviceActions,
    onPickCallingApp: () -> Unit,
    goBack: () -> Unit,
) {
    SettingsPage(stringResource(R.string.calling), goBack) {
        SettingsRow(
            stringResource(R.string.integrated_calling_app),
            store.preferredCallingPackage?.let(actions::appLabel)
                ?: actions.defaultCallingAppLabel(),
            Icons.Default.Phone,
            onClick = onPickCallingApp,
        )
        SettingsSwitchRow(
            title = stringResource(R.string.call_automatically),
            subtitle = stringResource(R.string.call_automatically_description),
            checked = store.callAutomatically,
            onCheckedChange = store::updateCallAutomatically,
        )
        Text(
            stringResource(R.string.calling_behavior_description),
            color = Muted,
            fontSize = Dimens.sp13,
        )
    }
}

@Composable
internal fun FileSearchSettingsPage(
    store: LauncherStore,
    mediaGranted: Boolean,
    onOpenPermissions: () -> Unit,
    onAddFolder: () -> Unit,
    onRemoveFolder: (SearchFolder) -> Unit,
    goBack: () -> Unit,
) {
    val appName = stringResource(R.string.app_name)
    SettingsPage(stringResource(R.string.file_search), goBack) {
        Text(stringResource(R.string.file_search_description, appName), color = Muted, fontSize = Dimens.sp13)
        SettingsRow(
            stringResource(R.string.photos_videos_audio),
            stringResource(if (mediaGranted) R.string.media_access_active else R.string.media_access_open_permissions),
            Icons.Default.PhotoLibrary,
            onClick = onOpenPermissions,
        )
        OutlinedButton(onClick = onAddFolder, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.CreateNewFolder, null)
            Text(stringResource(R.string.add_search_folder), Modifier.padding(start = Dimens.dp8))
        }
        if (store.searchFolders.isEmpty()) {
            Text(stringResource(R.string.no_document_folders), color = Muted, fontSize = Dimens.sp12)
        } else {
            store.searchFolders.forEach { folder ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(Dimens.dp14))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(start = Dimens.dp14, end = Dimens.dp4),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Folder, null, tint = Rust)
                    Text(
                        folder.label,
                        Modifier.weight(1f).padding(horizontal = Dimens.dp10),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(onClick = { onRemoveFolder(folder) }) {
                        Icon(Icons.Default.Close, stringResource(R.string.remove_folder, folder.label))
                    }
                }
            }
        }
    }
}
