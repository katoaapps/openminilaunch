package com.katoaapps.openminilaunch.ui.magic.communication

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.katoaapps.openminilaunch.ui.theme.Dimens

/** Shared compact treatment for message recipients shown immediately above Magic Box. */
@Composable
internal fun MagicRecipientRail(
    title: String,
    contentColor: Color,
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.dp4),
    ) {
        Text(
            text = title,
            color = contentColor.copy(alpha = .68f),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = Dimens.dp4),
        )
        LazyRow(
            state = state,
            horizontalArrangement = Arrangement.spacedBy(Dimens.dp8),
            contentPadding = PaddingValues(horizontal = Dimens.dp4),
            content = content,
        )
    }
}

/** One fixed-width recipient target shared by Conversations, shortcuts, and Favorites. */
@Composable
internal fun MagicRecipientTile(
    label: String,
    accessibilityLabel: String,
    contentColor: Color,
    onClick: () -> Unit,
    artwork: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    labelLeadingContent: (@Composable () -> Unit)? = null,
    supportingText: String? = null,
) {
    Column(
        modifier = modifier
            .width(if (supportingText == null) Dimens.dp64 else Dimens.dp88)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = accessibilityLabel
                role = Role.Button
                onClick {
                    onClick()
                    true
                }
            }
            .padding(vertical = Dimens.dp4),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.dp4),
    ) {
        artwork()
        Row(
            horizontalArrangement = Arrangement.spacedBy(Dimens.dp2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            labelLeadingContent?.invoke()
            Text(
                text = label,
                color = contentColor,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        supportingText?.let { detail ->
            Text(
                text = detail,
                color = contentColor.copy(alpha = .68f),
                fontSize = Dimens.sp11,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
