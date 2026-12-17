package com.katoaapps.openminilaunch.ui.conversations

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.contacts.FavoriteAndroidContactsRepository
import com.katoaapps.openminilaunch.features.contacts.AndroidFavoriteMessagingContactSnapshot
import com.katoaapps.openminilaunch.features.contacts.FavoriteAndroidContactsLoadResult
import com.katoaapps.openminilaunch.features.contacts.FavoriteContactRouteStore
import com.katoaapps.openminilaunch.features.contacts.FavoriteContactCatalog
import com.katoaapps.openminilaunch.features.demo.DemoFavoriteData
import com.katoaapps.openminilaunch.model.FavoriteContact
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContact
import com.katoaapps.openminilaunch.platform.DeviceActions
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Loads the mixed favorite catalog used to match notification conversations. */
@Composable
internal fun rememberOrderedConversationFavorites(
    store: LauncherStore,
    refreshKey: Any?,
    actions: DeviceActions? = null,
): List<FavoriteContact> {
    if (store.demoModeEnabled) {
        return remember(store.demoScenario) { DemoFavoriteData.contacts(store.demoScenario) }
    }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeRevision by remember { mutableIntStateOf(0) }
    var favorites by remember { mutableStateOf<List<FavoriteContact>>(emptyList()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeRevision++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val locale = context.resources.configuration.locales[0] ?: Locale.getDefault()
    val routeStore = remember(context) { FavoriteContactRouteStore(context.applicationContext) }
    LaunchedEffect(refreshKey, resumeRevision, locale) {
        val loadedFavorites = withContext(Dispatchers.IO) {
            val androidContacts = FavoriteAndroidContactsRepository(context).use { repository ->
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
            }
            val integratedContacts = store.favoriteIntegratedContactStore.contacts()
            store.favoriteContactOrderStore.applyTo(
                FavoriteContactCatalog.combine(androidContacts, integratedContacts, locale),
            )
        }
        favorites = if (actions == null) {
            loadedFavorites
        } else {
            loadedFavorites.map { contact ->
                if (contact is FavoriteIntegratedContact) {
                    actions.presentedIntegratedContact(contact)
                } else {
                    contact
                }
            }
        }
    }

    return favorites
}
