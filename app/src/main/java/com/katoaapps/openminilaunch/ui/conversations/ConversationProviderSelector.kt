package com.katoaapps.openminilaunch.ui.conversations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.conversations.ConversationProviderKey
import com.katoaapps.openminilaunch.features.conversations.ConversationProviderThread
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.theme.Dimens

@Composable
internal fun ConversationProviderSelector(
    providers: List<ConversationProviderThread>,
    selectedKey: ConversationProviderKey?,
    actions: DeviceActions,
    onSelected: (ConversationProviderKey) -> Unit,
) {
    if (providers.size < 2) return

    LazyRow(
        contentPadding = PaddingValues(horizontal = Dimens.dp18),
        horizontalArrangement = Arrangement.spacedBy(Dimens.dp8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(providers, key = { it.key.storageKey }) { provider ->
            val appName = actions.appLabel(provider.key.packageName)
            val label = if (provider.isWorkProfile) {
                stringResource(
                    R.string.two_part_label,
                    appName,
                    stringResource(R.string.work_profile),
                )
            } else {
                appName
            }
            FilterChip(
                selected = provider.key == selectedKey,
                onClick = { onSelected(provider.key) },
                label = { Text(label, maxLines = 1) },
                leadingIcon = {
                    ConversationSourceIcon(provider.key.packageName, actions, Dimens.dp20)
                },
                modifier = Modifier.padding(vertical = Dimens.dp2),
            )
        }
    }
}
