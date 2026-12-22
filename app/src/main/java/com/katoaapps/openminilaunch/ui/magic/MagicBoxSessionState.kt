package com.katoaapps.openminilaunch.ui.magic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.mapSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.katoaapps.openminilaunch.features.magic.MagicBoxRoute
import com.katoaapps.openminilaunch.model.CommunicationRecipient
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.ui.magic.communication.SelectedMessageRecipient
import com.katoaapps.openminilaunch.ui.magic.communication.recipientFromSnapshot
import com.katoaapps.openminilaunch.ui.magic.communication.snapshot

/**
 * The editable part of a Magic Box session.
 *
 * Home can move between a pager and a two-panel host while a fold changes size. Keeping this state
 * above both hosts prevents that necessary layout replacement from becoming an editor reset.
 */
@Stable
internal class MagicBoxSessionState private constructor(
    text: TextFieldValue,
    selectedRecipient: SelectedMessageRecipient?,
    route: MagicBoxRoute,
    expanded: Boolean,
) {
    val textState: MutableState<TextFieldValue> = mutableStateOf(text)
    val selectedRecipientState: MutableState<SelectedMessageRecipient?> =
        mutableStateOf(selectedRecipient)
    val routeState: MutableState<MagicBoxRoute> = mutableStateOf(route)
    val expandedState: MutableState<Boolean> = mutableStateOf(expanded)
    val featureTourRequestState: MutableState<Boolean> = mutableStateOf(false)
    val messageHandoffConfirmationVisibleState: MutableState<Boolean> = mutableStateOf(false)
    internal val companionHotkeyRequestState: MutableState<CompanionHotkeyRequest?> =
        mutableStateOf(null)
    private var companionHotkeyRequestSerial: Long = 0L

    val expanded: Boolean
        get() = expandedState.value

    val messageHandoffConfirmationVisible: Boolean
        get() = messageHandoffConfirmationVisibleState.value

    fun showMessageHandoffConfirmation() {
        messageHandoffConfirmationVisibleState.value = true
    }

    fun dismissMessageHandoffConfirmation() {
        messageHandoffConfirmationVisibleState.value = false
    }

    /** Routes a companion MinkBar key through the mounted Magic Box instead of duplicating it. */
    fun requestCompanionHotkey(trigger: Char) {
        companionHotkeyRequestSerial += 1L
        companionHotkeyRequestState.value = CompanionHotkeyRequest(
            trigger = trigger,
            serial = companionHotkeyRequestSerial,
        )
    }

    internal fun consumeCompanionHotkeyRequest(serial: Long) {
        if (companionHotkeyRequestState.value?.serial == serial) {
            companionHotkeyRequestState.value = null
        }
    }

    /** Starts a message draft with the person already selected by another Mink surface. */
    fun prepareMessage(
        recipient: CommunicationRecipient,
        providerPackage: String?,
        providerRouteOverridden: Boolean,
    ) {
        prepareMessageRecipient(
            SelectedMessageRecipient.AddressRecipient(
                recipient = recipient,
                providerPackage = providerPackage,
                providerRouteOverridden = providerRouteOverridden,
            ),
        )
    }

    /** Starts a message draft for an exact app-published conversation shortcut. */
    fun prepareConversationMessage(conversation: LauncherShortcutTarget) {
        prepareMessageRecipient(SelectedMessageRecipient.ConversationRecipient(conversation))
    }

    /** Restores a recipient handed back to the real Home task from another Mink workspace. */
    fun prepareMessageRecipient(recipient: SelectedMessageRecipient) {
        dismissMessageHandoffConfirmation()
        textState.value = TextFieldValue()
        selectedRecipientState.value = recipient
        routeState.value = MagicBoxRoute.MESSAGE
        expandedState.value = true
    }

    /** Prepares a fictional search without passing content to another app. */
    fun prepareDemoSearch(query: String) {
        dismissMessageHandoffConfirmation()
        textState.value = TextFieldValue(query, selection = TextRange(query.length))
        selectedRecipientState.value = null
        routeState.value = MagicBoxRoute.SEARCH
        expandedState.value = true
    }

    /** Clears pending input and opens Home so a requested Magic Box lesson owns the editor. */
    fun prepareFeatureTour() {
        dismissMessageHandoffConfirmation()
        textState.value = TextFieldValue()
        selectedRecipientState.value = null
        routeState.value = MagicBoxRoute.SEARCH
        expandedState.value = true
        featureTourRequestState.value = true
    }

    /** Consumes the manual replay event so remounting Home cannot replay it again. */
    fun consumeFeatureTourRequest() {
        featureTourRequestState.value = false
    }

    /** Returns the persistent Home editor to its clean opening frame. */
    fun resetForDemoHome() {
        dismissMessageHandoffConfirmation()
        textState.value = TextFieldValue()
        selectedRecipientState.value = null
        routeState.value = MagicBoxRoute.SEARCH
        expandedState.value = false
    }

    companion object {
        private const val TEXT_KEY = "text"
        private const val SELECTION_START_KEY = "selection_start"
        private const val SELECTION_END_KEY = "selection_end"
        private const val RECIPIENT_KEY = "recipient"
        private const val ROUTE_KEY = "route"
        private const val LEGACY_PREFIX_KEY = "prefix"
        private const val EXPANDED_KEY = "expanded"

        fun empty(initiallyExpanded: Boolean = false): MagicBoxSessionState = MagicBoxSessionState(
            text = TextFieldValue(),
            selectedRecipient = null,
            route = MagicBoxRoute.SEARCH,
            expanded = initiallyExpanded,
        )

        private fun savedValues(state: MagicBoxSessionState): Map<String, Any?> = mapOf(
            TEXT_KEY to state.textState.value.text,
            SELECTION_START_KEY to state.textState.value.selection.start,
            SELECTION_END_KEY to state.textState.value.selection.end,
            RECIPIENT_KEY to state.selectedRecipientState.value?.snapshot().orEmpty(),
            ROUTE_KEY to state.routeState.value.name,
            EXPANDED_KEY to state.expandedState.value,
        )

        private fun restoredState(saved: Map<String, Any?>): MagicBoxSessionState {
            val text = saved.getValue(TEXT_KEY) as String
            val selectionStart = (saved.getValue(SELECTION_START_KEY) as Int)
                .coerceIn(0, text.length)
            val selectionEnd = (saved.getValue(SELECTION_END_KEY) as Int)
                .coerceIn(0, text.length)
            val recipientSnapshot = saved.getValue(RECIPIENT_KEY) as String
            val restoredRoute = (saved[ROUTE_KEY] as? String)
                ?.let { savedRoute ->
                    MagicBoxRoute.entries.firstOrNull { it.name == savedRoute }
                }
                ?: (saved[LEGACY_PREFIX_KEY] as? Int)
                    ?.takeIf { it >= 0 }
                    ?.toChar()
                    ?.let(MagicBoxRoute::fromTrigger)
                ?: MagicBoxRoute.SEARCH
            return MagicBoxSessionState(
                text = TextFieldValue(
                    text = text,
                    selection = TextRange(selectionStart, selectionEnd),
                ),
                selectedRecipient = recipientSnapshot
                    .takeIf(String::isNotBlank)
                    ?.let(::recipientFromSnapshot),
                route = restoredRoute,
                expanded = saved.getValue(EXPANDED_KEY) as Boolean,
            )
        }

        val Saver = mapSaver(
            save = { state -> savedValues(state) },
            restore = ::restoredState,
        )

        internal val LauncherSaver = mapSaver(
            save = { state -> savedValues(state) },
            restore = { saved ->
                LauncherMagicBoxSessionRuntime.obtain(restoredState(saved))
            },
        )
    }
}

internal data class CompanionHotkeyRequest(
    val trigger: Char,
    val serial: Long,
)

@Composable
internal fun rememberMagicBoxSessionState(
    initiallyExpanded: Boolean = false,
): MagicBoxSessionState = rememberSaveable(saver = MagicBoxSessionState.Saver) {
    MagicBoxSessionState.empty(initiallyExpanded)
}

/**
 * The Home task and Desktop's Magic Box window are two hosts for one editor session.
 *
 * This runtime is deliberately process-local: Android still owns the separate window tasks, while
 * the saveable state in whichever host is restored first rehydrates the one canonical editor after
 * process recreation. Assistant remains an intentionally separate temporary session.
 */
private object LauncherMagicBoxSessionRuntime {
    private var state: MagicBoxSessionState? = null

    fun obtain(candidate: MagicBoxSessionState): MagicBoxSessionState =
        state ?: candidate.also { state = it }

    fun collapseIfPresent() {
        state?.expandedState?.value = false
    }
}

@Composable
internal fun rememberLauncherMagicBoxSessionState(
    initiallyExpanded: Boolean = false,
): MagicBoxSessionState = rememberSaveable(saver = MagicBoxSessionState.LauncherSaver) {
    LauncherMagicBoxSessionRuntime.obtain(MagicBoxSessionState.empty(initiallyExpanded))
}

/** Collapses only the launcher session when its dedicated Desktop task is actually finished. */
internal fun collapseLauncherMagicBoxSessionIfPresent() {
    LauncherMagicBoxSessionRuntime.collapseIfPresent()
}
