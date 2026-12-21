@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.katoaapps.openminilaunch.ui.appgrid

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.model.AppFolderAnimationStyle
import com.katoaapps.openminilaunch.model.AppFolderColorMode
import com.katoaapps.openminilaunch.model.AppFolderConfig
import com.katoaapps.openminilaunch.model.LauncherTarget
import com.katoaapps.openminilaunch.model.MAX_APP_FOLDER_NAME_LENGTH
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.components.LauncherTargetIcon
import com.katoaapps.openminilaunch.ui.components.UnavailableLauncherTargetIcon
import com.katoaapps.openminilaunch.ui.settings.AppearanceColorDialog
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.readableContentColor
import com.katoaapps.openminilaunch.ui.wellbeing.MinkPausedBadge

@Stable
internal class AppFolderContentsState(folder: AppFolderConfig) {
    var draftName by mutableStateOf(folder.customName.orEmpty())
    var draftColorMode by mutableStateOf(folder.colorMode)
    var draftColorArgb by mutableStateOf(folder.colorArgb)
    var showColorPicker by mutableStateOf(false)

    fun commitAppearance(
        appearanceEditable: Boolean,
        onAppearanceChange: (String?, AppFolderColorMode, Int?) -> Unit,
    ) {
        if (appearanceEditable) {
            onAppearanceChange(draftName, draftColorMode, draftColorArgb)
        }
    }
}

@Composable
internal fun rememberAppFolderContentsState(folder: AppFolderConfig): AppFolderContentsState =
    remember(folder.id) { AppFolderContentsState(folder) }

@Composable
internal fun AppFolderContentsSurface(
    folder: AppFolderConfig,
    state: AppFolderContentsState,
    animationStyle: AppFolderAnimationStyle,
    actions: DeviceActions,
    isPaused: (LauncherTarget) -> Boolean,
    onTarget: (LauncherTarget) -> Unit,
    onTargetLongClick: ((LauncherTarget) -> Unit)? = null,
    onAppearanceChange: (customName: String?, colorMode: AppFolderColorMode, colorArgb: Int?) -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    titleOverride: String? = null,
    targetsOverride: List<LauncherTarget>? = null,
    appearanceEditable: Boolean = true,
    showAddAction: Boolean = true,
    contentReady: Boolean = true,
) {
    val launcherAppsRevision by actions.launcherAppsRevision.collectAsState()
    val launcherShortcutsRevision by actions.launcherShortcutsRevision.collectAsState()
    val targets = remember(
        contentReady,
        targetsOverride,
        folder.orderedTargetKeys,
        actions,
        launcherAppsRevision,
        launcherShortcutsRevision,
    ) {
        if (contentReady) {
            targetsOverride ?: folder.orderedTargetKeys.map(actions::resolveLauncherSelection)
        } else {
            emptyList()
        }
    }
    val focusManager = LocalFocusManager.current
    val folderColor = folder.copy(
        colorMode = state.draftColorMode,
        colorArgb = state.draftColorArgb,
    ).backgroundColor(
        defaultColor = MaterialTheme.colorScheme.background,
        themeColor = MaterialTheme.colorScheme.primaryContainer,
    )
    val folderContentColor = readableContentColor(folderColor)
    val commitAppearance = {
        state.commitAppearance(appearanceEditable, onAppearanceChange)
    }
    val commitAndDismiss = {
        commitAppearance()
        onDismiss()
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(Dimens.dp24),
        color = folderColor,
        contentColor = folderContentColor,
    ) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(Dimens.dp14)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (appearanceEditable) {
                        BasicTextField(
                            value = state.draftName,
                            onValueChange = {
                                state.draftName = it.take(MAX_APP_FOLDER_NAME_LENGTH)
                            },
                            modifier = Modifier.weight(1f)
                                .padding(horizontal = Dimens.dp4, vertical = Dimens.dp8),
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleMedium.copy(
                                color = folderContentColor,
                                fontWeight = FontWeight.Black,
                            ),
                            cursorBrush = SolidColor(folderContentColor),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                focusManager.clearFocus()
                                commitAppearance()
                            }),
                            decorationBox = { field ->
                                Box {
                                    if (state.draftName.isBlank()) {
                                        Text(
                                            stringResource(R.string.apps),
                                            color = folderContentColor.copy(alpha = .62f),
                                            fontWeight = FontWeight.Black,
                                            fontSize = Dimens.sp18,
                                        )
                                    }
                                    field()
                                }
                            },
                        )
                        IconButton(onClick = { state.showColorPicker = true }) {
                            Icon(Icons.Default.Palette, stringResource(R.string.folder_color))
                        }
                    } else {
                        Text(
                            text = titleOverride ?: folder.customName
                                ?: stringResource(R.string.apps),
                            modifier = Modifier.weight(1f)
                                .padding(horizontal = Dimens.dp4, vertical = Dimens.dp8),
                            color = folderContentColor,
                            fontWeight = FontWeight.Black,
                            fontSize = Dimens.sp18,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (showAddAction) {
                        IconButton(onClick = {
                            commitAppearance()
                            onEdit()
                        }) {
                            Icon(Icons.Default.Add, stringResource(R.string.add))
                        }
                    }
                    IconButton(onClick = commitAndDismiss) {
                        Icon(Icons.Default.Close, stringResource(R.string.close))
                    }
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.dp8),
                    verticalArrangement = Arrangement.spacedBy(Dimens.dp8),
                ) {
                    itemsIndexed(targets, key = { _, target -> target.selectionKey }) { index, target ->
                        AnimatedFolderEntry(style = animationStyle, index = index) {
                            val targetModifier = if (onTargetLongClick == null) {
                                Modifier.clickable {
                                    commitAppearance()
                                    onTarget(target)
                                }
                            } else {
                                Modifier.combinedClickable(
                                    onClick = {
                                        commitAppearance()
                                        onTarget(target)
                                    },
                                    onLongClick = {
                                        commitAppearance()
                                        onTargetLongClick(target)
                                    },
                                )
                            }
                            Column(
                                targetModifier.fillMaxWidth()
                                    .padding(horizontal = Dimens.dp4, vertical = Dimens.dp8),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    Modifier.size(Dimens.dp48),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (target.isAvailable) {
                                        LauncherTargetIcon(target, actions, Dimens.dp48)
                                    } else {
                                        UnavailableLauncherTargetIcon(
                                            size = Dimens.dp48,
                                            contentDescription = stringResource(
                                                R.string.app_unavailable,
                                            ),
                                        )
                                    }
                                    if (target.isAvailable && isPaused(target)) {
                                        MinkPausedBadge(Modifier.align(Alignment.Center))
                                    }
                                }
                                Text(
                                    if (target.isAvailable) {
                                        target.label
                                    } else {
                                        stringResource(R.string.app_unavailable)
                                    },
                                    modifier = Modifier.padding(top = Dimens.dp6),
                                    textAlign = TextAlign.Center,
                                    fontSize = Dimens.sp11,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (appearanceEditable && state.showColorPicker) {
        AppearanceColorDialog(
            initialArgb = state.draftColorArgb
                ?: MaterialTheme.colorScheme.primaryContainer.toArgb(),
            titleRes = R.string.folder_color,
            descriptionRes = R.string.custom_panel_color_description,
            colorHotphrases = emptyMap(),
            onConfirm = { _, argb ->
                state.draftColorMode = AppFolderColorMode.CUSTOM
                state.draftColorArgb = argb
                onAppearanceChange(state.draftName, state.draftColorMode, argb)
                state.showColorPicker = false
            },
            onUseThemeColor = {
                state.draftColorMode = AppFolderColorMode.THEME
                state.draftColorArgb = null
                onAppearanceChange(state.draftName, state.draftColorMode, null)
                state.showColorPicker = false
            },
            onUseDefaultAppearance = {
                state.draftColorMode = AppFolderColorMode.DEFAULT
                state.draftColorArgb = null
                onAppearanceChange(state.draftName, state.draftColorMode, null)
                state.showColorPicker = false
            },
            onDismiss = { state.showColorPicker = false },
        )
    }
}
