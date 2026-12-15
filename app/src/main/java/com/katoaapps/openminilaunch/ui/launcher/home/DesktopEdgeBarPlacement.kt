package com.katoaapps.openminilaunch.ui.launcher.home

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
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

    fun alignment(): Alignment = when (side) {
        DesktopEdgeBarSide.LEFT -> when (verticalAnchor) {
            DesktopEdgeBarVerticalAnchor.TOP -> Alignment.TopStart
            DesktopEdgeBarVerticalAnchor.CENTER -> Alignment.CenterStart
            DesktopEdgeBarVerticalAnchor.BOTTOM -> Alignment.BottomStart
        }

        DesktopEdgeBarSide.RIGHT -> when (verticalAnchor) {
            DesktopEdgeBarVerticalAnchor.TOP -> Alignment.TopEnd
            DesktopEdgeBarVerticalAnchor.CENTER -> Alignment.CenterEnd
            DesktopEdgeBarVerticalAnchor.BOTTOM -> Alignment.BottomEnd
        }
    }
}

internal val DesktopEdgeBarPlacementSaver: Saver<DesktopEdgeBarPlacement, Any> =
    listSaver(
        save = { placement ->
            listOf(placement.side.name, placement.verticalAnchor.name)
        },
        restore = { values ->
            DesktopEdgeBarPlacement(
                side = DesktopEdgeBarSide.valueOf(values[0] as String),
                verticalAnchor = DesktopEdgeBarVerticalAnchor.valueOf(values[1] as String),
            )
        },
    )

/**
 * Keeps independently movable Desktop edge bars from covering one another. The bar being dragged
 * owns the request; the stationary bar never jumps away from the user's finger. When another anchor
 * on the requested edge fits, use the nearest one. Only fall back to the opposite edge when the
 * current window is too short to hold both bars on that side.
 */
internal fun resolveDesktopEdgeBarPlacement(
    requested: DesktopEdgeBarPlacement,
    movingHeightPixels: Float,
    occupiedPlacement: DesktopEdgeBarPlacement?,
    occupiedHeightPixels: Float,
    availableHeightPixels: Float,
    gapPixels: Float,
): DesktopEdgeBarPlacement {
    if (
        occupiedPlacement == null ||
        requested.side != occupiedPlacement.side ||
        movingHeightPixels <= 0f ||
        occupiedHeightPixels <= 0f ||
        availableHeightPixels <= 0f
    ) {
        return requested
    }

    val occupiedStart = occupiedPlacement.verticalStart(
        heightPixels = occupiedHeightPixels,
        availableHeightPixels = availableHeightPixels,
    )
    val occupiedEnd = occupiedStart + occupiedHeightPixels
    val availableAnchor = DesktopEdgeBarVerticalAnchor.entries
        .sortedBy { anchor -> abs(anchor.fraction - requested.verticalAnchor.fraction) }
        .firstOrNull { anchor ->
            val candidate = requested.copy(verticalAnchor = anchor)
            val candidateStart = candidate.verticalStart(
                heightPixels = movingHeightPixels,
                availableHeightPixels = availableHeightPixels,
            )
            val candidateEnd = candidateStart + movingHeightPixels
            candidateEnd + gapPixels <= occupiedStart ||
                occupiedEnd + gapPixels <= candidateStart
        }

    return if (availableAnchor != null) {
        requested.copy(verticalAnchor = availableAnchor)
    } else {
        requested.copy(side = requested.side.opposite())
    }
}

/** Shared drag, clamping, side docking, and collision policy for every Desktop edge bar. */
internal fun Modifier.desktopEdgeBarDrag(
    placement: DesktopEdgeBarPlacement,
    movingHeightPixels: Float,
    occupiedPlacement: DesktopEdgeBarPlacement?,
    occupiedHeightPixels: Float,
    availableHeightPixels: Float,
    verticalTravelPixels: Float,
    horizontalThresholdPixels: Float,
    gapPixels: Float,
    onDragOffsetChanged: (Offset) -> Unit,
    onPlacementRequest: (DesktopEdgeBarPlacement) -> Unit,
): Modifier = pointerInput(
    placement,
    movingHeightPixels,
    occupiedPlacement,
    occupiedHeightPixels,
    availableHeightPixels,
    verticalTravelPixels,
    horizontalThresholdPixels,
    gapPixels,
) {
    var accumulatedOffset = Offset.Zero
    val baseVerticalPixels = verticalTravelPixels * placement.verticalAnchor.fraction
    detectDragGestures(
        onDragStart = {
            accumulatedOffset = Offset.Zero
            onDragOffsetChanged(Offset.Zero)
        },
        onDragEnd = {
            val requestedPlacement = placement.movedBy(
                horizontalPixels = accumulatedOffset.x,
                verticalPixels = accumulatedOffset.y,
                horizontalThresholdPixels = horizontalThresholdPixels,
                verticalTravelPixels = verticalTravelPixels,
            )
            onPlacementRequest(
                resolveDesktopEdgeBarPlacement(
                    requested = requestedPlacement,
                    movingHeightPixels = movingHeightPixels,
                    occupiedPlacement = occupiedPlacement,
                    occupiedHeightPixels = occupiedHeightPixels,
                    availableHeightPixels = availableHeightPixels,
                    gapPixels = gapPixels,
                ),
            )
            accumulatedOffset = Offset.Zero
            onDragOffsetChanged(Offset.Zero)
        },
        onDragCancel = {
            accumulatedOffset = Offset.Zero
            onDragOffsetChanged(Offset.Zero)
        },
    ) { change, amount ->
        change.consume()
        val proposedVertical = accumulatedOffset.y + amount.y
        accumulatedOffset = Offset(
            x = accumulatedOffset.x + amount.x,
            y = proposedVertical.coerceIn(
                minimumValue = -baseVerticalPixels,
                maximumValue = verticalTravelPixels - baseVerticalPixels,
            ),
        )
        onDragOffsetChanged(accumulatedOffset)
    }
}

private fun DesktopEdgeBarPlacement.verticalStart(
    heightPixels: Float,
    availableHeightPixels: Float,
): Float = (availableHeightPixels - heightPixels)
    .coerceAtLeast(0f) * verticalAnchor.fraction
