package com.katoaapps.openminilaunch.ui.conversations

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.data.conversationShortcutProviderKey
import com.katoaapps.openminilaunch.features.messaging.MessagingProviderOption
import com.katoaapps.openminilaunch.features.messaging.canOpenInstallPage
import com.katoaapps.openminilaunch.model.LauncherAppTarget
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.components.AppIcon
import com.katoaapps.openminilaunch.ui.components.LauncherAppIcon
import com.katoaapps.openminilaunch.ui.components.MessagingProviderIcon
import com.katoaapps.openminilaunch.ui.components.MinkDialogDefaults
import com.katoaapps.openminilaunch.ui.components.minkDialogWidth
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.Muted
import java.util.Locale

/** Chooses which app/profile sections are discoverable on the Shortcuts tab. */
@Composable
internal fun ConversationShortcutAppsDialog(
    store: LauncherStore,
    actions: DeviceActions,
    publishers: List<ConversationShortcutPublisher>,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val appsRevision by actions.launcherAppsRevision.collectAsState()
    val launcherApps = remember(appsRevision) { actions.installedApps() }
    val providerOptions = remember(appsRevision) { actions.messagingProviderOptions() }
    val providerOptionsByPackage = remember(providerOptions) {
        buildMap {
            providerOptions.forEach { option ->
                option.preferencePackageName?.let { put(it, option) }
                option.installedPackageName?.let { put(it, option) }
            }
        }
    }
    val presentedPublishers = remember(publishers, providerOptions, actions) {
        conversationShortcutPickerPublishers(
            publishers = publishers,
            providerOptions = providerOptions,
            personalUserSerial = actions.personalUserSerial(),
        )
    }
    val selectedKeys = if (store.usesAllConversationShortcutProviders) {
        presentedPublishers.mapTo(linkedSetOf(), ConversationShortcutPublisher::providerKey)
    } else {
        store.visibleConversationShortcutProviderKeys.toSet()
    }
    val installedProviderKeys = remember(launcherApps) {
        launcherApps.asSequence()
            .filter(LauncherAppTarget::isAvailable)
            .map { app ->
                conversationShortcutProviderKey(
                    app.packageName,
                    app.userSerial,
                )
            }
            .toSet()
    } + providerOptions.asSequence()
        .filter(MessagingProviderOption::installed)
        .mapNotNull { option -> option.installedPackageName }
        .map { packageName ->
            conversationShortcutProviderKey(packageName, actions.personalUserSerial())
        }
        .toSet()
    val appLabel: (String) -> String = { packageName ->
        providerOptionsByPackage[packageName]?.label ?: actions.appLabel(packageName)
    }
    val sortedPublishers = presentedPublishers.sortedForAppPicker(
        selectedProviderKeys = selectedKeys,
        installedProviderKeys = installedProviderKeys,
        appLabel = appLabel,
    )
    val visiblePublishers = sortedPublishers.filter { publisher ->
        appLabel(publisher.packageName).contains(query.trim(), ignoreCase = true)
    }

    Dialog(onDismissRequest = onDismiss, properties = MinkDialogDefaults.properties) {
        Surface(
            Modifier.minkDialogWidth().fillMaxHeight(.92f),
            shape = RoundedCornerShape(Dimens.dp24),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(Modifier.padding(Dimens.dp14)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.choose_apps),
                            fontWeight = FontWeight.Black,
                            fontSize = Dimens.sp20,
                        )
                        Text(
                            stringResource(R.string.selected_count, selectedKeys.count { key ->
                                key in installedProviderKeys &&
                                    presentedPublishers.any { it.providerKey == key }
                            }),
                            color = Muted,
                            fontSize = Dimens.sp13,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, stringResource(R.string.close))
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.find_app)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(bottom = Dimens.dp8),
                )
                when {
                    presentedPublishers.isEmpty() -> Column(
                        Modifier.fillMaxSize().weight(1f),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            stringResource(R.string.no_app_shortcuts_found),
                            color = Muted,
                        )
                    }
                    visiblePublishers.isEmpty() -> Column(
                        Modifier.fillMaxSize().weight(1f),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(stringResource(R.string.no_matching_apps), color = Muted)
                    }
                    else -> LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                        items(visiblePublishers, key = ConversationShortcutPublisher::providerKey) { publisher ->
                            val label = appLabel(publisher.packageName)
                            val installed = publisher.providerKey in installedProviderKeys
                            val selected = installed && publisher.providerKey in selectedKeys
                            val providerOption = providerOptionsByPackage[publisher.packageName]
                            val canInstall = !installed && providerOption?.canOpenInstallPage == true
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .alpha(if (installed || canInstall) 1f else .42f)
                                    .clickable(enabled = installed || canInstall) {
                                        if (installed) {
                                            store.replaceVisibleConversationShortcutProviders(
                                                if (selected) {
                                                    selectedKeys - publisher.providerKey
                                                } else {
                                                    selectedKeys + publisher.providerKey
                                                },
                                            )
                                        } else {
                                            providerOption?.preferencePackageName
                                                ?.let(actions::openMessagingProviderInstallPage)
                                        }
                                    }
                                    .padding(vertical = Dimens.dp6),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ConversationShortcutProviderIcon(
                                    publisher = publisher,
                                    launcherApps = launcherApps,
                                    providerOption = providerOption,
                                    actions = actions,
                                )
                                Column(Modifier.weight(1f).padding(horizontal = Dimens.dp10)) {
                                    Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (publisher.workProfile || !installed) {
                                        Text(
                                            when {
                                                publisher.workProfile && !installed -> stringResource(
                                                    R.string.two_part_label,
                                                    stringResource(R.string.work_profile),
                                                    stringResource(R.string.not_installed),
                                                )
                                                publisher.workProfile -> stringResource(R.string.work_profile)
                                                else -> stringResource(R.string.not_installed)
                                            },
                                            color = Muted,
                                            fontSize = Dimens.sp11,
                                        )
                                    }
                                }
                                if (installed) {
                                    Checkbox(
                                        checked = selected,
                                        onCheckedChange = { checked ->
                                            store.replaceVisibleConversationShortcutProviders(
                                                if (checked) {
                                                    selectedKeys + publisher.providerKey
                                                } else {
                                                    selectedKeys - publisher.providerKey
                                                },
                                            )
                                        },
                                    )
                                } else if (canInstall) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = stringResource(R.string.messaging_not_installed),
                                        tint = Muted,
                                    )
                                }
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.weight(1f))
                    Button(onClick = onDismiss) { Text(stringResource(R.string.done)) }
                }
            }
        }
    }
}

internal fun conversationShortcutPickerPublishers(
    publishers: List<ConversationShortcutPublisher>,
    providerOptions: List<MessagingProviderOption>,
    personalUserSerial: Long,
): List<ConversationShortcutPublisher> {
    val providerPlaceholders = providerOptions.mapNotNull { option ->
        val packageName = option.installedPackageName ?: option.preferencePackageName
            ?: return@mapNotNull null
        ConversationShortcutPublisher(
            packageName = packageName,
            userSerial = personalUserSerial,
            workProfile = false,
            shortcuts = emptyList(),
        )
    }
    return (publishers + providerPlaceholders)
        .distinctBy(ConversationShortcutPublisher::providerKey)
}

internal fun List<ConversationShortcutPublisher>.sortedForAppPicker(
    selectedProviderKeys: Set<String>,
    installedProviderKeys: Set<String>,
    appLabel: (String) -> String,
): List<ConversationShortcutPublisher> = sortedWith(
    compareBy<ConversationShortcutPublisher> { publisher ->
        publisher.providerKey !in selectedProviderKeys ||
            publisher.providerKey !in installedProviderKeys
    }.thenBy { publisher ->
        publisher.providerKey !in installedProviderKeys
    }.thenBy { publisher ->
        appLabel(publisher.packageName).lowercase(Locale.ROOT)
    }.thenBy(ConversationShortcutPublisher::workProfile),
)

@Composable
private fun ConversationShortcutProviderIcon(
    publisher: ConversationShortcutPublisher,
    launcherApps: List<LauncherAppTarget>,
    providerOption: MessagingProviderOption?,
    actions: DeviceActions,
) {
    val app = launcherApps.firstOrNull { candidate ->
        candidate.packageName == publisher.packageName &&
            candidate.userSerial == publisher.userSerial
    }
    if (app != null) {
        LauncherAppIcon(app, actions, Dimens.dp34)
    } else if (providerOption != null) {
        MessagingProviderIcon(providerOption, Dimens.dp34)
    } else {
        AppIcon(publisher.packageName, actions, Dimens.dp34)
    }
}
