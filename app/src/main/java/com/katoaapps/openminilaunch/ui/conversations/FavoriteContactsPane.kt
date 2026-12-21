package com.katoaapps.openminilaunch.ui.conversations

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.smartComposeRouteRuntime
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.contacts.FavoriteAndroidContactsRepository
import com.katoaapps.openminilaunch.features.contacts.FavoriteAndroidContactsLoadResult
import com.katoaapps.openminilaunch.features.contacts.AndroidFavoriteMessagingContactSnapshot
import com.katoaapps.openminilaunch.features.contacts.FavoriteContactCatalog
import com.katoaapps.openminilaunch.features.contacts.FavoriteContactRouteStore
import com.katoaapps.openminilaunch.features.contacts.FavoriteIntegratedContactAddResult
import com.katoaapps.openminilaunch.features.contacts.conversationShortcutSelectionKeys
import com.katoaapps.openminilaunch.features.contacts.preferredMessageEndpoint
import com.katoaapps.openminilaunch.features.demo.DemoFavoriteData
import com.katoaapps.openminilaunch.features.messaging.PreferredMessageDraftResult
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.features.messaging.smartcompose.resolvePackage
import com.katoaapps.openminilaunch.model.CommunicationRecipient
import com.katoaapps.openminilaunch.model.AndroidContactPhone
import com.katoaapps.openminilaunch.model.AndroidPhoneSelection
import com.katoaapps.openminilaunch.model.ContactAppRoute
import com.katoaapps.openminilaunch.model.FavoriteAndroidContact
import com.katoaapps.openminilaunch.model.FavoriteContactActionRoutes
import com.katoaapps.openminilaunch.model.FavoriteContactId
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContact
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContactNameSource
import com.katoaapps.openminilaunch.model.FavoriteMessagingClient
import com.katoaapps.openminilaunch.model.FavoriteMessagingClientMapping
import com.katoaapps.openminilaunch.model.IntegratedContactCallEndpoint
import com.katoaapps.openminilaunch.model.IntegratedContactEndpoint
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import com.katoaapps.openminilaunch.model.LauncherAppTarget
import com.katoaapps.openminilaunch.model.favoritePhoneFingerprint
import com.katoaapps.openminilaunch.model.launcherShortcutSelectionKey
import com.katoaapps.openminilaunch.model.messagePreference
import com.katoaapps.openminilaunch.model.messagingClients
import com.katoaapps.openminilaunch.model.phoneSelection
import com.katoaapps.openminilaunch.model.preferredPhone
import com.katoaapps.openminilaunch.model.resolvePackage
import com.katoaapps.openminilaunch.model.uniquePhones
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.platform.isPermanentlyDenied
import com.katoaapps.openminilaunch.platform.supportsDirectCalls
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun FavoriteContactsPane(
    store: LauncherStore,
    actions: DeviceActions,
    onComposeMessage: (CommunicationRecipient, ContactAppRoute) -> Unit,
    onComposeConversationMessage: (LauncherShortcutTarget) -> Unit,
    requestedAndroidContactId: FavoriteContactId.Android? = null,
    requestedContactToken: Int = 0,
    onRequestedContactHandled: () -> Unit = {},
) {
    if (store.demoModeEnabled) {
        val context = LocalContext.current
        var selectedContact by remember(store.demoScenario) {
            mutableStateOf<FavoriteAndroidContact?>(null)
        }
        FavoriteContactsList(
            contacts = DemoFavoriteData.contacts(store.demoScenario),
            actions = actions,
            attentionColorFor = store::demoFavoriteAttentionColor,
            integratedAvailability = emptyMap(),
            integratedCallAvailability = emptyMap(),
            linkedMessagingClients = emptyMap(),
            onOpen = { contact -> selectedContact = contact as? FavoriteAndroidContact },
            onAddPerson = {},
            onReorder = {},
            keyboardNavigationEnabled = selectedContact == null,
            editable = false,
        )
        selectedContact?.let { contact ->
            FavoriteAndroidContactActionDialog(
                contact = contact,
                routes = FavoriteContactActionRoutes(),
                messagingClientMapping = FavoriteMessagingClientMapping(),
                messagingAppClients = emptyList(),
                messagingShortcutClients = emptyList(),
                messagingEndpointReady = true,
                inheritedMessagingAppLabel = actions.defaultMessagingAppLabel(),
                callingOptions = emptyList(),
                actions = actions,
                shortcutsRevision = 0L,
                preferredPhone = contact.phones.firstOrNull(),
                attentionColorArgb = store.demoFavoriteAttentionColor(contact.id),
                onAction = {
                    Toast.makeText(
                        context,
                        context.getString(R.string.demo_preview_action),
                        Toast.LENGTH_SHORT,
                    ).show()
                },
                onPreferredPhone = {},
                onMessagingClientMapping = {},
                onOpenMessagingShortcut = {},
                onCallRoute = {},
                onAttentionColor = { color ->
                    store.updateDemoFavoriteAttentionColor(contact.id, color)
                },
                onOpenContact = {},
                onDismiss = { selectedContact = null },
                showContactManagement = false,
                showActionRoutes = false,
            )
        }
        return
    }
    val context = LocalContext.current
    val activity = context as ComponentActivity
    var permissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var permissionRequested by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionRequested = true
        permissionGranted = granted
    }

    DisposableEffect(activity, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionGranted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_CONTACTS,
                ) == PackageManager.PERMISSION_GRANTED
            }
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }

    val requestContacts = {
        if (
            permissionRequested &&
            isPermanentlyDenied(context, Manifest.permission.READ_CONTACTS)
        ) {
            actions.openAppPermissionSettings()
        } else {
            permissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        }
        Unit
    }
    FavoriteContactsContent(
        store = store,
        actions = actions,
        onComposeMessage = onComposeMessage,
        onComposeConversationMessage = onComposeConversationMessage,
        contactsPermissionGranted = permissionGranted,
        onRequestContacts = requestContacts,
        requestedAndroidContactId = requestedAndroidContactId,
        requestedContactToken = requestedContactToken,
        onRequestedContactHandled = onRequestedContactHandled,
    )
}

@Composable
private fun FavoriteContactsContent(
    store: LauncherStore,
    actions: DeviceActions,
    onComposeMessage: (CommunicationRecipient, ContactAppRoute) -> Unit,
    onComposeConversationMessage: (LauncherShortcutTarget) -> Unit,
    contactsPermissionGranted: Boolean,
    onRequestContacts: () -> Unit,
    requestedAndroidContactId: FavoriteContactId.Android?,
    requestedContactToken: Int,
    onRequestedContactHandled: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val repository = remember(context, contactsPermissionGranted) {
        if (contactsPermissionGranted) {
            FavoriteAndroidContactsRepository(context.applicationContext)
        } else {
            null
        }
    }
    val routeStore = remember(context) { FavoriteContactRouteStore(context.applicationContext) }
    val persistedRouteRevision by routeStore.revision.collectAsState()
    val smartComposeRuntime = context.smartComposeRouteRuntime
    val orderStore = store.favoriteContactOrderStore
    val attentionColorStore = store.favoriteAttentionColorStore
    val integratedStore = store.favoriteIntegratedContactStore
    val scope = rememberCoroutineScope()
    val revision = repository?.revision?.collectAsState()?.value ?: 0L
    val shortcutsRevision by actions.launcherShortcutsRevision.collectAsState()
    var resumeRevision by remember { mutableLongStateOf(0L) }
    var selectedContact by remember { mutableStateOf<FavoriteAndroidContact?>(null) }
    var pendingPhoneChoice by remember { mutableStateOf<PendingPhoneChoice?>(null) }
    var routeRevision by remember { mutableIntStateOf(0) }
    var orderRevision by remember { mutableIntStateOf(0) }
    var pendingFavoriteOrder by remember { mutableStateOf<List<String>?>(null) }
    var integratedRevision by remember { mutableIntStateOf(0) }
    var selectedIntegratedContact by remember { mutableStateOf<FavoriteIntegratedContact?>(null) }
    var reconnectingIntegratedContact by remember {
        mutableStateOf<FavoriteIntegratedContact?>(null)
    }
    var showAddPerson by remember { mutableStateOf(false) }
    var pendingAutomaticCall by remember {
        mutableStateOf<Pair<String, String?>?>(null)
    }
    fun openCall(phone: String, packageName: String?, automatically: Boolean) {
        if (!actions.openCall(phone, packageName, automatically)) {
            Toast.makeText(
                context,
                context.getString(R.string.could_not_open_calling_app),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
    val callPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val pending = pendingAutomaticCall
        pendingAutomaticCall = null
        if (pending != null) {
            if (granted) {
                openCall(pending.first, pending.second, automatically = true)
            } else {
                openCall(pending.first, pending.second, automatically = false)
            }
        }
    }
    fun requestCall(phone: String, packageName: String?) {
        if (
            store.callAutomatically && supportsDirectCalls(context) &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            pendingAutomaticCall = phone to packageName
            callPermissionLauncher.launch(Manifest.permission.CALL_PHONE)
        } else {
            openCall(phone, packageName, store.callAutomatically)
        }
    }
    val storedIntegratedContacts by produceState<List<FavoriteIntegratedContact>?>(
        initialValue = null,
        key1 = integratedStore,
        key2 = integratedRevision,
    ) {
        value = withContext(Dispatchers.IO) { integratedStore.contacts() }
    }
    val topLevelFavoriteShortcutKeys = remember(storedIntegratedContacts) {
        storedIntegratedContacts.orEmpty().conversationShortcutSelectionKeys()
    }
    val integratedContacts = remember(
        storedIntegratedContacts,
        shortcutsRevision,
        resumeRevision,
    ) {
        storedIntegratedContacts?.map(actions::presentedIntegratedContact)
    }
    val actionAppOptions by produceState(
        initialValue = FavoriteActionAppOptions(),
        key1 = selectedContact?.id,
        key2 = showAddPerson,
        key3 = resumeRevision,
    ) {
        value = if (selectedContact == null && !showAddPerson) {
            FavoriteActionAppOptions()
        } else {
            withContext(Dispatchers.IO) {
                FavoriteActionAppOptions(
                    messaging = actions.messagingProviderOptions().filter { it.installed },
                    calling = actions.callingAppOptions(),
                    installedApps = actions.installedApps(),
                )
            }
        }
    }
    val messagingAppClients = remember(
        actionAppOptions.messaging,
        actionAppOptions.installedApps,
    ) {
        actionAppOptions.messaging.flatMap { option ->
            option.toFavoriteMessagingAppClients(actionAppOptions.installedApps)
        }
    }
    val messagingShortcutClients = remember(shortcutsRevision, resumeRevision) {
        actions.recentConversationShortcuts(
            sendAutomatically = false,
            preferredMessagingPackage = null,
        ).mapNotNull { shortcut ->
            smartComposeRuntime.preferenceForConversation(shortcut)?.let { preference ->
                shortcut.toFavoriteMessagingShortcutClient(preference)
            }
        }
    }
    val integratedAddressProviders by produceState(
        initialValue = emptyList(),
        key1 = showAddPerson,
        key2 = reconnectingIntegratedContact?.id,
        key3 = resumeRevision,
    ) {
        value = if (!showAddPerson && reconnectingIntegratedContact == null) {
            emptyList()
        } else {
            withContext(Dispatchers.IO) {
                actions.messagingProviderOptions().filter { option ->
                    option.installed && !option.systemDefault &&
                        option.installedPackageName != null && option.addressTypes.isNotEmpty()
                }
            }
        }
    }
    val contacts by produceState<List<FavoriteAndroidContact>?>(
        initialValue = null,
        repository,
        contactsPermissionGranted,
        revision,
        resumeRevision,
    ) {
        value = if (!contactsPermissionGranted) {
            emptyList()
        } else {
            withContext(Dispatchers.IO) {
                if (repository == null) return@withContext emptyList()
                runCatching {
                    val favorites = when (val result = repository.loadFavorites()) {
                        is FavoriteAndroidContactsLoadResult.Available -> result.contacts.also {
                            routeStore.reconcileAndroidFavoriteOwners(
                                it.mapTo(mutableSetOf()) { contact -> contact.id },
                            )
                        }
                        FavoriteAndroidContactsLoadResult.Unavailable -> emptyList()
                    }
                    val candidates = repository.portableIdentityCandidates()
                    store.favoriteAndroidAttentionReconciler.reconcilePending { candidates }
                    store.favoriteAndroidMessagingReconciler.reconcilePending(
                        AndroidFavoriteMessagingContactSnapshot(
                            contactsByLookupKey = favorites.associateBy { it.id.lookupKey },
                            candidatesByLookupKey = candidates,
                        ),
                    )
                    favorites
                }.getOrDefault(emptyList())
            }
        }
    }
    LaunchedEffect(requestedContactToken, requestedAndroidContactId, contacts) {
        val requestedId = requestedAndroidContactId ?: return@LaunchedEffect
        val loadedContacts = contacts ?: return@LaunchedEffect
        selectedContact = loadedContacts.firstOrNull { contact -> contact.id == requestedId }
        onRequestedContactHandled()
    }
    val locale = context.resources.configuration.locales[0]
    val favoriteContacts = remember(
        contacts,
        integratedContacts,
        locale,
        orderRevision,
        pendingFavoriteOrder,
    ) {
        contacts?.let { androidContacts -> integratedContacts?.let { ownedContacts ->
            val combined = FavoriteContactCatalog.combine(
                androidContacts = androidContacts,
                integratedContacts = ownedContacts,
                locale = locale,
            )
            pendingFavoriteOrder?.let { FavoriteContactCatalog.applyOrder(combined, it) }
                ?: orderStore.applyTo(combined)
        } }
    }
    val linkedMessagingClients by produceState(
        initialValue = emptyMap<FavoriteContactId.Android, List<FavoriteMessagingClient>>(),
        key1 = contacts,
        key2 = routeRevision,
        key3 = persistedRouteRevision,
    ) {
        value = withContext(Dispatchers.IO) {
            contacts.orEmpty().associate { contact ->
                contact.id to routeStore.routes(contact.id)
                    .messagingClientsByEndpoint
                    .values
                    .flatMap(FavoriteMessagingClientMapping::linkedClients)
                    .distinctBy(FavoriteMessagingClient::key)
            }
        }
    }
    val integratedAvailability = remember(
        integratedContacts,
        shortcutsRevision,
        resumeRevision,
        routeRevision,
    ) {
        integratedContacts.orEmpty().associate { contact ->
            val preference = routeStore.routes(contact.id).message
            contact.id to actions.integratedContactAvailability(
                contact = contact,
                endpoint = contact.preferredMessageEndpoint(preference),
            )
        }
    }
    val integratedCallAvailability = remember(
        integratedContacts,
        resumeRevision,
    ) {
        integratedContacts.orEmpty().associate { contact ->
            contact.id to actions.integratedCallAvailability(contact)
        }
    }

    DisposableEffect(repository, activity) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeRevision++
        }
        activity.lifecycle.addObserver(observer)
        onDispose {
            activity.lifecycle.removeObserver(observer)
            repository?.close()
        }
    }

    fun perform(
        contact: FavoriteAndroidContact,
        phone: AndroidContactPhone,
        action: FavoriteContactAction,
    ) {
        val routes = routeStore.routes(contact.id)
        val endpointFingerprint = favoritePhoneFingerprint(contact.id, phone.normalizedNumber)
        val messagePreference = routes.messagePreference(endpointFingerprint)
        when (action) {
            FavoriteContactAction.MESSAGE -> {
                onComposeMessage(
                    CommunicationRecipient(
                        address = phone.rawNumber,
                        displayName = contact.displayName,
                        detail = phone.label,
                        contactLookupKey = contact.id.lookupKey,
                        favoriteEndpointFingerprint = endpointFingerprint,
                    ),
                    messagePreference.toContactAppRoute(),
                )
            }
            FavoriteContactAction.CALL -> {
                val packageName = routes.call.resolvePackage(store.preferredCallingPackage)
                requestCall(phone.rawNumber, packageName)
            }
            FavoriteContactAction.OPEN_PREFERRED_CHAT -> {
                val preferredShortcut = routes.messagingClients(endpointFingerprint)
                    .preferredClient as? FavoriteMessagingClient.Shortcut
                val opened = preferredShortcut?.let { client ->
                    actions.launchLauncherTarget(client.toLauncherTarget())
                } ?: (actions.openPreferredMessageDraft(
                    recipient = CommunicationRecipient(
                        address = phone.rawNumber,
                        displayName = contact.displayName,
                        detail = phone.label,
                        contactLookupKey = contact.id.lookupKey,
                        favoriteEndpointFingerprint = endpointFingerprint,
                    ),
                    body = "",
                    preferredPackage = messagePreference.resolvePackage(
                        store.preferredMessagingPackage,
                    ),
                ) != PreferredMessageDraftResult.FAILED)
                if (!opened) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.no_compatible_messaging_app),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
        selectedContact = null
        pendingPhoneChoice = null
    }

    fun requestAction(contact: FavoriteAndroidContact, action: FavoriteContactAction) {
        val routes = routeStore.routes(contact.id)
        val preferredPhone = contact.preferredPhone(
            contact.id,
            routes.preferredPhoneFingerprint,
        )
        when (val selection = contact.phoneSelection(preferredPhone)) {
            AndroidPhoneSelection.None -> selectedContact = contact
            is AndroidPhoneSelection.Resolved -> perform(contact, selection.phone, action)
            is AndroidPhoneSelection.Choose -> {
                selectedContact = null
                pendingPhoneChoice = PendingPhoneChoice(contact, selection.phones, action)
            }
        }
    }

    fun composeIntegratedEndpoint(
        contact: FavoriteIntegratedContact,
        endpoint: IntegratedContactEndpoint?,
    ): Boolean {
        when (endpoint) {
            is IntegratedContactEndpoint.ConversationShortcut -> {
                val target = actions.resolveIntegratedContact(endpoint)
                if (target != null) {
                    onComposeConversationMessage(target)
                    return true
                }
            }
            is IntegratedContactEndpoint.ProviderAddress -> {
                if (actions.messagingProviderAvailability(endpoint.packageName).installed) {
                    onComposeMessage(
                        CommunicationRecipient(
                            address = endpoint.address,
                            displayName = contact.displayName,
                            detail = actions.appLabel(endpoint.packageName),
                            userEntered = true,
                        ),
                        ContactAppRoute.Package(endpoint.packageName),
                    )
                    return true
                }
            }
            null -> Unit
        }
        showConversationShortcutUnavailable(
            context = context,
            actions = actions,
            providerLabel = endpoint?.packageName
                ?.let(actions::messagingProviderAvailability)
                ?.label
                ?: contact.displayName,
        )
        return false
    }

    fun composeSmartCompose(contact: FavoriteIntegratedContact): Boolean {
        val preference = routeStore.routes(contact.id).message
        return composeIntegratedEndpoint(contact, contact.preferredMessageEndpoint(preference))
    }

    fun openIntegratedConversation(contact: FavoriteIntegratedContact): Boolean {
        val preference = routeStore.routes(contact.id).message
        val endpoint = contact.preferredMessageEndpoint(preference)
        val opened = when (endpoint) {
            is IntegratedContactEndpoint.ConversationShortcut -> {
                actions.resolveIntegratedContact(endpoint)?.let(actions::launchLauncherTarget)
                    ?: false
            }
            is IntegratedContactEndpoint.ProviderAddress -> {
                actions.openPreferredMessageDraft(
                    recipient = CommunicationRecipient(
                        address = endpoint.address,
                        displayName = contact.displayName,
                        detail = actions.appLabel(endpoint.packageName),
                        userEntered = true,
                    ),
                    body = "",
                    preferredPackage = endpoint.packageName,
                ) != PreferredMessageDraftResult.FAILED
            }
            null -> false
        }
        if (!opened) {
            showConversationShortcutUnavailable(
                context = context,
                actions = actions,
                providerLabel = endpoint?.packageName
                    ?.let(actions::messagingProviderAvailability)
                    ?.label
                    ?: contact.displayName,
            )
        }
        return opened
    }

    fun callIntegratedContact(contact: FavoriteIntegratedContact) {
        val endpoint = contact.callEndpoint as? IntegratedContactCallEndpoint.PhoneNumber
        if (endpoint == null) {
            Toast.makeText(
                context,
                context.getString(R.string.no_phone_numbers),
                Toast.LENGTH_SHORT,
            ).show()
            return
        }
        requestCall(endpoint.number, endpoint.packageName)
    }

    when {
        favoriteContacts == null -> FavoriteContactsLoadingState()
        favoriteContacts.isEmpty() -> FavoriteContactsEmptyState(
            openContacts = actions::openContactsApp,
            onAddPerson = { showAddPerson = true },
            contactsPermissionGranted = contactsPermissionGranted,
            onRequestContacts = onRequestContacts,
        )
        else -> FavoriteContactsList(
            contacts = favoriteContacts,
            actions = actions,
            attentionColorFor = attentionColorStore::color,
            integratedAvailability = integratedAvailability,
            integratedCallAvailability = integratedCallAvailability,
            linkedMessagingClients = linkedMessagingClients,
            onOpen = { contact ->
                when (contact) {
                    is FavoriteAndroidContact -> selectedContact = contact
                    is FavoriteIntegratedContact -> selectedIntegratedContact = contact
                }
            },
            onAddPerson = { showAddPerson = true },
            onReorder = { orderedIds ->
                val orderedKeys = orderedIds.map { it.storageKey }
                pendingFavoriteOrder = orderedKeys
                scope.launch {
                    val saved = withContext(Dispatchers.IO) {
                        orderStore.updateVisibleOrder(orderedKeys)
                    }
                    if (saved) orderRevision++
                    pendingFavoriteOrder = null
                }
            },
            keyboardNavigationEnabled = selectedContact == null &&
                selectedIntegratedContact == null &&
                reconnectingIntegratedContact == null &&
                pendingPhoneChoice == null &&
                !showAddPerson,
        )
    }

    selectedContact?.let { contact ->
        val contactRoutes = remember(contact.id, routeRevision) {
            routeStore.routes(contact.id)
        }
        val preferredPhone = remember(contact.phones, contact.id, contactRoutes) {
            contact.preferredPhone(contact.id, contactRoutes.preferredPhoneFingerprint)
        }
        val messagingEndpoint = preferredPhone ?: contact.uniquePhones().singleOrNull()
        val endpointFingerprint = messagingEndpoint?.let { phone ->
            favoritePhoneFingerprint(contact.id, phone.normalizedNumber)
        }
        val storedMessagingMapping = contactRoutes.messagingClients(endpointFingerprint)
        val messagingMapping = remember(
            endpointFingerprint,
            storedMessagingMapping,
            contactRoutes.message,
            messagingAppClients,
        ) {
            if (
                endpointFingerprint != null &&
                endpointFingerprint !in contactRoutes.messagingClientsByEndpoint &&
                contactRoutes.message != SmartComposeRoutePreference.Inherit
            ) {
                val legacyPackage = when (contactRoutes.message) {
                    SmartComposeRoutePreference.SystemMessages -> actionAppOptions.messaging
                        .firstOrNull { option -> option.systemDefault }
                        ?.installedPackageName
                    is SmartComposeRoutePreference.Integration ->
                        contactRoutes.message.target.packageName
                    SmartComposeRoutePreference.Inherit -> null
                }
                messagingAppClients.firstOrNull { client ->
                    !client.workProfile && client.packageName == legacyPackage
                }?.let { client ->
                    FavoriteMessagingClientMapping(
                        linkedClients = listOf(client),
                        preferredClientKey = client.key,
                    )
                } ?: storedMessagingMapping
            } else {
                storedMessagingMapping
            }
        }
        val unavailableShortcutKeys = remember(
            contact.id,
            routeRevision,
            topLevelFavoriteShortcutKeys,
        ) {
            topLevelFavoriteShortcutKeys + routeStore.linkedMessagingShortcutKeys(
                excludingContactId = contact.id,
            )
        }
        val availableMessagingShortcutClients = remember(
            messagingShortcutClients,
            unavailableShortcutKeys,
        ) {
            messagingShortcutClients.filterNot { client ->
                client.key in unavailableShortcutKeys
            }
        }
        val inheritedMessagingAppLabel = remember(
            contactRoutes,
            endpointFingerprint,
            store.preferredMessagingPackage,
            actionAppOptions.messaging,
        ) {
            contactRoutes.messagePreference(endpointFingerprint)
                .resolvePackage(store.preferredMessagingPackage)
                ?.let(actions::appLabel)
                ?: actions.defaultMessagingAppLabel()
        }
        FavoriteAndroidContactActionDialog(
            contact = contact,
            routes = contactRoutes,
            messagingClientMapping = messagingMapping,
            messagingAppClients = messagingAppClients,
            messagingShortcutClients = availableMessagingShortcutClients,
            messagingEndpointReady = endpointFingerprint != null,
            inheritedMessagingAppLabel = inheritedMessagingAppLabel,
            callingOptions = actionAppOptions.calling,
            actions = actions,
            shortcutsRevision = shortcutsRevision,
            preferredPhone = preferredPhone,
            attentionColorArgb = attentionColorStore.color(contact.id),
            onAction = { requestAction(contact, it) },
            onPreferredPhone = { phone ->
                routeStore.updatePreferredPhone(
                    contact.id,
                    phone?.let { favoritePhoneFingerprint(contact.id, it.normalizedNumber) },
                )
                routeRevision++
            },
            onMessagingClientMapping = { mapping ->
                endpointFingerprint?.let { fingerprint ->
                    val saved = routeStore.updateMessagingClients(
                        contactId = contact.id,
                        endpointFingerprint = fingerprint,
                        mapping = mapping,
                        reservedShortcutKeys = topLevelFavoriteShortcutKeys,
                    )
                    if (saved) {
                        routeRevision++
                    } else {
                        Toast.makeText(
                            context,
                            R.string.favorite_messaging_preference_save_failed,
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            },
            onOpenMessagingShortcut = { client ->
                if (!actions.launchLauncherTarget(client.toLauncherTarget())) {
                    showConversationShortcutUnavailable(
                        context = context,
                        actions = actions,
                        providerLabel = actions.appLabel(client.packageName),
                    )
                }
                selectedContact = null
            },
            onCallRoute = { route ->
                routeStore.updateCall(contact.id, route)
                routeRevision++
            },
            onAttentionColor = { color -> attentionColorStore.update(contact.id, color) },
            onOpenContact = {
                if (!actions.openContact(contact.contactUri)) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.could_not_open_contact),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
                selectedContact = null
            },
            onDismiss = { selectedContact = null },
        )
    }
    pendingPhoneChoice?.let { pending ->
        FavoritePhonePickerDialog(
            contact = pending.contact,
            phones = pending.phones,
            action = pending.action,
            onPhone = { perform(pending.contact, it, pending.action) },
            onDismiss = { pendingPhoneChoice = null },
        )
    }

    selectedIntegratedContact?.let { contact ->
        val preferredEndpoint = contact.preferredMessageEndpoint(
            routeStore.routes(contact.id).message,
        )
        val availability = integratedAvailability[contact.id]
            ?: actions.integratedContactAvailability(contact, preferredEndpoint)
        val alternativeMessageOptions = remember(
            contact,
            preferredEndpoint,
            shortcutsRevision,
            resumeRevision,
        ) {
            actions.availableIntegratedMessageOptions(contact)
                .filterNot { option -> option.endpoint == preferredEndpoint }
        }
        FavoriteIntegratedContactActionDialog(
            contact = contact,
            actions = actions,
            availability = availability,
            alternativeMessageOptions = alternativeMessageOptions,
            callAvailability = integratedCallAvailability[contact.id],
            attentionColorArgb = attentionColorStore.color(contact.id),
            onMessage = {
                if (composeSmartCompose(contact)) selectedIntegratedContact = null
            },
            onOpenConversation = {
                if (openIntegratedConversation(contact)) selectedIntegratedContact = null
            },
            onCall = {
                selectedIntegratedContact = null
                callIntegratedContact(contact)
            },
            onInstallProvider = {
                val packageName = preferredEndpoint?.packageName
                if (packageName != null && actions.openMessagingProviderInstallPage(packageName)) {
                    selectedIntegratedContact = null
                } else {
                    Toast.makeText(
                        context,
                        context.getString(R.string.could_not_open_app, availability.providerLabel),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            },
            onReconnect = {
                selectedIntegratedContact = null
                reconnectingIntegratedContact = contact
            },
            onAlternativeMessage = { option ->
                if (composeIntegratedEndpoint(contact, option.endpoint)) {
                    selectedIntegratedContact = null
                }
            },
            onRemove = {
                selectedIntegratedContact = null
                scope.launch {
                    if (withContext(Dispatchers.IO) { integratedStore.remove(contact.id) }) {
                        attentionColorStore.update(contact.id, null)
                        integratedRevision++
                    }
                }
            },
            onRename = { displayName ->
                scope.launch {
                    if (withContext(Dispatchers.IO) {
                        integratedStore.rename(contact.id, displayName)
                    }) {
                        selectedIntegratedContact = contact.copy(
                            displayName = displayName,
                            nameSource = FavoriteIntegratedContactNameSource.USER,
                        )
                        integratedRevision++
                    } else {
                        Toast.makeText(
                            context,
                            context.getString(R.string.could_not_rename_favorite),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            },
            onAttentionColor = { color -> attentionColorStore.update(contact.id, color) },
            onDismiss = { selectedIntegratedContact = null },
        )
    }

    reconnectingIntegratedContact?.let { contact ->
        val shortcuts = remember(
            contact.id,
            shortcutsRevision,
            integratedRevision,
        ) {
            val endpointsUsedByOtherContacts = integratedContacts.orEmpty()
                .filterNot { it.id == contact.id }
                .flatMap(FavoriteIntegratedContact::endpoints)
                .filterIsInstance<IntegratedContactEndpoint.ConversationShortcut>()
                .map { launcherShortcutSelectionKey(it.userSerial, it.packageName, it.shortcutId) }
                .toSet()
            actions.recentConversationShortcuts(
                sendAutomatically = false,
                preferredMessagingPackage = null,
            ).filterNot { it.selectionKey in endpointsUsedByOtherContacts }
        }
        ReconnectIntegratedContactDialog(
            contact = contact,
            shortcuts = shortcuts,
            addressProviders = integratedAddressProviders,
            actions = actions,
            onReconnect = { shortcut ->
                scope.launch {
                    val replaced = withContext(Dispatchers.IO) {
                        integratedStore.replaceEndpoint(contact.id, shortcut)
                    }
                    if (replaced) {
                        integratedRevision++
                        reconnectingIntegratedContact = null
                    } else {
                        Toast.makeText(
                            context,
                            context.getString(R.string.could_not_reconnect_conversation),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            },
            onReconnectAddress = { provider, addressType, address ->
                scope.launch {
                    val packageName = provider.installedPackageName
                    val replaced = packageName != null && withContext(Dispatchers.IO) {
                        integratedStore.replaceProviderAddress(
                            id = contact.id,
                            providerId = provider.id,
                            packageName = packageName,
                            addressType = addressType,
                            address = address,
                        )
                    }
                    if (replaced) {
                        integratedRevision++
                        reconnectingIntegratedContact = null
                    } else {
                        Toast.makeText(
                            context,
                            context.getString(R.string.could_not_reconnect_conversation),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            },
            onDismiss = { reconnectingIntegratedContact = null },
        )
    }

    if (showAddPerson) {
        val shortcuts = remember(shortcutsRevision, integratedRevision) {
            val imported = integratedContacts.orEmpty()
                .flatMap(FavoriteIntegratedContact::endpoints)
                .filterIsInstance<IntegratedContactEndpoint.ConversationShortcut>()
                .map { launcherShortcutSelectionKey(it.userSerial, it.packageName, it.shortcutId) }
                .toSet()
            actions.recentConversationShortcuts(
                sendAutomatically = false,
                preferredMessagingPackage = null,
            ).filterNot { it.selectionKey in imported }
        }
        AddIntegratedContactDialog(
            shortcuts = shortcuts,
            addressProviders = integratedAddressProviders,
            callingApps = actionAppOptions.calling,
            actions = actions,
            onOpenContacts = {
                showAddPerson = false
                if (contactsPermissionGranted) {
                    actions.openContactsApp()
                } else {
                    onRequestContacts()
                }
            },
            onAdd = { shortcut, displayName ->
                scope.launch {
                    when (withContext(Dispatchers.IO) {
                        integratedStore.add(shortcut, displayName)
                    }) {
                        FavoriteIntegratedContactAddResult.ADDED -> {
                            integratedRevision++
                            showAddPerson = false
                        }
                        FavoriteIntegratedContactAddResult.DUPLICATE -> Toast.makeText(
                            context,
                            context.getString(R.string.favorite_already_added),
                            Toast.LENGTH_SHORT,
                        ).show()
                        FavoriteIntegratedContactAddResult.FAILED -> Toast.makeText(
                            context,
                            context.getString(R.string.could_not_add_favorite),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            },
            onAddAddress = { provider, addressType, address, displayName ->
                scope.launch {
                    val packageName = provider.installedPackageName
                    val result = if (packageName != null) {
                        withContext(Dispatchers.IO) {
                            integratedStore.addProviderAddress(
                                providerId = provider.id,
                                packageName = packageName,
                                addressType = addressType,
                                address = address,
                                displayName = displayName,
                            )
                        }
                    } else {
                        FavoriteIntegratedContactAddResult.FAILED
                    }
                    when (result) {
                        FavoriteIntegratedContactAddResult.ADDED -> {
                            integratedRevision++
                            showAddPerson = false
                        }
                        FavoriteIntegratedContactAddResult.DUPLICATE -> Toast.makeText(
                            context,
                            context.getString(R.string.favorite_already_added),
                            Toast.LENGTH_SHORT,
                        ).show()
                        FavoriteIntegratedContactAddResult.FAILED -> Toast.makeText(
                            context,
                            context.getString(R.string.could_not_add_favorite),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            },
            onAddCall = { callingApp, number, displayName ->
                scope.launch {
                    when (withContext(Dispatchers.IO) {
                        integratedStore.addCall(
                            packageName = callingApp?.packageName,
                            phoneNumber = number,
                            displayName = displayName,
                        )
                    }) {
                        FavoriteIntegratedContactAddResult.ADDED -> {
                            integratedRevision++
                            showAddPerson = false
                        }
                        FavoriteIntegratedContactAddResult.DUPLICATE -> Toast.makeText(
                            context,
                            context.getString(R.string.favorite_already_added),
                            Toast.LENGTH_SHORT,
                        ).show()
                        FavoriteIntegratedContactAddResult.FAILED -> Toast.makeText(
                            context,
                            context.getString(R.string.could_not_add_favorite),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            },
            onDismiss = { showAddPerson = false },
        )
    }
}

private fun SmartComposeRoutePreference.toContactAppRoute(): ContactAppRoute = when (this) {
    SmartComposeRoutePreference.Inherit -> ContactAppRoute.Inherit
    SmartComposeRoutePreference.SystemMessages -> ContactAppRoute.SystemDefault
    is SmartComposeRoutePreference.Integration -> ContactAppRoute.Package(target.packageName)
}

private data class PendingPhoneChoice(
    val contact: FavoriteAndroidContact,
    val phones: List<AndroidContactPhone>,
    val action: FavoriteContactAction,
)

private data class FavoriteActionAppOptions(
    val messaging: List<com.katoaapps.openminilaunch.features.messaging.MessagingProviderOption> =
        emptyList(),
    val calling: List<com.katoaapps.openminilaunch.features.contacts.CallingAppOption> = emptyList(),
    val installedApps: List<LauncherAppTarget> = emptyList(),
)
