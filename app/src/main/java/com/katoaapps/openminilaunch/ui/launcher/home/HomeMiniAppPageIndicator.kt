package com.katoaapps.openminilaunch.ui.launcher.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.katoaapps.openminilaunch.ui.minkspace.core.MinkSpacePagePosition
import com.katoaapps.openminilaunch.ui.theme.Dimens

/** Decorative mini-app position rail drawn inside the Home pill's existing left inset. */
@Composable
internal fun HomeMiniAppPageIndicator(
    position: MinkSpacePagePosition,
    contentColor: Color,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    if (position.pageCount <= 0) return

    val dotSize = if (compact) Dimens.dp5 else Dimens.dp6
    val dotSpacing = if (compact) Dimens.dp5 else Dimens.dp6
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(dotSpacing),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        repeat(position.pageCount) { page ->
            val selected = page == position.currentPage
            Box(
                Modifier
                    .size(dotSize)
                    .then(
                        if (selected) {
                            Modifier.background(contentColor, CircleShape)
                        } else {
                            Modifier.border(
                                width = Dimens.dp1,
                                color = contentColor.copy(alpha = .72f),
                                shape = CircleShape,
                            )
                        },
                    ),
            )
        }
    }
}
