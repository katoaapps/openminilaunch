package com.katoaapps.openminilaunch.ui.components

import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.messaging.MessagingProviderOption
import com.katoaapps.openminilaunch.features.messaging.MessagingSupportTier
import com.katoaapps.openminilaunch.ui.theme.Dimens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource

/** Shared provider presentation for Settings and the one-time Magic Box chooser. */
@Composable
internal fun MessagingProviderIcon(
    option: MessagingProviderOption,
) {
    when {
        option.installedPackageName != null -> AppIcon(
            packageName = option.installedPackageName,
            actions = null,
            size = Dimens.dp46,
            contentDescription = option.label,
        )
        option.bundledIconRes != null -> Image(
            painter = painterResource(option.bundledIconRes),
            contentDescription = option.label,
            modifier = Modifier.size(Dimens.dp46),
        )
        option.systemDefault -> Icon(
            Icons.Default.Sms,
            contentDescription = option.label,
            modifier = Modifier.size(Dimens.dp40),
        )
        else -> Icon(
            Icons.AutoMirrored.Filled.Send,
            contentDescription = option.label,
            modifier = Modifier.size(Dimens.dp40),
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
