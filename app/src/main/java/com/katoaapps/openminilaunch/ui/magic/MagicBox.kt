@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.katoaapps.openminilaunch.ui.magic

import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.smartComposeRouteRuntime
import com.katoaapps.openminilaunch.todoFeatureRuntime
import com.katoaapps.openminilaunch.data.*
import com.katoaapps.openminilaunch.model.*
import com.katoaapps.openminilaunch.platform.*
import com.katoaapps.openminilaunch.features.apps.AppSearchMatcher
import com.katoaapps.openminilaunch.features.apps.launcherDiscoveryLabel
import com.katoaapps.openminilaunch.features.apps.launcherLibraryTargets
import com.katoaapps.openminilaunch.features.ai.*
import com.katoaapps.openminilaunch.features.calendar.*
import com.katoaapps.openminilaunch.features.calendar.engine.CalendarPhraseEngine
import com.katoaapps.openminilaunch.features.localization.SupportedAppLanguages
import com.katoaapps.openminilaunch.features.calendar.model.CalendarParseRequest
import com.katoaapps.openminilaunch.features.calendar.model.CalendarParseResult
import com.katoaapps.openminilaunch.features.conversations.*
import com.katoaapps.openminilaunch.features.contacts.FavoriteContactRouteStore
import com.katoaapps.openminilaunch.features.files.*
import com.katoaapps.openminilaunch.features.magic.*
import com.katoaapps.openminilaunch.features.messaging.*
import com.katoaapps.openminilaunch.features.messaging.smartcompose.*
import com.katoaapps.openminilaunch.features.keyboard.insertLauncherKeyboardText
import com.katoaapps.minkboard.core.LauncherCardAddResult
import com.katoaapps.openminilaunch.features.wellbeing.MinkAppAccessState
import com.katoaapps.openminilaunch.ui.components.*
import com.katoaapps.openminilaunch.ui.conversations.FavoriteContactAction
import com.katoaapps.openminilaunch.ui.conversations.FavoritePhonePickerDialog
import com.katoaapps.openminilaunch.ui.conversations.rememberOrderedConversationFavorites
import com.katoaapps.openminilaunch.ui.conversations.resolveIntegratedContact
import com.katoaapps.openminilaunch.ui.magic.bubbles.MagicAppBubbleDialogHost
import com.katoaapps.openminilaunch.ui.magic.bubbles.MagicAppBubbleHost
import com.katoaapps.openminilaunch.ui.magic.bubbles.rememberMagicAppBubbleFlow
import com.katoaapps.openminilaunch.ui.magic.calendar.CalendarParsePreview
import com.katoaapps.openminilaunch.ui.magic.calendar.CalendarReviewDialog
import com.katoaapps.openminilaunch.ui.magic.communication.AutomaticMessageAttempt
import com.katoaapps.openminilaunch.ui.magic.communication.AutomaticAddressMessageFallback
import com.katoaapps.openminilaunch.ui.magic.communication.AutomaticMessageRouteStartResult
import com.katoaapps.openminilaunch.ui.magic.communication.AutomaticMessageRouteFallbackReason
import com.katoaapps.openminilaunch.ui.magic.communication.SmartComposeController
import com.katoaapps.openminilaunch.ui.magic.communication.PendingAutomaticMessageRouteChoice
import com.katoaapps.openminilaunch.ui.magic.communication.ManualMessageRouteChoices
import com.katoaapps.openminilaunch.ui.magic.communication.MessageHandoffConfirmation
import com.katoaapps.openminilaunch.ui.magic.communication.MessageHandoffConfirmationCard
import com.katoaapps.openminilaunch.ui.magic.communication.MagicFavoriteContactsRow
import com.katoaapps.openminilaunch.ui.magic.communication.MagicFavoriteContactSelection
import com.katoaapps.openminilaunch.ui.magic.communication.SelectedMessageRecipient
import com.katoaapps.openminilaunch.ui.magic.communication.automaticAddressMessageFallback
import com.katoaapps.openminilaunch.ui.magic.communication.allowsDirectCarrierSms
import com.katoaapps.openminilaunch.ui.magic.communication.shouldShowAutomaticMessageRecovery
import com.katoaapps.openminilaunch.ui.magic.communication.detail
import com.katoaapps.openminilaunch.ui.magic.communication.forClient
import com.katoaapps.openminilaunch.ui.magic.communication.handleRecentConversationDraftSend
import com.katoaapps.openminilaunch.ui.magic.communication.handleRecentConversationTap
import com.katoaapps.openminilaunch.ui.magic.communication.MagicActiveConversationTarget
import com.katoaapps.openminilaunch.ui.magic.communication.conversationCenterTargets
import com.katoaapps.openminilaunch.ui.magic.communication.filterVisibleProviders
import com.katoaapps.openminilaunch.ui.magic.communication.rememberMagicCallFlow
import com.katoaapps.openminilaunch.ui.magic.communication.rememberMagicSmsFlow
import com.katoaapps.openminilaunch.ui.magic.communication.rememberMessagingShortcutResults
import com.katoaapps.openminilaunch.ui.magic.communication.recipientLabel
import com.katoaapps.openminilaunch.ui.magic.communication.canComposeMagicMessage
import com.katoaapps.openminilaunch.ui.magic.communication.magicMessageAppPackage
import com.katoaapps.openminilaunch.ui.magic.communication.resolveMagicFavoriteContact
import com.katoaapps.openminilaunch.ui.magic.communication.toMagicSelection
import com.katoaapps.openminilaunch.ui.magic.input.InitialMagicInputCorrection
import com.katoaapps.openminilaunch.ui.magic.input.MagicActionVisuals
import com.katoaapps.openminilaunch.ui.magic.input.MagicHardwareHotkeyEffect
import com.katoaapps.openminilaunch.ui.magic.input.MagicLauncherKeyboardHost
import com.katoaapps.openminilaunch.ui.keyboard.LauncherKeyboardHotkeyBar
import com.katoaapps.openminilaunch.ui.magic.results.MagicBoxLegend
import com.katoaapps.openminilaunch.ui.magic.results.MagicResultsPanel
import com.katoaapps.openminilaunch.ui.magic.results.QuickAppsPanel
import com.katoaapps.openminilaunch.ui.magic.results.rememberMagicFileSearchState
import com.katoaapps.openminilaunch.ui.magic.tutorial.MAGIC_BOX_FEATURE_TOUR_ID
import com.katoaapps.openminilaunch.ui.magic.tutorial.MAGIC_BOX_TOUR_SEARCH_QUERY
import com.katoaapps.openminilaunch.ui.magic.tutorial.MagicBoxFeatureTour
import com.katoaapps.openminilaunch.ui.magic.tutorial.MagicBoxTourScene
import com.katoaapps.openminilaunch.ui.magic.tutorial.magicBoxTourSteps
import com.katoaapps.openminilaunch.ui.magic.tutorial.rememberMagicBoxTourTargetRegistry
import com.katoaapps.openminilaunch.ui.magic.tutorial.route
import com.katoaapps.openminilaunch.ui.magic.tutorial.shouldStartMagicBoxFeatureTour
import com.katoaapps.openminilaunch.ui.theme.*
import com.katoaapps.openminilaunch.platform.hasMediaReadAccess
import com.katoaapps.openminilaunch.platform.isPermanentlyDenied
import com.katoaapps.openminilaunch.platform.mediaPermissionPermanentlyDenied
import com.katoaapps.openminilaunch.platform.mediaReadPermissions
import com.katoaapps.openminilaunch.platform.supportsDirectCalls
import com.katoaapps.openminilaunch.platform.supportsDirectSms
import com.katoaapps.openminilaunch.ui.wellbeing.rememberMinkAppAccessState

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

@Composable
internal fun MagicBoxContent(
    store: LauncherStore,
    actions: DeviceActions,
    favoriteRowContentColor: Color,
    sessionState: MagicBoxSessionState? = null,
    modifier: Modifier = Modifier,
    collapsedModifier: Modifier = Modifier,
    keyboardInputEnabled: Boolean = true,
    initiallyExpanded: Boolean = false,
    showSoftwareKeyboardOnStart: Boolean = false,
    autoOpenSoftwareKeyboardOnHome: Boolean = false,
    captureActivityCommandHotkeys: Boolean = false,
    homeRequestToken: Int = 0,
    focusRearmToken: Int = 0,
    keyboardDismissRequestToken: Int = 0,
    enableFirstOpenTour: Boolean = false,
    onTodoAdded: (String, onAnimationFinished: () -> Unit) -> Unit = { _, finished ->
        finished()
    },
    onOpenTodos: (() -> Unit)? = null,
    onOpenMagicBoxSettings: () -> Unit = {},
    onOpenKeyboardSettings: () -> Unit = {},
    onOpenTotalScreen: (() -> Unit)? = null,
    onSessionComplete: () -> Unit = {},
    onBubblePublished: () -> Unit = {},
    appBubbleHost: MagicAppBubbleHost = MagicAppBubbleHost.HOME,
    appAccessState: MinkAppAccessState? = null,
    homeHotkeyBarEnabled: Boolean = false,
    onCollapsedMagicCenterChanged: (Offset) -> Unit = {},
    onLauncherKeyboardVisibilityChanged: (Boolean) -> Unit = {},
) {
    val magicBoxMinimumHeight = Dimens.dp64
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val minkBoardController = remember(context) {
        context.todoFeatureRuntime.launcherController
    }
    val smartComposeRoutes = remember(context) {
        context.smartComposeRouteRuntime
    }
    val favoriteContactRoutes = remember(context) {
        FavoriteContactRouteStore(context.applicationContext)
    }
    val smartComposeRouteController = remember(context) {
        SmartComposeController(
            runtime = smartComposeRoutes,
            favoriteRoutes = favoriteContactRoutes,
        )
    }
    val configuration = LocalConfiguration.current
    val useDirectHardwareInput = hasUsableHardwareKeyboard(
        configuration.keyboard,
        configuration.hardKeyboardHidden,
    )
    val useMinkKeyboard = store.launcherKeyboardPreferences.useMinkKeyboard &&
        keyboardInputEnabled &&
        !useDirectHardwareInput
    val shouldAutoOpenOnHome = shouldAutoOpenSoftwareKeyboard(
        autoOpenSoftwareKeyboardOnHome,
        configuration.keyboard,
        configuration.hardKeyboardHidden,
    )
    val fileSearchRepository = remember { FileSearchRepository(context.applicationContext) }
    val launcherAppsRevision by actions.launcherAppsRevision.collectAsState()
    val launcherShortcutsRevision by actions.launcherShortcutsRevision.collectAsState()
    val localAppAccessState = if (appAccessState == null) rememberMinkAppAccessState(store) else null
    val effectiveAppAccessState = appAccessState ?: checkNotNull(localAppAccessState).value
    val editorSession = sessionState ?: rememberMagicBoxSessionState(initiallyExpanded)
    val magicBoxTourRegistry = rememberMagicBoxTourTargetRegistry()
    var text by editorSession.textState
    val initialInputCorrection = remember { InitialMagicInputCorrection() }
    var selectedRecipient by editorSession.selectedRecipientState
    var route by editorSession.routeState
    var expanded by editorSession.expandedState
    val featureTourRequested by editorSession.featureTourRequestState
    var featureTourActive by rememberSaveable { mutableStateOf(false) }
    var featureTourStarted by rememberSaveable { mutableStateOf(false) }
    var featureTourIndex by rememberSaveable { mutableIntStateOf(0) }
    val activeFeatureTourStep = magicBoxTourSteps
        .getOrNull(featureTourIndex)
        .takeIf { featureTourActive }
    var showKeyboardWhileCollapsed by remember {
        mutableStateOf(shouldAutoOpenOnHome && !useMinkKeyboard && !initiallyExpanded)
    }
    var minkKeyboardMinimized by remember { mutableStateOf(false) }
    var hasContacts by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED)
    }
    var hasMediaAccess by remember { mutableStateOf(hasMediaReadAccess(context)) }
    var showFileScopeChoice by remember { mutableStateOf(false) }
    var showAiPicker by remember { mutableStateOf(false) }
    var showAllAiApps by remember { mutableStateOf(false) }
    var pendingAiQuery by remember { mutableStateOf<String?>(null) }
    var pendingMessagingChoice by remember { mutableStateOf<MessageDraft?>(null) }
    var pendingMessagingRecoveryMessage by remember { mutableStateOf<String?>(null) }
    var pendingSuppressedSmartComposeRouteIds by remember {
        mutableStateOf<Set<String>>(emptySet())
    }
    var pendingAutomaticRouteChoice by remember {
        mutableStateOf<PendingAutomaticMessageRouteChoice?>(null)
    }
    var pendingAutomaticClientChoice by remember {
        mutableStateOf<AutomaticMessageRouteStartResult.NeedsClientChoice?>(null)
    }
    var pendingFavoritePhoneChoice by remember {
        mutableStateOf<MagicFavoriteContactSelection.ChoosePhone?>(null)
    }
    var messagingSubmissionInFlight by remember { mutableStateOf(false) }
    var handoffConfirmation by remember { mutableStateOf<MessageHandoffConfirmation?>(null) }
    var handoffConfirmationToken by remember { mutableIntStateOf(0) }
    var showNoteDeleteConfirmation by remember { mutableStateOf(false) }
    var showMessageDiscardConfirmation by remember { mutableStateOf(false) }
    var showCommandDiscardConfirmation by remember { mutableStateOf(false) }
    var todoCompletionPending by remember { mutableStateOf(false) }
    var lifecycleFocusRearmToken by remember { mutableIntStateOf(0) }
    val todoSubmissionInFlight = remember { AtomicBoolean(false) }
    var pendingCalendarReview by remember { mutableStateOf<CalendarParseResult?>(null) }
    val callFlow = rememberMagicCallFlow(
        actions = actions,
        callAutomatically = store.callAutomatically,
        preferredCallingPackage = store.preferredCallingPackage,
        onSessionComplete = onSessionComplete,
    )
    var aiProvidersLoaded by remember { mutableStateOf(false) }
    val aiProviders by produceState<List<AiProviderOption>>(
        initialValue = emptyList(),
        key1 = showAiPicker,
        key2 = launcherAppsRevision,
    ) {
        if (showAiPicker) {
            aiProvidersLoaded = false
            value = withContext(Dispatchers.IO) { actions.aiProviderOptions() }
            aiProvidersLoaded = true
        }
    }
    var allAiAppsLoaded by remember { mutableStateOf(false) }
    val allAiApps by produceState<List<LaunchableApp>>(
        initialValue = emptyList(),
        key1 = showAllAiApps,
        key2 = launcherAppsRevision,
    ) {
        if (showAllAiApps) {
            allAiAppsLoaded = false
            value = withContext(Dispatchers.IO) { actions.compatibleAiApps() }
            allAiAppsLoaded = true
        }
    }
    val messagingProviders by produceState(
        initialValue = MessagingOptionsLoadState(),
        key1 = pendingMessagingChoice?.recipient?.address,
        key2 = launcherAppsRevision,
    ) {
        if (pendingMessagingChoice != null) {
            value = MessagingOptionsLoadState(
                options = withContext(Dispatchers.IO) { actions.messagingProviderOptions() },
                loaded = true,
            )
        }
    }
    val manualSmartComposeRoutes by produceState(
        initialValue = ManualMessageRoutesLoadState(),
        key1 = pendingMessagingChoice?.recipient?.address,
        key2 = pendingMessagingChoice?.recipient?.contactLookupKey,
        key3 = store.preferredMessagingPackage to pendingSuppressedSmartComposeRouteIds,
    ) {
        value = ManualMessageRoutesLoadState(
            loading = pendingMessagingChoice != null,
        )
        pendingMessagingChoice?.let { draft ->
            value = runCatching {
                withContext(Dispatchers.IO) {
                    smartComposeRouteController.discoverManualAddressRoutes(
                        draft = draft,
                        launcherPreferredPackage = store.preferredMessagingPackage,
                    )
                }
            }.fold(
                onSuccess = { choices ->
                    val visibleCandidates = choices.candidates.filterNot { candidate ->
                        candidate.routeId.value in pendingSuppressedSmartComposeRouteIds
                    }
                    ManualMessageRoutesLoadState(
                        choices = choices.copy(
                            candidates = visibleCandidates,
                            preferredRouteId = choices.preferredRouteId?.takeIf { routeId ->
                                visibleCandidates.any { candidate -> candidate.routeId == routeId }
                            },
                        ),
                        loading = false,
                    )
                },
                onFailure = {
                    ManualMessageRoutesLoadState(loading = false)
                },
            )
        }
    }
    val activity = remember(context) { context.findComponentActivity() }
    DisposableEffect(context, activity) {
        val lifecycle = activity?.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasContacts = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
                hasMediaAccess = hasMediaReadAccess(context)
                lifecycleFocusRearmToken++
            }
        }
        lifecycle?.addObserver(observer)
        onDispose { lifecycle?.removeObserver(observer) }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasContacts = granted
        if (!granted && isPermanentlyDenied(context, Manifest.permission.READ_CONTACTS)) {
            actions.openAppPermissionSettings()
        }
    }
    val focusRequester = remember { FocusRequester() }
    val armedFocusRequester = remember { FocusRequester() }
    val inputSurfaceInteractionSource = remember { MutableInteractionSource() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var focusRequestSerial by remember { mutableIntStateOf(0) }
    var focusRequestShowsKeyboard by remember { mutableStateOf(true) }
    var textFieldPlaced by remember { mutableStateOf(false) }
    var armedTargetPlaced by remember { mutableStateOf(false) }

    fun refocus(showSoftwareKeyboard: Boolean = !useMinkKeyboard) {
        if (useMinkKeyboard) minkKeyboardMinimized = false
        focusRequestShowsKeyboard = showSoftwareKeyboard
        focusRequestSerial += 1
    }

    LaunchedEffect(keyboardDismissRequestToken) {
        if (keyboardDismissRequestToken > 0) {
            // Quick Drawer is outside Magic Box's editor flow. Retire either keyboard host
            // without clearing the draft so returning Home can resume the same session.
            showKeyboardWhileCollapsed = false
            minkKeyboardMinimized = true
            keyboard?.hide()
            focusManager.clearFocus(force = true)
        }
    }

    fun chooseMessagingApp(draft: MessageDraft) {
        val opened = actions.chooseMessagingApp(draft.body)
        if (!opened) {
            Toast.makeText(
                context,
                context.getString(R.string.no_compatible_messaging_app),
                Toast.LENGTH_LONG,
            ).show()
            refocus()
        }
    }

    fun openMessagingProvider(
        draft: MessageDraft,
        providerPackage: String?,
    ): PreferredMessageDraftResult {
        val providerLabel = providerPackage?.let(actions::appLabel)
            ?: context.getString(R.string.system_messages)
        val result = actions.openPreferredMessageDraft(
            draft.recipient,
            draft.body,
            providerPackage,
        )
        when (result) {
            PreferredMessageDraftResult.OPENED -> Unit
            PreferredMessageDraftResult.OPENED_WITH_RECIPIENT_PICKER -> Toast.makeText(
                context,
                context.getString(
                    R.string.choose_recipient_in_preferred_app,
                    draft.recipient.displayName,
                ),
                Toast.LENGTH_LONG,
            ).show()
            PreferredMessageDraftResult.FALLBACK_OPENED -> Toast.makeText(
                context,
                context.getString(
                    R.string.smart_compose_provider_fallback_opened,
                    providerLabel,
                ),
                Toast.LENGTH_LONG,
            ).show()
            PreferredMessageDraftResult.FAILED -> Unit
        }
        if (result == PreferredMessageDraftResult.FAILED) refocus()
        return result
    }

    fun showMessagingChooser(
        draft: MessageDraft,
        recoveryMessage: String? = null,
        suppressedRouteIds: Set<String> = emptySet(),
    ) {
        pendingAutomaticRouteChoice = null
        pendingAutomaticClientChoice = null
        smartComposeRouteController.cancelChoice()
        pendingMessagingChoice = draft
        pendingMessagingRecoveryMessage = recoveryMessage
        pendingSuppressedSmartComposeRouteIds = suppressedRouteIds
        minkKeyboardMinimized = true
        keyboard?.hide()
        focusManager.clearFocus(force = true)
    }
    val mediaPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        hasMediaAccess = hasMediaReadAccess(context)
        if (!hasMediaAccess && mediaPermissionPermanentlyDenied(context)) {
            actions.openAppPermissionSettings()
        }
        showFileScopeChoice = true
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let {
            runCatching { context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            store.addSearchFolder(it.toString(), fileSearchRepository.folderLabel(it))
            fileSearchRepository.invalidateFolders()
        }
    }
    val magicResultsScroll = rememberScrollState()
    val parsedInput = parseMagicBoxInput(text.text, route)
    val searchTerm = parsedInput.searchTerm
    val calendarLanguageTag = SupportedAppLanguages.activeLanguageTag(context)
    val calendarPayload = text.text.trim().takeIf { route == MagicBoxRoute.EVENT }.orEmpty()
    val calendarParseResult = remember(calendarPayload, calendarLanguageTag) {
        calendarPayload.takeIf(String::isNotBlank)?.let { payload ->
            CalendarPhraseEngine.parse(
                CalendarParseRequest(
                    text = payload,
                    defaultTitle = context.getString(R.string.new_event),
                    languageTag = calendarLanguageTag,
                ),
            )
        }
    }
    val canSearchContacts = hasContacts || store.demoModeEnabled
    val contactResults = remember(route, searchTerm, canSearchContacts, store.demoModeEnabled) {
        if (
            (route == MagicBoxRoute.MESSAGE || route == MagicBoxRoute.CALL) &&
            canSearchContacts &&
            selectedRecipient == null
        ) {
            actions.searchContacts(searchTerm, useDemoData = store.demoModeEnabled).take(5)
        } else emptyList()
    }
    val messagingShortcuts = rememberMessagingShortcutResults(
        route = route,
        query = searchTerm,
        hasSelectedRecipient = selectedRecipient != null,
        launcherShortcutsRevision = launcherShortcutsRevision,
        sendAutomatically = store.sendMessagesAutomatically,
        preferredMessagingPackage = store.preferredMessagingPackage,
        demoModeEnabled = store.demoModeEnabled,
        actions = actions,
    )
    val visibleMessagingShortcuts = remember(messagingShortcuts, effectiveAppAccessState) {
        if (effectiveAppAccessState.isResolved) {
            messagingShortcuts.filterNot(effectiveAppAccessState::isPaused)
        } else {
            messagingShortcuts
        }
    }
    val activeConversationResults = if (
        expanded && route == MagicBoxRoute.MESSAGE && selectedRecipient == null
    ) {
        conversationCenterTargets(
            conversations = ConversationNotificationStore.currentConversations(
                useDemoData = store.demoModeEnabled,
                demoScenario = store.demoScenario,
                demoConversationState = store.demoConversationState,
                demoSessionStartedAt = store.demoSessionStartedAt,
            ),
            query = searchTerm,
        )
            .filterVisibleProviders { packageName, userSerial ->
                store.demoModeEnabled || store.isConversationShortcutProviderVisible(
                    packageName = packageName,
                    userSerial = userSerial,
                )
            }
            .filterNot { conversation ->
                effectiveAppAccessState.isResolved &&
                    effectiveAppAccessState.isPaused(conversation.packageName)
            }
            .take(MAXIMUM_MAGIC_CONVERSATIONS)
    } else {
        emptyList()
    }
    val messageFavorites = if (
        expanded && route == MagicBoxRoute.MESSAGE && selectedRecipient == null
    ) {
        rememberOrderedConversationFavorites(
            store = store,
            refreshKey = launcherShortcutsRevision to hasContacts,
            actions = actions,
        ).filter(FavoriteContact::canComposeMagicMessage)
    } else {
        emptyList()
    }
    val alwaysVisibleTargetKeys = store.pinnedLauncherSelectionKeys
    val appSearchMatcher = remember(actions) { AppSearchMatcher(actions::appLabel) }
    val tutorialSettingsTarget = remember(launcherAppsRevision) {
        actions.installedApps().firstOrNull { target ->
            target.packageName == ANDROID_SETTINGS_PACKAGE && !target.isWorkProfile
        }
    }
    val appResults = remember(
        route,
        searchTerm,
        store.demoModeEnabled,
        launcherAppsRevision,
        launcherShortcutsRevision,
        alwaysVisibleTargetKeys,
        store.includeAppShortcutsInDiscovery,
        appSearchMatcher,
        activeFeatureTourStep?.scene,
        tutorialSettingsTarget,
    ) {
        if (activeFeatureTourStep?.scene == MagicBoxTourScene.APP_SEARCH) {
            listOfNotNull(tutorialSettingsTarget)
        } else if (store.demoModeEnabled) {
            emptyList()
        } else if (route == MagicBoxRoute.APP && searchTerm.isNotBlank()) {
            val targets = launcherLibraryTargets(
                apps = actions.selectableApps(),
                alwaysVisibleTargetKeys = alwaysVisibleTargetKeys,
                appShortcuts = actions.installedShortcuts(),
                includeAppShortcuts = store.includeAppShortcutsInDiscovery,
                resolveTarget = actions::resolveLauncherSelection,
            )
            appSearchMatcher.rank(targets, searchTerm).take(5).map { it.target }
        } else emptyList()
    }
    val visibleAppResults = remember(appResults, effectiveAppAccessState) {
        if (effectiveAppAccessState.isResolved) {
            appResults.filterNot(effectiveAppAccessState::isPaused)
        } else {
            appResults
        }
    }
    val plainQuery = parsedInput.plainQuery
    val aiQuery = if (route == MagicBoxRoute.ASSISTANT) text.text.trim() else plainQuery
    val noteMode = expanded && route == MagicBoxRoute.NOTE
    val hasTextDraft = expanded && hasMagicBoxDraftText(text.text)
    val hasNoteDraft = noteMode && hasTextDraft
    val hasMessageDraft = expanded &&
        route == MagicBoxRoute.MESSAGE &&
        selectedRecipient != null &&
        text.text.isNotBlank()
    val fileSearchState = rememberMagicFileSearchState(
        query = plainQuery,
        store = store,
        repository = fileSearchRepository,
        hasMediaAccess = hasMediaAccess,
        resultsScroll = magicResultsScroll,
    )
    val actionVisuals = when (route) {
        MagicBoxRoute.MESSAGE -> MagicActionVisuals(MagicTextColor, Icons.AutoMirrored.Filled.Send)
        MagicBoxRoute.CALL -> MagicActionVisuals(MagicCallColor, Icons.Default.Phone)
        MagicBoxRoute.TODO -> MagicActionVisuals(MagicTodoColor, Icons.Default.Checklist)
        MagicBoxRoute.NOTE -> MagicActionVisuals(MagicNoteColor, Icons.AutoMirrored.Filled.NoteAdd)
        MagicBoxRoute.EVENT -> if (
            calendarParseResult is CalendarParseResult.NeedsReview ||
            calendarParseResult is CalendarParseResult.Invalid
        ) {
            MagicActionVisuals(MaterialTheme.colorScheme.error, Icons.Default.WarningAmber)
        } else {
            MagicActionVisuals(MagicEventColor, Icons.Default.Event)
        }
        MagicBoxRoute.APP -> MagicActionVisuals(MagicAppColor, Icons.Default.Apps)
        MagicBoxRoute.ASSISTANT -> MagicActionVisuals(MinkBlack, Icons.Default.AutoAwesome)
        MagicBoxRoute.SEARCH -> MagicActionVisuals(
            MaterialTheme.colorScheme.primary,
            Icons.Default.Search,
        )
    }
    val actionContentColor = when (route) {
        MagicBoxRoute.TODO -> LightInk
        MagicBoxRoute.SEARCH -> MaterialTheme.colorScheme.onPrimary
        else -> MinkWhite
    }
    fun clearCommand() {
        fileSearchState.clear()
        initialInputCorrection.clear()
        text = TextFieldValue()
        selectedRecipient = null
        pendingAutomaticRouteChoice = null
        pendingAutomaticClientChoice = null
        pendingMessagingRecoveryMessage = null
        pendingSuppressedSmartComposeRouteIds = emptySet()
        messagingSubmissionInFlight = false
        smartComposeRouteController.reset()
        route = MagicBoxRoute.SEARCH
        pendingCalendarReview = null
    }

    fun showHandoffConfirmation(
        providerLabel: String,
        destinationLabel: String,
        providerPackage: String?,
        sourceNotificationKey: String? = null,
        sentAsSms: Boolean,
    ) {
        pendingMessagingChoice = null
        clearCommand()
        keyboard?.hide()
        expanded = false
        handoffConfirmationToken++
        handoffConfirmation = MessageHandoffConfirmation(
            token = handoffConfirmationToken,
            providerLabel = providerLabel,
            destinationLabel = destinationLabel,
            providerPackage = providerPackage,
            sourceNotificationKey = sourceNotificationKey,
            sentAsSms = sentAsSms,
        )
    }

    fun finishHandoffConfirmation(openProvider: Boolean) {
        val confirmation = handoffConfirmation ?: return
        handoffConfirmation = null
        if (openProvider) {
            val openedConversation = confirmation.sourceNotificationKey
                ?.let { key ->
                    ConversationNotificationStore.activeNotifications
                        .firstOrNull { notification -> notification.key == key }
                }
                ?.let { notification ->
                    ConversationNotificationStore.openConversation(context, notification)
                } == true
            if (!openedConversation) {
                confirmation.providerPackage?.let(actions::launchPackage)
            }
        }
        onSessionComplete()
    }

    val smsFlow = rememberMagicSmsFlow(
        actions = actions,
        onSessionComplete = onSessionComplete,
        onHandedOff = { draft ->
            val providerPackage = actions.defaultMessagingPackage()
            showHandoffConfirmation(
                providerLabel = providerPackage?.let(actions::appLabel)
                    ?: context.getString(R.string.system_messages),
                destinationLabel = draft.recipient.displayName,
                providerPackage = providerPackage,
                sentAsSms = true,
            )
        },
    )

    fun activateRoute(
        nextRoute: MagicBoxRoute,
        showSoftwareKeyboard: Boolean = !useMinkKeyboard,
    ) {
        clearCommand()
        route = nextRoute
        expanded = true
        refocus(showSoftwareKeyboard = showSoftwareKeyboard)
    }

    fun startFeatureTour() {
        featureTourStarted = true
        // The lesson writes its own sample text. Retire either keyboard host before
        // changing routes so a pending focus/show request cannot flash between scenes.
        showKeyboardWhileCollapsed = false
        featureTourActive = true
        featureTourIndex = 0
        clearCommand()
        minkKeyboardMinimized = true
        keyboard?.hide()
        focusManager.clearFocus(force = true)
    }

    LaunchedEffect(expanded, enableFirstOpenTour, featureTourStarted) {
        if (
            shouldStartMagicBoxFeatureTour(
                enabled = enableFirstOpenTour,
                expanded = expanded,
                currentTourSeen = store.hasSeenUpdate(MAGIC_BOX_FEATURE_TOUR_ID),
                alreadyStarted = featureTourStarted,
            )
        ) {
            startFeatureTour()
        }
    }

    LaunchedEffect(
        enableFirstOpenTour,
        featureTourRequested,
    ) {
        if (enableFirstOpenTour && featureTourRequested) {
            editorSession.consumeFeatureTourRequest()
            startFeatureTour()
        }
    }

    LaunchedEffect(featureTourActive, featureTourIndex) {
        if (!featureTourActive) return@LaunchedEffect
        val step = magicBoxTourSteps[featureTourIndex]
        clearCommand()
        route = step.route()
        val tutorialQuery = when (step.scene) {
            MagicBoxTourScene.HOTKEYS -> ""
            MagicBoxTourScene.APP_SEARCH ->
                tutorialSettingsTarget?.label ?: context.getString(R.string.settings)
            MagicBoxTourScene.SEARCH_DESTINATIONS -> MAGIC_BOX_TOUR_SEARCH_QUERY
        }
        text = TextFieldValue(
            text = tutorialQuery,
            selection = TextRange(tutorialQuery.length),
        )
        expanded = true
        minkKeyboardMinimized = true
        keyboard?.hide()
        focusManager.clearFocus(force = true)
        withFrameNanos { }
        magicResultsScroll.scrollTo(magicResultsScroll.maxValue)
    }

    fun updateEditorValue(value: TextFieldValue, correctHardwareInput: Boolean) {
        val wasCollapsed = !expanded
        val correction = if (correctHardwareInput) {
            initialInputCorrection.correct(value)
        } else {
            InitialMagicInputCorrection.Result(value)
        }
        val correctedValue = correction.value
        val trigger = consumeMagicBoxTrigger(
            previousText = if (correction.replacedInitialInput) "" else text.text,
            updatedText = correctedValue.text,
            routeSelectionEnabled = selectedRecipient == null,
        )
        if (trigger != null) {
            initialInputCorrection.clear()
            route = trigger.route
            selectedRecipient = null
            val selectionStart = (correctedValue.selection.start - 1)
                .coerceIn(0, trigger.content.length)
            val selectionEnd = (correctedValue.selection.end - 1)
                .coerceIn(0, trigger.content.length)
            text = TextFieldValue(
                text = trigger.content,
                selection = TextRange(selectionStart, selectionEnd),
            )
        } else {
            text = correctedValue
        }
        if (
            correctHardwareInput &&
            wasCollapsed &&
            trigger == null &&
            text.text.codePointCount(0, text.text.length) == 1
        ) {
            initialInputCorrection.beginPlatformInput(text.text)
        }
        if (!expanded && correctedValue.text.isNotEmpty()) expanded = true
    }

    fun beginCollapsedHardwareInput(typedText: String, keyCode: Int) {
        if (expanded) return
        clearCommand()
        val hotkeyRoute = typedText.singleOrNull()?.let(MagicBoxRoute::fromTrigger)
        if (hotkeyRoute != null) {
            route = hotkeyRoute
        } else {
            initialInputCorrection.beginHardwareCapture(typedText, keyCode)
            text = TextFieldValue(typedText, selection = TextRange(typedText.length))
        }
        expanded = true
        refocus(showSoftwareKeyboard = false)
    }

    fun requestClearMessageDraft() {
        if (text.text.isBlank()) {
            clearCommand()
            refocus()
        } else {
            keyboard?.hide()
            showMessageDiscardConfirmation = true
        }
    }

    fun dismiss() {
        clearCommand()
        keyboard?.hide()
        expanded = false
        onSessionComplete()
    }

    fun openTodos() {
        val callback = onOpenTodos ?: return
        dismiss()
        callback()
    }

    fun beginTodoCompletion(todo: String) {
        clearCommand()
        keyboard?.hide()
        expanded = false
        onTodoAdded(todo) {
            todoSubmissionInFlight.set(false)
            todoCompletionPending = false
            onSessionComplete()
        }
    }

    fun completeAppHandoff(target: LauncherAppTarget) {
        store.addSearchQuery("?${target.label}")
        clearCommand()
        keyboard?.hide()
        expanded = false
    }

    val appBubbleFlow = rememberMagicAppBubbleFlow(
        store = store,
        actions = actions,
        host = appBubbleHost,
        onBubblePublished = { target ->
            completeAppHandoff(target)
            onBubblePublished()
        },
        onAppOpenedNormally = { target ->
            completeAppHandoff(target)
            onSessionComplete()
        },
        onRefocus = { refocus() },
    )

    fun requestDismiss() {
        when {
            hasNoteDraft -> {
                keyboard?.hide()
                showNoteDeleteConfirmation = true
            }
            hasTextDraft -> {
                keyboard?.hide()
                showCommandDiscardConfirmation = true
            }
            else -> dismiss()
        }
    }

    fun collapseForDialog() {
        clearCommand()
        keyboard?.hide()
        expanded = false
    }

    fun useExistingAddressMessageFlow(draft: MessageDraft) {
        val fallbackRoute = if (
            draft.conversationPackage != null || draft.providerRouteOverridden
        ) {
            MessagingSendRoute.PREFERRED_DRAFT
        } else {
            messagingSendRoute(
                sendAutomatically = store.sendMessagesAutomatically,
                preferredPackage = store.preferredMessagingPackage,
            )
        }
        when (
            resolvedMessageSendRoute(
                recipient = draft.recipient,
                selectedConversationPackage = draft.conversationPackage,
                defaultSmsPackage = actions.defaultMessagingPackage(),
                sendAutomatically = store.sendMessagesAutomatically,
                preferredPackage = store.preferredMessagingPackage,
                fallbackRoute = fallbackRoute,
            )
        ) {
            MessagingSendRoute.DIRECT_SMS -> {
                collapseForDialog()
                smsFlow.requestDirect(draft)
            }
            MessagingSendRoute.PREFERRED_DRAFT -> {
                keyboard?.hide()
                val providerPackage = if (draft.providerRouteOverridden) {
                    draft.conversationPackage
                } else {
                    draft.conversationPackage ?: store.preferredMessagingPackage
                }
                if (
                    draft.conversationUserSerial != null &&
                    draft.conversationUserSerial != actions.personalUserSerial()
                ) {
                    showMessagingChooser(
                        draft = draft,
                        recoveryMessage = context.getString(
                            R.string.smart_compose_provider_unavailable,
                            providerPackage?.let(actions::appLabel)
                                ?: context.getString(R.string.system_messages),
                        ),
                    )
                    return
                }
                val result = openMessagingProvider(
                    draft,
                    providerPackage,
                )
                if (result == PreferredMessageDraftResult.FAILED) {
                    showMessagingChooser(
                        draft = draft,
                        recoveryMessage = context.getString(
                            R.string.smart_compose_provider_unavailable,
                            providerPackage?.let(actions::appLabel)
                                ?: context.getString(R.string.system_messages),
                        ),
                    )
                }
            }
            MessagingSendRoute.PROVIDER_PICKER -> showMessagingChooser(draft)
        }
    }

    fun useConversationShortcutDraft(draft: ConversationShortcutDraft): Boolean {
        return when (handleRecentConversationDraftSend(draft, actions)) {
            ConversationShortcutDraftHandoffResult.EXACT_DRAFT_OPENED -> true
            ConversationShortcutDraftHandoffResult.ADDRESS_DRAFT_REQUIRED -> {
                if (draft.shortcut.isWorkProfile) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.conversation_draft_unavailable_text_kept),
                        Toast.LENGTH_LONG,
                    ).show()
                    refocus()
                    return false
                }
                useExistingAddressMessageFlow(
                    MessageDraft(
                        recipient = checkNotNull(draft.fallbackRecipient),
                        body = draft.body,
                        conversationPackage = draft.shortcut.packageName,
                        providerRouteOverridden = true,
                    ),
                )
                true
            }
            ConversationShortcutDraftHandoffResult.RECIPIENT_PICKER_OPENED -> {
                Toast.makeText(
                    context,
                    context.getString(
                        R.string.choose_recipient_in_preferred_app,
                        draft.shortcut.label,
                    ),
                    Toast.LENGTH_LONG,
                ).show()
                true
            }
            ConversationShortcutDraftHandoffResult.UNAVAILABLE -> {
                Toast.makeText(
                    context,
                    context.getString(R.string.conversation_draft_unavailable_text_kept),
                    Toast.LENGTH_LONG,
                ).show()
                refocus()
                false
            }
        }
    }

    fun useExistingMessageFlow(
        attempt: AutomaticMessageAttempt,
        providerPackageOverride: String? = null,
        resolvedPreference: SmartComposeRoutePreference? = null,
    ) {
        pendingAutomaticRouteChoice = null
        pendingAutomaticClientChoice = null
        pendingMessagingChoice = null
        smartComposeRouteController.cancelChoice()
        when (attempt) {
            is AutomaticMessageAttempt.Address -> when (
                val fallback = automaticAddressMessageFallback(
                    draft = attempt.draft,
                    providerPackageOverride = providerPackageOverride,
                    resolvedPreference = resolvedPreference,
                    allowDirectSms = allowsDirectCarrierSms(
                        resolvedPreference = resolvedPreference,
                        defaultSmsPackage = actions.defaultMessagingPackage(),
                        personalUserSerial = actions.personalUserSerial(),
                        sendAutomatically = store.sendMessagesAutomatically,
                    ),
                )
            ) {
                AutomaticAddressMessageFallback.DirectSystemMessage -> {
                    messagingSubmissionInFlight = false
                    collapseForDialog()
                    smsFlow.requestDirect(attempt.draft)
                }
                is AutomaticAddressMessageFallback.ProviderDraft -> {
                    useExistingAddressMessageFlow(fallback.draft)
                    messagingSubmissionInFlight = false
                }
            }
            is AutomaticMessageAttempt.Conversation -> {
                useConversationShortcutDraft(attempt.draft)
                messagingSubmissionInFlight = false
            }
        }
    }

    fun showAutomaticMessageRecovery(
        result: AutomaticMessageRouteStartResult.UseFallback,
    ): Boolean {
        val addressAttempt = result.attempt as? AutomaticMessageAttempt.Address ?: return false
        if (!shouldShowAutomaticMessageRecovery(
                reason = result.reason,
                draft = addressAttempt.draft,
                resolvedPreference = result.resolvedPreference,
                defaultSmsPackage = actions.defaultMessagingPackage(),
                personalUserSerial = actions.personalUserSerial(),
                sendAutomatically = store.sendMessagesAutomatically,
            )
        ) {
            return false
        }
        val providerLabel = when (val preference = result.resolvedPreference) {
            SmartComposeRoutePreference.SystemMessages ->
                context.getString(R.string.system_messages)
            is SmartComposeRoutePreference.Integration ->
                actions.appLabel(preference.target.packageName)
            SmartComposeRoutePreference.Inherit, null ->
                store.preferredMessagingPackage
                    ?.let(actions::appLabel)
                    ?: context.getString(R.string.system_messages)
        }
        val message = when (result.reason) {
            AutomaticMessageRouteFallbackReason.NO_SAVED_ROUTE -> return false
            AutomaticMessageRouteFallbackReason.SAVED_ROUTE_UNAVAILABLE,
            AutomaticMessageRouteFallbackReason.ROUTE_LOOKUP_FAILED,
            -> context.getString(
                R.string.smart_compose_continue_ready,
                providerLabel,
            )
            AutomaticMessageRouteFallbackReason.INDISTINGUISHABLE_ROUTES -> context.getString(
                R.string.smart_compose_choose_safe_destination,
            )
            AutomaticMessageRouteFallbackReason.PERMISSION_UNAVAILABLE -> context.getString(
                R.string.smart_compose_temporarily_unavailable,
            )
            AutomaticMessageRouteFallbackReason.INVALID_RECIPIENT -> context.getString(
                R.string.smart_compose_choose_safe_destination,
            )
        }
        val chooserDraft = when (
            val fallback = automaticAddressMessageFallback(
                draft = addressAttempt.draft,
                providerPackageOverride = null,
                resolvedPreference = result.resolvedPreference,
                allowDirectSms = allowsDirectCarrierSms(
                    resolvedPreference = result.resolvedPreference,
                    defaultSmsPackage = actions.defaultMessagingPackage(),
                    personalUserSerial = actions.personalUserSerial(),
                    sendAutomatically = store.sendMessagesAutomatically,
                ),
            )
        ) {
            AutomaticAddressMessageFallback.DirectSystemMessage -> addressAttempt.draft.copy(
                conversationPackage = null,
                providerRouteOverridden = true,
            )
            is AutomaticAddressMessageFallback.ProviderDraft -> fallback.draft
        }
        showMessagingChooser(chooserDraft, recoveryMessage = message)
        return true
    }

    fun showSmartComposeDispatchRecovery(
        attempt: AutomaticMessageAttempt,
        candidate: SmartComposeRouteCandidate,
    ): Boolean {
        val addressAttempt = attempt as? AutomaticMessageAttempt.Address ?: return false
        val providerPackage = candidate.key.packageName
        val providerLabel = actions.appLabel(providerPackage)
        showMessagingChooser(
            draft = addressAttempt.draft.copy(
                conversationPackage = providerPackage,
                providerRouteOverridden = true,
                conversationUserSerial = candidate.key.userSerial,
            ),
            recoveryMessage = context.getString(
                R.string.smart_compose_continue_ready,
                providerLabel,
            ),
            suppressedRouteIds = setOf(candidate.routeId.value),
        )
        return true
    }

    fun handleSmartComposeDispatchResult(
        attempt: AutomaticMessageAttempt,
        result: SmartComposeRouteDispatchResult,
    ) {
        when (result) {
            is SmartComposeRouteDispatchResult.HandedOff -> {
                val label = actions.appLabel(result.candidate.key.packageName)
                showHandoffConfirmation(
                    providerLabel = label,
                    destinationLabel = attempt.recipientLabel,
                    providerPackage = result.candidate.key.packageName,
                    sourceNotificationKey = result.candidate.sourceNotificationKey,
                    sentAsSms = false,
                )
            }
            is SmartComposeRouteDispatchResult.HandleChanged -> {
                messagingSubmissionInFlight = false
                if (!showSmartComposeDispatchRecovery(
                        attempt,
                        result.candidate,
                    )) {
                    useExistingMessageFlow(
                        attempt = attempt,
                        providerPackageOverride = result.candidate.key.packageName,
                    )
                }
            }
            is SmartComposeRouteDispatchResult.ReplyActionFailed -> {
                messagingSubmissionInFlight = false
                if (!showSmartComposeDispatchRecovery(
                        attempt,
                        result.candidate,
                    )) {
                    useExistingMessageFlow(
                        attempt = attempt,
                        providerPackageOverride = result.candidate.key.packageName,
                    )
                }
            }
            SmartComposeRouteDispatchResult.InvalidMessage -> {
                messagingSubmissionInFlight = false
                pendingAutomaticRouteChoice = null
                pendingAutomaticClientChoice = null
                smartComposeRouteController.cancelChoice()
                refocus()
            }
            SmartComposeRouteDispatchResult.DuplicateSuppressed -> {
                messagingSubmissionInFlight = false
                pendingAutomaticRouteChoice = null
                pendingAutomaticClientChoice = null
                smartComposeRouteController.cancelChoice()
                refocus()
            }
        }
    }

    suspend fun dispatchSmartCompose(
        pending: PendingAutomaticMessageRouteChoice,
        candidate: SmartComposeRouteCandidate,
    ) {
        val result = withContext(Dispatchers.IO) {
            smartComposeRouteController.dispatch(
                pending = pending,
                candidate = candidate,
            )
        }
        handleSmartComposeDispatchResult(pending.attempt, result)
    }

    fun dispatchManualSmartCompose(
        draft: MessageDraft,
        candidate: SmartComposeRouteCandidate,
    ) {
        if (messagingSubmissionInFlight) return
        messagingSubmissionInFlight = true
        coroutineScope.launch {
            val attempt = AutomaticMessageAttempt.Address(draft)
            val result = withContext(Dispatchers.IO) {
                smartComposeRouteController.dispatchManual(attempt, candidate)
            }
            handleSmartComposeDispatchResult(attempt, result)
        }
    }

    fun beginAutomaticMessage(attempt: AutomaticMessageAttempt) {
        if (messagingSubmissionInFlight) return
        messagingSubmissionInFlight = true
        coroutineScope.launch {
            when (
                val result = withContext(Dispatchers.IO) {
                    smartComposeRouteController.resolve(
                        attempt = attempt,
                        launcherPreferredPackage = store.preferredMessagingPackage,
                    )
                }
            ) {
                is AutomaticMessageRouteStartResult.Ready ->
                    dispatchSmartCompose(result.pending, result.candidate)
                is AutomaticMessageRouteStartResult.NeedsChoice -> {
                    pendingAutomaticRouteChoice = result.pending
                    messagingSubmissionInFlight = false
                    minkKeyboardMinimized = true
                    keyboard?.hide()
                    focusManager.clearFocus(force = true)
                }
                is AutomaticMessageRouteStartResult.NeedsClientChoice -> {
                    pendingAutomaticClientChoice = result
                    messagingSubmissionInFlight = false
                    minkKeyboardMinimized = true
                    keyboard?.hide()
                    focusManager.clearFocus(force = true)
                }
                is AutomaticMessageRouteStartResult.UseFallback -> {
                    if (showAutomaticMessageRecovery(result)) {
                        messagingSubmissionInFlight = false
                    } else {
                        useExistingMessageFlow(
                            attempt = result.attempt,
                            resolvedPreference = result.resolvedPreference,
                        )
                    }
                }
                AutomaticMessageRouteStartResult.Abandoned -> {
                    messagingSubmissionInFlight = false
                }
                AutomaticMessageRouteStartResult.AlreadyInFlight -> Unit
            }
        }
    }

    fun completeAiHandoff(
        query: String,
        packageName: String,
        result: AiHandoffResult,
    ) {
        if (result == AiHandoffResult.COPIED_AND_OPENED) {
            Toast.makeText(
                context,
                context.getString(
                    R.string.ai_query_copied_paste_in_app,
                    actions.appLabel(packageName),
                ),
                Toast.LENGTH_LONG,
            ).show()
        }
        store.addSearchQuery(query)
        dismiss()
    }

    fun submitAi() {
        val query = aiQuery
        if (query.isBlank()) return
        val preferredPackage = store.preferredAiPackage
        if (!preferredPackage.isNullOrBlank()) {
            val result = actions.handoffQueryToAiApp(query, preferredPackage)
            if (result.succeeded) {
                completeAiHandoff(query, preferredPackage, result)
                return
            }
            store.resetPreferredAiApp()
        }
        pendingAiQuery = query
        showAiPicker = true
        keyboard?.hide()
    }

    fun selectAiPackage(packageName: String) {
        val query = pendingAiQuery ?: return
        val result = actions.handoffQueryToAiApp(query, packageName)
        if (!result.succeeded) return

        store.setPreferredAiApp(packageName)
        showAiPicker = false
        showAllAiApps = false
        pendingAiQuery = null
        completeAiHandoff(query, packageName, result)
    }

    fun selectAiApp(app: LaunchableApp) {
        selectAiPackage(app.packageName)
    }

    fun dismissAiPickers() {
        showAiPicker = false
        showAllAiApps = false
        pendingAiQuery = null
        refocus()
    }

    fun selectContact(contact: ContactResult) {
        if (store.demoModeEnabled && route == MagicBoxRoute.CALL) {
            Toast.makeText(context, R.string.demo_preview_action, Toast.LENGTH_SHORT).show()
        } else if (route == MagicBoxRoute.CALL) {
            callFlow.requestConfirmation(contact.toCommunicationRecipient())
            collapseForDialog()
        } else {
            smartComposeRouteController.beginRecipient()
            selectedRecipient = SelectedMessageRecipient.AddressRecipient(
                contact.toCommunicationRecipient(),
            )
            text = TextFieldValue()
            refocus()
        }
    }

    fun selectRecentConversation(conversation: LauncherShortcutTarget) {
        handleRecentConversationTap(
            context = context,
            shortcut = conversation,
            canSearchContacts = canSearchContacts,
            actions = actions,
            onShortcutDraft = { shortcut ->
                val fallbackRecipient = if (canSearchContacts && !shortcut.isWorkProfile) {
                    uniqueContactForConversation(
                        conversationLabel = shortcut.label,
                        contacts = actions.searchContacts(shortcut.label),
                    )?.toCommunicationRecipient()
                } else {
                    null
                }
                smartComposeRouteController.beginRecipient()
                route = MagicBoxRoute.MESSAGE
                selectedRecipient = SelectedMessageRecipient.ConversationRecipient(
                    conversationShortcut = shortcut,
                    recipient = fallbackRecipient,
                )
                text = TextFieldValue()
                refocus()
            },
            onDraftRecipient = { contact, packageName ->
                smartComposeRouteController.beginRecipient()
                route = MagicBoxRoute.MESSAGE
                selectedRecipient = SelectedMessageRecipient.AddressRecipient(
                    recipient = contact.toCommunicationRecipient(),
                    providerPackage = packageName,
                )
                text = TextFieldValue()
                refocus()
            },
            onDirectOpen = ::dismiss,
        )
    }

    fun selectActiveConversation(conversation: MagicActiveConversationTarget) {
        smartComposeRouteController.beginRecipient()
        route = MagicBoxRoute.MESSAGE
        selectedRecipient = SelectedMessageRecipient.ActiveConversationRecipient(
            conversationId = conversation.conversationId,
            label = conversation.name,
            providerPackage = conversation.packageName,
            userSerial = conversation.userSerial,
        )
        text = TextFieldValue()
        refocus()
    }

    fun selectFavoriteAddress(selection: MagicFavoriteContactSelection.Address) {
        smartComposeRouteController.beginRecipient()
        route = MagicBoxRoute.MESSAGE
        selectedRecipient = SelectedMessageRecipient.AddressRecipient(
            recipient = selection.recipient,
            providerPackage = selection.providerPackage,
            providerRouteOverridden = selection.providerRouteOverridden,
        )
        text = TextFieldValue()
        refocus()
    }

    fun selectFavoritePhone(
        contact: FavoriteAndroidContact,
        phone: AndroidContactPhone,
    ) {
        selectFavoriteAddress(phone.toMagicSelection(contact))
    }

    fun selectFavoriteContact(favorite: FavoriteContact) {
        when (
            val selection = resolveMagicFavoriteContact(
                favorite = favorite,
                routes = favoriteContactRoutes.routes(favorite.id),
                resolveShortcut = actions::resolveIntegratedContact,
                providerInstalled = { packageName ->
                    actions.messagingProviderAvailability(packageName).installed
                },
                appLabel = actions::appLabel,
            )
        ) {
            is MagicFavoriteContactSelection.Address -> selectFavoriteAddress(selection)
            is MagicFavoriteContactSelection.Conversation ->
                selectRecentConversation(selection.shortcut)
            is MagicFavoriteContactSelection.ChoosePhone -> {
                pendingFavoritePhoneChoice = selection
                keyboard?.hide()
            }
            MagicFavoriteContactSelection.Unavailable -> Toast.makeText(
                context,
                R.string.integrated_contact_unavailable,
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    fun selectApp(app: LauncherTarget) {
        if (store.demoModeEnabled) {
            Toast.makeText(context, R.string.demo_preview_action, Toast.LENGTH_SHORT).show()
        } else if (app is LauncherAppTarget && appBubbleFlow.opensAutomatically(app)) {
            appBubbleFlow.launchInBubble(app)
        } else if (actions.launchLauncherTarget(app)) {
            store.addSearchQuery("?${app.label}")
            dismiss()
        } else {
            val displayLabel = launcherDiscoveryLabel(app, actions::appLabel)
            Toast.makeText(
                context,
                context.getString(R.string.launcher_app_unavailable, displayLabel),
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    fun showAppActions(target: LauncherAppTarget) {
        if (store.demoModeEnabled) {
            Toast.makeText(context, R.string.demo_preview_action, Toast.LENGTH_SHORT).show()
            return
        }
        keyboard?.hide()
        appBubbleFlow.showActions(target)
    }

    fun selectFirstCommandResult(): Boolean {
        when (route) {
            MagicBoxRoute.MESSAGE,
            MagicBoxRoute.CALL,
            -> {
                contactResults.firstOrNull()?.let {
                    selectContact(it)
                    return true
                }
                if (route == MagicBoxRoute.MESSAGE) {
                    activeConversationResults.firstOrNull()?.let {
                        selectActiveConversation(it)
                        return true
                    }
                    visibleMessagingShortcuts.firstOrNull()?.let {
                        selectRecentConversation(it)
                        return true
                    }
                }
            }
            MagicBoxRoute.APP -> visibleAppResults.firstOrNull()?.let {
                selectApp(it)
                return true
            }
            else -> Unit
        }
        return false
    }

    fun submit() {
        if (messagingSubmissionInFlight && route == MagicBoxRoute.MESSAGE) return
        if (onOpenTodos != null && isOpenTodosCommand(text.text, route)) {
            openTodos()
            return
        }
        if (route == MagicBoxRoute.TODO) {
            val payload = text.text.trim()
            if (payload.isBlank() || !todoSubmissionInFlight.compareAndSet(false, true)) return
            todoCompletionPending = true
            keyboard?.hide()
            coroutineScope.launch {
                var completionHandedOff = false
                var restoreEditor = true
                try {
                    when (minkBoardController.addToIntake(payload)) {
                        is LauncherCardAddResult.Added -> {
                            completionHandedOff = true
                            beginTodoCompletion(payload)
                        }
                        LauncherCardAddResult.InvalidText -> Unit
                        LauncherCardAddResult.Unbound,
                        is LauncherCardAddResult.BrokenBinding,
                        -> Toast.makeText(
                            context,
                            R.string.minkboard_home_needs_repair,
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                } catch (cancelled: CancellationException) {
                    restoreEditor = false
                    throw cancelled
                } catch (_: Exception) {
                    Toast.makeText(
                        context,
                        R.string.minkboard_change_failed,
                        Toast.LENGTH_LONG,
                    ).show()
                } finally {
                    if (!completionHandedOff) {
                        todoSubmissionInFlight.set(false)
                        todoCompletionPending = false
                        if (restoreEditor && expanded) {
                            refocus(showSoftwareKeyboard = !useMinkKeyboard)
                        }
                    }
                }
            }
            return
        }
        if (store.demoModeEnabled && route != MagicBoxRoute.TODO) {
            Toast.makeText(context, R.string.demo_preview_action, Toast.LENGTH_SHORT).show()
            return
        }
        if (selectFirstCommandResult()) return
        if (route == MagicBoxRoute.ASSISTANT) {
            submitAi()
            return
        }
        if (route == MagicBoxRoute.EVENT) {
            when (val result = calendarParseResult) {
                is CalendarParseResult.Success,
                is CalendarParseResult.NoTemporalPhrase -> {
                    if (actions.createEvent(checkNotNull(result).draft)) dismiss()
                }
                is CalendarParseResult.NeedsReview,
                is CalendarParseResult.Invalid -> {
                    pendingCalendarReview = result
                    keyboard?.hide()
                }
                null -> Unit
            }
            return
        }
        dispatchMagicCommand(
            route = route,
            rawText = text.text,
            selectedRecipient = selectedRecipient,
            store = store,
            actions = actions,
            onExternalDraftOpened = { keyboard?.hide() },
            onMessage = { draft, _ ->
                if (store.sendMessagesAutomatically) {
                    beginAutomaticMessage(AutomaticMessageAttempt.Address(draft))
                } else {
                    showMessagingChooser(draft)
                }
            },
            onConversationShortcutMessage = { draft ->
                keyboard?.hide()
                if (store.sendMessagesAutomatically) {
                    beginAutomaticMessage(AutomaticMessageAttempt.Conversation(draft))
                } else if (!messagingSubmissionInFlight) {
                    messagingSubmissionInFlight = true
                    useConversationShortcutDraft(draft)
                    messagingSubmissionInFlight = false
                }
            },
            onActiveConversationMessage = { recipient, body ->
                if (!messagingSubmissionInFlight) {
                    messagingSubmissionInFlight = true
                    keyboard?.hide()
                    val target = ConversationNotificationStore.currentConversations(
                        useDemoData = store.demoModeEnabled,
                        demoScenario = store.demoScenario,
                        demoConversationState = store.demoConversationState,
                        demoSessionStartedAt = store.demoSessionStartedAt,
                    )
                        .firstOrNull { it.id == recipient.conversationId }
                        ?.notifications
                        ?.filter { notification ->
                            notification.canReply &&
                                notification.packageName == recipient.providerPackage &&
                                (recipient.userSerial == null ||
                                    notification.userSerial == recipient.userSerial)
                        }
                        ?.maxByOrNull { it.postedAt }
                    if (target != null && ConversationNotificationStore.sendReply(target, body)) {
                        showHandoffConfirmation(
                            providerLabel = actions.appLabel(target.packageName),
                            destinationLabel = recipient.label,
                            providerPackage = target.packageName,
                            sourceNotificationKey = target.key,
                            sentAsSms = false,
                        )
                    } else {
                        messagingSubmissionInFlight = false
                        Toast.makeText(
                            context,
                            R.string.conversation_draft_unavailable_text_kept,
                            Toast.LENGTH_LONG,
                        ).show()
                        refocus()
                    }
                }
            },
            onDismiss = ::dismiss,
        )
    }

    // Keep collapsed Home armed without focusing a text editor. This lets a physical
    // keyboard open Magic Mode with its first printable key without giving keyboard apps
    // an input connection (and therefore a suggestion toolbar) before typing begins.
    // The Home-keyboard preference still focuses the real field for touch-first devices.
    LaunchedEffect(
        keyboardInputEnabled,
        useMinkKeyboard,
        expanded,
        handoffConfirmation,
        showKeyboardWhileCollapsed,
        todoCompletionPending,
        focusRearmToken,
        lifecycleFocusRearmToken,
        featureTourActive,
    ) {
        if (featureTourActive) {
            keyboard?.hide()
            focusManager.clearFocus(force = true)
        } else if (!keyboardInputEnabled) {
            keyboard?.hide()
            focusManager.clearFocus(force = true)
        } else if (!expanded && handoffConfirmation == null && !todoCompletionPending) {
            if (showKeyboardWhileCollapsed) {
                while (!textFieldPlaced) withFrameNanos { }
                withFrameNanos { }
                focusRequester.requestFocus()
                withFrameNanos { }
                if (!useMinkKeyboard) keyboard?.show() else keyboard?.hide()
            } else {
                while (!armedTargetPlaced) withFrameNanos { }
                withFrameNanos { }
                armedFocusRequester.requestFocus()
                keyboard?.hide()
            }
        } else {
            armedTargetPlaced = false
            if (expanded) showKeyboardWhileCollapsed = false
            if (expanded && focusRequestSerial == 0) {
                if (useMinkKeyboard) {
                    // Mink's keyboard writes directly to this editor, so the field still needs
                    // focus for an immediate cursor and selection even though Android's IME is
                    // intentionally blocked by MagicInputField.
                    while (!textFieldPlaced) withFrameNanos { }
                    withFrameNanos { }
                    focusRequester.requestFocus()
                    keyboard?.hide()
                } else {
                    while (!textFieldPlaced) withFrameNanos { }
                    withFrameNanos { }
                    focusRequester.requestFocus()
                    withFrameNanos { }
                    if (showSoftwareKeyboardOnStart || !useDirectHardwareInput) {
                        keyboard?.show()
                    } else {
                        keyboard?.hide()
                    }
                }
            }
        }
    }

    LaunchedEffect(homeRequestToken, shouldAutoOpenOnHome, keyboardInputEnabled, useMinkKeyboard) {
        if (homeRequestToken > 0 && shouldAutoOpenOnHome && keyboardInputEnabled &&
            !expanded && text.text.isBlank() &&
            route == MagicBoxRoute.SEARCH && selectedRecipient == null
        ) {
            // Android can redeliver the launcher's Home intent while a fold changes displays.
            // Re-arm an idle field, but never erase an expanded draft as a side effect.
            clearCommand()
            if (useMinkKeyboard) {
                keyboard?.hide()
            } else {
                showKeyboardWhileCollapsed = true
            }
        }
    }

    LaunchedEffect(shouldAutoOpenOnHome, useMinkKeyboard) {
        showKeyboardWhileCollapsed = shouldAutoOpenOnHome && !useMinkKeyboard && !expanded
        if (!useMinkKeyboard) minkKeyboardMinimized = false
    }

    LaunchedEffect(focusRequestSerial) {
        if (focusRequestSerial > 0 && !featureTourActive) {
            if (useMinkKeyboard) {
                while (!textFieldPlaced) withFrameNanos { }
                withFrameNanos { }
                focusRequester.requestFocus()
                keyboard?.hide()
            } else {
                // TextField focus can request bring-into-view. Wait until its newly docked parent
                // has completed placement before requesting focus or showing the IME.
                while (!textFieldPlaced) withFrameNanos { }
                withFrameNanos { }
                focusRequester.requestFocus()
                if (focusRequestShowsKeyboard) {
                    withFrameNanos { }
                    keyboard?.show()
                }
            }
        }
    }

    MagicHardwareHotkeyEffect(
        enabled = captureActivityCommandHotkeys &&
            keyboardInputEnabled &&
            !featureTourActive &&
            !expanded &&
            handoffConfirmation == null &&
            !todoCompletionPending,
        onHotkey = ::beginCollapsedHardwareInput,
    )

    val resolvedLauncherKeyboardHeight = resolveLauncherKeyboardHeightDp(
        preferences = store.launcherKeyboardPreferences,
        screenWidthDp = configuration.screenWidthDp,
        screenHeightDp = configuration.screenHeightDp,
    )
    val launcherKeyboardPreferences = store.launcherKeyboardPreferences.copy(
        heightDp = resolvedLauncherKeyboardHeight.coerceAtMost(
            (configuration.screenHeightDp - 168).coerceAtLeast(168).toFloat(),
        ),
    )
    val onLauncherKeyboardValueChange: (TextFieldValue) -> Unit = { value ->
        updateEditorValue(value, correctHardwareInput = false)
    }
    val showDockedLauncherKeyboard = useMinkKeyboard &&
        !minkKeyboardMinimized &&
        shouldAutoOpenOnHome &&
        !expanded &&
        handoffConfirmation == null &&
        !todoCompletionPending
    val showLauncherKeyboard = keyboardInputEnabled &&
        useMinkKeyboard &&
        !featureTourActive &&
        !minkKeyboardMinimized &&
        !todoCompletionPending &&
        (expanded || showDockedLauncherKeyboard)
    val showHomeHotkeyBar = homeHotkeyBarEnabled &&
        keyboardInputEnabled &&
        !showLauncherKeyboard &&
        !featureTourActive &&
        handoffConfirmation == null &&
        !todoCompletionPending

    LaunchedEffect(showLauncherKeyboard) {
        onLauncherKeyboardVisibilityChanged(showLauncherKeyboard)
    }
    DisposableEffect(Unit) {
        onDispose { onLauncherKeyboardVisibilityChanged(false) }
    }
    val launcherKeyboardNavigationBottom = if (useMinkKeyboard) {
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    } else {
        Dimens.dp0
    }
    val launcherKeyboardTotalHeight =
        launcherKeyboardPreferences.heightDp.dp + launcherKeyboardNavigationBottom

    fun minimizeMinkKeyboard() {
        minkKeyboardMinimized = true
        focusManager.clearFocus(force = true)
    }

    fun handleOutsideTap() {
        if (showLauncherKeyboard) {
            minimizeMinkKeyboard()
        } else {
            keyboard?.hide()
            focusManager.clearFocus(force = true)
        }
    }

    fun activateFreshHotkeyRoute(
        trigger: Char,
        showSoftwareKeyboard: Boolean,
    ): Boolean {
        val nextRoute = MagicBoxRoute.fromTrigger(trigger)
        val shouldActivateRoute = nextRoute != null &&
            shouldActivateLauncherKeyboardRoute(
                route = route,
                text = text.text,
                hasSelectedRecipient = selectedRecipient != null,
            )
        if (shouldActivateRoute) {
            activateRoute(
                checkNotNull(nextRoute),
                showSoftwareKeyboard = showSoftwareKeyboard,
            )
        }
        return shouldActivateRoute
    }

    fun handleHomeHotkey(trigger: Char) {
        if (activateFreshHotkeyRoute(trigger, showSoftwareKeyboard = !useMinkKeyboard)) return

        // Once a command is in progress these keys are punctuation, matching Mink Keyboard.
        updateEditorValue(
            insertLauncherKeyboardText(text, trigger.toString()),
            correctHardwareInput = false,
        )
        expanded = true
        refocus()
    }

    BackHandler(enabled = (expanded || showLauncherKeyboard) && !featureTourActive) {
        if (!todoCompletionPending) {
            if (showLauncherKeyboard) minimizeMinkKeyboard() else requestDismiss()
        }
    }

    Box(modifier) {
        if (expanded) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(MinkBlack.copy(alpha = .48f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = ::handleOutsideTap,
                    ),
            )
        }

        Box(
            modifier = Modifier
                .matchParentSize()
                .statusBarsPadding()
                .then(
                    if (!showLauncherKeyboard) {
                        Modifier
                            .navigationBarsPadding()
                            .then(
                                if (!useMinkKeyboard) Modifier.imePadding() else Modifier,
                            )
                    } else {
                        Modifier
                    },
                ),
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = Dimens.dp720)
                    .fillMaxSize()
                    .padding(
                        start = Dimens.dp18,
                        top = Dimens.dp18,
                        end = Dimens.dp18,
                        bottom = if (expanded && useMinkKeyboard) {
                            Dimens.dp0
                        } else {
                            Dimens.dp18
                        },
                    ),
                verticalArrangement = Arrangement.spacedBy(Dimens.dp8),
            ) {
            if (!noteMode) {
                if (expanded) {
                    MagicResultsPanel(
                        store = store,
                        actions = actions,
                        rawText = text.text,
                        route = route,
                        launcherAppsRevision = launcherAppsRevision,
                        launcherShortcutsRevision = launcherShortcutsRevision,
                        plainQuery = plainQuery,
                        fileSearchLoading = fileSearchState.loading,
                        fileResults = fileSearchState.results,
                        fileSearchRepository = fileSearchRepository,
                        hasMediaAccess = hasMediaAccess,
                        canSearchContacts = canSearchContacts,
                        contactResults = contactResults,
                        activeConversations = activeConversationResults,
                        messagingShortcuts = visibleMessagingShortcuts,
                        recipientRailContentColor = favoriteRowContentColor,
                        forcedRecipient = searchTerm.takeIf {
                            (route == MagicBoxRoute.MESSAGE || route == MagicBoxRoute.CALL) &&
                                it.isNotBlank() &&
                                selectedRecipient == null
                        },
                        appResults = visibleAppResults,
                        includeAppShortcuts = store.includeAppShortcutsInDiscovery,
                        showClearMessage = hasMessageDraft,
                        scrollState = magicResultsScroll,
                        onSelectHistory = { query ->
                            updateEditorValue(
                                TextFieldValue(query, selection = TextRange(query.length)),
                                correctHardwareInput = false,
                            )
                            refocus()
                        },
                        onOpenFile = { file ->
                            if (store.demoModeEnabled) {
                                Toast.makeText(
                                    context,
                                    R.string.demo_preview_action,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            } else {
                                store.addSearchQuery(plainQuery)
                                actions.openFile(file)
                                dismiss()
                            }
                        },
                        onRequestMedia = { mediaPermissionLauncher.launch(mediaReadPermissions()) },
                        onRequestFolder = { showFileScopeChoice = true },
                        onSubmitWeb = ::submit,
                        onSubmitAi = {
                            if (store.demoModeEnabled) {
                                Toast.makeText(
                                    context,
                                    R.string.demo_preview_action,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            } else {
                                submitAi()
                            }
                        },
                        onOpenTodos = onOpenTodos?.let { { openTodos() } },
                        onSelectContact = ::selectContact,
                        onSelectActiveConversation = ::selectActiveConversation,
                        onSelectRecentConversation = ::selectRecentConversation,
                        onSelectForcedRecipient = { identifier ->
                            if (store.demoModeEnabled && route == MagicBoxRoute.CALL) {
                                Toast.makeText(
                                    context,
                                    R.string.demo_preview_action,
                                    Toast.LENGTH_SHORT,
                                ).show()
                                return@MagicResultsPanel
                            }
                            val recipient = userEnteredRecipient(identifier)
                            if (route == MagicBoxRoute.CALL) {
                                callFlow.requestConfirmation(recipient)
                                collapseForDialog()
                            } else {
                                route = MagicBoxRoute.MESSAGE
                                smartComposeRouteController.beginRecipient()
                                selectedRecipient = SelectedMessageRecipient.AddressRecipient(
                                    recipient = recipient,
                                    providerPackage = automaticMessagingPackage(
                                        sendAutomatically = store.sendMessagesAutomatically,
                                        preferredPackage = store.preferredMessagingPackage,
                                        defaultMessagingPackage = actions.defaultMessagingPackage(),
                                    ),
                                )
                                text = TextFieldValue()
                                refocus()
                            }
                        },
                        onSelectApp = ::selectApp,
                        onLongPressApp = ::showAppActions,
                        onIncludeAppShortcutsChange = store::updateIncludeAppShortcutsInDiscovery,
                        onRequestContacts = {
                            permissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                        },
                        onClearMessage = ::requestClearMessageDraft,
                        tourRegistry = magicBoxTourRegistry.takeIf { featureTourActive },
                        tutorialSearchDemo = activeFeatureTourStep?.scene ==
                            MagicBoxTourScene.SEARCH_DESTINATIONS,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    )
                } else {
                    Spacer(Modifier.fillMaxWidth().weight(1f))
                }
            }

            if (
                !noteMode && expanded && text.text.isBlank() &&
                route == MagicBoxRoute.SEARCH
            ) {
                if (appBubbleHost == MagicAppBubbleHost.ASSISTANT) {
                    QuickAppsPanel(
                        store = store,
                        actions = actions,
                        appAccessState = effectiveAppAccessState,
                        onSelect = ::selectApp,
                    )
                } else {
                    MagicBoxLegend(
                        activePrefix = activeFeatureTourStep?.hotkey ?: route.trigger,
                        enabled = !featureTourActive,
                        tourRegistry = magicBoxTourRegistry.takeIf { featureTourActive },
                    ) { key ->
                        MagicBoxRoute.fromTrigger(key)?.let(::activateRoute)
                    }
                }
            }

            calendarParseResult?.let { result ->
                CalendarParsePreview(
                    result = result,
                    languageTag = calendarLanguageTag,
                    use24HourClock = store.use24HourClock,
                    onReview = {
                        pendingCalendarReview = result
                        keyboard?.hide()
                    },
                )
            }

            if (expanded && route == MagicBoxRoute.MESSAGE && selectedRecipient == null) {
                MagicFavoriteContactsRow(
                    favorites = messageFavorites,
                    actions = actions,
                    launcherAppsRevision = launcherAppsRevision,
                    launcherShortcutsRevision = launcherShortcutsRevision,
                    messageAppPackageFor = { favorite ->
                        favorite.magicMessageAppPackage(
                            routes = favoriteContactRoutes.routes(favorite.id),
                            inheritedPackage = store.preferredMessagingPackage,
                            systemMessagingPackage = actions.defaultMessagingPackage(),
                        )
                    },
                    attentionColorFor = { favoriteId ->
                        if (store.demoModeEnabled) {
                            store.demoFavoriteAttentionColor(favoriteId)
                        } else {
                            store.favoriteAttentionColorStore.color(favoriteId)
                        }
                    },
                    contentColor = favoriteRowContentColor,
                    onSelect = ::selectFavoriteContact,
                )
            }

            MagicEditorSurface(
                noteMode = noteMode,
                text = text,
                selectedRecipientLabel = selectedRecipient?.label,
                selectedRecipientDetail = selectedRecipient?.detail(actions::appLabel),
                selectedRecipientLeadingIcon = selectedRecipient?.providerPackage?.let { packageName ->
                    {
                        DrawableIcon(
                            drawable = actions.appIcon(packageName),
                            iconKey = "selected-conversation:$packageName:$launcherAppsRevision",
                            size = Dimens.dp18,
                        )
                    }
                },
                route = route,
                submissionPending = todoCompletionPending || messagingSubmissionInFlight,
                acceptPlatformTextInput = !useMinkKeyboard && !featureTourActive,
                actionVisuals = actionVisuals,
                actionContentColor = actionContentColor,
                focusRequester = focusRequester,
                interactionSource = inputSurfaceInteractionSource,
                onRefocus = { refocus(showSoftwareKeyboard = !useMinkKeyboard) },
                onInputFocusGained = {
                    if (useMinkKeyboard && minkKeyboardMinimized) {
                        // A BasicTextField consumes its own tap before the surrounding surface.
                        // Restore the custom keyboard when that tap gives the editor focus again.
                        minkKeyboardMinimized = false
                        keyboard?.hide()
                    }
                },
                onTextChange = { value ->
                    updateEditorValue(value, correctHardwareInput = true)
                },
                onPlaced = { textFieldPlaced = true },
                onSubmit = ::submit,
                onHardwareKeyUp = initialInputCorrection::onHardwareKeyUp,
                onClearMessage = ::requestClearMessageDraft,
                onDeleteNote = {
                    keyboard?.hide()
                    showNoteDeleteConfirmation = true
                },
                onOpenSettings = {
                    keyboard?.hide()
                    onOpenMagicBoxSettings()
                },
                settingsEnabled = !featureTourActive,
                settingsVisible = text.text.isEmpty() && route == MagicBoxRoute.SEARCH,
                visible = expanded,
                modifier = Modifier.fillMaxWidth().then(
                    if (noteMode) Modifier.weight(1f) else Modifier.heightIn(min = magicBoxMinimumHeight),
                ),
            )

                if (expanded && showHomeHotkeyBar) {
                    LauncherKeyboardHotkeyBar(
                        preferences = launcherKeyboardPreferences,
                        themePrimaryArgb = store.effectiveHomePanelColorArgb,
                        themeSecondaryArgb = store.effectiveThemeSecondaryColorArgb,
                        onHotkey = ::handleHomeHotkey,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (expanded && showLauncherKeyboard) {
                    Spacer(
                        Modifier.height(
                            launcherKeyboardTotalHeight + Dimens.dp8,
                        ),
                    )
                }
            }

        }

        if (!expanded && handoffConfirmation == null && !todoCompletionPending) {
            Column(
                modifier = collapsedModifier
                    .then(
                        if (showDockedLauncherKeyboard) {
                            Modifier.padding(
                                // Home's collapsed modifier already owns the navigation-bar inset.
                                // Reserve only the visible key area here so the inset is not counted twice.
                                bottom = launcherKeyboardPreferences.heightDp.dp + Dimens.dp8,
                            )
                        } else {
                            Modifier
                        },
                    )
                    .align(Alignment.BottomCenter),
                verticalArrangement = Arrangement.spacedBy(Dimens.dp8),
            ) {
                CollapsedMagicBar(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coordinates ->
                            val origin = coordinates.positionInRoot()
                            onCollapsedMagicCenterChanged(
                                origin + Offset(
                                    coordinates.size.width / 2f,
                                    coordinates.size.height / 2f,
                                ),
                            )
                        },
                    minimumHeight = magicBoxMinimumHeight,
                    armedFocusRequester = armedFocusRequester,
                    onArmedPlaced = { armedTargetPlaced = true },
                    onPrintableKeyDown = { typedText, keyCode ->
                        if (!expanded) {
                            beginCollapsedHardwareInput(typedText, keyCode)
                        } else {
                            val updatedText = text.text + typedText
                            text = TextFieldValue(
                                updatedText,
                                selection = TextRange(updatedText.length),
                            )
                        }
                    },
                    onOpen = {
                        clearCommand()
                        expanded = true
                        refocus(showSoftwareKeyboard = !useMinkKeyboard)
                    },
                    onOpenSettings = onOpenMagicBoxSettings,
                    settingsEnabled = !featureTourActive,
                    onOpenTotalScreen = onOpenTotalScreen,
                )
                if (showHomeHotkeyBar) {
                    LauncherKeyboardHotkeyBar(
                        preferences = launcherKeyboardPreferences,
                        themePrimaryArgb = store.effectiveHomePanelColorArgb,
                        themeSecondaryArgb = store.effectiveThemeSecondaryColorArgb,
                        onHotkey = ::handleHomeHotkey,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

        }

        // Removing the host, rather than merely animating it to hidden, guarantees that
        // programmatic tutorial text never redraws one frame of the Mink keyboard.
        if (!featureTourActive) {
            MagicLauncherKeyboardHost(
                visible = showLauncherKeyboard,
                value = text,
                onValueChange = { value ->
                    val changed = value.text != text.text
                    onLauncherKeyboardValueChange(value)
                    if (!expanded && changed) {
                        expanded = true
                        refocus(showSoftwareKeyboard = false)
                    }
                },
                preferences = launcherKeyboardPreferences,
                themePrimaryArgb = store.effectiveHomePanelColorArgb,
                themeSecondaryArgb = store.effectiveThemeSecondaryColorArgb,
                onHotkey = { trigger ->
                    activateFreshHotkeyRoute(trigger, showSoftwareKeyboard = false)
                },
                onSubmit = ::submit,
                multiline = expanded && noteMode,
                onOpenSettings = onOpenKeyboardSettings,
                onMinimize = ::minimizeMinkKeyboard,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        handoffConfirmation?.let { confirmation ->
            MessageHandoffConfirmationCard(
                confirmation = confirmation,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = Dimens.dp16, vertical = Dimens.dp18),
                onOpenProvider = { finishHandoffConfirmation(openProvider = true) },
                onTimeout = { finishHandoffConfirmation(openProvider = false) },
            )
        }

        if (featureTourActive) {
            MagicBoxFeatureTour(
                currentIndex = featureTourIndex,
                registry = magicBoxTourRegistry,
                settingsTarget = tutorialSettingsTarget,
                actions = actions,
                onPrevious = {
                    if (featureTourIndex > 0) featureTourIndex--
                },
                onNext = {
                    if (featureTourIndex < magicBoxTourSteps.lastIndex) {
                        featureTourIndex++
                    } else {
                        store.markUpdateSeen(MAGIC_BOX_FEATURE_TOUR_ID)
                        featureTourActive = false
                        clearCommand()
                        expanded = true
                        minkKeyboardMinimized = false
                        refocus(showSoftwareKeyboard = !useMinkKeyboard)
                    }
                },
            )
        }
    }
    MagicDraftDialogHost(
        showNoteDelete = showNoteDeleteConfirmation,
        showMessageDiscard = showMessageDiscardConfirmation,
        showCommandDiscard = showCommandDiscardConfirmation,
        showFileScopeChoice = showFileScopeChoice,
        showSmsAssistantDisclosure = smsFlow.assistantDisclosureVisible,
        onDeleteNote = {
            showNoteDeleteConfirmation = false
            dismiss()
        },
        onKeepNote = {
            showNoteDeleteConfirmation = false
            refocus()
        },
        onDiscardMessage = {
            showMessageDiscardConfirmation = false
            clearCommand()
            refocus()
        },
        onKeepMessage = {
            showMessageDiscardConfirmation = false
            refocus()
        },
        onDiscardCommand = {
            showCommandDiscardConfirmation = false
            dismiss()
        },
        onKeepCommand = {
            showCommandDiscardConfirmation = false
            refocus()
        },
        onChooseFolder = {
            showFileScopeChoice = false
            folderPicker.launch(null)
        },
        onSkipFolder = { showFileScopeChoice = false },
        onAssistantContinue = smsFlow::continueAssistantSelection,
        onAssistantDismiss = smsFlow::dismissAssistantDisclosure,
    )

    MagicPickerDialogHost(
        messageDraft = pendingMessagingChoice,
        automaticRouteCandidates = pendingAutomaticRouteChoice?.candidates,
        automaticClientChoices = pendingAutomaticClientChoice?.clients,
        messagingOptions = messagingProviders.options,
        messagingOptionsLoaded = messagingProviders.loaded,
        manualSmartComposeRoutes = manualSmartComposeRoutes.choices,
        manualSmartComposeRoutesLoading = manualSmartComposeRoutes.loading,
        messagingSubmissionInFlight = messagingSubmissionInFlight,
        messagingRecoveryMessage = pendingMessagingRecoveryMessage,
        preferredMessagingPackage = store.preferredMessagingPackage,
        showAiPicker = showAiPicker,
        showAllAiApps = showAllAiApps,
        aiProviders = aiProviders,
        aiProvidersLoaded = aiProvidersLoaded,
        allAiApps = allAiApps,
        allAiAppsLoaded = allAiAppsLoaded,
        preferredAiPackage = store.preferredAiPackage,
        onMessagingProvider = { draft, option ->
            if (messagingSubmissionInFlight) return@MagicPickerDialogHost
            messagingSubmissionInFlight = true
            val result = openMessagingProvider(
                draft,
                providerPackage = if (option.systemDefault) null else option.preferencePackageName,
            )
            messagingSubmissionInFlight = false
            if (result != PreferredMessageDraftResult.FAILED) {
                pendingMessagingChoice = null
                pendingMessagingRecoveryMessage = null
                pendingSuppressedSmartComposeRouteIds = emptySet()
            } else {
                pendingMessagingRecoveryMessage = context.getString(
                    R.string.smart_compose_provider_unavailable,
                    option.label,
                )
            }
        },
        onManualMessagingClient = { draft, client ->
            if (messagingSubmissionInFlight) return@MagicPickerDialogHost
            messagingSubmissionInFlight = true
            pendingMessagingChoice = null
            when (client) {
                is FavoriteMessagingClient.App -> useExistingAddressMessageFlow(
                    draft.copy(
                        conversationPackage = client.packageName,
                        providerRouteOverridden = true,
                        conversationUserSerial = client.userSerial,
                    ),
                )
                is FavoriteMessagingClient.Shortcut -> {
                    val handedOff = useConversationShortcutDraft(
                        ConversationShortcutDraft(
                            shortcut = client.toLauncherTarget(),
                            body = draft.body,
                            fallbackRecipient = draft.recipient,
                        ),
                    )
                    if (!handedOff) pendingMessagingChoice = draft
                }
            }
            messagingSubmissionInFlight = false
        },
        onManualSmartComposeRoute = ::dispatchManualSmartCompose,
        onMessagingDraftChange = { draft ->
            pendingMessagingChoice = draft
            if (route == MagicBoxRoute.MESSAGE && selectedRecipient != null) {
                text = TextFieldValue(
                    text = draft.body,
                    selection = TextRange(draft.body.length),
                )
            }
        },
        onInstallMessagingProvider = { option ->
            option.preferencePackageName?.let(actions::openMessagingProviderInstallPage)
        },
        onSeeAllMessagingApps = { draft ->
            if (messagingSubmissionInFlight) return@MagicPickerDialogHost
            messagingSubmissionInFlight = true
            pendingMessagingChoice = null
            chooseMessagingApp(draft)
            messagingSubmissionInFlight = false
        },
        onDismissMessaging = {
            pendingMessagingChoice = null
            pendingMessagingRecoveryMessage = null
            pendingSuppressedSmartComposeRouteIds = emptySet()
            refocus()
        },
        automaticRouteAppLabel = actions::appLabel,
        automaticRouteAppIcon = actions::appIcon,
        automaticRouteIsWorkProfile = smartComposeRoutes::isWorkProfile,
        automaticRouteFallbackTitle = pendingAutomaticRouteChoice?.attempt?.recipientLabel,
        onAutomaticRoute = { candidate ->
            pendingAutomaticRouteChoice?.let { pending ->
                if (messagingSubmissionInFlight) return@let
                messagingSubmissionInFlight = true
                coroutineScope.launch { dispatchSmartCompose(pending, candidate) }
            }
        },
        onDismissAutomaticRoutes = {
            pendingAutomaticRouteChoice = null
            smartComposeRouteController.cancelChoice()
            refocus()
        },
        onAutomaticClient = { client ->
            pendingAutomaticClientChoice?.let { pending ->
                pendingAutomaticClientChoice = null
                beginAutomaticMessage(pending.attempt.forClient(client))
            }
        },
        onDismissAutomaticClients = {
            pendingAutomaticClientChoice = null
            smartComposeRouteController.cancelChoice()
            refocus()
        },
        onSeeAllAiApps = {
            showAiPicker = false
            showAllAiApps = true
        },
        onAiProvider = { option ->
            option.installedPackageName?.let(::selectAiPackage)
        },
        onInstallAiProvider = { actions.openAiProviderInstallPage(it) },
        onDismissCuratedAi = ::dismissAiPickers,
        onAllAiApp = ::selectAiApp,
        onDismissAllAi = ::dismissAiPickers,
    )

    MagicAppBubbleDialogHost(appBubbleFlow, actions)

    MagicCommunicationDialogHost(
        callRecipient = callFlow.recipientToConfirm,
        callAutomatically = callFlow.callAutomatically,
        smsDraft = smsFlow.draftToConfirm,
        assistantActive = actions.isAssistantRoleHeld(),
        smsSending = smsFlow.sending,
        onCallNow = { callFlow.callNow() },
        onChooseCallingApp = { callFlow.chooseCallingApp() },
        onDismissCall = callFlow::dismiss,
        onSendSms = { smsFlow.confirmDraft() },
        onChooseMessagingApp = {
            smsFlow.chooseMessagingApp { draft -> showMessagingChooser(draft) }
        },
        onDismissSms = { smsFlow.dismissDraft(onSessionComplete) },
    )
    pendingFavoritePhoneChoice?.let { pending ->
        FavoritePhonePickerDialog(
            contact = pending.contact,
            phones = pending.phones,
            action = FavoriteContactAction.MESSAGE,
            onPhone = { phone ->
                pendingFavoritePhoneChoice = null
                selectFavoritePhone(pending.contact, phone)
            },
            onDismiss = {
                pendingFavoritePhoneChoice = null
                refocus()
            },
        )
    }
    pendingCalendarReview?.let { review ->
        CalendarReviewDialog(
            result = review,
            onContinueWithoutTime = { draft ->
                pendingCalendarReview = null
                if (actions.createEvent(draft.copy(startMillis = null, endMillis = null, allDay = false))) {
                    dismiss()
                } else {
                    refocus()
                }
            },
            onEdit = {
                pendingCalendarReview = null
                refocus()
            },
        )
    }
}

private const val ANDROID_SETTINGS_PACKAGE = "com.android.settings"
private const val MAXIMUM_MAGIC_CONVERSATIONS = 12

private fun Context.findComponentActivity(): ComponentActivity? {
    var current: Context? = this
    while (current != null) {
        if (current is ComponentActivity) return current
        current = (current as? ContextWrapper)
            ?.baseContext
            ?.takeUnless { it === current }
    }
    return null
}
