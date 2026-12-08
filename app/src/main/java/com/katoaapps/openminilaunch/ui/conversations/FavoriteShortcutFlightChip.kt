package com.katoaapps.openminilaunch.ui.conversations

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.magic.communication.MessagingShortcutIcon
import com.katoaapps.openminilaunch.ui.theme.Dimens
import kotlin.math.roundToInt

internal fun favoriteShortcutFlightAnimationSpec(): FiniteAnimationSpec<Float> = tween(
    durationMillis = 1_300,
    easing = FastOutSlowInEasing,
)

/** Mirrors the Todo flight while keeping the actual provider shortcut visually identifiable. */
@Composable
internal fun FavoriteShortcutFlightChip(
    shortcut: LauncherShortcutTarget,
    actions: DeviceActions,
    shortcutsRevision: Long,
    progress: Animatable<Float, *>,
    start: Offset,
    destination: Offset,
) {
    val value = progress.value
    val position = Offset(
        x = start.x + (destination.x - start.x) * value,
        y = start.y + (destination.y - start.y) * value,
    )
    val alpha = if (value < .72f) 1f else ((1f - value) / .28f).coerceIn(0f, 1f)

    Surface(
        modifier = Modifier
            .offset { IntOffset((position.x - 100).roundToInt(), (position.y - 26).roundToInt()) }
            .graphicsLayer { this.alpha = alpha }
            .zIndex(40f)
            .shadow(Dimens.dp8, RoundedCornerShape(Dimens.dp18)),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(Dimens.dp18),
    ) {
        Row(
            Modifier.widthIn(max = Dimens.dp200)
                .padding(horizontal = Dimens.dp12, vertical = Dimens.dp7),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MessagingShortcutIcon(
                conversation = shortcut,
                actions = actions,
                shortcutsRevision = shortcutsRevision,
                appsRevision = 0L,
            )
            Text(
                text = shortcut.label,
                modifier = Modifier.padding(start = Dimens.dp6, end = Dimens.dp4),
                maxLines = 1,
                fontWeight = FontWeight.SemiBold,
            )
            Icon(Icons.Default.Star, contentDescription = null)
        }
    }
}
