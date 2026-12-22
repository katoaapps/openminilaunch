package com.katoaapps.openminilaunch.ui.launcher.home

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.conversations.ConversationNotificationStore
import com.katoaapps.openminilaunch.features.notifications.SystemNotificationCountStore
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.MinkFeatureColors
import com.katoaapps.openminilaunch.ui.wellbeing.MinkHomeIcon

@Composable
internal fun DesktopStatusBar(
    store: LauncherStore,
    actions: DeviceActions,
    minkStatusActive: Boolean,
    updateAvailable: Boolean,
    onMinkDay: () -> Unit,
    onUpdate: () -> Unit,
    onNotifications: () -> Unit,
    onConversations: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val contentColor = launcherBackgroundContentColor(store, header = true)
    val actionSize = DesktopTaskbarButtonSize
    val iconSize = Dimens.dp22
    val conversations = ConversationNotificationStore.currentConversations(
        useDemoData = store.demoModeEnabled,
        demoScenario = store.demoScenario,
        demoConversationState = store.demoConversationState,
        demoSessionStartedAt = store.demoSessionStartedAt,
    )
    val favoriteAttention = rememberPendingFavoriteAttention(
        store = store,
        conversations = conversations,
        defaultColorArgb = MinkFeatureColors.ConversationAttention.toArgb(),
    )
    val dateTime = rememberHomeDateTimeParts(
        datePattern = stringResource(R.string.home_date_pattern),
        showDate = true,
        showClock = true,
        use24HourClock = store.use24HourClock,
    )
    val openClock = {
        if (!actions.openClock()) {
            Toast.makeText(context, R.string.no_clock_app_found, Toast.LENGTH_SHORT).show()
        }
    }

    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides actionSize) {
        CutoutAwareHomeHeaderLayout(
            modifier = modifier.fillMaxWidth().homeHeaderStatusBarPadding(),
            horizontalPadding = Dimens.dp16,
            verticalPadding = Dimens.dp6,
            rowHeight = actionSize,
            groupGap = Dimens.dp4,
            leadingContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MinkHomeIcon(
                        store = store,
                        isActive = minkStatusActive,
                        onClick = onMinkDay,
                        modifier = Modifier.size(actionSize),
                    )
                    if (updateAvailable) {
                        IconButton(onClick = onUpdate, modifier = Modifier.size(actionSize)) {
                            Icon(
                                Icons.Default.SystemUpdateAlt,
                                stringResource(R.string.update_available),
                                Modifier.size(iconSize),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Row(
                        Modifier.height(actionSize).padding(horizontal = Dimens.dp6),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.dp4),
                    ) {
                        Icon(
                            Icons.Default.BatteryFull,
                            contentDescription = null,
                            modifier = Modifier.size(Dimens.dp18),
                            tint = contentColor,
                        )
                        rememberBatteryPercentageText()?.let { battery ->
                            Text(
                                battery,
                                color = contentColor,
                                fontSize = Dimens.sp12,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            },
            dateContent = {
                DesktopDateTimeText(dateTime.date, contentColor, openClock)
            },
            timeContent = {
                DesktopDateTimeText(dateTime.time, contentColor, openClock)
            },
            trailingContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.dp4),
                ) {
                    DesktopNotificationAction(
                        actionSize = actionSize,
                        iconSize = iconSize,
                        contentColor = contentColor,
                        notificationCount = resolveDesktopNotificationCount(
                            liveCount = SystemNotificationCountStore.count,
                            demoModeEnabled = store.demoModeEnabled,
                        ),
                        onClick = onNotifications,
                    )
                    ConversationAttentionButton(
                        conversationCount = conversations.size,
                        attentionColors = favoriteAttention.map { Color(it.colorArgb) },
                        actionSize = actionSize,
                        iconSize = iconSize,
                        restingColor = contentColor,
                        onClick = onConversations,
                    )
                }
            },
        )
    }
}

@Composable
private fun DesktopDateTimeText(text: String, color: Color, onClick: () -> Unit) {
    Box(
        Modifier.height(DesktopTaskbarButtonSize).clip(RoundedCornerShape(Dimens.dp12))
            .clickable(onClick = onClick)
            .padding(horizontal = Dimens.dp8),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = color,
            fontSize = Dimens.sp12,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DesktopNotificationAction(
    actionSize: Dp,
    iconSize: Dp,
    contentColor: Color,
    notificationCount: Int,
    onClick: () -> Unit,
) {
    DesktopChromeAction(
        icon = Icons.Default.Notifications,
        label = stringResource(R.string.notifications),
        contentColor = contentColor,
        actionSize = actionSize,
        iconSize = iconSize,
        badgeCount = notificationCount,
        onClick = onClick,
    )
}

internal fun resolveDesktopNotificationCount(
    liveCount: Int,
    demoModeEnabled: Boolean,
): Int = if (demoModeEnabled) 0 else liveCount
