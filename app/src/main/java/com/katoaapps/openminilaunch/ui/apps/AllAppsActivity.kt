@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.katoaapps.openminilaunch.ui.apps

import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.data.*
import com.katoaapps.openminilaunch.model.*
import com.katoaapps.openminilaunch.platform.*
import com.katoaapps.openminilaunch.features.apps.*
import com.katoaapps.openminilaunch.ui.components.*
import com.katoaapps.openminilaunch.ui.theme.*
import com.katoaapps.openminilaunch.features.wellbeing.*
import com.katoaapps.openminilaunch.ui.wellbeing.rememberMinkAppAccessState

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.util.lerp as lerpFloat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

class AllAppsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val store = LauncherStore.get(this)
        applyLargeDisplayOrientation(this, store.twoPanelModeForLargeDisplays)
        val actions = DeviceActions(this)
        setContent {
            AllAppsTheme(store) {
                AllAppsScreen(
                    store = store,
                    actions = actions,
                    onClose = ::finish,
                    onSwipeDown = ::finishToBottom,
                )
            }
        }
    }

    private fun finishToBottom() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(
                Activity.OVERRIDE_TRANSITION_CLOSE,
                R.anim.hold_position,
                R.anim.slide_out_to_bottom,
            )
            finish()
        } else {
            finish()
            @Suppress("DEPRECATION")
            overridePendingTransition(R.anim.hold_position, R.anim.slide_out_to_bottom)
        }
    }
}

@Composable
private fun AllAppsTheme(
    store: LauncherStore,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val transparent = MinkTransparent
    SideEffect {
        val activityWindow = (context as Activity).window
        activityWindow.statusBarColor = transparent.toArgb()
        activityWindow.navigationBarColor = transparent.toArgb()
        WindowInsetsControllerCompat(activityWindow, view).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
    }
    MinkLauncherTheme(store, content)
}

@Composable
internal fun AllAppsScreen(
    store: LauncherStore,
    actions: DeviceActions,
    onClose: () -> Unit,
    onSwipeDown: () -> Unit,
    embedded: Boolean = false,
    onAppLaunched: () -> Unit = {},
    launchTarget: ((LauncherTarget) -> Boolean)? = null,
    launchWindowTarget: ((LauncherAppTarget, DesktopWindowPlacement) -> Boolean)? = null,
) {
    val context = LocalContext.current
    val launcherAppsRevision by actions.launcherAppsRevision.collectAsState()
    val launcherShortcutsRevision by actions.launcherShortcutsRevision.collectAsState()
    val alwaysVisibleTargetKeys = store.pinnedLauncherSelectionKeys
    val targetsState by produceState<List<LauncherTarget>?>(
        initialValue = null,
        actions,
        launcherAppsRevision,
        launcherShortcutsRevision,
        alwaysVisibleTargetKeys,
        store.includeAppShortcutsInDiscovery,
    ) {
        value = withContext(Dispatchers.IO) {
            launcherLibraryTargets(
                apps = actions.selectableApps(),
                alwaysVisibleTargetKeys = alwaysVisibleTargetKeys,
                appShortcuts = actions.installedShortcuts(),
                includeAppShortcuts = store.includeAppShortcutsInDiscovery,
                resolveTarget = actions::resolveLauncherSelection,
            )
        }
    }
    val appAccessState by rememberMinkAppAccessState(store)
    val installedTargets = targetsState.orEmpty()
    val apps = remember(installedTargets, appAccessState) {
        if (appAccessState.isResolved) {
            installedTargets
                .filterNot(LauncherTarget::isWorkProfile)
                .filterNot(appAccessState::isPaused)
        } else {
            emptyList()
        }
    }
    val pagerState = rememberPagerState(pageCount = { apps.size })
    val flingPageLimit = allAppsFlingPageLimit(apps.size)
    val pagerSnapDistance = remember(flingPageLimit) {
        PagerSnapDistance.atMost(flingPageLimit)
    }
    val pagerFlingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        pagerSnapDistance = pagerSnapDistance,
    )
    val scope = rememberCoroutineScope()
    var managementTarget by remember { mutableStateOf<LauncherTarget?>(null) }
    var iconPickerTarget by remember { mutableStateOf<LauncherTarget?>(null) }
    var windowPlacementTarget by remember { mutableStateOf<LauncherAppTarget?>(null) }

    LaunchedEffect(apps) {
        if (apps.isNotEmpty()) pagerState.scrollToPage(initialLauncherTargetsIndex(apps))
    }

    val focusedApp = apps.getOrNull(pagerState.currentPage)
    val settledApp = apps.getOrNull(pagerState.settledPage)
    val availableLetters = remember(apps) {
        apps.mapNotNull { letterForLauncherTarget(it) }.toSet()
    }
    val fallbackAccent = Color(store.effectiveHomePanelColorArgb)
    var targetAccent by remember { mutableStateOf(fallbackAccent) }
    LaunchedEffect(
        settledApp?.selectionKey,
        fallbackAccent,
        launcherAppsRevision,
        launcherShortcutsRevision,
    ) {
        val accent = withContext(Dispatchers.Default) {
            settledApp?.let { dominantAppColor(actions.launcherTargetIcon(it)) }
        } ?: fallbackAccent
        targetAccent = accent
    }
    val accent by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(durationMillis = 420),
        label = "all-apps-accent",
    )
    val centerGlow = lerpColor(accent, Color.White, .34f)
    val edgeColor = lerpColor(accent, Color.Black, .68f)
    val density = LocalDensity.current

    fun openApp(app: LauncherTarget) {
        val launched = launchTarget?.invoke(app) ?: actions.launchLauncherTarget(app)
        if (!launched) {
            Toast.makeText(
                context,
                context.getString(
                    R.string.launcher_app_unavailable,
                    launcherDiscoveryLabel(app, actions::appLabel),
                ),
                Toast.LENGTH_LONG,
            ).show()
        } else {
            onAppLaunched()
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize()
            .navigateAllAppsWithDpad(
                enabled = apps.isNotEmpty(),
                onStep = { step ->
                    val currentLetter = letterForLauncherTarget(
                        apps.getOrNull(pagerState.targetPage),
                    )
                    adjacentAvailableAppLetter(availableLetters, currentLetter, step)
                        ?.let { letter -> launcherTargetIndexForLetter(apps, letter) }
                        ?.let { targetPage ->
                            if (targetPage != pagerState.targetPage) {
                                scope.launch { pagerState.animateScrollToPage(targetPage) }
                            }
                        }
                },
                onSelect = { focusedApp?.let(::openApp) },
            )
            .dismissAllAppsOnSwipeDown(onSwipeDown),
    ) {
        val compact = maxHeight < Dimens.dp560
        val availableWidth = maxWidth
        Box(
            Modifier.fillMaxSize().background(
                Brush.radialGradient(
                    colors = listOf(centerGlow, accent, edgeColor),
                    radius = with(density) { availableWidth.toPx() } * .88f,
                ),
            ),
        ) {
            Column(
                Modifier.fillMaxSize().then(
                    if (embedded) Modifier
                    else Modifier.statusBarsPadding().navigationBarsPadding()
                ),
            ) {
            Row(
                Modifier.fillMaxWidth().height(if (compact) Dimens.dp48 else Dimens.dp64)
                    .padding(horizontal = Dimens.dp8),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = Color.White)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.all_apps),
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        letterSpacing = Dimens.sp1_5,
                    )
                    Text(
                        stringResource(R.string.all_apps_hint),
                        color = Color.White.copy(alpha = .72f),
                        fontSize = Dimens.sp11,
                    )
                }
                if (apps.isNotEmpty()) {
                    Text(
                        stringResource(R.string.app_position, pagerState.currentPage + 1, apps.size),
                        color = Color.White.copy(alpha = .72f),
                        fontSize = Dimens.sp12,
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Dimens.dp16),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.include_app_shortcuts),
                    modifier = Modifier.padding(end = Dimens.dp10),
                    color = Color.White,
                    fontSize = Dimens.sp12,
                    fontWeight = FontWeight.SemiBold,
                )
                Switch(
                    checked = store.includeAppShortcutsInDiscovery,
                    onCheckedChange = store::updateIncludeAppShortcutsInDiscovery,
                )
            }

            when {
                targetsState == null || !appAccessState.isResolved -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White)
                }
                apps.isEmpty() -> Column(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Default.Apps, null, Modifier.size(Dimens.dp64), tint = Color.White)
                    Text(
                        stringResource(R.string.no_apps_available),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = Dimens.dp14),
                    )
                }
                else -> {
                    val pageWidth = Dimens.dp116
                    val iconSize = if (compact) Dimens.dp72 else Dimens.dp140
                    HorizontalPager(
                        state = pagerState,
                        pageSize = PageSize.Fixed(pageWidth),
                        contentPadding = PaddingValues(horizontal = (availableWidth - pageWidth) / 2),
                        pageSpacing = if (compact) Dimens.dp4 else Dimens.dp8,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        flingBehavior = pagerFlingBehavior,
                    ) { page ->
                        val pageOffset = abs(
                            (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction,
                        ).coerceIn(0f, 1f)
                        val scale = lerpFloat(.60f, 1f, 1f - pageOffset)
                        val app = apps[page]
                        val displayLabel = launcherDiscoveryLabel(app, actions::appLabel)
                        AppCarouselItem(
                            app = app,
                            displayLabel = displayLabel,
                            actions = actions,
                            iconSize = iconSize,
                            scale = scale,
                            focused = page == pagerState.currentPage,
                            onClick = {
                                if (page == pagerState.currentPage) {
                                    openApp(app)
                                } else {
                                    scope.launch { pagerState.animateScrollToPage(page) }
                                }
                            },
                            onLongClick = { managementTarget = app },
                        )
                    }
                    LetterArc(
                        availableLetters = availableLetters,
                        selectedLetter = letterForLauncherTarget(focusedApp),
                        selectedContentColor = edgeColor,
                        compact = compact,
                        onLetter = { letter ->
                            launcherTargetIndexForLetter(apps, letter)?.let { index ->
                                scope.launch { pagerState.scrollToPage(index) }
                            }
                        },
                    )
                }
            }
        }
    }

    managementTarget?.let { target ->
        val displayLabel = launcherDiscoveryLabel(target, actions::appLabel)
        AppManagementDialog(
            target = target,
            displayLabel = displayLabel,
            actions = actions,
            onDismiss = { managementTarget = null },
            onChooseIcon = {
                managementTarget = null
                iconPickerTarget = target
            },
            onWindowPosition = (target as? LauncherAppTarget)
                ?.takeIf {
                    launchWindowTarget != null && actions.supportsDesktopFreeformWindows()
                }
                ?.let { app ->
                    {
                        managementTarget = null
                        windowPlacementTarget = app
                    }
                },
            onAppInfo = {
                managementTarget = null
                if (!actions.openLauncherTargetAppInfo(target)) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.app_info_unavailable),
                        Toast.LENGTH_LONG,
                    ).show()
                }
            },
        )
    }
    windowPlacementTarget?.let { target ->
        DesktopWindowPlacementDialog(
            target = target,
            displayLabel = launcherDiscoveryLabel(target, actions::appLabel),
            actions = actions,
            currentPlacement = store.desktopWindowPlacement(target.selectionKey),
            onSelect = { placement ->
                store.updateDesktopWindowPlacement(target.selectionKey, placement)
                val launched = launchWindowTarget?.invoke(target, placement) == true
                if (launched) {
                    onAppLaunched()
                    windowPlacementTarget = null
                } else {
                    Toast.makeText(
                        context,
                        context.getString(R.string.launcher_app_unavailable, target.label),
                        Toast.LENGTH_LONG,
                    ).show()
                }
            },
            onDismiss = { windowPlacementTarget = null },
        )
    }
    iconPickerTarget?.let { target ->
        AppIconOverrideDialog(
            appLabel = launcherDiscoveryLabel(target, actions::appLabel),
            current = store.appIconOverrides[target.selectionKey],
            onSelect = { override ->
                store.setAppIconOverride(target.selectionKey, override)
                iconPickerTarget = null
            },
            onDismiss = { iconPickerTarget = null },
        )
    }
}
}
