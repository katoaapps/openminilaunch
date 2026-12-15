package com.katoaapps.openminilaunch.ui.launcher.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.katoaapps.openminilaunch.ui.components.MinkCountBadge

@Composable
internal fun DesktopChromeAction(
    icon: ImageVector,
    label: String,
    contentColor: Color,
    actionSize: Dp = DesktopTaskbarButtonSize,
    iconSize: Dp,
    active: Boolean? = null,
    badgeCount: Int? = null,
    onClick: () -> Unit,
) {
    val isActive = active == true
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val rotation by animateFloatAsState(
        targetValue = when {
            isActive && pressed -> DesktopActiveRotationDegrees - 6f
            isActive -> DesktopActiveRotationDegrees
            pressed -> -6f
            else -> 0f
        },
        animationSpec = tween(durationMillis = DesktopActionRotationDurationMillis),
        label = "$label rotation",
    )
    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> .9f
            isActive -> 1.08f
            else -> 1f
        },
        animationSpec = tween(durationMillis = DesktopActionScaleDurationMillis),
        label = "$label scale",
    )
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(actionSize).then(
            if (active == null) {
                Modifier
            } else {
                Modifier.semantics { selected = isActive }
            },
        ),
        interactionSource = interactionSource,
    ) {
        BadgedBox(
            badge = { badgeCount?.let { MinkCountBadge(it) } },
        ) {
            Icon(
                icon,
                label,
                Modifier.size(iconSize).graphicsLayer {
                    rotationZ = rotation
                    scaleX = scale
                    scaleY = scale
                },
                tint = contentColor,
            )
        }
    }
}
