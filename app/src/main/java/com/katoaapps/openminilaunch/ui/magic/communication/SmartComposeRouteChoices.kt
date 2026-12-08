package com.katoaapps.openminilaunch.ui.magic.communication

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRouteCandidate
import com.katoaapps.openminilaunch.ui.components.DrawableIcon
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.Muted

@Composable
internal fun SmartComposeRouteChoiceRail(
    candidates: List<SmartComposeRouteCandidate>,
    selectedRouteId: String?,
    fallbackTitle: String,
    enabled: Boolean,
    appLabel: (String) -> String,
    appIcon: (String) -> android.graphics.drawable.Drawable?,
    isWorkProfile: (SmartComposeRouteCandidate) -> Boolean,
    onSelect: (SmartComposeRouteCandidate) -> Unit,
) {
    if (candidates.size == 1) {
        SmartComposeRouteChoiceCard(
            candidate = candidates.single(),
            selected = candidates.single().routeId.value == selectedRouteId,
            fallbackTitle = fallbackTitle,
            enabled = enabled,
            appLabel = appLabel,
            appIcon = appIcon,
            isWorkProfile = isWorkProfile,
            modifier = Modifier.fillMaxWidth(),
            onSelect = onSelect,
        )
        return
    }
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.dp8),
    ) {
        items(candidates, key = { it.routeId.value }) { candidate ->
            SmartComposeRouteChoiceCard(
                candidate = candidate,
                selected = candidate.routeId.value == selectedRouteId,
                fallbackTitle = fallbackTitle,
                enabled = enabled,
                appLabel = appLabel,
                appIcon = appIcon,
                isWorkProfile = isWorkProfile,
                modifier = Modifier.width(Dimens.dp240),
                onSelect = onSelect,
            )
        }
    }
}

@Composable
internal fun SmartComposeRouteChoiceCard(
    candidate: SmartComposeRouteCandidate,
    selected: Boolean,
    fallbackTitle: String,
    enabled: Boolean,
    appLabel: (String) -> String,
    appIcon: (String) -> android.graphics.drawable.Drawable?,
    isWorkProfile: (SmartComposeRouteCandidate) -> Boolean,
    modifier: Modifier = Modifier,
    onSelect: (SmartComposeRouteCandidate) -> Unit,
) {
    val provider = appLabel(candidate.key.packageName)
    val destination = candidate.presentation.labels().firstOrNull() ?: fallbackTitle
    Surface(
        onClick = { onSelect(candidate) },
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(Dimens.dp16),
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
        Row(
            modifier = Modifier.padding(horizontal = Dimens.dp12, vertical = Dimens.dp10),
            horizontalArrangement = Arrangement.spacedBy(Dimens.dp10),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DrawableIcon(
                drawable = appIcon(candidate.key.packageName),
                iconKey = "smart-compose:${candidate.key.packageName}:${candidate.key.userSerial}",
                size = Dimens.dp32,
                contentDescription = provider,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = destination,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildString {
                        append(provider)
                        append(" · ")
                        append(
                            stringResource(
                                if (isWorkProfile(candidate)) {
                                    R.string.work_profile
                                } else {
                                    R.string.smart_compose_personal_profile
                                },
                            ),
                        )
                        candidate.presentation.accountLabel
                            ?.takeUnless { it.equals(destination, ignoreCase = true) }
                            ?.let { account ->
                                append(" · ")
                                append(account)
                            }
                    },
                    color = Muted,
                    fontSize = Dimens.sp11,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selected) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = stringResource(R.string.selected_label),
                    tint = MaterialTheme.colorScheme.primary,
                )
            } else {
                Text(
                    text = stringResource(R.string.smart_compose_send_now),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    fontSize = Dimens.sp11,
                )
            }
        }
    }
}
