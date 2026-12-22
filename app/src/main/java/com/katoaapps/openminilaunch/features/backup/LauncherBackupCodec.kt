package com.katoaapps.openminilaunch.features.backup

import com.katoaapps.openminilaunch.features.contacts.MAX_FAVORITE_ATTENTION_COLORS
import com.katoaapps.openminilaunch.features.contacts.AndroidFavoriteAttentionTransfer
import com.katoaapps.openminilaunch.features.contacts.AndroidFavoriteAttentionTransferEntry
import com.katoaapps.openminilaunch.features.contacts.AndroidFavoriteAttentionTransfers
import com.katoaapps.openminilaunch.features.contacts.isExactPortableFavoriteAttentionColorKey
import com.katoaapps.openminilaunch.features.contacts.isPortableFavoriteAttentionColorKey
import com.katoaapps.openminilaunch.features.minkspace.MinkSpaceMiniApp
import com.katoaapps.openminilaunch.features.minkspace.todo.TodoItem
import com.katoaapps.openminilaunch.model.AppFolderConfig
import com.katoaapps.openminilaunch.model.AppFolderAnimationStyle
import com.katoaapps.openminilaunch.model.AppFolderColorMode
import com.katoaapps.openminilaunch.model.AppFolderIndicatorStyle
import com.katoaapps.openminilaunch.model.AppGridAssignment
import com.katoaapps.openminilaunch.model.AppGridSlot
import com.katoaapps.openminilaunch.model.CompactHomeLayoutStyle
import com.katoaapps.openminilaunch.model.DesktopAppLaunchMode
import com.katoaapps.openminilaunch.model.DesktopEdgeBarPlacement
import com.katoaapps.openminilaunch.model.DesktopEdgeBarSide
import com.katoaapps.openminilaunch.model.DesktopEdgeBarVerticalAnchor
import com.katoaapps.openminilaunch.model.DesktopWindowPlacement
import com.katoaapps.openminilaunch.model.FontAppearance
import com.katoaapps.openminilaunch.model.FontSource
import com.katoaapps.openminilaunch.model.IconAppearance
import com.katoaapps.openminilaunch.model.IconSource
import com.katoaapps.openminilaunch.model.HomeLayoutStyle
import com.katoaapps.openminilaunch.model.MAX_APP_FOLDER_NAME_LENGTH
import com.katoaapps.openminilaunch.model.MAX_SOCIAL_GOAL_HOURS
import com.katoaapps.openminilaunch.model.MIN_SOCIAL_GOAL_HOURS
import com.katoaapps.openminilaunch.model.MinkAppPauseMode
import com.katoaapps.openminilaunch.model.LauncherKeyboardColorSource
import com.katoaapps.openminilaunch.model.LauncherKeyboardLayout
import com.katoaapps.openminilaunch.model.LauncherKeyboardPreferences
import com.katoaapps.openminilaunch.model.LauncherKeyboardStyle
import com.katoaapps.openminilaunch.model.LauncherIconOverride
import com.katoaapps.openminilaunch.model.LauncherKeyboardHeightPreset
import com.katoaapps.openminilaunch.model.DEFAULT_KEYBOARD_HEIGHT_DP
import com.katoaapps.openminilaunch.model.normalizeLauncherKeyboardHeight
import com.katoaapps.openminilaunch.model.PalettePreference
import com.katoaapps.openminilaunch.model.QuickDrawerConfig
import com.katoaapps.openminilaunch.model.ThemePreference
import com.katoaapps.openminilaunch.model.MAX_WIDGET_ENTRIES
import com.katoaapps.openminilaunch.model.WidgetGridSize
import com.katoaapps.openminilaunch.model.WidgetProviderIdentity
import com.katoaapps.openminilaunch.model.WidgetRestoreRecipe
import com.katoaapps.openminilaunch.model.appGridSlotFromStoredName
import com.katoaapps.openminilaunch.model.appFolderColorMode
import com.katoaapps.openminilaunch.model.configurableAppGridSlots
import com.katoaapps.openminilaunch.model.legacyTargetKey
import com.katoaapps.openminilaunch.model.normalizeFontSizeScale
import com.katoaapps.openminilaunch.model.normalizeHomePanelTransparency
import com.katoaapps.openminilaunch.model.normalizedAppGridOrder
import org.json.JSONArray
import org.json.JSONObject
import java.util.Base64

internal object LauncherBackupCodec {
    private const val MAX_APP_FOLDERS = 64
    private const val MAX_TARGETS = 1_000
    private const val MAX_TODOS = 5_000
    private const val MAX_TARGET_LENGTH = 2_048
    private const val MAX_TODO_TEXT_LENGTH = 20_000
    private const val MAX_MINKBOARD_ENVELOPE_BYTES = 32 * 1024 * 1024
    private const val MAX_MINKBOARD_HOME_ENVELOPE_BYTES = 64 * 1024
    private const val TOTAL_SCREEN_SHORTCUT_OFF = "off"

    fun encode(backup: LauncherBackup): String = JSONObject().apply {
        put("format", LAUNCHER_BACKUP_FORMAT)
        put("schemaVersion", LAUNCHER_BACKUP_SCHEMA_VERSION)
        put("sourceAppVersion", backup.sourceAppVersion)
        put("exportedAtMillis", backup.exportedAtMillis)
        put("launcher", encodeLauncher(backup.launcher))
        put("settings", encodeSettings(backup.settings))
        backup.minkBoardEnvelope?.let { envelope ->
            require(envelope.isNotEmpty() && envelope.size <= MAX_MINKBOARD_ENVELOPE_BYTES) {
                "MinkBoard backup envelope size is invalid"
            }
            put("minkBoard", Base64.getEncoder().encodeToString(envelope))
            backup.minkBoardHomeEnvelope?.let { homeEnvelope ->
                require(
                    homeEnvelope.isNotEmpty() &&
                        homeEnvelope.size <= MAX_MINKBOARD_HOME_ENVELOPE_BYTES,
                ) { "MinkBoard Home envelope size is invalid" }
                put("minkBoardHome", Base64.getEncoder().encodeToString(homeEnvelope))
            }
        } ?: put("todos", JSONArray().apply {
            backup.todos.forEach { todo ->
                put(JSONObject().apply {
                    put("id", todo.id)
                    put("text", todo.text)
                    put("completed", todo.completed)
                })
            }
        })
        put("widgets", encodeWidgetRecipes(backup.widgetRecipes))
        backup.integratedContacts?.let {
            put("favoriteContacts", FavoriteContactBackupCodec.encodeContacts(it))
        }
        backup.integratedContactOrder?.let { order ->
            put("favoriteContactOrder", FavoriteContactBackupCodec.encodeOrder(order))
        }
        backup.favoriteAttentionColors?.let { colors ->
            put("favoriteAttentionColors", encodeFavoriteAttentionColors(colors))
        }
        backup.androidFavoriteAttention
            ?.takeIf(AndroidFavoriteAttentionTransfers::valid)
            ?.let { transfer ->
                put("androidFavoriteAttention", encodeAndroidFavoriteAttention(transfer))
            }
        backup.androidFavoriteMessaging?.let { transfer ->
            put("androidFavoriteMessaging", FavoriteMessagingBackupCodec.encode(transfer))
        }
        backup.profile?.let { put("profile", ProfileBackupCodec.encode(it, backup.profileLinks)) }
        put("notIncluded", PORTABILITY_EXCLUSIONS.stringsJsonArray())
    }.toString(2)

    fun decode(json: String): LauncherBackup {
        val root = JSONObject(json)
        require(root.optString("format") == LAUNCHER_BACKUP_FORMAT) { "Not an OpenMink backup" }
        require(root.optInt("schemaVersion", -1) in 1..LAUNCHER_BACKUP_MAX_READABLE_SCHEMA_VERSION) {
            "Unsupported OpenMink backup version"
        }
        val profile = root.optJSONObject("profile")?.let(ProfileBackupCodec::decode)
        val launcher = decodeLauncher(root.getJSONObject("launcher"))

        val minkBoardEnvelope = if (root.has("minkBoard")) {
            val encoded = root.optString("minkBoard")
            require(encoded.isNotBlank()) { "MinkBoard backup envelope is empty" }
            runCatching { Base64.getDecoder().decode(encoded) }
                .getOrElse { throw IllegalArgumentException("MinkBoard backup envelope is invalid") }
                .also { envelope ->
                    require(envelope.isNotEmpty() && envelope.size <= MAX_MINKBOARD_ENVELOPE_BYTES) {
                        "MinkBoard backup envelope size is invalid"
                    }
                }
        } else null
        require(minkBoardEnvelope != null || !root.has("minkBoardHome")) {
            "MinkBoard Home settings require MinkBoard data"
        }
        val minkBoardHomeEnvelope = if (root.has("minkBoardHome")) {
            val encoded = root.optString("minkBoardHome")
            require(encoded.isNotBlank()) { "MinkBoard Home envelope is empty" }
            runCatching { Base64.getDecoder().decode(encoded) }
                .getOrElse {
                    throw IllegalArgumentException("MinkBoard Home envelope is invalid")
                }
                .also { envelope ->
                    require(
                        envelope.isNotEmpty() &&
                            envelope.size <= MAX_MINKBOARD_HOME_ENVELOPE_BYTES,
                    ) { "MinkBoard Home envelope size is invalid" }
                }
        } else null

        return LauncherBackup(
            sourceAppVersion = root.optString("sourceAppVersion").safeText(80),
            exportedAtMillis = root.optLong("exportedAtMillis", 0L),
            launcher = launcher,
            settings = decodeSettings(root.getJSONObject("settings"), launcher.drawerTargets),
            todos = if (minkBoardEnvelope == null) {
                decodeTodos(root.optJSONArray("todos") ?: JSONArray())
            } else {
                // A present rich field is authoritative. Never fall back to a sibling legacy list.
                emptyList()
            },
            legacyTodosPresent = root.has("todos"),
            minkBoardEnvelope = minkBoardEnvelope,
            minkBoardHomeEnvelope = minkBoardHomeEnvelope,
            profile = profile?.first,
            profileLinks = profile?.second.orEmpty(),
            widgetRecipes = decodeWidgetRecipes(root.optJSONArray("widgets")),
            integratedContacts = if (root.has("favoriteContacts")) {
                FavoriteContactBackupCodec.decodeContacts(root.optJSONArray("favoriteContacts"))
            } else null,
            integratedContactOrder = if (root.has("favoriteContactOrder")) {
                FavoriteContactBackupCodec.decodeOrder(root.optJSONArray("favoriteContactOrder"))
            } else null,
            favoriteAttentionColors = if (root.has("favoriteAttentionColors")) {
                decodeFavoriteAttentionColors(root.optJSONObject("favoriteAttentionColors"))
            } else null,
            androidFavoriteAttention = decodeAndroidFavoriteAttention(
                root.optJSONObject("androidFavoriteAttention"),
            ),
            androidFavoriteMessaging = FavoriteMessagingBackupCodec.decode(
                root.optJSONObject("androidFavoriteMessaging"),
            ),
        )
    }

    private fun encodeFavoriteAttentionColors(colors: Map<String, Int>) = JSONObject().apply {
        colors.asSequence()
            .filter { (key, _) -> isExactPortableFavoriteAttentionColorKey(key) }
            .take(MAX_FAVORITE_ATTENTION_COLORS)
            .forEach { (key, color) -> put(key, color or OPAQUE_ALPHA) }
    }

    private fun encodeAndroidFavoriteAttention(
        transfer: AndroidFavoriteAttentionTransfer,
    ) = JSONObject().apply {
        put("scopeKey", transfer.scopeKey)
        put("entries", JSONArray().apply {
            transfer.entries.take(AndroidFavoriteAttentionTransfers.MAX_TRANSFER_ENTRIES)
                .forEach { entry ->
                    put(JSONObject().apply {
                        put("color", entry.colorArgb or OPAQUE_ALPHA)
                        put("tokens", JSONArray().apply {
                            entry.tokens.take(AndroidFavoriteAttentionTransfers.MAX_TOKENS_PER_ENTRY)
                                .forEach(::put)
                        })
                    })
                }
        })
    }

    private fun decodeAndroidFavoriteAttention(
        json: JSONObject?,
    ): AndroidFavoriteAttentionTransfer? {
        val source = json ?: return null
        val entriesJson = source.optJSONArray("entries") ?: return null
        if (entriesJson.length() !in 1..AndroidFavoriteAttentionTransfers.MAX_TRANSFER_ENTRIES) {
            return null
        }
        val entries = buildList {
            repeat(entriesJson.length()) { index ->
                val entry = entriesJson.optJSONObject(index) ?: return null
                val tokensJson = entry.optJSONArray("tokens") ?: return null
                if (
                    tokensJson.length() !in
                    1..AndroidFavoriteAttentionTransfers.MAX_TOKENS_PER_ENTRY
                ) {
                    return null
                }
                val tokens = List(tokensJson.length()) { tokenIndex ->
                    tokensJson.optString(tokenIndex).takeIf(String::isNotBlank) ?: return null
                }
                val color = entry.opt("color") as? Number ?: return null
                add(
                    AndroidFavoriteAttentionTransferEntry(
                        tokens = tokens,
                        colorArgb = color.toInt() or OPAQUE_ALPHA,
                    ),
                )
            }
        }
        val transfer = AndroidFavoriteAttentionTransfer(
            scopeKey = source.optString("scopeKey"),
            entries = entries,
        )
        return transfer.takeIf(AndroidFavoriteAttentionTransfers::valid)
    }

    private fun decodeFavoriteAttentionColors(json: JSONObject?): Map<String, Int> = buildMap {
        val source = json ?: return@buildMap
        val keys = source.keys()
        while (keys.hasNext() && size < MAX_FAVORITE_ATTENTION_COLORS) {
            val key = keys.next()
            val color = source.opt(key) as? Number ?: continue
            if (isPortableFavoriteAttentionColorKey(key)) {
                put(key, color.toInt() or OPAQUE_ALPHA)
            }
        }
    }

    private fun encodeWidgetRecipes(recipes: List<WidgetRestoreRecipe>) = JSONArray().apply {
        recipes.distinctBy(WidgetRestoreRecipe::entryId)
            .take(MAX_WIDGET_ENTRIES)
            .forEach { recipe ->
                put(
                    JSONObject().apply {
                        put("entryId", recipe.entryId)
                        put("providerPackage", recipe.provider.packageName)
                        put("providerClass", recipe.provider.className)
                        put("appLabel", recipe.provider.appLabel)
                        put("widgetLabel", recipe.provider.widgetLabel)
                        put("columns", recipe.gridSize.columns)
                        put("rows", recipe.gridSize.rows)
                    },
                )
            }
    }

    private fun decodeWidgetRecipes(array: JSONArray?): List<WidgetRestoreRecipe> = buildList {
        val source = array ?: return@buildList
        repeat(minOf(source.length(), MAX_WIDGET_ENTRIES)) { index ->
            val saved = source.optJSONObject(index) ?: return@repeat
            val entryId = saved.optString("entryId").safeText(128)
            val packageName = saved.optString("providerPackage").safeText(255)
            val className = saved.optString("providerClass").safeText(512)
            val columns = saved.optInt("columns", 0)
            val rows = saved.optInt("rows", 0)
            if (
                entryId.isBlank() || packageName.isBlank() || className.isBlank() ||
                columns !in 1..4 || rows !in 1..5 || any { it.entryId == entryId }
            ) {
                return@repeat
            }
            add(
                WidgetRestoreRecipe(
                    entryId = entryId,
                    provider = WidgetProviderIdentity(
                        packageName = packageName,
                        className = className,
                        appLabel = saved.optString("appLabel").safeText(160),
                        widgetLabel = saved.optString("widgetLabel").safeText(160),
                    ),
                    gridSize = WidgetGridSize(columns, rows),
                ),
            )
        }
    }

    private fun encodeLauncher(layout: LauncherBackupLayout) = JSONObject().apply {
        val foldersById = layout.appFolders.associateBy(AppFolderConfig::id)
        put("shortcutTargets", JSONObject().apply {
            layout.appGridAssignments.forEach { (slot, assignment) ->
                assignment.legacyTargetKey(foldersById::get)?.let { put(slot.name, it) }
            }
        })
        put("appGridAssignments", JSONObject().apply {
            layout.appGridAssignments.forEach { (slot, assignment) ->
                assignment.toJson()?.let { put(slot.name, it) }
            }
        })
        put("appFolders", JSONArray().apply {
            layout.appFolders.forEach { folder ->
                put(JSONObject().apply {
                    put("id", folder.id)
                    folder.customName?.let { put("customName", it) }
                    put("targetKeys", folder.orderedTargetKeys.stringsJsonArray())
                    if (folder.colorMode != AppFolderColorMode.DEFAULT) {
                        put("colorMode", folder.colorMode.name)
                    }
                    putNullable("colorArgb", folder.colorArgb)
                    if (folder.retainAsContainer) put("retainAsContainer", true)
                })
            }
        })
        put("shortcutOrder", layout.appGridOrder.namesJsonArray())
        put("confirmedShortcutChoices", layout.confirmedAppGridChoices.namesJsonArray())
        put("drawerTargets", layout.drawerTargets.stringsJsonArray())
        put("libraryShortcutTargets", layout.libraryShortcutTargets.stringsJsonArray())
        put("iconOverrides", JSONObject().apply {
            layout.iconOverrides.forEach { (selectionKey, override) ->
                put(
                    selectionKey,
                    JSONObject()
                        .put("iconPackPackage", override.iconPackPackage)
                        .put("drawableName", override.drawableName),
                )
            }
        })
        put("desktopWindowPlacements", JSONObject().apply {
            layout.desktopWindowPlacements.forEach { (selectionKey, placement) ->
                put(selectionKey, placement.name)
            }
        })
    }

    private fun decodeLauncher(json: JSONObject): LauncherBackupLayout {
        val targetJson = json.optJSONObject("shortcutTargets") ?: JSONObject()
        val legacyAssignments = buildMap<AppGridSlot, AppGridAssignment> {
            AppGridSlot.entries.forEach { slot ->
                targetJson.optString(slot.name).safeTarget()?.let { targetKey ->
                    put(slot, AppGridAssignment.Target(targetKey))
                }
            }
        }
        val assignmentJson = json.optJSONObject("appGridAssignments")
        val appGridAssignments = if (assignmentJson != null) {
            buildMap<AppGridSlot, AppGridAssignment> {
                configurableAppGridSlots.forEach { slot ->
                    assignmentJson.optJSONObject(slot.name)
                        ?.toAppGridAssignment()
                        ?.let { put(slot, it) }
                }
            }
        } else {
            legacyAssignments
        }
        val appFolders = json.optJSONArray("appFolders").appFolderConfigs()
        val savedOrder = json.optJSONArray("shortcutOrder").appGridSlotValues()
        val appGridOrder = normalizedAppGridOrder(savedOrder)

        return LauncherBackupLayout(
            appGridAssignments = appGridAssignments,
            appFolders = appFolders,
            appGridOrder = appGridOrder,
            confirmedAppGridChoices = json.optJSONArray("confirmedShortcutChoices")
                .appGridSlotValues()
                .filter { it in configurableAppGridSlots }
                .distinct(),
            drawerTargets = json.optJSONArray("drawerTargets").safeTargets(),
            libraryShortcutTargets = json.optJSONArray("libraryShortcutTargets").safeTargets(),
            iconOverrides = json.optJSONObject("iconOverrides").launcherIconOverrides(),
            desktopWindowPlacements = json.optJSONObject("desktopWindowPlacements")
                .desktopWindowPlacements(),
        )
    }

    private fun encodeSettings(settings: LauncherBackupSettings) = JSONObject().apply {
        put("appearance", JSONObject().apply {
            put("theme", settings.themePreference.name)
            put("palette", settings.palettePreference.name)
            put("hideStatusBar", settings.hideStatusBar)
            put("alignHomePanelBottom", settings.alignHomePanelBottom)
            settings.twoPanelModeForLargeDisplays?.let { put("twoPanelModeForLargeDisplays", it) }
            put("showClock", settings.showClock)
            put("showDate", settings.showDate)
            put("showBatteryPercentage", settings.showBatteryPercentage)
            put("use24HourClock", settings.use24HourClock)
            put("homePanelColorArgb", settings.homePanelColorArgb)
            put("watermelonModeEnabled", settings.watermelonModeEnabled)
            put("homePanelTransparency", settings.homePanelTransparency)
            putNullable("appBackgroundColorArgb", settings.appBackgroundColorArgb)
            putNullable("appBackgroundPresetId", settings.appBackgroundPresetId)
            put("iconSource", settings.iconAppearance.source.name)
            putNullable("iconPackPackage", settings.iconAppearance.iconPackPackage)
            putNullable("minkIconColorArgb", settings.iconAppearance.minkIconColorArgb)
            put("fontSource", settings.fontAppearance.source.name)
            put("fontSizeScale", settings.fontAppearance.sizeScale.toDouble())
            putNullable("fontColorArgb", settings.fontAppearance.colorArgb)
            putNullable("customFontName", settings.fontAppearance.customFontName)
        })
        put("magicBox", JSONObject().apply {
            put("openSoftwareKeyboardOnHome", settings.openSoftwareKeyboardOnHome)
            settings.openSoftwareKeyboardOnDesktopHome?.let {
                put("openSoftwareKeyboardOnDesktopHome", it)
            }
            put("includeAppShortcutsInDiscovery", settings.includeAppShortcutsInDiscovery)
            put("automaticAppBubbleTargets", settings.automaticAppBubbleTargets.stringsJsonArray())
            putNullable("preferredAiPackage", settings.preferredAiPackage)
            putNullable("preferredWebPackage", settings.preferredWebPackage)
            settings.launcherKeyboardPreferences?.let { keyboard ->
                put("launcherKeyboard", JSONObject().apply {
                    put("useMinkKeyboard", keyboard.useMinkKeyboard)
                    put("style", keyboard.style.name)
                    put("layout", keyboard.layout.name)
                    put("colorSource", keyboard.colorSource.name)
                    put("customPrimaryArgb", keyboard.customPrimaryArgb)
                    put("customSecondaryArgb", keyboard.customSecondaryArgb)
                    keyboard.keyColorOverrideArgb?.let { put("keyColorOverrideArgb", it) }
                    put("splitOnWideDisplays", keyboard.splitOnWideDisplays)
                    put("hapticFeedbackEnabled", keyboard.hapticFeedbackEnabled)
                    put("heightDp", keyboard.heightDp.toDouble())
                    put("portraitHeightPreset", keyboard.portraitHeightPreset.name)
                })
            }
        })
        settings.minkSpaceMiniAppOrder?.let { order ->
            put("minkSpace", JSONObject().apply {
                put("order", order.map(MinkSpaceMiniApp::stableId).stringsJsonArray())
                put(
                    "enabled",
                    settings.enabledMinkSpaceMiniApps
                        .orEmpty()
                        .map(MinkSpaceMiniApp::stableId)
                        .stringsJsonArray(),
                )
                settings.minkSpaceTotalScreenShortcut?.let { shortcut ->
                    put(
                        "totalScreenShortcut",
                        shortcut.miniApp?.stableId ?: TOTAL_SCREEN_SHORTCUT_OFF,
                    )
                }
                settings.minkSpaceMusicApp?.let { musicApp ->
                    putNullable("musicAppPackage", musicApp.packageName)
                }
            })
        }
        put("messaging", JSONObject().apply {
            put("sendMessagesAutomatically", settings.sendMessagesAutomatically)
            putNullable("preferredMessagingPackage", settings.preferredMessagingPackage)
            settings.conversationShortcutVisibility?.let { visibility ->
                put("shortcutVisibility", JSONObject().apply {
                    put("usesAllProviders", visibility.usesAllProviders)
                    put("providers", JSONArray().apply {
                        visibility.providers.distinct().take(MAX_SHORTCUT_VISIBILITY_PROVIDERS)
                            .forEach { provider ->
                                put(JSONObject().apply {
                                    put("packageName", provider.packageName)
                                    put("workProfile", provider.workProfile)
                                })
                            }
                    })
                })
            }
        })
        put("calling", JSONObject().apply {
            put("callAutomatically", settings.callAutomatically)
            putNullable("preferredCallingPackage", settings.preferredCallingPackage)
        })
        settings.quickDrawer?.let { quickDrawer ->
            put("quickDrawer", JSONObject().apply {
                put("orderedTargetKeys", quickDrawer.orderedTargetKeys.stringsJsonArray())
                put("showMinkPad", quickDrawer.showMinkPad)
                put("showPrivateSpace", quickDrawer.showPrivateSpace)
                put("showWorkProfile", quickDrawer.showWorkProfile)
                putNullable("colorArgb", quickDrawer.colorArgb)
            })
        }
        if (
            settings.folderIndicatorStyle != null ||
            settings.folderAnimationStyle != null ||
            settings.homeLayoutStyle != null ||
            settings.compactHomeLayoutStyle != null ||
            settings.desktopAppLaunchMode != null ||
            settings.desktopMiniAppBarPlacement != null ||
            settings.desktopMinkBarPlacement != null ||
            settings.classicHomeSlot != null
        ) {
            put("appGrid", JSONObject().apply {
                settings.folderIndicatorStyle?.let { put("folderIndicatorStyle", it.name) }
                settings.folderAnimationStyle?.let { put("folderAnimationStyle", it.name) }
                settings.homeLayoutStyle?.let { put("homeLayoutStyle", it.name) }
                settings.compactHomeLayoutStyle?.let {
                    put("compactHomeLayoutStyle", it.name)
                }
                settings.desktopAppLaunchMode?.let { put("desktopAppLaunchMode", it.name) }
                settings.desktopMiniAppBarPlacement?.let { placement ->
                    put("desktopMiniAppBarPlacement", encodeDesktopEdgeBarPlacement(placement))
                }
                settings.desktopMinkBarPlacement?.let { placement ->
                    put("desktopMinkBarPlacement", encodeDesktopEdgeBarPlacement(placement))
                }
                settings.classicHomeSlot?.let { putNullable("classicHomeSlot", it.slot?.name) }
            })
        }
        put("minkDay", JSONObject().apply {
            put("usesAutomaticSocialApps", settings.usesAutomaticSocialApps)
            put("socialPackages", settings.socialPackages.stringsJsonArray())
            put("socialGoalHours", settings.socialGoalHours)
            put("pauseMode", settings.minkAppPauseMode.name)
            settings.showMinkDayTab?.let { put("showTab", it) }
        })
        put("githubUpdateChecksEnabled", settings.githubUpdateChecksEnabled)
        settings.minkPadPreferences?.let { put("minkPad", MinkPadBackupCodec.encode(it)) }
    }

    private fun decodeSettings(
        json: JSONObject,
        legacyDrawerTargets: List<String>,
    ): LauncherBackupSettings {
        val appearance = json.getJSONObject("appearance")
        val magicBox = json.getJSONObject("magicBox")
        val launcherKeyboard = magicBox.optJSONObject("launcherKeyboard")
        val messaging = json.getJSONObject("messaging")
        val calling = json.optJSONObject("calling")
        val quickDrawer = json.optJSONObject("quickDrawer")
        val appGrid = json.optJSONObject("appGrid")
        val minkDay = json.getJSONObject("minkDay")
        val minkSpace = json.optJSONObject("minkSpace")
        val minkSpaceOrder = minkSpace?.optJSONArray("order")?.minkSpaceMiniApps()
        val enabledMinkSpaceMiniApps = minkSpace?.optJSONArray("enabled")
            ?.minkSpaceMiniApps()
            ?.toSet()
            ?.let { enabled ->
                if (minkSpaceOrder != null && MinkSpaceMiniApp.VCARD !in minkSpaceOrder) {
                    enabled + MinkSpaceMiniApp.VCARD
                } else {
                    enabled
                }
            }
        val minkSpaceTotalScreenShortcut = minkSpace
            ?.takeIf { it.has("totalScreenShortcut") }
            ?.optString("totalScreenShortcut")
            ?.let { stableId ->
                when (stableId) {
                    TOTAL_SCREEN_SHORTCUT_OFF -> MinkSpaceTotalScreenShortcutBackup(null)
                    else -> MinkSpaceMiniApp.fromStableId(stableId)
                        ?.let(::MinkSpaceTotalScreenShortcutBackup)
                }
            }
        val minkSpaceMusicApp = minkSpace
            ?.takeIf { it.has("musicAppPackage") }
            ?.let { musicApp ->
                MinkSpaceMusicAppBackup(
                    musicApp.optNullableString("musicAppPackage")?.safePackage(),
                )
            }

        return LauncherBackupSettings(
            themePreference = appearance.enumValue("theme", ThemePreference.SYSTEM),
            palettePreference = appearance.enumValue("palette", PalettePreference.MINK),
            hideStatusBar = appearance.optBoolean("hideStatusBar", true),
            alignHomePanelBottom = appearance.optBoolean("alignHomePanelBottom", false),
            twoPanelModeForLargeDisplays = if (appearance.has("twoPanelModeForLargeDisplays")) {
                appearance.getBoolean("twoPanelModeForLargeDisplays")
            } else null,
            showClock = appearance.optBoolean("showClock", false),
            showDate = appearance.optBoolean("showDate", true),
            showBatteryPercentage = appearance.optBoolean("showBatteryPercentage", false),
            use24HourClock = appearance.optBoolean("use24HourClock", false),
            homePanelColorArgb = appearance.optInt("homePanelColorArgb"),
            watermelonModeEnabled = appearance.optBoolean("watermelonModeEnabled", false),
            homePanelTransparency = normalizeHomePanelTransparency(
                appearance.optDouble("homePanelTransparency", 0.0).toFloat(),
            ),
            appBackgroundColorArgb = appearance.optNullableInt("appBackgroundColorArgb"),
            appBackgroundPresetId = appearance.optNullableString("appBackgroundPresetId")
                ?.safeText(80),
            iconAppearance = IconAppearance(
                source = appearance.enumValue("iconSource", IconSource.MINK),
                iconPackPackage = appearance.optNullableString("iconPackPackage")?.safePackage(),
                minkIconColorArgb = appearance.optNullableInt("minkIconColorArgb"),
            ),
            fontAppearance = FontAppearance(
                source = appearance.enumValue("fontSource", FontSource.DEFAULT),
                sizeScale = normalizeFontSizeScale(
                    appearance.optDouble("fontSizeScale", 1.0).toFloat(),
                ),
                colorArgb = appearance.optNullableInt("fontColorArgb"),
                customFontName = appearance.optNullableString("customFontName")?.safeText(120),
            ),
            // Backups created before this preference existed preserve their historical behavior.
            // Fresh installs use GeneralPreferenceStore's current default instead.
            openSoftwareKeyboardOnHome = magicBox.optBoolean("openSoftwareKeyboardOnHome", true),
            openSoftwareKeyboardOnDesktopHome =
                if (magicBox.has("openSoftwareKeyboardOnDesktopHome")) {
                    magicBox.getBoolean("openSoftwareKeyboardOnDesktopHome")
                } else {
                    null
                },
            launcherKeyboardPreferences = launcherKeyboard?.let { keyboard ->
                val heightDp = normalizeLauncherKeyboardHeight(
                    keyboard.optDouble("heightDp", DEFAULT_KEYBOARD_HEIGHT_DP.toDouble()).toFloat(),
                )
                LauncherKeyboardPreferences(
                    useMinkKeyboard = keyboard.optBoolean("useMinkKeyboard", true),
                    style = keyboard.enumValue("style", LauncherKeyboardStyle.FLAT_PRIMARY),
                    layout = keyboard.enumValue("layout", LauncherKeyboardLayout.QWERTY),
                    colorSource = keyboard.enumValue("colorSource", LauncherKeyboardColorSource.THEME),
                    customPrimaryArgb = keyboard.optInt("customPrimaryArgb", 0xFF4B250F.toInt()),
                    customSecondaryArgb = keyboard.optInt("customSecondaryArgb", 0xFFFFE9CB.toInt()),
                    keyColorOverrideArgb = keyboard.optNullableInt("keyColorOverrideArgb"),
                    splitOnWideDisplays = keyboard.optBoolean("splitOnWideDisplays", true),
                    hapticFeedbackEnabled = keyboard.optBoolean("hapticFeedbackEnabled", true),
                    heightDp = heightDp,
                    portraitHeightPreset = keyboard.enumValue(
                        "portraitHeightPreset",
                        LauncherKeyboardHeightPreset.BALANCED,
                    ),
                )
            },
            includeAppShortcutsInDiscovery = magicBox.optBoolean("includeAppShortcutsInDiscovery", false),
            automaticAppBubbleTargets = magicBox.optJSONArray("automaticAppBubbleTargets").safeTargets(),
            minkSpaceMiniAppOrder = minkSpaceOrder,
            enabledMinkSpaceMiniApps = enabledMinkSpaceMiniApps,
            minkSpaceTotalScreenShortcut = minkSpaceTotalScreenShortcut,
            minkSpaceMusicApp = minkSpaceMusicApp,
            // Automatic messaging is the product default. Backups created before this
            // preference existed must inherit that default instead of silently opting out.
            sendMessagesAutomatically = messaging.optBoolean("sendMessagesAutomatically", true),
            preferredMessagingPackage = messaging.optNullableString("preferredMessagingPackage")?.safePackage(),
            conversationShortcutVisibility = messaging.optJSONObject("shortcutVisibility")
                ?.let { visibility ->
                    val providers = buildList {
                        val source = visibility.optJSONArray("providers")
                        repeat(minOf(source?.length() ?: 0, MAX_SHORTCUT_VISIBILITY_PROVIDERS)) { index ->
                            val provider = source?.optJSONObject(index) ?: return@repeat
                            val packageName = provider.optString("packageName").safePackage()
                            if (packageName != null) {
                                add(
                                    PortableConversationShortcutProvider(
                                        packageName = packageName,
                                        workProfile = provider.optBoolean("workProfile", false),
                                    ),
                                )
                            }
                        }
                    }.distinct()
                    ConversationShortcutVisibilityBackup(
                        usesAllProviders = visibility.optBoolean("usesAllProviders", true),
                        providers = providers,
                    )
                },
            callAutomatically = calling?.optBoolean("callAutomatically", false) ?: false,
            preferredCallingPackage = calling?.optNullableString("preferredCallingPackage")?.safePackage(),
            quickDrawer = quickDrawer?.let { drawer ->
                QuickDrawerConfig(
                    orderedTargetKeys = drawer.optJSONArray("orderedTargetKeys")
                        ?.safeTargets()
                        ?: legacyDrawerTargets,
                    showMinkPad = drawer.optBoolean("showMinkPad", true),
                    showPrivateSpace = drawer.optBoolean("showPrivateSpace", true),
                    showWorkProfile = drawer.optBoolean("showWorkProfile", true),
                    colorArgb = drawer.optNullableInt("colorArgb"),
                )
            },
            folderIndicatorStyle = appGrid
                ?.enumValueOrNull<AppFolderIndicatorStyle>("folderIndicatorStyle"),
            folderAnimationStyle = appGrid
                ?.enumValueOrNull<AppFolderAnimationStyle>("folderAnimationStyle"),
            homeLayoutStyle = appGrid
                ?.enumValueOrNull<HomeLayoutStyle>("homeLayoutStyle"),
            compactHomeLayoutStyle = appGrid
                ?.enumValueOrNull<CompactHomeLayoutStyle>("compactHomeLayoutStyle"),
            desktopAppLaunchMode = appGrid
                ?.enumValueOrNull<DesktopAppLaunchMode>("desktopAppLaunchMode"),
            desktopMiniAppBarPlacement = appGrid
                ?.desktopEdgeBarPlacement("desktopMiniAppBarPlacement"),
            desktopMinkBarPlacement = appGrid
                ?.desktopEdgeBarPlacement("desktopMinkBarPlacement"),
            classicHomeSlot = appGrid
                ?.takeIf { it.has("classicHomeSlot") }
                ?.let { grid ->
                    ClassicHomeSlotBackup(
                        grid.optNullableString("classicHomeSlot")
                            ?.let(::appGridSlotFromStoredName)
                            ?.takeIf(configurableAppGridSlots::contains),
                    )
                },
            preferredAiPackage = magicBox.optNullableString("preferredAiPackage")?.safePackage(),
            preferredWebPackage = magicBox.optNullableString("preferredWebPackage")?.safePackage(),
            usesAutomaticSocialApps = minkDay.optBoolean("usesAutomaticSocialApps", true),
            socialPackages = minkDay.optJSONArray("socialPackages").safePackages(),
            socialGoalHours = minkDay.optInt("socialGoalHours", 1)
                .coerceIn(MIN_SOCIAL_GOAL_HOURS, MAX_SOCIAL_GOAL_HOURS),
            minkAppPauseMode = minkDay.enumValue("pauseMode", MinkAppPauseMode.NEVER),
            showMinkDayTab = if (minkDay.has("showTab")) minkDay.getBoolean("showTab") else null,
            githubUpdateChecksEnabled = json.optBoolean("githubUpdateChecksEnabled", true),
            minkPadPreferences = json.optJSONObject("minkPad")?.let(MinkPadBackupCodec::decode),
        )
    }

    private fun decodeTodos(array: JSONArray): List<TodoItem> = buildList {
        repeat(minOf(array.length(), MAX_TODOS)) { index ->
            val item = array.optJSONObject(index) ?: return@repeat
            val text = item.optString("text").safeText(MAX_TODO_TEXT_LENGTH)
            if (text.isNotBlank()) {
                add(
                    TodoItem(
                        id = item.optString("id").safeText(128),
                        text = text,
                        completed = item.optBoolean("completed", false),
                    ),
                )
            }
        }
    }

    private inline fun <reified T : Enum<T>> JSONArray?.enumValues(): List<T> = buildList {
        val source = this@enumValues ?: return@buildList
        repeat(minOf(source.length(), MAX_ENUM_VALUES)) { index ->
            runCatching { enumValueOf<T>(source.optString(index)) }.getOrNull()?.let(::add)
        }
    }

    private fun JSONArray?.appGridSlotValues(): List<AppGridSlot> = buildList {
        val source = this@appGridSlotValues ?: return@buildList
        repeat(minOf(source.length(), MAX_ENUM_VALUES)) { index ->
            val value = appGridSlotFromStoredName(source.optString(index))
            value?.let { if (it !in this) add(it) }
        }
    }

    private fun JSONObject.toAppGridAssignment(): AppGridAssignment? = when (optString("type")) {
        "target" -> optString("selectionKey").safeTarget()?.let(AppGridAssignment::Target)
        "folder" -> optString("folderId")
            .safeText(128)
            .takeIf(String::isNotBlank)
            ?.let(AppGridAssignment::Folder)
        else -> null
    }

    private fun AppGridAssignment.toJson(): JSONObject? = when (this) {
        AppGridAssignment.DefaultAction -> null
        is AppGridAssignment.Target -> JSONObject()
            .put("type", "target")
            .put("selectionKey", selectionKey)
        is AppGridAssignment.Folder -> JSONObject()
            .put("type", "folder")
            .put("folderId", folderId)
    }

    private fun JSONArray?.appFolderConfigs(): List<AppFolderConfig> = buildList {
        val source = this@appFolderConfigs ?: return@buildList
        repeat(minOf(source.length(), MAX_APP_FOLDERS)) { index ->
            val folder = source.optJSONObject(index) ?: return@repeat
            val id = folder.optString("id").safeText(128)
            if (id.isBlank() || any { it.id == id }) return@repeat
            val colorArgb = folder.optNullableInt("colorArgb")
            add(
                AppFolderConfig(
                    id = id,
                    customName = folder.optString("customName")
                        .ifBlank { folder.optString("name") }
                        .safeText(MAX_APP_FOLDER_NAME_LENGTH)
                        .takeIf(String::isNotBlank),
                    orderedTargetKeys = folder.optJSONArray("targetKeys").safeTargets(),
                    colorMode = appFolderColorMode(folder.optString("colorMode").takeIf(String::isNotBlank), colorArgb),
                    colorArgb = colorArgb,
                    retainAsContainer = folder.optBoolean("retainAsContainer", false),
                ),
            )
        }
    }

    private fun JSONObject?.launcherIconOverrides(): Map<String, LauncherIconOverride> = buildMap {
        val source = this@launcherIconOverrides ?: return@buildMap
        val keys = source.keys()
        while (keys.hasNext() && size < MAX_TARGETS) {
            val rawSelectionKey = keys.next()
            val selectionKey = rawSelectionKey.safeText(MAX_TARGET_LENGTH)
            val saved = source.optJSONObject(rawSelectionKey) ?: continue
            val iconPackPackage = saved.optString("iconPackPackage").safePackage() ?: continue
            val drawableName = saved.optString("drawableName").safeText(256)
            if (selectionKey.isNotBlank() && drawableName.isNotBlank()) {
                put(selectionKey, LauncherIconOverride(iconPackPackage, drawableName))
            }
        }
    }

    private fun JSONObject?.desktopWindowPlacements(): Map<String, DesktopWindowPlacement> =
        buildMap {
            val source = this@desktopWindowPlacements ?: return@buildMap
            val keys = source.keys()
            while (keys.hasNext() && size < MAX_TARGETS) {
                val rawSelectionKey = keys.next()
                val selectionKey = rawSelectionKey.safeText(MAX_TARGET_LENGTH)
                val placement = runCatching {
                    enumValueOf<DesktopWindowPlacement>(source.optString(rawSelectionKey))
                }.getOrNull()
                if (
                    selectionKey.isNotBlank() &&
                    placement != null &&
                    placement != DesktopWindowPlacement.STANDARD
                ) {
                    put(selectionKey, placement)
                }
            }
        }

    private inline fun <reified T : Enum<T>> JSONObject.enumValue(key: String, fallback: T): T =
        runCatching { enumValueOf<T>(optString(key)) }.getOrDefault(fallback)

    private inline fun <reified T : Enum<T>> JSONObject.enumValueOrNull(key: String): T? =
        optString(key)
            .takeIf(String::isNotBlank)
            ?.let { runCatching { enumValueOf<T>(it) }.getOrNull() }

    private fun encodeDesktopEdgeBarPlacement(
        placement: DesktopEdgeBarPlacement,
    ): JSONObject = JSONObject().apply {
        put("side", placement.side.name)
        put("verticalAnchor", placement.verticalAnchor.name)
    }

    private fun JSONObject.desktopEdgeBarPlacement(key: String): DesktopEdgeBarPlacement? {
        val placement = optJSONObject(key) ?: return null
        val side = placement.enumValueOrNull<DesktopEdgeBarSide>("side") ?: return null
        val anchor = placement.enumValueOrNull<DesktopEdgeBarVerticalAnchor>("verticalAnchor")
            ?: return null
        return DesktopEdgeBarPlacement(side = side, verticalAnchor = anchor)
    }

    private fun JSONArray?.safeTargets(): List<String> = safeStrings(MAX_TARGET_LENGTH)

    private fun JSONArray?.minkSpaceMiniApps(): List<MinkSpaceMiniApp> = buildList {
        val source = this@minkSpaceMiniApps ?: return@buildList
        repeat(minOf(source.length(), MAX_ENUM_VALUES)) { index ->
            MinkSpaceMiniApp.fromStableId(source.optString(index))?.let { miniApp ->
                if (miniApp.readyForHome && miniApp !in this) add(miniApp)
            }
        }
    }

    private fun JSONArray?.safePackages(): List<String> = safeStrings(255)

    private fun JSONArray?.safeStrings(maxLength: Int): List<String> = buildList {
        val source = this@safeStrings ?: return@buildList
        repeat(minOf(source.length(), MAX_TARGETS)) { index ->
            source.optString(index).safeText(maxLength).takeIf(String::isNotBlank)?.let(::add)
        }
    }.distinct()

    private fun String.safeTarget(): String? = safeText(MAX_TARGET_LENGTH).takeIf(String::isNotBlank)

    private fun String.safePackage(): String? = safeText(255).takeIf(String::isNotBlank)

    private fun String.safeText(maxLength: Int): String = trim().take(maxLength)

    private fun JSONObject.putNullable(key: String, value: Any?) {
        put(key, value ?: JSONObject.NULL)
    }

    private fun JSONObject.optNullableString(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf(String::isNotBlank)

    private fun JSONObject.optNullableInt(key: String): Int? =
        if (isNull(key)) null else optInt(key)

    private fun <T : Enum<T>> List<T>.namesJsonArray() = JSONArray().apply {
        this@namesJsonArray.forEach { put(it.name) }
    }

    private fun List<String>.stringsJsonArray() = JSONArray().apply {
        this@stringsJsonArray.forEach(::put)
    }

    private val PORTABILITY_EXCLUSIONS = listOf(
        "androidPermissionsAndSystemRoles",
        "accessibilityAndNotificationAccess",
        "widgetProviderConfigurationAndContent",
        "documentFolderAccess",
        "wallpaperImage",
        "recentQueryHistory",
        "demoData",
        "profilePhoto",
        "minkSpaceCalculatorHistory",
        "minkSpaceMediaSelectionsAndUriGrants",
        "activeMediaSessions",
        "workAndPrivateProfileState",
        "devicePrivateAreaGateway",
        "activeBubbleNotifications",
        "updateCacheAndReminders",
        "minkPadHostsAndSession",
        "smartComposeLearnedRouteLedger",
        "smartComposeLiveReplyHandles",
        "activeConversationNotificationContent",
    )

    private const val MAX_ENUM_VALUES = 100
    private const val MAX_SHORTCUT_VISIBILITY_PROVIDERS = 128
    private const val OPAQUE_ALPHA = 0xFF000000.toInt()
}
