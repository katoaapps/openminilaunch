package com.katoaapps.openminilaunch.ui.launcher.home

internal enum class DesktopOverlayPhase {
    CLOSED,
    ENTERING,
    VISIBLE,
    EXITING,
}

internal data class DesktopOverlayTransitionState(
    val displayedOverlay: DesktopHomeOverlay? = null,
    val pendingOverlay: DesktopHomeOverlay? = null,
    val phase: DesktopOverlayPhase = DesktopOverlayPhase.CLOSED,
    val contentMounted: Boolean = false,
) {
    val targetVisible: Boolean
        get() = phase == DesktopOverlayPhase.ENTERING || phase == DesktopOverlayPhase.VISIBLE
}

internal fun DesktopOverlayTransitionState.requestOverlay(
    requestedOverlay: DesktopHomeOverlay?,
): DesktopOverlayTransitionState = when (phase) {
    DesktopOverlayPhase.CLOSED -> if (requestedOverlay == null) {
        this
    } else {
        DesktopOverlayTransitionState(
            displayedOverlay = requestedOverlay,
            phase = DesktopOverlayPhase.ENTERING,
        )
    }

    DesktopOverlayPhase.ENTERING,
    DesktopOverlayPhase.VISIBLE -> if (requestedOverlay == displayedOverlay) {
        this
    } else {
        copy(
            pendingOverlay = requestedOverlay,
            phase = DesktopOverlayPhase.EXITING,
        )
    }

    DesktopOverlayPhase.EXITING -> copy(pendingOverlay = requestedOverlay)
}

internal fun DesktopOverlayTransitionState.animationSettled(
    visible: Boolean,
): DesktopOverlayTransitionState = when {
    visible && phase == DesktopOverlayPhase.ENTERING -> copy(
        phase = DesktopOverlayPhase.VISIBLE,
        contentMounted = true,
    )

    !visible && phase == DesktopOverlayPhase.EXITING && pendingOverlay != null -> {
        DesktopOverlayTransitionState(
            displayedOverlay = pendingOverlay,
            phase = DesktopOverlayPhase.ENTERING,
        )
    }

    !visible && phase == DesktopOverlayPhase.EXITING -> DesktopOverlayTransitionState()
    else -> this
}
