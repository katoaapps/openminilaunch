package com.katoaapps.openminilaunch.ui.components

import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.messaging.MessagingProviderOption
import com.katoaapps.openminilaunch.features.messaging.MessagingSupportTier
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.Muted

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp

/** Shared provider presentation for Settings and the one-time Magic Box chooser. */
@Composable
internal fun MessagingProviderIcon(
    option: MessagingProviderOption,
    size: Dp = Dimens.dp46,
) {
    val fallbackIconSize = size * (40f / 46f)
    when {
        option.installedPackageName != null -> AppIcon(
            packageName = option.installedPackageName,
            actions = null,
            size = size,
            contentDescription = option.label,
        )
        option.bundledIconRes != null -> Image(
            painter = painterResource(option.bundledIconRes),
            contentDescription = option.label,
            modifier = Modifier.size(size),
        )
        option.systemDefault -> Icon(
            Icons.Default.Sms,
            contentDescription = option.label,
            modifier = Modifier.size(fallbackIconSize),
        )
        else -> Icon(
            Icons.AutoMirrored.Filled.Send,
            contentDescription = option.label,
            modifier = Modifier.size(fallbackIconSize),
        )
    }
}

@Composable
internal fun messagingProviderSubtitle(option: MessagingProviderOption): String = when {
    option.systemDefault -> stringResource(R.string.messaging_system_default_description)
    !option.installed -> stringResource(R.string.messaging_not_installed)
    option.betaCompatibility -> stringResource(R.string.messaging_beta_compatibility)
    option.supportTier == MessagingSupportTier.CONTACT_AND_DRAFT &&
        option.supportsRecentChatDrafts ->
        stringResource(R.string.messaging_contact_and_recent_draft_support)
    option.supportsRecentChatDrafts ->
        stringResource(R.string.messaging_recent_draft_support)
    option.supportTier == MessagingSupportTier.RECIPIENT_IN_APP ->
        stringResource(R.string.messaging_body_only_support)
    option.supportTier == MessagingSupportTier.CONDITIONAL ->
        stringResource(R.string.messaging_conditional_support_description)
    else -> stringResource(R.string.messaging_contact_and_body_support)
}

/** Shared visual language for provider choices in Settings and Conversation Center. */
@Composable
internal fun MessagingProviderPickerRow(
    label: String,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean,
    showInstallAction: Boolean,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().alpha(if (enabled) 1f else .42f),
        shape = RoundedCornerShape(Dimens.dp16),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(
                horizontal = Dimens.dp12,
                vertical = Dimens.dp9,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon()
            Column(Modifier.weight(1f).padding(start = Dimens.dp10)) {
                Text(
                    label,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    subtitle,
                    color = Muted,
                    fontSize = Dimens.sp11,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selected || showInstallAction) {
                Spacer(Modifier.width(Dimens.dp8))
                Icon(
                    imageVector = if (selected) {
                        Icons.Default.CheckCircle
                    } else {
                        Icons.AutoMirrored.Filled.OpenInNew
                    },
                    contentDescription = if (selected) {
                        stringResource(R.string.selected_label)
                    } else {
                        stringResource(R.string.messaging_not_installed)
                    },
                    tint = if (selected) MaterialTheme.colorScheme.primary else Muted,
                )
            }
        }
    }
}
