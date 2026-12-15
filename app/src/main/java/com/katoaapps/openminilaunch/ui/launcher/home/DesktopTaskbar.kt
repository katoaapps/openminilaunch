package com.katoaapps.openminilaunch.ui.launcher.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.wellbeing.MinkAppAccessState
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.theme.Dimens
import kotlin.math.roundToInt

@Composable
internal fun DesktopTaskbar(
    store: LauncherStore,
    actions: DeviceActions,
    appAccessState: MinkAppAccessState,
    magicBoxWidth: Dp,
    keyboardLift: Dp,
    activeOverlay: DesktopHomeOverlay?,
    onOpenAllApps: () -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenWidgets: () -> Unit,
    onTaskbarTopChanged: (Int) -> Unit,
    onPausedApp: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor = launcherBackgroundContentColor(store)
    val containerColor = launcherBackgroundColor(store)
    CompositionLocalProvider(
        LocalMinimumInteractiveComponentSize provides DesktopTaskbarButtonSize,
    ) {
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
                    .onGloballyPositioned { coordinates ->
                        onTaskbarTopChanged(coordinates.positionInWindow().y.roundToInt())
                    }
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
                DesktopChromeAction(
                    icon = Icons.Default.Apps,
                    label = stringResource(R.string.all_apps),
                    contentColor = contentColor,
                    iconSize = Dimens.dp24,
                    active = activeOverlay == DesktopHomeOverlay.ALL_APPS,
                    onClick = onOpenAllApps,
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
                DesktopChromeAction(
                    icon = Icons.Default.Widgets,
                    label = stringResource(R.string.widgets),
                    contentColor = contentColor,
                    iconSize = Dimens.dp24,
                    active = activeOverlay == DesktopHomeOverlay.WIDGETS,
                    onClick = onOpenWidgets,
                )
                DesktopChromeAction(
                    icon = Icons.Default.Tune,
                    label = stringResource(R.string.system_controls),
                    contentColor = contentColor,
                    iconSize = Dimens.dp24,
                    onClick = actions::expandSystemControlPanel,
                )
            }
        }
    }
}
