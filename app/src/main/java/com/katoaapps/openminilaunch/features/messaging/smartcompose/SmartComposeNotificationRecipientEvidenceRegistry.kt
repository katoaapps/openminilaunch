package com.katoaapps.openminilaunch.features.messaging.smartcompose

/** Exact recipient evidence held only long enough to derive privacy-preserving route tokens. */
internal sealed interface SmartComposeNotificationRecipientEvidence {
    data class PhoneAddress(val rawAddress: String) :
        SmartComposeNotificationRecipientEvidence
}

/**
 * Package-scoped adapter for reliable recipient metadata that is not part of Android's public
 * notification contract. An adapter must never infer identity from display names or message text.
 */
internal interface SmartComposeNotificationRecipientEvidenceAdapter {
    val supportedPackages: Set<String>

    fun exactDirectRecipient(
        stringExtra: (String) -> String?,
    ): SmartComposeNotificationRecipientEvidence?
}

/**
 * Resolves exact direct-message recipient evidence in trust order.
 *
 * Android-standard evidence always wins. Curated provider adapters are considered only for their
 * declared package names, and group conversations never collapse to one participant's identity.
 */
internal class SmartComposeNotificationRecipientEvidenceRegistry(
    adapters: List<SmartComposeNotificationRecipientEvidenceAdapter>,
) {
    private val adaptersByPackage = adapters
        .flatMap { adapter -> adapter.supportedPackages.map { packageName -> packageName to adapter } }
        .groupBy({ it.first }, { it.second })

    fun resolve(
        packageName: String,
        isGroupConversation: Boolean,
        standardEvidence: SmartComposeNotificationRecipientEvidence?,
        stringExtra: (String) -> String?,
    ): SmartComposeNotificationRecipientEvidence? {
        if (isGroupConversation) return null
        standardEvidence.normalized()?.let { return it }
        return adaptersByPackage[packageName]
            .orEmpty()
            .firstNotNullOfOrNull { adapter ->
                adapter.exactDirectRecipient(stringExtra).normalized()
            }
    }

    companion object {
        fun default(): SmartComposeNotificationRecipientEvidenceRegistry =
            SmartComposeNotificationRecipientEvidenceRegistry(
                adapters = listOf(GoogleMessagesNotificationRecipientEvidenceAdapter),
            )
    }
}

/** Google Messages exposes an exact normalized participant outside the public Android contract. */
private object GoogleMessagesNotificationRecipientEvidenceAdapter :
    SmartComposeNotificationRecipientEvidenceAdapter {
    override val supportedPackages = setOf("com.google.android.apps.messaging")

    override fun exactDirectRecipient(
        stringExtra: (String) -> String?,
    ): SmartComposeNotificationRecipientEvidence? = stringExtra(
        PARTICIPANT_NORMALIZED_DESTINATION_EXTRA,
    )?.let(SmartComposeNotificationRecipientEvidence::PhoneAddress)

    private const val PARTICIPANT_NORMALIZED_DESTINATION_EXTRA =
        "extra_im_notification_participant_normalized_destination"
}

private fun SmartComposeNotificationRecipientEvidence?.normalized():
    SmartComposeNotificationRecipientEvidence? = when (this) {
    is SmartComposeNotificationRecipientEvidence.PhoneAddress -> rawAddress
        .trim()
        .takeIf(String::isNotEmpty)
        ?.let(SmartComposeNotificationRecipientEvidence::PhoneAddress)
    null -> null
}
