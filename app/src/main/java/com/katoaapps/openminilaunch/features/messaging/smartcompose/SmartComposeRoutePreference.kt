package com.katoaapps.openminilaunch.features.messaging.smartcompose

import com.katoaapps.openminilaunch.features.messaging.MessagingProviderCatalog
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import java.util.Locale

/**
 * A provider choice saved for one favorite or selected for the current compose action.
 *
 * Package-only preferences intentionally remain provider choices. They never claim an Android
 * profile, provider account, or conversation that the user did not explicitly select.
 */
internal sealed interface SmartComposeRoutePreference {
    data object Inherit : SmartComposeRoutePreference
    data object SystemMessages : SmartComposeRoutePreference
    data class Integration(
        val target: SmartComposeRoutePreferenceTarget,
    ) : SmartComposeRoutePreference

    companion object {
        /** Lazily upgrades the old package preference without inventing exact route identity. */
        fun fromLegacyPackage(packageName: String): SmartComposeRoutePreference {
            val cleanPackage = packageName.trim()
            if (cleanPackage.isEmpty()) return Inherit
            val provider = MessagingProviderCatalog.providerForPackage(cleanPackage)
            return Integration(
                SmartComposeRoutePreferenceTarget(
                    integrationId = provider?.id ?: LEGACY_PACKAGE_INTEGRATION_ID,
                    packageName = cleanPackage,
                ),
            )
        }
    }
}

/**
 * Complete preference identity. Nullable exact fields mean "this provider" rather than "this
 * provider conversation" and therefore cannot authorize notification-backed automatic sending.
 */
internal data class SmartComposeRoutePreferenceTarget(
    val integrationId: String,
    val packageName: String,
    val userSerial: Long? = null,
    val providerAccountFingerprint: String? = null,
    val providerConversationFingerprint: String? = null,
    val endpointFingerprint: String? = null,
) {
    init {
        require(integrationId == integrationId.cleanPreferenceIdentity()?.lowercase(Locale.ROOT))
        require(packageName == packageName.cleanPreferenceIdentity())
        require(userSerial == null || userSerial >= 0L)
        require(
            providerAccountFingerprint ==
                providerAccountFingerprint.cleanOptionalPreferenceIdentity(),
        )
        require(
            providerConversationFingerprint ==
                providerConversationFingerprint.cleanOptionalPreferenceIdentity(),
        )
        require(endpointFingerprint == endpointFingerprint.cleanOptionalPreferenceIdentity())
        require(providerConversationFingerprint == null || userSerial != null) {
            "Exact conversation identity must include an Android profile"
        }
        require(
            userSerial != null ||
                (providerAccountFingerprint == null && endpointFingerprint == null),
        ) { "Account and endpoint preferences require an Android profile" }
    }

    val isExactConversation: Boolean
        get() = userSerial != null && providerConversationFingerprint != null

    fun matches(routeKey: SmartComposeRouteKey): Boolean =
        integrationId == routeKey.integrationId &&
            packageName == routeKey.packageName &&
            (userSerial == null || userSerial == routeKey.userSerial) &&
            (providerAccountFingerprint == null ||
                providerAccountFingerprint == routeKey.providerAccountFingerprint) &&
            (providerConversationFingerprint == null ||
                providerConversationFingerprint == routeKey.providerConversationFingerprint) &&
            (endpointFingerprint == null || endpointFingerprint == routeKey.endpointFingerprint)

    companion object {
        fun fromRouteKey(key: SmartComposeRouteKey): SmartComposeRoutePreferenceTarget =
            SmartComposeRoutePreferenceTarget(
                integrationId = key.integrationId,
                packageName = key.packageName,
                userSerial = key.userSerial,
                providerAccountFingerprint = key.providerAccountFingerprint,
                providerConversationFingerprint = key.providerConversationFingerprint,
                endpointFingerprint = key.endpointFingerprint,
            )

        fun fromConversationShortcut(
            integrationId: String,
            shortcut: LauncherShortcutTarget,
            identityFingerprinter: SmartComposeRouteIdentityFingerprinter,
        ): SmartComposeRoutePreferenceTarget {
            require(shortcut.shortcutId.isNotBlank())
            return SmartComposeRoutePreferenceTarget(
                integrationId = integrationId.trim().lowercase(Locale.ROOT),
                packageName = shortcut.packageName,
                userSerial = shortcut.userSerial,
                providerConversationFingerprint = identityFingerprinter.fingerprint(
                    SmartComposeRouteFingerprintPurpose.PROVIDER_CONVERSATION,
                    "${shortcut.packageName}\u0000${shortcut.userSerial}\u0000${shortcut.shortcutId}",
                ),
            )
        }
    }
}

internal enum class SmartComposeRoutePreferenceSource {
    CURRENT_COMPOSE,
    FAVORITE,
    LAUNCHER,
    SYSTEM_DEFAULT,
}

internal data class ResolvedSmartComposeRoutePreference(
    val preference: SmartComposeRoutePreference,
    val source: SmartComposeRoutePreferenceSource,
)

/** Resolves provider choice before Phase 5 is allowed to query executable route candidates. */
internal object SmartComposeRoutePreferenceResolver {
    fun resolve(
        currentComposeChoice: SmartComposeRoutePreference?,
        favoritePreference: SmartComposeRoutePreference,
        launcherPreferredPackage: String?,
    ): ResolvedSmartComposeRoutePreference {
        if (
            currentComposeChoice is SmartComposeRoutePreference.Integration &&
            favoritePreference is SmartComposeRoutePreference.Integration &&
            !currentComposeChoice.target.isExactConversation &&
            favoritePreference.target.isExactConversation &&
            currentComposeChoice.target.packageName == favoritePreference.target.packageName
        ) {
            // Favorites UI historically reduced its exact saved route to a package selection.
            // Preserve the exact favorite route when that package-level choice did not actually
            // select a different provider.
            return ResolvedSmartComposeRoutePreference(
                preference = favoritePreference,
                source = SmartComposeRoutePreferenceSource.FAVORITE,
            )
        }
        currentComposeChoice?.takeUnless { it == SmartComposeRoutePreference.Inherit }?.let {
            return ResolvedSmartComposeRoutePreference(
                preference = it,
                source = SmartComposeRoutePreferenceSource.CURRENT_COMPOSE,
            )
        }
        favoritePreference.takeUnless { it == SmartComposeRoutePreference.Inherit }?.let {
            return ResolvedSmartComposeRoutePreference(
                preference = it,
                source = SmartComposeRoutePreferenceSource.FAVORITE,
            )
        }
        return launcherPreferredPackage
            ?.takeIf(String::isNotBlank)
            ?.let(SmartComposeRoutePreference::fromLegacyPackage)
            ?.let {
                ResolvedSmartComposeRoutePreference(
                    preference = it,
                    source = SmartComposeRoutePreferenceSource.LAUNCHER,
                )
            }
            ?: ResolvedSmartComposeRoutePreference(
                preference = SmartComposeRoutePreference.SystemMessages,
                source = SmartComposeRoutePreferenceSource.SYSTEM_DEFAULT,
            )
    }
}

internal fun SmartComposeRoutePreference.resolvePackage(
    inheritedPackage: String?,
): String? = when (this) {
    SmartComposeRoutePreference.Inherit -> inheritedPackage
    SmartComposeRoutePreference.SystemMessages -> null
    is SmartComposeRoutePreference.Integration -> target.packageName
}

internal const val LEGACY_PACKAGE_INTEGRATION_ID = "legacy-package"

private fun String.cleanPreferenceIdentity(): String? = trim().takeIf(String::isNotEmpty)

private fun String?.cleanOptionalPreferenceIdentity(): String? =
    this?.trim()?.takeIf(String::isNotEmpty)
