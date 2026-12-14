package com.katoaapps.openminilaunch.ui.launcher.home

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.material.icons.filled.Widgets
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
import androidx.compose.ui.unit.dp
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.conversations.ConversationNotificationStore
import com.katoaapps.openminilaunch.features.wellbeing.MinkAppAccessState
import com.katoaapps.openminilaunch.model.LauncherWindowWidthClass
import com.katoaapps.openminilaunch.model.launcherWindowWidthClass
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.MinkFeatureColors
import com.katoaapps.openminilaunch.ui.wellbeing.MinkHomeIcon

internal val DesktopTaskbarHorizontalPadding = 12.dp
internal val DesktopTaskbarBottomPadding = 12.dp
internal val DesktopTaskbarButtonSize = 48.dp
internal val DesktopTaskbarGap = 6.dp
internal val DesktopTaskbarHeight = 72.dp
internal val DesktopTaskbarContentPadding = 8.dp
internal val DesktopTaskbarContentHeight = 56.dp

internal fun desktopMagicBoxWidth(availableWidth: Dp): Dp = when (
    launcherWindowWidthClass(availableWidth.value)
) {
    LauncherWindowWidthClass.MEDIUM -> 220.dp
    LauncherWindowWidthClass.EXPANDED -> 280.dp
    LauncherWindowWidthClass.EXTRA_WIDE -> 320.dp
    LauncherWindowWidthClass.COMPACT -> 220.dp
}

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
        Row(
            Modifier.fillMaxWidth().statusBarsPadding()
                .padding(horizontal = Dimens.dp16, vertical = Dimens.dp6),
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

            Spacer(Modifier.weight(1f))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.dp4),
            ) {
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
                DesktopDateTimeText(dateTime.date, contentColor, openClock)
                DesktopDateTimeText(dateTime.time, contentColor, openClock)
                IconButton(onClick = onNotifications, modifier = Modifier.size(actionSize)) {
                    Icon(
                        Icons.Default.Notifications,
                        stringResource(R.string.notifications),
                        Modifier.size(iconSize),
                        tint = contentColor,
                    )
                }
                ConversationAttentionButton(
                    conversationCount = conversations.size,
                    attentionColors = favoriteAttention.map { Color(it.colorArgb) },
                    actionSize = actionSize,
                    iconSize = iconSize,
                    restingColor = contentColor,
                    onClick = onConversations,
                )
            }
        }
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
internal fun DesktopTaskbar(
    store: LauncherStore,
    actions: DeviceActions,
    appAccessState: MinkAppAccessState,
    magicBoxWidth: Dp,
    keyboardLift: Dp,
    onOpenDrawer: () -> Unit,
    onOpenWidgets: () -> Unit,
    onPausedApp: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor = launcherBackgroundContentColor(store)
    val containerColor = launcherBackgroundColor(store)
    Box(
        modifier.fillMaxWidth().navigationBarsPadding()
            .padding(
                start = DesktopTaskbarHorizontalPadding,
                end = DesktopTaskbarHorizontalPadding,
                bottom = DesktopTaskbarBottomPadding + keyboardLift,
            ),
    ) {
        Row(
            Modifier.fillMaxWidth().height(DesktopTaskbarHeight)
                .clip(RoundedCornerShape(Dimens.dp24))
                .background(containerColor)
                .border(
                    width = 1.dp,
                    color = contentColor.copy(alpha = .18f),
                    shape = RoundedCornerShape(Dimens.dp24),
                )
                .padding(
                    horizontal = DesktopTaskbarContentPadding,
                    vertical = DesktopTaskbarContentPadding,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DesktopTaskbarGap),
        ) {
            DesktopTaskbarAction(
                icon = Icons.Default.Apps,
                label = stringResource(R.string.all_apps),
                contentColor = contentColor,
                onClick = actions::openAllApps,
            )
            Spacer(Modifier.width(magicBoxWidth))
            DesktopDockSlots(
                store = store,
                actions = actions,
                appAccessState = appAccessState,
                contentColor = contentColor,
                onOpenDrawer = onOpenDrawer,
                onPausedApp = onPausedApp,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            DesktopTaskbarAction(
                icon = Icons.Default.Widgets,
                label = stringResource(R.string.widgets),
                contentColor = contentColor,
                onClick = onOpenWidgets,
            )
            DesktopTaskbarAction(
                icon = Icons.Default.Settings,
                label = stringResource(R.string.system_settings),
                contentColor = contentColor,
                onClick = actions::openSystemSettings,
            )
        }
    }
}

@Composable
private fun DesktopTaskbarAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    contentColor: Color,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(DesktopTaskbarButtonSize)) {
        Icon(icon, label, Modifier.size(Dimens.dp24), tint = contentColor)
    }
}
