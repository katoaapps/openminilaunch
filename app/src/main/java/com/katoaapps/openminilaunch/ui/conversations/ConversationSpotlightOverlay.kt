package com.katoaapps.openminilaunch.ui.conversations

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.ui.theme.Dimens
import kotlin.math.roundToInt

@Composable
internal fun ConversationSpotlightOverlay(
    step: ConversationTourStep,
    index: Int,
    count: Int,
    targetBoundsInRoot: Rect?,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .zIndex(30f)
            .onGloballyPositioned { rootOrigin = it.positionInRoot() },
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val spotlight = targetBoundsInRoot
            ?.translate(-rootOrigin.x, -rootOrigin.y)
            ?.expandAndClamp(
                padding = with(density) { SPOTLIGHT_PADDING.toPx() },
                maxWidth = widthPx,
                maxHeight = heightPx,
            )

        if (spotlight == null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(TOUR_SCRIM)
                    .pointerInput(index) {
                        detectTapGestures(onPress = { tryAwaitRelease() })
                    },
            )
            return@BoxWithConstraints
        }
        SpotlightScrim(spotlight)
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(index) {
                    detectTapGestures(onPress = { tryAwaitRelease() })
                },
        )
        ConversationTourCard(
            step = step,
            index = index,
            count = count,
            target = spotlight,
            screenHeightPx = heightPx,
            onPrevious = onPrevious,
            onNext = onNext,
        )
    }
}

@Composable
private fun SpotlightScrim(spotlight: Rect) {
    val outlineColor = MaterialTheme.colorScheme.primary
    Canvas(
        Modifier.fillMaxSize().graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
        },
    ) {
        drawRect(TOUR_SCRIM)
        drawRoundRect(
            color = Color.Transparent,
            topLeft = spotlight.topLeft,
            size = spotlight.size,
            cornerRadius = CornerRadius(SPOTLIGHT_CORNER.toPx()),
            blendMode = BlendMode.Clear,
        )
        drawRoundRect(
            color = outlineColor,
            topLeft = spotlight.topLeft,
            size = spotlight.size,
            cornerRadius = CornerRadius(SPOTLIGHT_CORNER.toPx()),
            style = Stroke(width = 3.dp.toPx()),
        )
    }
}

@Composable
private fun BoxScope.ConversationTourCard(
    step: ConversationTourStep,
    index: Int,
    count: Int,
    target: Rect,
    screenHeightPx: Float,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    var horizontalDrag by remember(index) { mutableFloatStateOf(0f) }
    var cardHeightPx by remember(index) { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val edgeMarginPx = with(density) { Dimens.dp18.toPx() }
    val targetGapPx = with(density) { Dimens.dp12.toPx() }
    val cardTopPx = conversationTourCardTop(
        target = target,
        screenHeightPx = screenHeightPx,
        cardHeightPx = cardHeightPx.toFloat(),
        edgeMarginPx = edgeMarginPx,
        targetGapPx = targetGapPx,
    )
    val cardContentColor = MaterialTheme.colorScheme.inverseOnSurface

    Surface(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(horizontal = Dimens.dp16)
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .onSizeChanged { cardHeightPx = it.height }
            .offset { IntOffset(x = 0, y = cardTopPx.roundToInt()) }
            .pointerInput(index) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, amount -> horizontalDrag += amount },
                    onDragEnd = {
                        val threshold = with(density) { 48.dp.toPx() }
                        when {
                            horizontalDrag < -threshold -> onNext()
                            horizontalDrag > threshold -> onPrevious()
                        }
                        horizontalDrag = 0f
                    },
                    onDragCancel = { horizontalDrag = 0f },
                )
            },
        shape = RoundedCornerShape(Dimens.dp28),
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = cardContentColor,
        shadowElevation = Dimens.dp16,
    ) {
        Column(
            Modifier.padding(horizontal = Dimens.dp20, vertical = Dimens.dp18),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(step.titleRes),
                fontSize = Dimens.sp19,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(Dimens.dp6))
            Text(
                stringResource(step.descriptionRes),
                color = cardContentColor.copy(alpha = .82f),
                fontSize = Dimens.sp14,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(Dimens.dp14))
            LinearProgressIndicator(
                progress = { (index + 1f) / count },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.inversePrimary,
                trackColor = cardContentColor.copy(alpha = .24f),
            )
            Spacer(Modifier.height(Dimens.dp10))
            Box(Modifier.fillMaxWidth()) {
                Text(
                    text = "${index + 1} / $count",
                    modifier = Modifier.align(Alignment.Center),
                    color = cardContentColor.copy(alpha = .72f),
                    fontSize = Dimens.sp12,
                )
                Button(onClick = onNext, modifier = Modifier.align(Alignment.CenterEnd)) {
                    Text(stringResource(if (index == count - 1) R.string.done else R.string.next))
                }
            }
        }
    }
}

internal fun conversationTourCardTop(
    target: Rect,
    screenHeightPx: Float,
    cardHeightPx: Float,
    edgeMarginPx: Float,
    targetGapPx: Float,
): Float {
    val maxTop = (screenHeightPx - edgeMarginPx - cardHeightPx).coerceAtLeast(edgeMarginPx)
    val aboveTop = target.top - targetGapPx - cardHeightPx
    val belowTop = target.bottom + targetGapPx
    val aboveFits = aboveTop >= edgeMarginPx
    val belowFits = belowTop + cardHeightPx <= screenHeightPx - edgeMarginPx
    val spaceAbove = target.top - targetGapPx - edgeMarginPx
    val spaceBelow = screenHeightPx - target.bottom - targetGapPx - edgeMarginPx
    val preferredTop = when {
        aboveFits && belowFits -> if (spaceAbove >= spaceBelow) aboveTop else belowTop
        aboveFits -> aboveTop
        belowFits -> belowTop
        spaceAbove >= spaceBelow -> aboveTop
        else -> belowTop
    }
    return preferredTop.coerceIn(edgeMarginPx, maxTop)
}

private fun Rect.expandAndClamp(
    padding: Float,
    maxWidth: Float,
    maxHeight: Float,
): Rect = Rect(
    left = (left - padding).coerceAtLeast(0f),
    top = (top - padding).coerceAtLeast(0f),
    right = (right + padding).coerceAtMost(maxWidth),
    bottom = (bottom + padding).coerceAtMost(maxHeight),
)

private val SPOTLIGHT_PADDING = 6.dp
private val SPOTLIGHT_CORNER = 18.dp
private val TOUR_SCRIM = Color.Black.copy(alpha = .76f)
