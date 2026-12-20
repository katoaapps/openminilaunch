package com.katoaapps.openminilaunch.features.apps

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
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
import com.katoaapps.openminilaunch.model.LauncherActionTarget
import com.katoaapps.openminilaunch.model.LauncherAppTarget
import com.katoaapps.openminilaunch.model.LauncherTarget
import com.katoaapps.openminilaunch.model.LauncherWindowWidthClass
import com.katoaapps.openminilaunch.model.launcherWindowWidthClass
import kotlinx.coroutines.flow.StateFlow
import org.lsposed.hiddenapibypass.HiddenApiBypass
import java.util.concurrent.atomic.AtomicBoolean

/** Desktop-only presentation policy. Every unsuccessful special launch falls back exactly once. */
internal class DesktopAppLauncher(
    context: Context,
    private val appRepository: LauncherAppRepository,
    private val bubbleManager: AppBubbleManager,
    launchCanvasOverride: DesktopLaunchCanvas? = null,
) {
    private val appContext = context.applicationContext
    private val freeformGuidance = DesktopFreeformGuidanceState(appContext)
    private var pendingGuidedLaunch: PendingGuidedLaunch? = null
    private val freeformLauncher = DesktopFreeformWindowLauncher(
        context = context,
        appRepository = appRepository,
        launchCanvasOverride = launchCanvasOverride,
    )

    fun freeformStatus(): DesktopFreeformStatus = freeformLauncher.status()

    val freeformGuidanceRequest: StateFlow<DesktopFreeformStatus?> =
        freeformGuidance.request

    fun dismissFreeformGuidance() {
        pendingGuidedLaunch = null
        freeformGuidance.dismiss()
    }

    fun cancelFreeformGuidance() {
        pendingGuidedLaunch = null
        freeformGuidance.cancel()
    }

    fun continueFreeformGuidance(): Boolean {
        val pending = pendingGuidedLaunch
        pendingGuidedLaunch = null
        freeformGuidance.dismiss()
        return pending?.let { request ->
            launchWithFallback(
                target = request.target,
                mode = DesktopAppLaunchMode.APP_BUBBLE,
                placement = request.placement,
                launchNormally = request.launchNormally,
            )
        } ?: false
    }

    fun supportsFreeformWindows(): Boolean =
        freeformStatus().capability == DesktopFreeformCapability.READY

    fun updateUsableVerticalBounds(
        contentTopPixels: Int?,
        taskbarTopPixels: Int?,
    ) {
        freeformLauncher.updateUsableVerticalBounds(
            contentTopPixels = contentTopPixels,
            taskbarTopPixels = taskbarTopPixels,
        )
    }

    fun setLaunchCanvasOverride(launchCanvas: DesktopLaunchCanvas) {
        freeformLauncher.setLaunchCanvasOverride(launchCanvas)
    }

    fun launchPanel(
        intent: Intent,
        boundsKind: DesktopPanelBoundsKind,
    ): Boolean {
        val status = freeformStatus()
        if (status.capability != DesktopFreeformCapability.READY) return false
        return freeformLauncher.launchPanel(intent, boundsKind)
    }

    fun launch(
        target: LauncherTarget,
        mode: DesktopAppLaunchMode,
        placement: DesktopWindowPlacement,
        launchNormally: (LauncherTarget) -> Boolean,
    ): Boolean {
        val status = freeformStatus()
        val guidanceRequested = shouldRequestDesktopFreeformGuidance(target, status) &&
            freeformGuidance.request(status)
        if (shouldHoldDesktopLaunchForGuidance(guidanceRequested)) {
            // Keep the first guided launch behind the prompt regardless of its presentation mode.
            // Otherwise an installed app can publish an App Bubble over the dialog while a
            // launcher-owned action can hide it behind a fullscreen Activity. After the user
            // acknowledges the guidance, the next tap follows the established launch route.
            pendingGuidedLaunch = PendingGuidedLaunch(
                target = target,
                placement = placement,
                launchNormally = launchNormally,
            ).takeIf {
                status.guidanceContinuationMode() != null
            }
            return true
        }
        return launchWithFallback(
            target = target,
            mode = mode,
            placement = placement,
            launchNormally = launchNormally,
        )
    }

    private fun launchWithFallback(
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

private data class PendingGuidedLaunch(
    val target: LauncherTarget,
    val placement: DesktopWindowPlacement,
    val launchNormally: (LauncherTarget) -> Boolean,
)

internal fun shouldRequestDesktopFreeformGuidance(
    target: LauncherTarget,
    status: DesktopFreeformStatus,
): Boolean = (target is LauncherAppTarget || target is LauncherActionTarget) &&
    status.capability != DesktopFreeformCapability.READY

internal fun shouldHoldDesktopLaunchForGuidance(guidanceRequested: Boolean): Boolean =
    guidanceRequested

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
    launchCanvasOverride: DesktopLaunchCanvas?,
) {
    // Keep the visual source context. Application-scoped WindowManager/resources can follow the
    // most recently resumed Activity in this process, which means an already-open compact panel can
    // accidentally become the geometry source for the next panel. MainActivity's context remains
    // tied to Desktop Home; panel Activities use the immutable Home canvas supplied in their intent.
    private val launchContext = context
    private val appContext = context.applicationContext
    private var hiddenActivityOptionsAvailable: Boolean? = null
    private var contentTopInWindowPixels: Int? = null
    private var taskbarTopInWindowPixels: Int? = null
    private var launchCanvasOverride: DesktopLaunchCanvas? = launchCanvasOverride

    fun updateUsableVerticalBounds(
        contentTopPixels: Int?,
        taskbarTopPixels: Int?,
    ) {
        contentTopInWindowPixels = contentTopPixels
        taskbarTopInWindowPixels = taskbarTopPixels
    }

    fun setLaunchCanvasOverride(launchCanvas: DesktopLaunchCanvas) {
        launchCanvasOverride = launchCanvas
    }

    fun status(): DesktopFreeformStatus = desktopFreeformStatus(
        apiLevel = Build.VERSION.SDK_INT,
        platformFeature = appContext.packageManager.hasSystemFeature(
            PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT,
        ),
        globalSettingValue = runCatching {
            Settings.Global.getString(
                appContext.contentResolver,
                FREEFORM_SUPPORT_SETTING,
            )?.toIntOrNull()?.let { it != 0 }
        }.getOrNull(),
        developerOptionsAvailable = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
            .resolveActivity(appContext.packageManager) != null,
        developerOptionsEnabled = runCatching {
            Settings.Global.getInt(
                appContext.contentResolver,
                Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
                0,
            ) != 0
        }.getOrDefault(false),
    )

    fun isSupported(): Boolean = status().capability == DesktopFreeformCapability.READY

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
        val options = freeformActivityOptions(placementLaunchBounds(placement)) ?: return false
        return appRepository.launch(target, options)
    }

    fun launchPanel(
        intent: Intent,
        boundsKind: DesktopPanelBoundsKind,
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || !isSupported()) return false
        val launchCanvas = resolvedLaunchCanvas()
        val options = freeformActivityOptions(
            desktopPanelBounds(launchCanvas, boundsKind).toAndroidRect(),
        ) ?: return false
        return runCatching {
            launchContext.startActivity(
                Intent(intent)
                    .putDesktopLaunchCanvas(launchCanvas)
                    .addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP,
                    ),
                options,
            )
            true
        }.onFailure { error ->
            Log.w(LOG_TAG, "Unable to open Desktop panel", error)
        }.getOrDefault(false)
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun freeformActivityOptions(bounds: Rect): Bundle? {
        if (!ensureHiddenActivityOptionsAccess()) return null
        return runCatching {
            ActivityOptions.makeBasic().apply {
                ActivityOptions::class.java
                    .getMethod(SET_LAUNCH_WINDOWING_MODE, Int::class.javaPrimitiveType)
                    .invoke(this, WINDOWING_MODE_FREEFORM)
                launchBounds = bounds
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
        val launchCanvas = launchCanvasOverride ?: resolvedLaunchCanvas()
        val bounds = desktopWindowBounds(launchCanvas, placement)
        return bounds.toAndroidRect()
    }

    private fun resolvedLaunchCanvas(): DesktopLaunchCanvas {
        val geometry = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            currentDisplayGeometry()
        } else {
            @Suppress("DEPRECATION")
            launchContext.resources.displayMetrics.let { metrics ->
                DesktopDisplayGeometry(
                    bounds = Rect(0, 0, metrics.widthPixels, metrics.heightPixels),
                    systemTopInsetPixels = 0,
                    systemBottomInsetPixels = 0,
                )
            }
        }
        val chromeInsets = desktopWindowChromeInsets(
            displayHeightPixels = geometry.bounds.height(),
            contentTopInWindowPixels = contentTopInWindowPixels,
            taskbarTopInWindowPixels = taskbarTopInWindowPixels,
            density = launchContext.resources.displayMetrics.density,
            systemTopInsetPixels = geometry.systemTopInsetPixels,
            systemBottomInsetPixels = geometry.systemBottomInsetPixels,
        )
        return DesktopLaunchCanvas(
            displayBounds = DesktopWindowBounds(
                geometry.bounds.left,
                geometry.bounds.top,
                geometry.bounds.right,
                geometry.bounds.bottom,
            ),
            widthClass = launcherWindowWidthClass(
                launchContext.resources.configuration.smallestScreenWidthDp.toFloat(),
            ),
            chromeInsets = chromeInsets,
            density = launchContext.resources.displayMetrics.density,
        )
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun currentDisplayGeometry(): DesktopDisplayGeometry {
        val metrics = launchContext.getSystemService(WindowManager::class.java).currentWindowMetrics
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

private fun DesktopWindowBounds.toAndroidRect(): Rect = Rect(left, top, right, bottom)

private data class DesktopDisplayGeometry(
    val bounds: Rect,
    val systemTopInsetPixels: Int,
    val systemBottomInsetPixels: Int,
)

private fun Intent.putDesktopLaunchCanvas(launchCanvas: DesktopLaunchCanvas): Intent = apply {
    putExtra(EXTRA_CANVAS_LEFT, launchCanvas.displayBounds.left)
    putExtra(EXTRA_CANVAS_TOP, launchCanvas.displayBounds.top)
    putExtra(EXTRA_CANVAS_RIGHT, launchCanvas.displayBounds.right)
    putExtra(EXTRA_CANVAS_BOTTOM, launchCanvas.displayBounds.bottom)
    putExtra(EXTRA_CANVAS_WIDTH_CLASS, launchCanvas.widthClass.name)
    putExtra(EXTRA_CANVAS_CHROME_TOP, launchCanvas.chromeInsets.top)
    putExtra(EXTRA_CANVAS_CHROME_BOTTOM, launchCanvas.chromeInsets.bottom)
    putExtra(EXTRA_CANVAS_DENSITY, launchCanvas.density)
}

internal fun desktopLaunchCanvas(intent: Intent?): DesktopLaunchCanvas? {
    intent ?: return null
    val requiredIntExtras = listOf(
        EXTRA_CANVAS_LEFT,
        EXTRA_CANVAS_TOP,
        EXTRA_CANVAS_RIGHT,
        EXTRA_CANVAS_BOTTOM,
        EXTRA_CANVAS_CHROME_TOP,
        EXTRA_CANVAS_CHROME_BOTTOM,
    )
    if (requiredIntExtras.any { extra -> !intent.hasExtra(extra) }) return null
    val bounds = DesktopWindowBounds(
        left = intent.getIntExtra(EXTRA_CANVAS_LEFT, 0),
        top = intent.getIntExtra(EXTRA_CANVAS_TOP, 0),
        right = intent.getIntExtra(EXTRA_CANVAS_RIGHT, 0),
        bottom = intent.getIntExtra(EXTRA_CANVAS_BOTTOM, 0),
    )
    if (bounds.right <= bounds.left || bounds.bottom <= bounds.top) return null
    val widthClass = intent.getStringExtra(EXTRA_CANVAS_WIDTH_CLASS)
        ?.let { name ->
            runCatching { LauncherWindowWidthClass.valueOf(name) }.getOrNull()
        }
        ?: return null
    val density = intent.getFloatExtra(EXTRA_CANVAS_DENSITY, Float.NaN)
    if (!density.isFinite() || density <= 0f) return null
    return DesktopLaunchCanvas(
        displayBounds = bounds,
        widthClass = widthClass,
        chromeInsets = DesktopWindowChromeInsets(
            top = intent.getIntExtra(EXTRA_CANVAS_CHROME_TOP, 0).coerceAtLeast(0),
            bottom = intent.getIntExtra(EXTRA_CANVAS_CHROME_BOTTOM, 0).coerceAtLeast(0),
        ),
        density = density,
    )
}

private const val EXTRA_CANVAS_LEFT = "desktop_canvas_left"
private const val EXTRA_CANVAS_TOP = "desktop_canvas_top"
private const val EXTRA_CANVAS_RIGHT = "desktop_canvas_right"
private const val EXTRA_CANVAS_BOTTOM = "desktop_canvas_bottom"
private const val EXTRA_CANVAS_WIDTH_CLASS = "desktop_canvas_width_class"
private const val EXTRA_CANVAS_CHROME_TOP = "desktop_canvas_chrome_top"
private const val EXTRA_CANVAS_CHROME_BOTTOM = "desktop_canvas_chrome_bottom"
private const val EXTRA_CANVAS_DENSITY = "desktop_canvas_density"

internal fun supportsDesktopFreeformWindows(
    apiLevel: Int,
    platformFeature: Boolean,
    globalSettingEnabled: Boolean,
): Boolean = desktopFreeformCapability(
    apiLevel = apiLevel,
    platformFeature = platformFeature,
    globalSettingValue = globalSettingEnabled,
    developerOptionsAvailable = false,
    developerOptionsEnabled = false,
) == DesktopFreeformCapability.READY

internal enum class DesktopFreeformCapability {
    READY,
    SETUP_REQUIRED,
    UNAVAILABLE,
}

internal enum class DesktopFreeformSetupStep {
    REVEAL_DEVELOPER_OPTIONS,
    ENABLE_FREEFORM_WINDOWS,
}

internal data class DesktopFreeformStatus(
    val capability: DesktopFreeformCapability,
    val setupStep: DesktopFreeformSetupStep? = null,
)

internal fun desktopFreeformCapability(
    apiLevel: Int,
    platformFeature: Boolean,
    globalSettingValue: Boolean?,
    developerOptionsAvailable: Boolean,
    developerOptionsEnabled: Boolean,
): DesktopFreeformCapability = desktopFreeformStatus(
    apiLevel = apiLevel,
    platformFeature = platformFeature,
    globalSettingValue = globalSettingValue,
    developerOptionsAvailable = developerOptionsAvailable,
    developerOptionsEnabled = developerOptionsEnabled,
).capability

internal fun desktopFreeformStatus(
    apiLevel: Int,
    platformFeature: Boolean,
    globalSettingValue: Boolean?,
    developerOptionsAvailable: Boolean,
    developerOptionsEnabled: Boolean,
): DesktopFreeformStatus = when {
    apiLevel < Build.VERSION_CODES.Q -> DesktopFreeformStatus(
        DesktopFreeformCapability.UNAVAILABLE,
    )
    platformFeature || globalSettingValue == true -> DesktopFreeformStatus(
        DesktopFreeformCapability.READY,
    )
    !developerOptionsAvailable -> DesktopFreeformStatus(
        DesktopFreeformCapability.UNAVAILABLE,
    )
    !developerOptionsEnabled -> DesktopFreeformStatus(
        capability = DesktopFreeformCapability.SETUP_REQUIRED,
        setupStep = DesktopFreeformSetupStep.REVEAL_DEVELOPER_OPTIONS,
    )
    globalSettingValue == false -> DesktopFreeformStatus(
        capability = DesktopFreeformCapability.SETUP_REQUIRED,
        setupStep = DesktopFreeformSetupStep.ENABLE_FREEFORM_WINDOWS,
    )
    else -> DesktopFreeformStatus(DesktopFreeformCapability.UNAVAILABLE)
}
