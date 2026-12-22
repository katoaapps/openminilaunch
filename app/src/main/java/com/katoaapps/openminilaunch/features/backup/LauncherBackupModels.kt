package com.katoaapps.openminilaunch.features.backup

import com.katoaapps.openminilaunch.features.minkspace.MinkSpaceMiniApp
import com.katoaapps.openminilaunch.features.contacts.AndroidFavoriteAttentionTransfer
import com.katoaapps.openminilaunch.features.contacts.AndroidFavoriteMessagingTransfer
import com.katoaapps.openminilaunch.features.minkspace.todo.TodoItem
import com.katoaapps.openminilaunch.features.profile.ProfileCard
import com.katoaapps.openminilaunch.features.profile.ProfileLink
import com.katoaapps.openminilaunch.model.AppFolderConfig
import com.katoaapps.openminilaunch.model.AppFolderAnimationStyle
import com.katoaapps.openminilaunch.model.AppFolderIndicatorStyle
import com.katoaapps.openminilaunch.model.AppGridAssignment
import com.katoaapps.openminilaunch.model.AppGridSlot
import com.katoaapps.openminilaunch.model.CompactHomeLayoutStyle
import com.katoaapps.openminilaunch.model.DesktopAppLaunchMode
import com.katoaapps.openminilaunch.model.DesktopEdgeBarPlacement
import com.katoaapps.openminilaunch.model.DesktopWindowPlacement
import com.katoaapps.openminilaunch.model.FontAppearance
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContact
import com.katoaapps.openminilaunch.model.IconAppearance
import com.katoaapps.openminilaunch.model.HomeLayoutStyle
import com.katoaapps.openminilaunch.model.LauncherIconOverride
import com.katoaapps.openminilaunch.model.MinkAppPauseMode
import com.katoaapps.openminilaunch.model.LauncherKeyboardPreferences
import com.katoaapps.openminilaunch.model.PalettePreference
import com.katoaapps.openminilaunch.model.QuickDrawerConfig
import com.katoaapps.openminilaunch.model.ThemePreference
import com.katoaapps.openminilaunch.model.WidgetRestoreRecipe

internal const val LAUNCHER_BACKUP_FORMAT = "minklauncher-open-backup"
// Schema 6 adds opaque Android-Favorite messaging configuration. Older launchers must reject it
// instead of claiming to restore linked chats while silently dropping that user-authored state.
internal const val LAUNCHER_BACKUP_SCHEMA_VERSION = 6
// Interim 2.0 development builds wrote schema 4 before downgrade compatibility was restored.
internal const val LAUNCHER_BACKUP_MAX_READABLE_SCHEMA_VERSION = 6

/** Portable state that is safe to move between OpenMink distributions on the same device. */
internal data class LauncherBackup(
    val sourceAppVersion: String,
    val exportedAtMillis: Long,
    val launcher: LauncherBackupLayout,
    val settings: LauncherBackupSettings,
    val todos: List<TodoItem>,
    /** Distinguishes an intentionally empty legacy list from a backup that never contained it. */
    val legacyTodosPresent: Boolean = true,
    /** Passphrase-encrypted, versioned MinkBoard launcher envelope. Null means a legacy backup. */
    val minkBoardEnvelope: ByteArray? = null,
    /** Encrypted launcher-owned MinkSpace status visibility; only valid with [minkBoardEnvelope]. */
    val minkBoardHomeEnvelope: ByteArray? = null,
    val profile: ProfileCard?,
    val profileLinks: List<ProfileLink>,
    val widgetRecipes: List<WidgetRestoreRecipe> = emptyList(),
    /** Null means this backup predates portable Mink-created Favorites. */
    val integratedContacts: List<FavoriteIntegratedContact>? = null,
    /** Relative order for portable Mink-created Favorites; Android contact IDs stay local. */
    val integratedContactOrder: List<String>? = null,
    /** Null means this backup predates portable favorite attention colors. */
    val favoriteAttentionColors: Map<String, Int>? = null,
    /** Opaque, export-scoped tokens for best-effort Android favorite color reconciliation. */
    val androidFavoriteAttention: AndroidFavoriteAttentionTransfer? = null,
    /** Opaque declarative choices only. Learned Smart Compose routes are never included. */
    val androidFavoriteMessaging: AndroidFavoriteMessagingTransfer? = null,
)

internal data class LauncherBackupLayout(
    val appGridAssignments: Map<AppGridSlot, AppGridAssignment>,
    val appFolders: List<AppFolderConfig>,
    val appGridOrder: List<AppGridSlot>,
    val confirmedAppGridChoices: List<AppGridSlot>,
    val drawerTargets: List<String>,
    val libraryShortcutTargets: List<String>,
    val iconOverrides: Map<String, LauncherIconOverride> = emptyMap(),
    val desktopWindowPlacements: Map<String, DesktopWindowPlacement> = emptyMap(),
)

internal data class LauncherBackupSettings(
    val themePreference: ThemePreference,
    val palettePreference: PalettePreference = PalettePreference.MINK,
    val hideStatusBar: Boolean,
    val alignHomePanelBottom: Boolean,
    /** Null means this backup predates the two-panel preference. */
    val twoPanelModeForLargeDisplays: Boolean?,
    val showClock: Boolean,
    val showDate: Boolean,
    val showBatteryPercentage: Boolean,
    val use24HourClock: Boolean,
    val homePanelColorArgb: Int,
    val watermelonModeEnabled: Boolean,
    val homePanelTransparency: Float,
    val appBackgroundColorArgb: Int?,
    val appBackgroundPresetId: String?,
    val iconAppearance: IconAppearance,
    val openSoftwareKeyboardOnHome: Boolean,
    /** Null means this backup predates Desktop Home's independent keyboard preference. */
    val openSoftwareKeyboardOnDesktopHome: Boolean? = null,
    /** Null means this backup predates the launcher-owned keyboard. */
    val launcherKeyboardPreferences: LauncherKeyboardPreferences? = null,
    val includeAppShortcutsInDiscovery: Boolean,
    val automaticAppBubbleTargets: List<String>,
    /** Null means this backup predates portable MinkSpace preferences. */
    val minkSpaceMiniAppOrder: List<MinkSpaceMiniApp>?,
    /** Null means this backup predates portable MinkSpace preferences. */
    val enabledMinkSpaceMiniApps: Set<MinkSpaceMiniApp>?,
    /** Null wrapper means this backup predates the shortcut; a null mini-app means explicit Off. */
    val minkSpaceTotalScreenShortcut: MinkSpaceTotalScreenShortcutBackup? = null,
    /** Null wrapper means this backup predates the choice; a null package means Android decides. */
    val minkSpaceMusicApp: MinkSpaceMusicAppBackup? = null,
    val sendMessagesAutomatically: Boolean,
    val preferredMessagingPackage: String?,
    /** Null means this backup predates portable Conversation Center shortcut visibility. */
    val conversationShortcutVisibility: ConversationShortcutVisibilityBackup? = null,
    val callAutomatically: Boolean = false,
    val preferredCallingPackage: String? = null,
    val preferredAiPackage: String?,
    val preferredWebPackage: String?,
    val usesAutomaticSocialApps: Boolean,
    val socialPackages: List<String>,
    val socialGoalHours: Int,
    val minkAppPauseMode: MinkAppPauseMode,
    /** Null means this backup predates the Mink's Day tab visibility preference. */
    val showMinkDayTab: Boolean? = null,
    val githubUpdateChecksEnabled: Boolean,
    val minkPadPreferences: com.katoaapps.minkpad.core.MinkPadPreferences? = null,
    val fontAppearance: FontAppearance = FontAppearance(),
    /** Null means this backup predates Quick Drawer appearance and control preferences. */
    val quickDrawer: QuickDrawerConfig? = null,
    /** Null means this backup predates the folder-indicator preference. */
    val folderIndicatorStyle: AppFolderIndicatorStyle? = null,
    /** Null means this backup predates the folder-animation preference. */
    val folderAnimationStyle: AppFolderAnimationStyle? = null,
    /** Null means this backup predates the optional Classic Home layout. */
    val homeLayoutStyle: HomeLayoutStyle? = null,
    /** Null means this backup predates separate compact-screen Home layouts. */
    val compactHomeLayoutStyle: CompactHomeLayoutStyle? = null,
    /** Null means this backup predates Desktop Home's app-presentation preference. */
    val desktopAppLaunchMode: DesktopAppLaunchMode? = null,
    /** Null means this backup predates persistent Desktop Mini-App rail placement. */
    val desktopMiniAppBarPlacement: DesktopEdgeBarPlacement? = null,
    /** Null means this backup predates persistent Desktop MinkBar placement. */
    val desktopMinkBarPlacement: DesktopEdgeBarPlacement? = null,
    /** Null wrapper means this backup predates the Classic default-folder preference. */
    val classicHomeSlot: ClassicHomeSlotBackup? = null,
)

internal data class ConversationShortcutVisibilityBackup(
    val usesAllProviders: Boolean,
    val providers: List<PortableConversationShortcutProvider> = emptyList(),
)

/** Package plus profile role; Android user serials are installation-local. */
internal data class PortableConversationShortcutProvider(
    val packageName: String,
    val workProfile: Boolean,
)

internal data class ClassicHomeSlotBackup(
    /** Null slot explicitly restores Mini-Apps as Classic Home. */
    val slot: AppGridSlot?,
)

internal data class MinkSpaceTotalScreenShortcutBackup(
    val miniApp: MinkSpaceMiniApp?,
)

internal data class MinkSpaceMusicAppBackup(
    val packageName: String?,
)
