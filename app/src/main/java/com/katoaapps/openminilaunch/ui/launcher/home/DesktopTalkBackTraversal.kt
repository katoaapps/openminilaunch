package com.katoaapps.openminilaunch.ui.launcher.home

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex

/**
 * Major Desktop regions in the same order exposed by the existing keyboard focus tree.
 *
 * TalkBack otherwise derives an order from geometry, which can jump between the independently
 * positioned status bar, edge rails, taskbar, and Magic Box. Region indices only stabilize screen
 * reader traversal; they do not participate in Compose focus search or consume hardware keys.
 */
internal enum class DesktopTalkBackRegion(val traversalIndex: Float) {
    STATUS_BAR(-2f),
    WORKSPACE(-1f),
    TASKBAR(0f),
    MAGIC_BOX(1f),
}

internal fun Modifier.desktopTalkBackTraversalRoot(enabled: Boolean): Modifier = then(
    if (enabled) Modifier.semantics { isTraversalGroup = true } else Modifier,
)

internal fun Modifier.desktopTalkBackTraversalGroup(
    region: DesktopTalkBackRegion,
): Modifier = semantics {
    isTraversalGroup = true
    traversalIndex = region.traversalIndex
}
