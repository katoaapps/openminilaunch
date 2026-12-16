package com.katoaapps.openminilaunch.model

import kotlin.math.abs

internal enum class DesktopEdgeBarSide {
    LEFT,
    RIGHT,
    ;

    fun opposite(): DesktopEdgeBarSide = when (this) {
        LEFT -> RIGHT
        RIGHT -> LEFT
    }
}

internal enum class DesktopEdgeBarVerticalAnchor(val fraction: Float) {
    TOP(0f),
    CENTER(.5f),
    BOTTOM(1f),
}

internal data class DesktopEdgeBarPlacement(
    val side: DesktopEdgeBarSide,
    val verticalAnchor: DesktopEdgeBarVerticalAnchor,
) {
    fun movedBy(
        horizontalPixels: Float,
        verticalPixels: Float,
        horizontalThresholdPixels: Float,
        verticalTravelPixels: Float,
    ): DesktopEdgeBarPlacement {
        val requestedSide = when {
            horizontalPixels <= -horizontalThresholdPixels -> DesktopEdgeBarSide.LEFT
            horizontalPixels >= horizontalThresholdPixels -> DesktopEdgeBarSide.RIGHT
            else -> side
        }
        val destinationFraction = if (verticalTravelPixels > 0f) {
            (verticalAnchor.fraction + verticalPixels / verticalTravelPixels).coerceIn(0f, 1f)
        } else {
            verticalAnchor.fraction
        }
        val requestedAnchor = DesktopEdgeBarVerticalAnchor.entries.minBy { anchor ->
            abs(anchor.fraction - destinationFraction)
        }
        return DesktopEdgeBarPlacement(requestedSide, requestedAnchor)
    }
}

internal val DefaultDesktopMiniAppBarPlacement = DesktopEdgeBarPlacement(
    side = DesktopEdgeBarSide.RIGHT,
    verticalAnchor = DesktopEdgeBarVerticalAnchor.CENTER,
)

internal val DefaultDesktopMinkBarPlacement = DesktopEdgeBarPlacement(
    side = DesktopEdgeBarSide.LEFT,
    verticalAnchor = DesktopEdgeBarVerticalAnchor.CENTER,
)

internal fun parseDesktopEdgeBarPlacement(
    sideName: String?,
    anchorName: String?,
    fallback: DesktopEdgeBarPlacement,
): DesktopEdgeBarPlacement = DesktopEdgeBarPlacement(
    side = sideName.enumValueOrNull<DesktopEdgeBarSide>() ?: fallback.side,
    verticalAnchor = anchorName.enumValueOrNull<DesktopEdgeBarVerticalAnchor>()
        ?: fallback.verticalAnchor,
)

private inline fun <reified T : Enum<T>> String?.enumValueOrNull(): T? =
    this?.let { value -> runCatching { enumValueOf<T>(value) }.getOrNull() }
