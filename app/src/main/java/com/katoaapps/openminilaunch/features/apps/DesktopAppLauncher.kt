package com.katoaapps.openminilaunch.features.apps

import android.app.ActivityOptions
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.Toast
import androidx.annotation.RequiresApi
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.features.bubbles.AppBubbleLaunchResult
import com.katoaapps.openminilaunch.features.bubbles.AppBubbleManager
import com.katoaapps.openminilaunch.features.minkpad.MinkPadLauncherEntry
import com.katoaapps.openminilaunch.model.DesktopAppLaunchMode
import com.katoaapps.openminilaunch.model.DesktopWindowPlacement
import com.katoaapps.openminilaunch.model.LauncherAppTarget
import com.katoaapps.openminilaunch.model.LauncherTarget
import com.katoaapps.openminilaunch.model.launcherWindowWidthClass
import org.lsposed.hiddenapibypass.HiddenApiBypass
import java.util.concurrent.atomic.AtomicBoolean

/** Desktop-only presentation policy. Every unsuccessful special launch falls back exactly once. */
internal class DesktopAppLauncher(
    context: Context,
    private val appRepository: LauncherAppRepository,
    private val bubbleManager: AppBubbleManager,
) {
    private val appContext = context.applicationContext
    private val freeformLauncher = DesktopFreeformWindowLauncher(context, appRepository)

    fun supportsFreeformWindows(): Boolean = freeformLauncher.isSupported()

    fun updateUsableVerticalBounds(
        contentTopPixels: Int?,
        taskbarTopPixels: Int?,
    ) {
        freeformLauncher.updateUsableVerticalBounds(
            contentTopPixels = contentTopPixels,
            taskbarTopPixels = taskbarTopPixels,
        )
    }

    fun launch(
        target: LauncherTarget,
        mode: DesktopAppLaunchMode,
        placement: DesktopWindowPlacement,
        launchNormally: (LauncherTarget) -> Boolean,
    ): Boolean = launchDesktopTargetWithFallback(
        target = target,
        mode = mode,
        placement = placement,
        launchWindow = freeformLauncher::launch,
        launchBubble = { app, onPublicationRejected ->
            bubbleManager.launch(
                target = app,
                onPublicationRejected = onPublicationRejected,
                rejectionMessageRes = R.string.desktop_app_bubble_fallback_to_normal,
            )
        },
        launchNormally = launchNormally,
        onWindowFallback = { app ->
            toast(R.string.desktop_window_fallback_to_bubble, app.label)
        },
        onBubbleFallback = { app ->
            toast(R.string.desktop_app_bubble_fallback_to_normal, app.label)
        },
    )

    private fun toast(messageRes: Int, appLabel: String) {
        Toast.makeText(
            appContext,
            appContext.getString(messageRes, appLabel),
            Toast.LENGTH_SHORT,
        ).show()
    }
}

internal fun launchDesktopTargetWithFallback(
    target: LauncherTarget,
    mode: DesktopAppLaunchMode,
    placement: DesktopWindowPlacement,
    launchWindow: (LauncherAppTarget, DesktopWindowPlacement) -> Boolean,
    launchBubble: (LauncherAppTarget, onPublicationRejected: () -> Unit) -> AppBubbleLaunchResult,
    launchNormally: (LauncherTarget) -> Boolean,
    onWindowFallback: (LauncherAppTarget) -> Unit = {},
    onBubbleFallback: (LauncherAppTarget) -> Unit = {},
): Boolean {
    val app = target as? LauncherAppTarget ?: return launchNormally(target)

    val normalFallbackStarted = AtomicBoolean(false)
    fun launchNormallyOnce(): Boolean {
        if (!normalFallbackStarted.compareAndSet(false, true)) return true
        return launchNormally(target)
    }
    fun launchBubbleThenNormally(): Boolean {
        val result = launchBubble(app, ::launchNormallyOnce)
        if (result == AppBubbleLaunchResult.PUBLISHED) return true
        onBubbleFallback(app)
        return launchNormallyOnce()
    }

    return when (mode) {
        DesktopAppLaunchMode.WINDOW -> {
            if (launchWindow(app, placement)) {
                true
            } else {
                onWindowFallback(app)
                launchBubbleThenNormally()
            }
        }
        DesktopAppLaunchMode.APP_BUBBLE -> launchBubbleThenNormally()
        DesktopAppLaunchMode.FULL_SCREEN -> launchNormallyOnce()
    }
}

/**
 * Small, provenance-tracked adaptation of Taskbar's freeform launch path.
 *
 * Taskbar commit e2a00b9a3f3adda069059abb9aebcb8b4e18954f (Apache-2.0) checks the
 * platform freeform feature/global flag, requests windowing mode 5 through ActivityOptions, and
 * supplies centered launch bounds. OpenMink intentionally ports only that launch primitive: no
 * Taskbar overlay, service, taskbar UI, external-display mode, or boot behavior is included.
 */
private class DesktopFreeformWindowLauncher(
    context: Context,
    private val appRepository: LauncherAppRepository,
) {
    private val appContext = context.applicationContext
    private var hiddenActivityOptionsAvailable: Boolean? = null
    private var contentTopInWindowPixels: Int? = null
    private var taskbarTopInWindowPixels: Int? = null

    fun updateUsableVerticalBounds(
        contentTopPixels: Int?,
        taskbarTopPixels: Int?,
    ) {
        contentTopInWindowPixels = contentTopPixels
        taskbarTopInWindowPixels = taskbarTopPixels
    }

    fun isSupported(): Boolean = supportsDesktopFreeformWindows(
        apiLevel = Build.VERSION.SDK_INT,
        platformFeature = appContext.packageManager.hasSystemFeature(
            PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT,
        ),
        globalSettingEnabled = runCatching {
            Settings.Global.getInt(
                appContext.contentResolver,
                FREEFORM_SUPPORT_SETTING,
                0,
            ) != 0
        }.getOrDefault(false),
    )

    fun launch(
        target: LauncherAppTarget,
        placement: DesktopWindowPlacement,
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || !isSupported() || !target.isAvailable) {
            return false
        }
        if (target.selectionKey == MinkPadLauncherEntry.KEY) return false
        if (appRepository.explicitlyRejectsFreeformWindow(target)) {
            Log.i(LOG_TAG, "${target.packageName} explicitly rejects resizable windows")
            return false
        }
        val options = freeformActivityOptions(placement) ?: return false
        return appRepository.launch(target, options)
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun freeformActivityOptions(placement: DesktopWindowPlacement): Bundle? {
        if (!ensureHiddenActivityOptionsAccess()) return null
        return runCatching {
            ActivityOptions.makeBasic().apply {
                ActivityOptions::class.java
                    .getMethod(SET_LAUNCH_WINDOWING_MODE, Int::class.javaPrimitiveType)
                    .invoke(this, WINDOWING_MODE_FREEFORM)
                launchBounds = placementLaunchBounds(placement)
            }.toBundle()
        }.getOrElse { error ->
            Log.w(LOG_TAG, "Unable to create freeform ActivityOptions", error)
            null
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun ensureHiddenActivityOptionsAccess(): Boolean {
        hiddenActivityOptionsAvailable?.let { return it }
        return runCatching {
            HiddenApiBypass.addHiddenApiExemptions(ACTIVITY_OPTIONS_DESCRIPTOR)
            true
        }.getOrElse { error ->
            Log.w(LOG_TAG, "Unable to access freeform ActivityOptions", error)
            false
        }.also { hiddenActivityOptionsAvailable = it }
    }

    private fun placementLaunchBounds(placement: DesktopWindowPlacement): Rect {
        val geometry = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            currentDisplayGeometry()
        } else {
            @Suppress("DEPRECATION")
            appContext.resources.displayMetrics.let { metrics ->
                DesktopDisplayGeometry(
                    bounds = Rect(0, 0, metrics.widthPixels, metrics.heightPixels),
                    systemTopInsetPixels = 0,
                    systemBottomInsetPixels = 0,
                )
            }
        }
        val widthClass = launcherWindowWidthClass(
            appContext.resources.configuration.smallestScreenWidthDp.toFloat(),
        )
        val chromeInsets = desktopWindowChromeInsets(
            displayHeightPixels = geometry.bounds.height(),
            contentTopInWindowPixels = contentTopInWindowPixels,
            taskbarTopInWindowPixels = taskbarTopInWindowPixels,
            density = appContext.resources.displayMetrics.density,
            systemTopInsetPixels = geometry.systemTopInsetPixels,
            systemBottomInsetPixels = geometry.systemBottomInsetPixels,
        )
        val bounds = desktopWindowBounds(
            displayBounds = DesktopWindowBounds(
                geometry.bounds.left,
                geometry.bounds.top,
                geometry.bounds.right,
                geometry.bounds.bottom,
            ),
            widthClass = widthClass,
            requestedPlacement = placement,
            reservedTopPixels = chromeInsets.top,
            reservedBottomPixels = chromeInsets.bottom,
        )
        return Rect(bounds.left, bounds.top, bounds.right, bounds.bottom)
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun currentDisplayGeometry(): DesktopDisplayGeometry {
        val metrics = appContext.getSystemService(WindowManager::class.java).currentWindowMetrics
        val systemInsets = metrics.windowInsets.getInsetsIgnoringVisibility(
            WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
        )
        return DesktopDisplayGeometry(
            bounds = metrics.bounds,
            systemTopInsetPixels = systemInsets.top,
            systemBottomInsetPixels = systemInsets.bottom,
        )
    }

    private companion object {
        const val FREEFORM_SUPPORT_SETTING = "enable_freeform_support"
        const val ACTIVITY_OPTIONS_DESCRIPTOR = "Landroid/app/ActivityOptions;"
        const val SET_LAUNCH_WINDOWING_MODE = "setLaunchWindowingMode"
        const val WINDOWING_MODE_FREEFORM = 5
        const val LOG_TAG = "DesktopFreeform"
    }
}

private data class DesktopDisplayGeometry(
    val bounds: Rect,
    val systemTopInsetPixels: Int,
    val systemBottomInsetPixels: Int,
)

internal fun supportsDesktopFreeformWindows(
    apiLevel: Int,
    platformFeature: Boolean,
    globalSettingEnabled: Boolean,
): Boolean = apiLevel >= Build.VERSION_CODES.Q && (platformFeature || globalSettingEnabled)
