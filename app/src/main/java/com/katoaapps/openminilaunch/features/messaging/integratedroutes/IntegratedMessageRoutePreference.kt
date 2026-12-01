package com.katoaapps.openminilaunch.features.messaging.integratedroutes

import com.katoaapps.openminilaunch.features.messaging.MessagingProviderCatalog
import com.katoaapps.openminilaunch.model.LauncherShortcutTarget
import java.util.Locale

/**
 * A provider choice saved for one favorite or selected for the current compose action.
 *
 * Package-only preferences intentionally remain provider choices. They never claim an Android
 * profile, provider account, or conversation that the user did not explicitly select.
 */
internal sealed interface IntegratedMessageRoutePreference {
    data object Inherit : IntegratedMessageRoutePreference
    data object SystemMessages : IntegratedMessageRoutePreference
    data class Integration(
        val target: IntegratedMessageRoutePreferenceTarget,
    ) : IntegratedMessageRoutePreference

    companion object {
        /** Lazily upgrades the old package preference without inventing exact route identity. */
        fun fromLegacyPackage(packageName: String): IntegratedMessageRoutePreference {
            val cleanPackage = packageName.trim()
            if (cleanPackage.isEmpty()) return Inherit
            val provider = MessagingProviderCatalog.providerForPackage(cleanPackage)
            return Integration(
                IntegratedMessageRoutePreferenceTarget(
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
internal data class IntegratedMessageRoutePreferenceTarget(
    val integrationId: String,
    val packageName: String,
    val userSerial: Long? = null,
    val providerAccountFingerprint: String? = null,
    val providerConversationFingerprint: String? = null,
    val kind: IntegratedMessageRouteKind? = null,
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
        require(
            (providerConversationFingerprint == null && kind == null) ||
                (userSerial != null && providerConversationFingerprint != null && kind != null),
        ) { "Exact conversation identity must be complete" }
        require(
            userSerial != null ||
                (providerAccountFingerprint == null && endpointFingerprint == null),
        ) { "Account and endpoint preferences require an Android profile" }
    }

    val isExactConversation: Boolean
        get() = userSerial != null && providerConversationFingerprint != null && kind != null

    fun matches(routeKey: IntegratedMessageRouteKey): Boolean =
        integrationId == routeKey.integrationId &&
            packageName == routeKey.packageName &&
            (userSerial == null || userSerial == routeKey.userSerial) &&
            (providerAccountFingerprint == null ||
                providerAccountFingerprint == routeKey.providerAccountFingerprint) &&
            (providerConversationFingerprint == null ||
                providerConversationFingerprint == routeKey.providerConversationFingerprint) &&
            (kind == null || kind == routeKey.kind) &&
            (endpointFingerprint == null || endpointFingerprint == routeKey.endpointFingerprint)

    companion object {
        fun fromRouteKey(key: IntegratedMessageRouteKey): IntegratedMessageRoutePreferenceTarget =
            IntegratedMessageRoutePreferenceTarget(
                integrationId = key.integrationId,
                packageName = key.packageName,
                userSerial = key.userSerial,
                providerAccountFingerprint = key.providerAccountFingerprint,
                providerConversationFingerprint = key.providerConversationFingerprint,
                kind = key.kind,
                endpointFingerprint = key.endpointFingerprint,
            )

        fun fromConversationShortcut(
            integrationId: String,
            shortcut: LauncherShortcutTarget,
            kind: IntegratedMessageRouteKind,
            identityFingerprinter: IntegratedMessageRouteIdentityFingerprinter,
        ): IntegratedMessageRoutePreferenceTarget {
            require(shortcut.shortcutId.isNotBlank())
            return IntegratedMessageRoutePreferenceTarget(
                integrationId = integrationId.trim().lowercase(Locale.ROOT),
                packageName = shortcut.packageName,
                userSerial = shortcut.userSerial,
                providerConversationFingerprint = identityFingerprinter.fingerprint(
                    IntegratedMessageRouteFingerprintPurpose.PROVIDER_CONVERSATION,
                    "${shortcut.packageName}\u0000${shortcut.userSerial}\u0000${shortcut.shortcutId}",
                ),
                kind = kind,
            )
        }
    }
}

internal enum class IntegratedMessageRoutePreferenceSource {
    CURRENT_COMPOSE,
    FAVORITE,
    LAUNCHER,
    SYSTEM_DEFAULT,
}

internal data class ResolvedIntegratedMessageRoutePreference(
    val preference: IntegratedMessageRoutePreference,
    val source: IntegratedMessageRoutePreferenceSource,
)

/** Resolves provider choice before Phase 5 is allowed to query executable route candidates. */
internal object IntegratedMessageRoutePreferenceResolver {
    fun resolve(
        currentComposeChoice: IntegratedMessageRoutePreference?,
        favoritePreference: IntegratedMessageRoutePreference,
        launcherPreferredPackage: String?,
    ): ResolvedIntegratedMessageRoutePreference {
        currentComposeChoice?.takeUnless { it == IntegratedMessageRoutePreference.Inherit }?.let {
            return ResolvedIntegratedMessageRoutePreference(
                preference = it,
                source = IntegratedMessageRoutePreferenceSource.CURRENT_COMPOSE,
            )
        }
        favoritePreference.takeUnless { it == IntegratedMessageRoutePreference.Inherit }?.let {
            return ResolvedIntegratedMessageRoutePreference(
                preference = it,
                source = IntegratedMessageRoutePreferenceSource.FAVORITE,
            )
        }
        return launcherPreferredPackage
            ?.takeIf(String::isNotBlank)
            ?.let(IntegratedMessageRoutePreference::fromLegacyPackage)
            ?.let {
                ResolvedIntegratedMessageRoutePreference(
                    preference = it,
                    source = IntegratedMessageRoutePreferenceSource.LAUNCHER,
                )
            }
            ?: ResolvedIntegratedMessageRoutePreference(
                preference = IntegratedMessageRoutePreference.SystemMessages,
                source = IntegratedMessageRoutePreferenceSource.SYSTEM_DEFAULT,
            )
    }
}

internal fun IntegratedMessageRoutePreference.resolvePackage(
    inheritedPackage: String?,
): String? = when (this) {
    IntegratedMessageRoutePreference.Inherit -> inheritedPackage
    IntegratedMessageRoutePreference.SystemMessages -> null
    is IntegratedMessageRoutePreference.Integration -> target.packageName
}

internal const val LEGACY_PACKAGE_INTEGRATION_ID = "legacy-package"

private fun String.cleanPreferenceIdentity(): String? = trim().takeIf(String::isNotEmpty)

private fun String?.cleanOptionalPreferenceIdentity(): String? =
    this?.trim()?.takeIf(String::isNotEmpty)
