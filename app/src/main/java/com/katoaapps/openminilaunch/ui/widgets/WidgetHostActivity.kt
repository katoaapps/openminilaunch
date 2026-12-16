package com.katoaapps.openminilaunch.ui.widgets

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.content.Intent
import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity

private const val REQUEST_CONFIGURE_APP_WIDGET = 0x4D4B
private const val STATE_CONFIGURING_WIDGET_ID = "configuring_widget_id"
private const val STATE_WIDGET_RESULT_ID = "widget_result_id"
private const val STATE_WIDGET_RESULT_OK = "widget_result_ok"

/**
 * Shared Activity contract for launcher surfaces that display and configure the same widget host.
 * Listening remains owned by each concrete Activity because Home delays it until startup settles,
 * while the Desktop panel only needs it while its Widgets destination is visible.
 */
abstract class WidgetHostActivity : FragmentActivity() {
    private var configuringWidgetId: Int? = null
    internal var widgetConfigurationResult by mutableStateOf<Pair<Int, Boolean>?>(null)
        private set

    internal val appWidgetHost by lazy {
        InteractiveAppWidgetHost(this, MINK_WIDGET_HOST_ID)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configuringWidgetId = savedInstanceState
            ?.takeIf { state -> state.containsKey(STATE_CONFIGURING_WIDGET_ID) }
            ?.getInt(STATE_CONFIGURING_WIDGET_ID)
        widgetConfigurationResult = savedInstanceState
            ?.takeIf { state -> state.containsKey(STATE_WIDGET_RESULT_ID) }
            ?.let { state ->
                state.getInt(STATE_WIDGET_RESULT_ID) to
                    state.getBoolean(STATE_WIDGET_RESULT_OK)
            }
    }

    internal fun configureAppWidget(
        host: AppWidgetHost,
        appWidgetId: Int,
    ): Boolean {
        configuringWidgetId = appWidgetId
        widgetConfigurationResult = null
        return runCatching {
            host.startAppWidgetConfigureActivityForResult(
                this,
                appWidgetId,
                0,
                REQUEST_CONFIGURE_APP_WIDGET,
                null,
            )
        }.onFailure {
            configuringWidgetId = null
        }.isSuccess
    }

    internal fun consumeWidgetConfigurationResult(appWidgetId: Int): Boolean? {
        val (resultId, configured) = widgetConfigurationResult ?: return null
        if (resultId != appWidgetId) return null
        widgetConfigurationResult = null
        return configured
    }

    override fun onSaveInstanceState(outState: Bundle) {
        configuringWidgetId?.let { appWidgetId ->
            outState.putInt(STATE_CONFIGURING_WIDGET_ID, appWidgetId)
        }
        widgetConfigurationResult?.let { (appWidgetId, configured) ->
            outState.putInt(STATE_WIDGET_RESULT_ID, appWidgetId)
            outState.putBoolean(STATE_WIDGET_RESULT_OK, configured)
        }
        super.onSaveInstanceState(outState)
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CONFIGURE_APP_WIDGET) {
            configuringWidgetId?.let { appWidgetId ->
                widgetConfigurationResult = appWidgetId to (resultCode == Activity.RESULT_OK)
            }
            configuringWidgetId = null
        }
    }
}

/**
 * Android tracks widget-host callbacks by package and host ID, so two Activity-owned hosts cannot
 * listen concurrently to the same saved widget IDs. Hand listening from Home to the Desktop Widget
 * panel in a defined order, then restore Home when the panel leaves.
 */
internal object WidgetHostListeningHandoff {
    private var homeOwner: Any? = null
    private var setHomeSuppressed: ((Boolean) -> Unit)? = null
    private var panelOwner: Any? = null

    fun attachHome(
        owner: Any,
        onSuppressionChanged: (Boolean) -> Unit,
    ) {
        homeOwner = owner
        setHomeSuppressed = onSuppressionChanged
        onSuppressionChanged(panelOwner != null)
    }

    fun detachHome(owner: Any) {
        if (homeOwner !== owner) return
        homeOwner = null
        setHomeSuppressed = null
    }

    fun acquirePanel(owner: Any): Boolean {
        if (panelOwner === owner) return true
        if (panelOwner != null) return false
        setHomeSuppressed?.invoke(true)
        panelOwner = owner
        return true
    }

    fun releasePanel(owner: Any) {
        if (panelOwner !== owner) return
        panelOwner = null
        setHomeSuppressed?.invoke(false)
    }
}
