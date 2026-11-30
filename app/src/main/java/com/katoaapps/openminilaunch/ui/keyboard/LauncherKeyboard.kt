package com.katoaapps.openminilaunch.ui.keyboard

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.katoaapps.openminilaunch.features.keyboard.LauncherKeyboardKey
import com.katoaapps.openminilaunch.features.keyboard.ContextAwareKeyHitResolver
import com.katoaapps.openminilaunch.features.keyboard.KeyboardLanguageModelRepository
import com.katoaapps.openminilaunch.features.keyboard.deleteLauncherKeyboardText
import com.katoaapps.openminilaunch.features.keyboard.insertLauncherKeyboardText
import com.katoaapps.openminilaunch.features.keyboard.keyboardKeyCodePoint
import com.katoaapps.openminilaunch.features.keyboard.keyboardPreviousCodePoint
import com.katoaapps.openminilaunch.features.keyboard.launcherKeyboardHotkeys
import com.katoaapps.openminilaunch.features.keyboard.launcherKeyboardNumberKeys
import com.katoaapps.openminilaunch.features.keyboard.launcherKeyboardOutput
import com.katoaapps.openminilaunch.features.keyboard.launcherKeyboardRows
import com.katoaapps.openminilaunch.features.keyboard.launcherKeyboardUsesUppercase
import com.katoaapps.openminilaunch.features.keyboard.shouldCapitalizeLauncherKeyboardSentence
import com.katoaapps.openminilaunch.features.keyboard.splitLauncherKeyboardRow
import com.katoaapps.openminilaunch.features.localization.SupportedAppLanguages
import com.katoaapps.openminilaunch.model.LauncherKeyboardPreferences
import com.katoaapps.openminilaunch.ui.theme.MagicAppColor
import com.katoaapps.openminilaunch.ui.theme.MagicCallColor
import com.katoaapps.openminilaunch.ui.theme.MagicEventColor
import com.katoaapps.openminilaunch.ui.theme.MagicNoteColor
import com.katoaapps.openminilaunch.ui.theme.MagicTextColor
import com.katoaapps.openminilaunch.ui.theme.MagicTodoColor
import com.katoaapps.openminilaunch.ui.theme.MinkWhite

@Composable
internal fun LauncherKeyboard(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    preferences: LauncherKeyboardPreferences,
    themePrimaryArgb: Int,
    themeSecondaryArgb: Int,
    onSubmit: () -> Unit,
    multiline: Boolean,
    modifier: Modifier = Modifier,
    onOpenSettings: () -> Unit = {},
    onMinimize: () -> Unit = {},
    onHotkey: ((Char) -> Boolean)? = null,
    extendBehindNavigationBar: Boolean = false,
) {
    var symbols by remember { mutableStateOf(false) }
    var shiftOverride by remember { mutableStateOf<Boolean?>(null) }
    var editValue by remember { mutableStateOf(value) }
    LaunchedEffect(value) {
        editValue = value
    }
    val configuration = LocalConfiguration.current
    val context = LocalContext.current
    val split = preferences.splitOnWideDisplays && (
        configuration.screenWidthDp >= 600 ||
            configuration.screenWidthDp > configuration.screenHeightDp
        )
    val colors = resolveLauncherKeyboardColors(
        preferences = preferences,
        themePrimaryArgb = themePrimaryArgb,
        themeSecondaryArgb = themeSecondaryArgb,
    )
    val style = preferences.style
    val sentenceCaps = !symbols && preferences.layout.supportsCase &&
        shouldCapitalizeLauncherKeyboardSentence(editValue)
    val uppercase = !symbols && preferences.layout.supportsCase &&
        launcherKeyboardUsesUppercase(shiftOverride, sentenceCaps)
    val keyboardLanguageTag = SupportedAppLanguages.activeLanguageTag(context)
    val languageModel = remember(preferences.layout, keyboardLanguageTag) {
        KeyboardLanguageModelRepository.model(
            context = context.applicationContext,
            layout = preferences.layout,
            languageTag = keyboardLanguageTag,
        )
    }
    @Composable
    fun actionColors(actionColor: Color, contentColor: Color? = null) =
        colors.forAction(actionColor, contentColor)
    val hotkeyColors = mapOf(
        "@" to actionColors(MagicTextColor),
        "#" to actionColors(MagicCallColor),
        "-" to actionColors(MagicTodoColor, contentColor = MinkWhite),
        "/" to actionColors(MagicNoteColor),
        "+" to actionColors(MagicEventColor),
        "?" to actionColors(MagicAppColor),
    )
    val navigationBarBottom = if (extendBehindNavigationBar) {
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    } else {
        0.dp
    }
    fun updateValue(transform: (TextFieldValue) -> TextFieldValue) {
        val updated = transform(editValue)
        editValue = updated
        onValueChange(updated)
    }

    fun insert(text: String) {
        updateValue { current -> insertLauncherKeyboardText(current, text) }
    }

    fun insertKey(key: LauncherKeyboardKey) {
        insert(
            launcherKeyboardOutput(
                key = key,
                uppercase = uppercase,
                supportsCase = preferences.layout.supportsCase,
            ),
        )
        shiftOverride = null
    }

    fun insertAlternateKey(key: LauncherKeyboardKey) {
        key.secondaryLabel?.let(::insert)
        shiftOverride = null
    }

    fun insertContextAwareKey(
        row: List<LauncherKeyboardKey>,
        primaryIndex: Int,
        touchFraction: Float,
    ) {
        val model = languageModel
        val previousCodePoint = model?.let { keyboardPreviousCodePoint(editValue, it) }
        val resolved = if (!symbols && model != null && previousCodePoint != null) {
            ContextAwareKeyHitResolver.resolve(
                row = row,
                primaryIndex = primaryIndex,
                touchFraction = touchFraction,
            ) { candidate ->
                keyboardKeyCodePoint(candidate)?.let { candidateCodePoint ->
                    model.logLikelihood(previousCodePoint, candidateCodePoint)
                }
            }
        } else {
            row[primaryIndex]
        }
        insertKey(resolved)
    }

    val contextAwareTapHandler: ((List<LauncherKeyboardKey>, Int, Float) -> Unit)? =
        if (!symbols && languageModel != null) ::insertContextAwareKey else null

    fun activateHotkey(key: LauncherKeyboardKey) {
        val trigger = key.label.singleOrNull()?.takeIf { it.toString() in launcherKeyboardHotkeys }
        if (trigger != null && onHotkey?.invoke(trigger) == true) {
            shiftOverride = null
        } else {
            insertKey(key)
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(preferences.heightDp.dp + navigationBarBottom),
        shape = RectangleShape,
        color = colors.board,
        contentColor = colors.content,
        shadowElevation = 10.dp,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val horizontalPadding = if (maxWidth < 400.dp) {
                LauncherKeyboardGeometry.compactHorizontalPadding
            } else {
                LauncherKeyboardGeometry.wideHorizontalPadding
            }
            val splitGeometry = if (split) resolveSplitKeyboardGeometry(maxWidth) else null
            val keyboardRows = launcherKeyboardRows(preferences.layout, symbols)
            Column(
                Modifier.fillMaxSize().padding(
                    start = if (style.isFlatKeyboardStyle) 0.dp else horizontalPadding,
                    end = if (style.isFlatKeyboardStyle) 0.dp else horizontalPadding,
                    top = if (style.isFlatKeyboardStyle) 0.dp else 7.dp,
                    bottom = if (style.isFlatKeyboardStyle) {
                        navigationBarBottom
                    } else {
                        6.dp + navigationBarBottom
                    },
                ),
                verticalArrangement = Arrangement.spacedBy(LauncherKeyboardGeometry.verticalGap),
            ) {
                val hotkeyKeys = launcherKeyboardHotkeys.map(::LauncherKeyboardKey)
                val numberKeys = launcherKeyboardNumberKeys(symbols)
                if (splitGeometry != null) {
                    SplitKeyboardKeyRow(
                        keys = hotkeyKeys,
                        geometry = splitGeometry,
                        uppercaseLabels = false,
                        colors = colors,
                        style = style,
                        haptic = preferences.hapticFeedbackEnabled,
                        onKey = ::activateHotkey,
                        rowWeight = LauncherKeyboardGeometry.hotkeyRowWeight,
                        keyColors = { key -> hotkeyColors[key.label] },
                        solidKeysWhenFlat = true,
                    )
                    SplitKeyboardKeyRow(
                        keys = numberKeys,
                        geometry = splitGeometry,
                        uppercaseLabels = false,
                        colors = colors,
                        style = style,
                        haptic = preferences.hapticFeedbackEnabled,
                        onKey = ::insertKey,
                        rowWeight = LauncherKeyboardGeometry.numberRowWeight,
                    )
                } else {
                    KeyboardKeyRow(
                        keys = hotkeyKeys,
                        uppercaseLabels = false,
                        colors = colors,
                        style = style,
                        haptic = preferences.hapticFeedbackEnabled,
                        onKey = ::activateHotkey,
                        rowWeight = LauncherKeyboardGeometry.hotkeyRowWeight,
                        keyColors = { key -> hotkeyColors[key.label] },
                        solidKeysWhenFlat = true,
                    )
                    KeyboardKeyRow(
                        keys = numberKeys,
                        uppercaseLabels = false,
                        colors = colors,
                        style = style,
                        haptic = preferences.hapticFeedbackEnabled,
                        onKey = ::insertKey,
                        rowWeight = LauncherKeyboardGeometry.numberRowWeight,
                    )
                }
                keyboardRows.forEachIndexed { rowIndex, row ->
                    val isBottomLetterRow = rowIndex == keyboardRows.lastIndex
                    when {
                        isBottomLetterRow -> KeyboardBottomLetterRow(
                            keys = row,
                            splitGeometry = splitGeometry,
                            uppercaseLabels = uppercase,
                            supportsCase = preferences.layout.supportsCase,
                            shiftSelected = uppercase,
                            colors = colors,
                            style = style,
                            haptic = preferences.hapticFeedbackEnabled,
                            onShift = {
                                if (!symbols && preferences.layout.supportsCase) {
                                    shiftOverride = !uppercase
                                }
                            },
                            onBackspace = {
                                updateValue(::deleteLauncherKeyboardText)
                            },
                            onKey = ::insertKey,
                            onAlternateKey = ::insertAlternateKey,
                            onTapKey = contextAwareTapHandler,
                        )

                        splitGeometry != null -> {
                            val splitRow = splitLauncherKeyboardRow(row)
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        horizontal = splitGeometry.letterRowOuterInset(rowIndex),
                                    )
                                    .weight(LauncherKeyboardGeometry.letterRowWeight),
                                horizontalArrangement = Arrangement.spacedBy(
                                    LauncherKeyboardGeometry.horizontalGap,
                                ),
                            ) {
                                KeyboardSplitGroup(
                                    keys = splitRow.left,
                                    uppercaseLabels = uppercase,
                                    supportsCase = preferences.layout.supportsCase,
                                    colors = colors,
                                    style = style,
                                    haptic = preferences.hapticFeedbackEnabled,
                                    onKey = ::insertKey,
                                    onAlternateKey = ::insertAlternateKey,
                                    weight = splitRow.left.size.toFloat(),
                                    onTapKey = contextAwareTapHandler,
                                )
                                InvisibleReachKeyGap(
                                    splitRow = splitRow,
                                    width = splitGeometry.centerGap,
                                    haptic = preferences.hapticFeedbackEnabled,
                                    onKey = ::insertKey,
                                )
                                KeyboardSplitGroup(
                                    keys = splitRow.right,
                                    uppercaseLabels = uppercase,
                                    supportsCase = preferences.layout.supportsCase,
                                    colors = colors,
                                    style = style,
                                    haptic = preferences.hapticFeedbackEnabled,
                                    onKey = ::insertKey,
                                    onAlternateKey = ::insertAlternateKey,
                                    weight = splitRow.right.size.toFloat(),
                                    onTapKey = contextAwareTapHandler,
                                )
                            }
                        }

                        else -> {
                            KeyboardKeyRow(
                                keys = row,
                                uppercaseLabels = uppercase,
                                supportsCase = preferences.layout.supportsCase,
                                colors = colors,
                                style = style,
                                haptic = preferences.hapticFeedbackEnabled,
                                onKey = ::insertKey,
                                onAlternateKey = ::insertAlternateKey,
                                rowWeight = LauncherKeyboardGeometry.letterRowWeight,
                                centerOnTenKeyGrid = true,
                                onTapKey = contextAwareTapHandler,
                            )
                        }
                    }
                }
                KeyboardUtilityRow(
                    splitGeometry = splitGeometry,
                    symbols = symbols,
                    multiline = multiline,
                    colors = colors,
                    style = style,
                    haptic = preferences.hapticFeedbackEnabled,
                    onToggleSymbols = {
                        symbols = !symbols
                        shiftOverride = null
                    },
                    onOpenSettings = onOpenSettings,
                    onMinimize = onMinimize,
                    onComma = { insert(",") },
                    onSpace = { insert(" ") },
                    onPeriod = { insert(".") },
                    onSubmit = {
                        if (multiline) insert("\n") else onSubmit()
                    },
                )
            }
        }
    }
}
