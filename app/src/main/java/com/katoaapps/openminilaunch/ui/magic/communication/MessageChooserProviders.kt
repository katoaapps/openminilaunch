package com.katoaapps.openminilaunch.ui.magic.communication

import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.messaging.MessagingProviderOption
import com.katoaapps.openminilaunch.features.messaging.canOpenInstallPage
import com.katoaapps.openminilaunch.features.messaging.isDraftReady
import com.katoaapps.openminilaunch.ui.components.MessagingProviderIcon
import com.katoaapps.openminilaunch.ui.components.messagingProviderSubtitle
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.Muted

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow

internal fun orderedMessageChooserProviders(
    options: List<MessagingProviderOption>,
): List<MessagingProviderOption> = options.sortedWith(
    compareBy<MessagingProviderOption> { option -> !option.systemDefault }
        .thenBy { option -> !option.installed }
        .thenBy { option -> !option.isDraftReady }
        .thenBy { option -> option.label.lowercase() },
)

internal fun availableMessageChooserProviderId(
    options: List<MessagingProviderOption>,
    requestedProviderId: String?,
): String? = options.firstOrNull { option ->
    option.id == requestedProviderId && option.installed
}?.id ?: options.firstOrNull(MessagingProviderOption::systemDefault)?.id
    ?: options.firstOrNull(MessagingProviderOption::installed)?.id

@Composable
internal fun MessageChooserProviderRail(
    options: List<MessagingProviderOption>,
    loading: Boolean,
    selectedProviderId: String?,
    enabled: Boolean = true,
    onSelect: (MessagingProviderOption) -> Unit,
    onInstall: (MessagingProviderOption) -> Unit,
) {
    val displayOptions = orderedMessageChooserProviders(options)
    when {
        loading -> ProviderRailPlaceholder { CircularProgressIndicator() }
        displayOptions.isEmpty() -> ProviderRailPlaceholder {
            Text(
                stringResource(R.string.no_messaging_providers_found),
                color = Muted,
            )
        }
        else -> LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.dp8),
        ) {
            items(displayOptions, key = MessagingProviderOption::id) { option ->
                MessageChooserProviderTile(
                    option = option,
                    selected = option.id == selectedProviderId,
                    enabled = enabled,
                    onClick = {
                        when {
                            option.installed -> onSelect(option)
                            option.canOpenInstallPage -> onInstall(option)
                        }
                    },
                )
            }
        }
    }
}

@Composable
internal fun MessageChooserSelectedProvider(option: MessagingProviderOption) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.dp16),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Dimens.dp12, vertical = Dimens.dp9),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MessagingProviderIcon(option)
            Column(Modifier.weight(1f).padding(start = Dimens.dp10)) {
                Text(option.label, fontWeight = FontWeight.Bold)
                Text(
                    messagingProviderSubtitle(option),
                    color = Muted,
                    fontSize = Dimens.sp11,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ProviderRailPlaceholder(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().height(Dimens.dp116),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun MessageChooserProviderTile(
    option: MessagingProviderOption,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val interactive = enabled && (option.installed || option.canOpenInstallPage)
    Surface(
        onClick = onClick,
        enabled = interactive,
        modifier = Modifier
            .width(Dimens.dp96)
            .height(Dimens.dp116)
            .alpha(if (interactive) 1f else .42f),
        shape = RoundedCornerShape(Dimens.dp18),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = if (selected) {
            BorderStroke(Dimens.dp2, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
    ) {
        Box(Modifier.fillMaxSize().padding(Dimens.dp8)) {
            Column(
                modifier = Modifier.fillMaxWidth().align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Dimens.dp6),
            ) {
                MessagingProviderIcon(option)
                Text(
                    option.label,
                    fontSize = Dimens.sp11,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            when {
                selected -> Icon(
                    Icons.Default.CheckCircle,
                    stringResource(R.string.selected_label),
                    modifier = Modifier.size(Dimens.dp20).align(Alignment.TopEnd),
                    tint = MaterialTheme.colorScheme.primary,
                )
                option.canOpenInstallPage -> Icon(
                    Icons.Default.Download,
                    stringResource(R.string.messaging_not_installed),
                    modifier = Modifier.size(Dimens.dp18).align(Alignment.TopEnd),
                    tint = Muted,
                )
            }
        }
    }
}
