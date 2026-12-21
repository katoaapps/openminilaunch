package com.katoaapps.openminilaunch.features.apps

import android.content.Context
import com.katoaapps.openminilaunch.model.DesktopAppLaunchMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Installation-local, one-time guidance for the current freeform capability state. */
internal class DesktopFreeformGuidanceState(context: Context) {
    private val preferences = context.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )
    private val mutableRequest = MutableStateFlow<DesktopFreeformStatus?>(null)
    val request = mutableRequest.asStateFlow()

    fun request(status: DesktopFreeformStatus): Boolean {
        val key = status.guidancePreferenceKey() ?: return false
        if (!preferences.getBoolean(key, false)) {
            mutableRequest.value = status
            return true
        }
        return false
    }

    fun dismiss() {
        val status = mutableRequest.value ?: return
        status.guidancePreferenceKey()?.let { key ->
            preferences.edit().putBoolean(key, true).apply()
        }
        mutableRequest.value = null
    }

    fun cancel() {
        mutableRequest.value = null
    }

    private companion object {
        const val PREFERENCES_NAME = "desktop_freeform_guidance"
    }
}

internal fun DesktopFreeformStatus.guidancePreferenceKey(): String? = when (capability) {
    DesktopFreeformCapability.READY -> null
    DesktopFreeformCapability.SETUP_REQUIRED -> when (setupStep) {
        DesktopFreeformSetupStep.REVEAL_DEVELOPER_OPTIONS ->
            "desktop_window_guidance_v4_reveal_developer_options_seen"
        DesktopFreeformSetupStep.ENABLE_FREEFORM_WINDOWS ->
            "desktop_window_guidance_v4_enable_freeform_windows_seen"
        null -> "desktop_window_guidance_v4_setup_required_seen"
    }
    DesktopFreeformCapability.UNAVAILABLE ->
        "desktop_window_guidance_v5_unavailable_seen"
}

internal enum class DesktopFreeformGuidanceDestination {
    LAUNCHER_SETTINGS,
    SYSTEM_SETTINGS,
}

internal fun DesktopFreeformStatus.guidanceDestination(): DesktopFreeformGuidanceDestination =
    when (capability) {
        DesktopFreeformCapability.SETUP_REQUIRED ->
            DesktopFreeformGuidanceDestination.SYSTEM_SETTINGS
        DesktopFreeformCapability.READY,
        DesktopFreeformCapability.UNAVAILABLE,
        -> DesktopFreeformGuidanceDestination.LAUNCHER_SETTINGS
    }

internal fun DesktopFreeformStatus.guidanceContinuationMode(): DesktopAppLaunchMode? =
    DesktopAppLaunchMode.APP_BUBBLE.takeIf {
        capability == DesktopFreeformCapability.UNAVAILABLE
    }
