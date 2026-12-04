package com.katoaapps.openminilaunch.ui.conversations

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.conversations.ConversationNotificationStore
import com.katoaapps.openminilaunch.features.conversations.NotificationConversation
import com.katoaapps.openminilaunch.features.conversations.conversationActivityAt
import com.katoaapps.openminilaunch.features.conversations.matchDemoFavoriteMessages
import com.katoaapps.openminilaunch.features.conversations.matchFavoriteMessages
import com.katoaapps.openminilaunch.features.conversations.prioritizeFavoriteMessages
import com.katoaapps.openminilaunch.features.conversations.shouldShowConversationAttention
import com.katoaapps.openminilaunch.model.CommunicationRecipient
import com.katoaapps.openminilaunch.model.ContactAppRoute
import com.katoaapps.openminilaunch.model.FavoriteContact
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.components.PageHeader
import com.katoaapps.openminilaunch.ui.settings.NotificationAccessDisclosureDialog
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.MinkFeatureColors
import kotlinx.coroutines.flow.first

private const val CONVERSATION_FEATURE_TOUR_ID = "conversation_feature_tour_v1"

private data class FavoriteShortcutFlight(
    val shortcut: LauncherShortcutTarget,
    val start: Offset,
)

/** Embedded host state; content selection and reply drafts remain owned by Conversation Center. */
internal data class ConversationCenterUiState(
    val replyEditorActive: Boolean = false,
    val keyboardVisible: Boolean = false,
)

/** Container for the independent Messages, Favorites, and Shortcuts tabs. */
@Composable
internal fun ConversationCenterScreen(
    store: LauncherStore,
    actions: DeviceActions,
    onComposeMessage: (CommunicationRecipient, ContactAppRoute) -> Unit,
    onComposeConversationMessage: (LauncherShortcutTarget) -> Unit,
    goBack: () -> Unit,
    embedded: Boolean = false,
    hostActive: Boolean = true,
    rootRequestToken: Int = 0,
    launcherKeyboardVisible: Boolean = false,
    onUiStateChanged: (ConversationCenterUiState) -> Unit = {},
) {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val shortcutsRevision by actions.launcherShortcutsRevision.collectAsState()
    val demoModeEnabled = store.demoModeEnabled
    var accessGranted by remember {
        mutableStateOf(ConversationNotificationStore.hasNotificationAccess(context))
    }
    var showAccessDisclosure by remember { mutableStateOf(false) }
    var showFeatureTour by rememberSaveable(demoModeEnabled) {
        mutableStateOf(!demoModeEnabled && !store.hasSeenUpdate(CONVERSATION_FEATURE_TOUR_ID))
    }
    var selectedMessageId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedSection by rememberSaveable { mutableStateOf(ConversationSection.MESSAGES) }
    var favoriteMutationRevision by remember { mutableIntStateOf(0) }
    var favoriteTabCenter by remember { mutableStateOf(Offset.Zero) }
    var favoriteShortcutFlight by remember { mutableStateOf<FavoriteShortcutFlight?>(null) }
    var favoriteShortcutFlightActive by remember { mutableStateOf(false) }
    val favoriteShortcutFlightProgress = remember { Animatable(0f) }
    var acknowledgementRevision by remember { mutableIntStateOf(0) }
    var conversationKeyboardVisible by remember { mutableStateOf(false) }
    val messages = ConversationNotificationStore.currentConversations(
        useDemoData = demoModeEnabled,
        demoScenario = store.demoScenario,
        demoConversationState = store.demoConversationState,
        demoSessionStartedAt = store.demoSessionStartedAt,
    )
    val favoriteContacts = rememberOrderedConversationFavorites(
        store = store,
        refreshKey = shortcutsRevision to favoriteMutationRevision,
        actions = actions,
    )
    val messageFavorites = rememberMessageFavoriteState(
        store = store,
        actions = actions,
        messages = messages,
        favorites = favoriteContacts,
        refreshKey = favoriteMutationRevision to shortcutsRevision,
        onFavoritesChanged = { favoriteMutationRevision++ },
        onShortcutFavorited = { shortcut, sourceCenter ->
            favoriteShortcutFlight = FavoriteShortcutFlight(shortcut, sourceCenter)
        },
    )
    val favoriteMatches = remember(
        messages,
        favoriteContacts,
        demoModeEnabled,
        messageFavorites.favoriteIdByMessageId,
    ) {
        if (demoModeEnabled) {
            matchDemoFavoriteMessages(messages, favoriteContacts)
        } else {
            matchFavoriteMessages(messageFavorites.favoriteIdByMessageId, favoriteContacts)
        }
    }
    val orderedMessages = remember(messages, favoriteMatches) {
        prioritizeFavoriteMessages(messages, favoriteMatches)
    }
    val favoriteContactsByMessage = remember(favoriteMatches, favoriteContacts) {
        val favoriteContactsById = favoriteContacts.associateBy(FavoriteContact::id)
        favoriteMatches.mapNotNull { (messageId, match) ->
            favoriteContactsById[match.favoriteId]?.let { messageId to it }
        }.toMap()
    }
    val messagesById = remember(messages) {
        messages.associateBy(NotificationConversation::id)
    }
    val acknowledgedActivityByMessageId = remember(messages, acknowledgementRevision) {
        messages.associate { message ->
            message.id to if (demoModeEnabled) {
                0L
            } else {
                store.acknowledgedConversationActivityAt(message.id)
            }
        }
    }
    val favoriteRowStyles = favoriteMatches.mapValues { (messageId, match) ->
        MessageFavoriteRowStyle(
            color = (if (demoModeEnabled) {
                store.demoFavoriteAttentionColor(match.favoriteId)
            } else {
                store.favoriteAttentionColorStore.color(match.favoriteId)
            })?.let(::Color)
                ?: MinkFeatureColors.ConversationAttention,
            isUnread = shouldShowConversationAttention(
                latestActivityAt = messagesById[messageId]
                    ?.let(::conversationActivityAt),
                acknowledgedThrough = acknowledgedActivityByMessageId[messageId] ?: 0L,
            ),
        )
    }
    val selectedMessage = messages.firstOrNull { it.id == selectedMessageId }
    val selectedActivityAt = selectedMessage?.let(::conversationActivityAt)
    val uiState = ConversationCenterUiState(
        replyEditorActive = selectedMessage?.replyTarget != null,
        keyboardVisible = conversationKeyboardVisible,
    )
    val currentOnUiStateChanged by rememberUpdatedState(onUiStateChanged)

    LaunchedEffect(favoriteShortcutFlight) {
        val flight = favoriteShortcutFlight ?: return@LaunchedEffect
        snapshotFlow { favoriteTabCenter }
            .first { destination -> destination != Offset.Zero && flight.start != Offset.Zero }
        favoriteShortcutFlightProgress.snapTo(0f)
        favoriteShortcutFlightActive = true
        favoriteShortcutFlightProgress.animateTo(1f, favoriteShortcutFlightAnimationSpec())
        favoriteShortcutFlightActive = false
        favoriteShortcutFlight = null
    }

    LaunchedEffect(uiState) {
        currentOnUiStateChanged(uiState)
    }
    DisposableEffect(Unit) {
        onDispose { currentOnUiStateChanged(ConversationCenterUiState()) }
    }

    LaunchedEffect(rootRequestToken) {
        if (rootRequestToken > 0) {
            selectedMessageId = null
            selectedSection = ConversationSection.MESSAGES
            conversationKeyboardVisible = false
        }
    }

    LaunchedEffect(context, accessGranted, demoModeEnabled) {
        if (accessGranted && !demoModeEnabled) {
            ConversationNotificationStore.refreshActiveNotifications(context)
        }
    }

    LaunchedEffect(selectedMessage?.id, selectedActivityAt, demoModeEnabled) {
        if (!demoModeEnabled && selectedMessage != null) {
            store.acknowledgeConversationActivity(
                conversationId = selectedMessage.id,
                activityAt = selectedActivityAt,
            )
            acknowledgementRevision++
        }
    }

    DisposableEffect(activity, context, demoModeEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessGranted = ConversationNotificationStore.hasNotificationAccess(context)
                if (accessGranted && !demoModeEnabled) {
                    ConversationNotificationStore.refreshActiveNotifications(context)
                }
            }
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = selectedMessage != null && !conversationKeyboardVisible) {
        selectedMessageId = null
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(Modifier.widthIn(max = Dimens.dp720).fillMaxWidth().fillMaxHeight()) {
            if (selectedMessage != null) {
                MessageWindow(
                    message = selectedMessage,
                    displayName = favoriteContactsByMessage[selectedMessage.id]
                        ?.displayName
                        ?: selectedMessage.name,
                    favoriteContact = favoriteContactsByMessage[selectedMessage.id],
                    actions = actions,
                    favorite = selectedMessage.id in messageFavorites.favoriteMessageIds,
                    favoritePending = selectedMessage.id in
                        messageFavorites.pendingMessageIds,
                    onFavorite = { sourceCenter ->
                        messageFavorites.star(selectedMessage, sourceCenter)
                    },
                    goBack = { selectedMessageId = null },
                    embedded = embedded,
                    launcherKeyboardVisible = launcherKeyboardVisible,
                    onKeyboardVisibilityChanged = { visible ->
                        conversationKeyboardVisible = visible
                    },
                )
            } else {
                Column(
                    Modifier.fillMaxSize().then(
                        if (embedded) Modifier else Modifier.statusBarsPadding().navigationBarsPadding(),
                    ),
                ) {
                    if (!embedded) PageHeader(stringResource(R.string.conversations), goBack)
                    ConversationSectionTabs(
                        selected = selectedSection,
                        onSelected = { selectedSection = it },
                        onSectionCenterChanged = { section, center ->
                            if (section == ConversationSection.FAVORITES) favoriteTabCenter = center
                        },
                    )
                    when (selectedSection) {
                        ConversationSection.FAVORITES -> FavoriteContactsPane(
                            store = store,
                            actions = actions,
                            onComposeMessage = onComposeMessage,
                            onComposeConversationMessage = onComposeConversationMessage,
                        )
                        ConversationSection.SHORTCUTS -> ConversationShortcutsPane(
                            store = store,
                            actions = actions,
                            favorites = favoriteContacts,
                            shortcutsRevision = shortcutsRevision,
                            onFavoritesChanged = { favoriteMutationRevision++ },
                            onShortcutFavorited = { shortcut, start ->
                                favoriteShortcutFlight = FavoriteShortcutFlight(shortcut, start)
                            },
                        )
                        ConversationSection.MESSAGES -> when {
                            !accessGranted && !demoModeEnabled -> {
                                MessageAccessEmptyState { showAccessDisclosure = true }
                            }
                            messages.isEmpty() -> NoMessagesEmptyState()
                            else -> MessageList(
                                messages = orderedMessages,
                                favoriteRowStyles = favoriteRowStyles,
                                favoriteContacts = favoriteContactsByMessage,
                                linkedAndroidClientMessageIds =
                                    messageFavorites.linkedAndroidClientMessageIds,
                                actions = actions,
                                favoriteMessageIds = messageFavorites.favoriteMessageIds,
                                pendingFavoriteMessageIds = messageFavorites.pendingMessageIds,
                                onFavorite = { message, sourceCenter ->
                                    messageFavorites.star(message, sourceCenter)
                                },
                                onMessage = { selectedMessageId = it.id },
                            )
                        }
                    }
                }
            }
        }
        favoriteShortcutFlight?.takeIf { favoriteShortcutFlightActive }?.let { flight ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopStart) {
                FavoriteShortcutFlightChip(
                    shortcut = flight.shortcut,
                    actions = actions,
                    shortcutsRevision = shortcutsRevision,
                    progress = favoriteShortcutFlightProgress,
                    start = flight.start,
                    destination = favoriteTabCenter,
                )
            }
        }
    }

    if (showAccessDisclosure) {
        NotificationAccessDisclosureDialog(
            onOpenAppInfo = actions::openAppInfo,
            onOpenNotificationAccess = {
                showAccessDisclosure = false
                actions.openNotificationAccessSettings()
            },
            onDismiss = { showAccessDisclosure = false },
        )
    }
    if (showFeatureTour && hostActive) {
        ConversationFeatureTour(
            onDismiss = {
                store.markUpdateSeen(CONVERSATION_FEATURE_TOUR_ID)
                showFeatureTour = false
            },
        )
    }
}
