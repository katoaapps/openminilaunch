package com.katoaapps.openminilaunch.ui.launcher.home

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.katoaapps.openminilaunch.data.LauncherStore
import com.katoaapps.openminilaunch.features.apps.DesktopLaunchCanvas
import com.katoaapps.openminilaunch.features.apps.DesktopPanelBoundsKind
import com.katoaapps.openminilaunch.features.apps.desktopLaunchCanvas
import com.katoaapps.openminilaunch.model.AppGridSlot
import com.katoaapps.openminilaunch.model.Screen
import com.katoaapps.openminilaunch.platform.DeviceActions
import com.katoaapps.openminilaunch.ui.apps.DesktopFreeformGuidanceDialog
import com.katoaapps.openminilaunch.ui.launcher.MinkWorkspaceActivity
import com.katoaapps.openminilaunch.ui.theme.MinkLauncherTheme
import com.katoaapps.openminilaunch.ui.settings.SettingsDestination
import com.katoaapps.openminilaunch.ui.magic.collapseLauncherMagicBoxSessionIfPresent
import com.katoaapps.openminilaunch.ui.widgets.WidgetHostActivity
import com.katoaapps.openminilaunch.ui.widgets.WidgetHostListeningHandoff
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Shared host for one permission-free, Recents-excluded Desktop panel task. */
abstract class DesktopPanelActivity : WidgetHostActivity() {
    protected abstract val destinationWireName: String

    private val destination: DesktopPanelDestination
        get() = checkNotNull(desktopPanelDestination(destinationWireName))

    private val sessionOwner = Any()
    private lateinit var panelActions: DeviceActions
    private var panelRequest by mutableStateOf<DesktopPanelRequest?>(null)
    private var activityStarted = false
    private var widgetHostListening = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val request = requestedDesktopPanel(intent, destination)
        if (request == null) {
            finishAndRemoveTask()
            return
        }
        panelRequest = request
        val store = LauncherStore.get(this)
        panelActions = DeviceActions(this).also { actions ->
            actions.useDesktopLaunchCanvas(request.launchCanvas)
        }
        DesktopPanelSession.attach(
            owner = sessionOwner,
            destination = request.destination,
            slot = request.slot,
            close = ::finishAndRemoveTask,
        )
        setContent {
            MinkLauncherTheme(store) {
                panelRequest?.let { currentRequest ->
                    DesktopPanelContent(
                        request = currentRequest,
                        store = store,
                        actions = panelActions,
                        onClose = ::finishAndRemoveTask,
                    )
                }
                DesktopFreeformGuidanceDialog(
                    actions = panelActions,
                    openLauncherSettings = {
                        startActivity(
                            MinkWorkspaceActivity.intent(
                                context = this@DesktopPanelActivity,
                                screen = Screen.SETTINGS,
                                settingsDestination = SettingsDestination.LAUNCHER,
                            ),
                        )
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val request = requestedDesktopPanel(intent, destination)
        if (request == null) {
            finishAndRemoveTask()
            return
        }
        panelActions.useDesktopLaunchCanvas(request.launchCanvas)
        panelRequest = request
        DesktopPanelSession.update(
            owner = sessionOwner,
            destination = request.destination,
            slot = request.slot,
        )
        updateWidgetHostListening()
    }

    override fun onStart() {
        super.onStart()
        activityStarted = true
        updateWidgetHostListening()
    }

    override fun onStop() {
        activityStarted = false
        updateWidgetHostListening()
        super.onStop()
    }

    override fun onDestroy() {
        if (widgetHostListening) {
            runCatching { appWidgetHost.stopListening() }
            widgetHostListening = false
        }
        WidgetHostListeningHandoff.releasePanel(sessionOwner)
        if (isFinishing && destination == DesktopPanelDestination.MAGIC_BOX) {
            collapseLauncherMagicBoxSessionIfPresent()
        }
        DesktopPanelSession.detach(sessionOwner)
        super.onDestroy()
    }

    private fun updateWidgetHostListening() {
        val shouldListen = activityStarted &&
            panelRequest?.destination == DesktopPanelDestination.WIDGETS
        if (shouldListen == widgetHostListening) return
        if (shouldListen) {
            if (!WidgetHostListeningHandoff.acquirePanel(sessionOwner)) return
            widgetHostListening = runCatching { appWidgetHost.startListening() }.isSuccess
            if (!widgetHostListening) {
                WidgetHostListeningHandoff.releasePanel(sessionOwner)
            }
        } else {
            runCatching { appWidgetHost.stopListening() }
            widgetHostListening = false
            WidgetHostListeningHandoff.releasePanel(sessionOwner)
        }
    }

    companion object {
        private const val EXTRA_DESTINATION = "desktop_panel_destination"
        private const val EXTRA_SLOT = "desktop_panel_slot"
        private const val EXTRA_DOCK_SLOT_MODE = "desktop_dock_slot_mode"

        fun allAppsIntent(context: Context): Intent = intentFor(
            context = context,
            destination = DesktopPanelDestination.ALL_APPS,
            activityClass = DesktopAllAppsPanelActivity::class.java,
        )

        fun widgetsIntent(context: Context): Intent = intentFor(
            context = context,
            destination = DesktopPanelDestination.WIDGETS,
            activityClass = DesktopWidgetsPanelActivity::class.java,
        )

        fun magicBoxIntent(context: Context): Intent = intentFor(
            context = context,
            destination = DesktopPanelDestination.MAGIC_BOX,
            activityClass = DesktopMagicBoxPanelActivity::class.java,
        )

        fun conversationsIntent(context: Context): Intent = intentFor(
            context = context,
            destination = DesktopPanelDestination.CONVERSATIONS,
            activityClass = DesktopConversationsPanelActivity::class.java,
        )

        internal fun folderIntent(
            context: Context,
            slot: AppGridSlot,
            mode: DesktopDockSlotPanelMode = DesktopDockSlotPanelMode.CONTENT,
        ): Intent =
            intentFor(
                context = context,
                destination = DesktopPanelDestination.FOLDER,
                activityClass = DesktopFolderPanelActivity::class.java,
            ).apply {
                putExtra(EXTRA_SLOT, slot.name)
                putExtra(EXTRA_DOCK_SLOT_MODE, mode.name)
            }

        private fun intentFor(
            context: Context,
            destination: DesktopPanelDestination,
            activityClass: Class<out DesktopPanelActivity>,
        ): Intent = Intent(context, activityClass).apply {
            action = Intent.ACTION_VIEW
            data = Uri.Builder()
                .scheme("mink-desktop-panel")
                .authority(destination.wireName)
                .build()
            putExtra(EXTRA_DESTINATION, destination.wireName)
        }

        internal fun requestedDesktopPanelSlot(intent: Intent?): AppGridSlot? =
            desktopPanelSlot(intent?.getStringExtra(EXTRA_SLOT))

        internal fun requestedDesktopPanelDestination(intent: Intent?): DesktopPanelDestination? =
            desktopPanelDestination(intent?.getStringExtra(EXTRA_DESTINATION))

        internal fun requestedDesktopDockSlotPanelMode(
            intent: Intent?,
        ): DesktopDockSlotPanelMode = desktopDockSlotPanelMode(
            intent?.getStringExtra(EXTRA_DOCK_SLOT_MODE),
        ) ?: DesktopDockSlotPanelMode.CONTENT

        private fun requestedDesktopPanel(
            intent: Intent?,
            expectedDestination: DesktopPanelDestination,
        ): DesktopPanelRequest? {
            val destination = requestedDesktopPanelDestination(intent) ?: return null
            if (destination != expectedDestination) return null
            val launchCanvas = desktopLaunchCanvas(intent) ?: return null
            val slot = when (destination) {
                DesktopPanelDestination.FOLDER -> requestedDesktopPanelSlot(intent) ?: return null
                DesktopPanelDestination.ALL_APPS,
                DesktopPanelDestination.WIDGETS,
                DesktopPanelDestination.MAGIC_BOX,
                DesktopPanelDestination.CONVERSATIONS,
                -> null
            }
            val dockSlotMode = if (destination == DesktopPanelDestination.FOLDER) {
                requestedDesktopDockSlotPanelMode(intent)
            } else {
                DesktopDockSlotPanelMode.CONTENT
            }
            return DesktopPanelRequest(
                destination = destination,
                slot = slot,
                launchCanvas = launchCanvas,
                dockSlotMode = dockSlotMode,
            )
        }
    }
}

class DesktopFolderPanelActivity : DesktopPanelActivity() {
    override val destinationWireName = DesktopPanelDestination.FOLDER.wireName
}

class DesktopAllAppsPanelActivity : DesktopPanelActivity() {
    override val destinationWireName = DesktopPanelDestination.ALL_APPS.wireName
}

class DesktopWidgetsPanelActivity : DesktopPanelActivity() {
    override val destinationWireName = DesktopPanelDestination.WIDGETS.wireName
}

class DesktopMagicBoxPanelActivity : DesktopPanelActivity() {
    override val destinationWireName = DesktopPanelDestination.MAGIC_BOX.wireName
}

class DesktopConversationsPanelActivity : DesktopPanelActivity() {
    override val destinationWireName = DesktopPanelDestination.CONVERSATIONS.wireName
}

internal enum class DesktopPanelDestination(
    val wireName: String,
    val boundsKind: DesktopPanelBoundsKind,
) {
    FOLDER("folder", DesktopPanelBoundsKind.FOLDER),
    ALL_APPS("all_apps", DesktopPanelBoundsKind.ALL_APPS),
    WIDGETS("widgets", DesktopPanelBoundsKind.WIDGETS),
    MAGIC_BOX("magic_box", DesktopPanelBoundsKind.MAGIC_BOX),
    CONVERSATIONS("conversations", DesktopPanelBoundsKind.CONVERSATIONS),
}

internal object DesktopPanelSession {
    private data class ActivePanel(
        val owner: Any,
        val destination: DesktopPanelDestination,
        val slot: AppGridSlot?,
        val close: () -> Unit,
    )

    private val activePanels = mutableMapOf<Any, ActivePanel>()
    private val mutableActiveSelections = MutableStateFlow<Set<DesktopPanelSelection>>(emptySet())
    val activeSelections = mutableActiveSelections.asStateFlow()

    fun attach(
        owner: Any,
        destination: DesktopPanelDestination,
        slot: AppGridSlot?,
        close: () -> Unit,
    ) {
        activePanels.entries.removeAll { (existingOwner, panel) ->
            existingOwner !== owner && panel.destination == destination
        }
        activePanels[owner] = ActivePanel(owner, destination, slot, close)
        publishSelections()
    }

    fun update(
        owner: Any,
        destination: DesktopPanelDestination,
        slot: AppGridSlot?,
    ) {
        val active = activePanels[owner]?.takeIf { panel -> panel.owner === owner } ?: return
        activePanels[owner] = active.copy(destination = destination, slot = slot)
        publishSelections()
    }

    fun detach(owner: Any) {
        if (activePanels.remove(owner) != null) publishSelections()
    }

    fun closeIfActive(
        destination: DesktopPanelDestination,
        slot: AppGridSlot? = null,
    ): Boolean {
        val active = activePanels.values.firstOrNull { panel ->
            panel.destination == destination && (slot == null || panel.slot == slot)
        } ?: return false
        active.close()
        return true
    }

    private fun publishSelections() {
        mutableActiveSelections.value = activePanels.values
            .mapTo(linkedSetOf()) { panel ->
                DesktopPanelSelection(panel.destination, panel.slot)
            }
    }
}

internal data class DesktopPanelSelection(
    val destination: DesktopPanelDestination,
    val slot: AppGridSlot?,
)

internal data class DesktopPanelRequest(
    val destination: DesktopPanelDestination,
    val slot: AppGridSlot?,
    val launchCanvas: DesktopLaunchCanvas,
    val dockSlotMode: DesktopDockSlotPanelMode = DesktopDockSlotPanelMode.CONTENT,
)

internal enum class DesktopDockSlotPanelMode {
    CONTENT,
    EDIT,
}

internal fun desktopPanelSlot(slotName: String?): AppGridSlot? =
    AppGridSlot.values().firstOrNull { slot -> slot.name == slotName }

internal fun desktopPanelDestination(wireName: String?): DesktopPanelDestination? =
    DesktopPanelDestination.entries.firstOrNull { destination -> destination.wireName == wireName }

internal fun desktopDockSlotPanelMode(modeName: String?): DesktopDockSlotPanelMode? =
    DesktopDockSlotPanelMode.entries.firstOrNull { mode -> mode.name == modeName }
