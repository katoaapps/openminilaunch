package com.katoaapps.openminilaunch.ui.components

import androidx.compose.material3.Badge
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.ui.theme.MinkFeatureColors
import com.katoaapps.openminilaunch.ui.theme.readableContentColor

@Composable
internal fun MinkCountBadge(count: Int) {
    if (count <= 0) return
    Badge(
        containerColor = MinkFeatureColors.ConversationCount,
        contentColor = readableContentColor(MinkFeatureColors.ConversationCount),
    ) {
        Text(
            if (count > 99) {
                stringResource(R.string.notification_count_overflow)
            } else {
                count.toString()
            },
        )
    }
}
