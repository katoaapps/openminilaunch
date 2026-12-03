package com.katoaapps.openminilaunch.ui.magic.communication

import android.os.Build
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.ui.theme.Dimens

internal data class MessageHandoffConfirmation(
    val token: Int,
    val providerLabel: String,
    val destinationLabel: String,
    val providerPackage: String?,
    val sourceNotificationKey: String?,
    val sentAsSms: Boolean,
)

@Composable
internal fun MessageHandoffConfirmationCard(
    confirmation: MessageHandoffConfirmation,
    modifier: Modifier = Modifier,
    onOpenProvider: () -> Unit,
    onTimeout: () -> Unit,
) {
    val context = LocalContext.current
    val currentOnTimeout by rememberUpdatedState(onTimeout)
    val progress = remember(confirmation.token) { Animatable(1f) }
    val durationMillis = remember(confirmation.token) {
        val baseline = TOAST_SHORT_EQUIVALENT_MILLIS
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.getSystemService(AccessibilityManager::class.java)
                ?.getRecommendedTimeoutMillis(
                    baseline,
                    AccessibilityManager.FLAG_CONTENT_TEXT or
                        AccessibilityManager.FLAG_CONTENT_ICONS or
                        AccessibilityManager.FLAG_CONTENT_CONTROLS,
                ) ?: baseline
        } else {
            baseline
        }
    }
    LaunchedEffect(confirmation.token, durationMillis) {
        progress.snapTo(1f)
        progress.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = durationMillis, easing = LinearEasing),
        )
        currentOnTimeout()
    }

    Surface(
        modifier = modifier.clickable(
            enabled = confirmation.providerPackage != null,
            onClick = onOpenProvider,
        ),
        shape = RoundedCornerShape(Dimens.dp24),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shadowElevation = Dimens.dp16,
    ) {
        Column {
            Row(
                modifier = Modifier.padding(
                    start = Dimens.dp20,
                    top = Dimens.dp16,
                    end = Dimens.dp20,
                    bottom = Dimens.dp12,
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.dp12),
            ) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(Dimens.dp30),
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (confirmation.sentAsSms) {
                            stringResource(R.string.sent_as_sms)
                        } else {
                            stringResource(
                                R.string.smart_compose_sent_with_provider,
                                confirmation.providerLabel,
                            )
                        },
                        fontSize = Dimens.sp17,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = confirmation.destinationLabel,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = .72f),
                        fontSize = Dimens.sp13,
                    )
                }
                if (confirmation.providerPackage != null) {
                    Text(
                        text = stringResource(
                            R.string.smart_compose_open_provider,
                            confirmation.providerLabel,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = Dimens.sp12,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            LinearProgressIndicator(
                progress = { progress.value },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primary.copy(alpha = .18f),
            )
        }
    }
}

private const val TOAST_SHORT_EQUIVALENT_MILLIS = 2_000
