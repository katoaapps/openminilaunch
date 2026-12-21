package com.katoaapps.openminilaunch.ui.apps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.model.DesktopWindowPlacement
import com.katoaapps.openminilaunch.model.LauncherAppTarget
import com.katoaapps.openminilaunch.model.desktopWindowPlacementsFor
import com.katoaapps.openminilaunch.model.launcherWindowWidthClass
import com.katoaapps.openminilaunch.model.normalizeDesktopWindowPlacement
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.components.LauncherTargetIcon
import com.katoaapps.openminilaunch.ui.components.MinkDialogDefaults
import com.katoaapps.openminilaunch.ui.components.minkDialogWidth
import com.katoaapps.openminilaunch.ui.theme.Dimens

@Composable
internal fun DesktopWindowPlacementDialog(
    target: LauncherAppTarget,
    displayLabel: String,
    actions: DeviceActions,
    currentPlacement: DesktopWindowPlacement,
    onSelect: (DesktopWindowPlacement) -> Unit,
    onDismiss: () -> Unit,
) {
    val widthClass = launcherWindowWidthClass(
        LocalConfiguration.current.smallestScreenWidthDp.toFloat(),
    )
    val selectedPlacement = normalizeDesktopWindowPlacement(currentPlacement, widthClass)

    Dialog(onDismissRequest = onDismiss, properties = MinkDialogDefaults.properties) {
        Surface(
            modifier = Modifier.minkDialogWidth(),
            shape = RoundedCornerShape(Dimens.dp24),
            tonalElevation = Dimens.dp6,
        ) {
            Column(
                modifier = Modifier.padding(Dimens.dp18),
                verticalArrangement = Arrangement.spacedBy(Dimens.dp10),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LauncherTargetIcon(
                        target = target,
                        actions = actions,
                        size = Dimens.dp42,
                        contentDescription = null,
                    )
                    Column(Modifier.weight(1f).padding(start = Dimens.dp12)) {
                        Text(
                            text = stringResource(R.string.desktop_window_position),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = displayLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, stringResource(R.string.close))
                    }
                }
                desktopWindowPlacementsFor(widthClass).forEach { placement ->
                    AppManagementActionRow(
                        label = stringResource(placement.labelResource),
                        icon = {
                            Icon(
                                imageVector = if (placement == selectedPlacement) {
                                    Icons.Default.CheckCircle
                                } else {
                                    Icons.Outlined.Circle
                                },
                                contentDescription = null,
                            )
                        },
                        modifier = Modifier.semantics {
                            selected = placement == selectedPlacement
                        },
                        onClick = { onSelect(placement) },
                    )
                }
            }
        }
    }
}

private val DesktopWindowPlacement.labelResource: Int
    get() = when (this) {
        DesktopWindowPlacement.STANDARD -> R.string.desktop_window_standard
        DesktopWindowPlacement.LEFT -> R.string.desktop_window_left
        DesktopWindowPlacement.RIGHT -> R.string.desktop_window_right
        DesktopWindowPlacement.CENTER -> R.string.desktop_window_center
        DesktopWindowPlacement.UPPER_CENTER -> R.string.desktop_window_upper_center
        DesktopWindowPlacement.BOTTOM_CENTER -> R.string.desktop_window_bottom_center
    }
