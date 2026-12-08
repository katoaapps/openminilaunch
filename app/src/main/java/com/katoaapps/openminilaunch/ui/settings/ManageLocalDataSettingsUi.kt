package com.katoaapps.openminilaunch.ui.settings

import android.text.format.Formatter
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.localdata.LauncherLocalDataCategory
import com.katoaapps.openminilaunch.features.localdata.LauncherLocalDataInspectionItem
import com.katoaapps.openminilaunch.ui.components.SectionLabel
import com.katoaapps.openminilaunch.ui.components.SettingsRow
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.Muted

internal data class LocalDataOption(
    val category: LauncherLocalDataCategory,
    @param:StringRes val titleRes: Int,
    @param:StringRes val descriptionRes: Int,
    @param:StringRes val confirmationRes: Int,
    val icon: ImageVector,
)

internal val contactDataOptions = listOf(
    LocalDataOption(
        LauncherLocalDataCategory.CONVERSATIONS,
        R.string.conversations,
        R.string.conversations_data_description,
        R.string.clear_conversations_data_message,
        Icons.Default.Forum,
    ),
    LocalDataOption(
        LauncherLocalDataCategory.FAVORITES,
        R.string.favorites,
        R.string.favorites_data_description,
        R.string.clear_favorites_data_message,
        Icons.Default.Star,
    ),
    LocalDataOption(
        LauncherLocalDataCategory.SMART_COMPOSE,
        R.string.smart_compose,
        R.string.smart_compose_data_description,
        R.string.clear_smart_compose_data_message,
        Icons.Default.AutoAwesome,
    ),
)

internal val configurationDataOptions = listOf(
    LocalDataOption(
        LauncherLocalDataCategory.WIDGETS,
        R.string.widgets,
        R.string.widgets_data_description,
        R.string.clear_widgets_data_message,
        Icons.Default.Widgets,
    ),
    LocalDataOption(
        LauncherLocalDataCategory.APPEARANCE,
        R.string.appearance,
        R.string.appearance_data_description,
        R.string.clear_appearance_data_message,
        Icons.Default.Palette,
    ),
    LocalDataOption(
        LauncherLocalDataCategory.FOLDERS,
        R.string.folders_data_title,
        R.string.folders_data_description,
        R.string.clear_folders_data_message,
        Icons.Default.Folder,
    ),
)

internal val todosDataOptions = listOf(
    LocalDataOption(
        LauncherLocalDataCategory.BOARDS,
        R.string.boards_data_title,
        R.string.boards_data_description,
        R.string.clear_boards_data_message,
        Icons.Default.Checklist,
    ),
)

internal val localDataOptionsByCategory = (
    contactDataOptions + configurationDataOptions + todosDataOptions
).associateBy(LocalDataOption::category)

@Composable
internal fun LocalDataSection(
    @StringRes titleRes: Int,
    options: List<LocalDataOption>,
    clearing: Boolean,
    sizes: Map<LauncherLocalDataCategory, Long>,
    expandedCategory: LauncherLocalDataCategory?,
    inspectedItems: Map<LauncherLocalDataCategory, List<LauncherLocalDataInspectionItem>>,
    inspectingCategory: LauncherLocalDataCategory?,
    onToggle: (LocalDataOption) -> Unit,
    onClear: (LauncherLocalDataCategory) -> Unit,
) {
    val context = LocalContext.current
    SectionLabel(stringResource(titleRes))
    options.forEach { option ->
        val expanded = expandedCategory == option.category
        SettingsRow(
            title = stringResource(option.titleRes),
            subtitle = stringResource(option.descriptionRes),
            icon = option.icon,
            trailingText = sizes[option.category]?.let { bytes ->
                Formatter.formatShortFileSize(context, bytes).let { formatted ->
                    if (bytes == 0L) formatted else "~$formatted"
                }
            } ?: "…",
            trailingIcon = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            onClick = { if (!clearing) onToggle(option) },
        )
        if (expanded) {
            LocalDataInspectionPanel(
                items = inspectedItems[option.category],
                loading = inspectingCategory == option.category,
                clearing = clearing,
                onClear = { onClear(option.category) },
            )
        }
    }
}

@Composable
private fun LocalDataInspectionPanel(
    items: List<LauncherLocalDataInspectionItem>?,
    loading: Boolean,
    clearing: Boolean,
    onClear: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.dp8)
            .clip(RoundedCornerShape(bottomStart = Dimens.dp16, bottomEnd = Dimens.dp16))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .padding(horizontal = Dimens.dp14, vertical = Dimens.dp10),
    ) {
        when {
            loading || items == null -> Text("…", color = Muted)
            items.isEmpty() -> Text(stringResource(R.string.nothing_here_yet), color = Muted)
            else -> items.forEachIndexed { index, item ->
                Column(Modifier.fillMaxWidth().padding(vertical = Dimens.dp6)) {
                    Text(item.title, fontWeight = FontWeight.SemiBold)
                    if (item.detail.isNotBlank()) {
                        Text(item.detail, color = Muted, fontSize = Dimens.sp12)
                    }
                }
                if (index < items.lastIndex) HorizontalDivider()
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.dp12))
                .background(MaterialTheme.colorScheme.errorContainer)
                .clickable(
                    enabled = !clearing,
                    role = Role.Button,
                    onClick = onClear,
                )
                .padding(horizontal = Dimens.dp14, vertical = Dimens.dp12),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.clear_data),
                color = MaterialTheme.colorScheme.onErrorContainer,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
