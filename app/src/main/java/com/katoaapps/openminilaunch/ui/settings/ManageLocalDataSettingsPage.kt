package com.katoaapps.openminilaunch.ui.settings

import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.localdata.LauncherLocalDataCategory
import com.katoaapps.openminilaunch.features.localdata.LauncherLocalDataInspector
import com.katoaapps.openminilaunch.features.localdata.LauncherLocalDataInspectionItem
import com.katoaapps.openminilaunch.features.localdata.LauncherLocalDataResetter
import com.katoaapps.openminilaunch.smartComposeRouteRuntime
import com.katoaapps.openminilaunch.todoFeatureRuntime
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.Muted
import kotlinx.coroutines.launch

/** User-owned deletion entry point. Each action delegates to the feature that owns the data. */
@Composable
internal fun ManageLocalDataSettingsPage(
    store: LauncherStore,
    goBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val resetter = remember(context, store) {
        LauncherLocalDataResetter(
            context = context,
            store = store,
            smartCompose = context.smartComposeRouteRuntime,
            todos = context.todoFeatureRuntime,
        )
    }
    val inspector = remember(context, store) {
        LauncherLocalDataInspector(
            context = context,
            store = store,
            smartCompose = context.smartComposeRouteRuntime,
            todos = context.todoFeatureRuntime,
        )
    }
    var pendingResetCategory by rememberSaveable {
        mutableStateOf<LauncherLocalDataCategory?>(null)
    }
    var clearing by remember { mutableStateOf(false) }
    var sizes by remember { mutableStateOf<Map<LauncherLocalDataCategory, Long>>(emptyMap()) }
    var expandedCategory by remember { mutableStateOf<LauncherLocalDataCategory?>(null) }
    var inspectedItems by remember {
        mutableStateOf<Map<LauncherLocalDataCategory, List<LauncherLocalDataInspectionItem>>>(
            emptyMap(),
        )
    }
    var inspectingCategory by remember { mutableStateOf<LauncherLocalDataCategory?>(null) }

    fun toggleInspection(option: LocalDataOption) {
        if (expandedCategory == option.category) {
            expandedCategory = null
            return
        }
        expandedCategory = option.category
        inspectingCategory = option.category
        scope.launch {
            val items = runCatching { inspector.items(option.category) }.getOrDefault(emptyList())
            inspectedItems = inspectedItems + (option.category to items)
            if (inspectingCategory == option.category) inspectingCategory = null
        }
    }

    LaunchedEffect(inspector) {
        sizes = inspector.sizes()
    }

    SettingsPage(stringResource(R.string.manage_local_data), goBack) {
        Text(
            stringResource(R.string.manage_local_data_description),
            color = Muted,
            fontSize = Dimens.sp13,
        )
        LocalDataSection(
            titleRes = R.string.contact_data,
            options = contactDataOptions,
            clearing = clearing,
            sizes = sizes,
            expandedCategory = expandedCategory,
            inspectedItems = inspectedItems,
            inspectingCategory = inspectingCategory,
            onToggle = ::toggleInspection,
            onClear = { pendingResetCategory = it },
        )
        LocalDataSection(
            titleRes = R.string.configuration_data,
            options = configurationDataOptions,
            clearing = clearing,
            sizes = sizes,
            expandedCategory = expandedCategory,
            inspectedItems = inspectedItems,
            inspectingCategory = inspectingCategory,
            onToggle = ::toggleInspection,
            onClear = { pendingResetCategory = it },
        )
        LocalDataSection(
            titleRes = R.string.todos_data,
            options = todosDataOptions,
            clearing = clearing,
            sizes = sizes,
            expandedCategory = expandedCategory,
            inspectedItems = inspectedItems,
            inspectingCategory = inspectingCategory,
            onToggle = ::toggleInspection,
            onClear = { pendingResetCategory = it },
        )
    }

    pendingResetCategory?.let { category ->
        val option = localDataOptionsByCategory.getValue(category)
        val title = stringResource(option.titleRes)
        val clearedMessage = stringResource(R.string.local_data_cleared, title)
        val failedMessage = stringResource(R.string.local_data_clear_failed, title)
        AlertDialog(
            onDismissRequest = { if (!clearing) pendingResetCategory = null },
            title = { Text(stringResource(R.string.clear_local_data_title, title)) },
            text = { Text(stringResource(option.confirmationRes)) },
            confirmButton = {
                TextButton(
                    enabled = !clearing,
                    onClick = {
                        clearing = true
                        scope.launch {
                            val cleared = runCatching {
                                resetter.clear(category)
                            }.getOrDefault(false)
                            if (cleared) {
                                sizes = runCatching { inspector.sizes() }.getOrDefault(sizes)
                                val refreshedItems = runCatching {
                                    inspector.items(category)
                                }.getOrDefault(emptyList())
                                inspectedItems = inspectedItems + (category to refreshedItems)
                            }
                            clearing = false
                            if (cleared) pendingResetCategory = null
                            Toast.makeText(
                                context,
                                if (cleared) clearedMessage else failedMessage,
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                ) {
                    Text(
                        stringResource(R.string.clear_data),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !clearing,
                    onClick = { pendingResetCategory = null },
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}
