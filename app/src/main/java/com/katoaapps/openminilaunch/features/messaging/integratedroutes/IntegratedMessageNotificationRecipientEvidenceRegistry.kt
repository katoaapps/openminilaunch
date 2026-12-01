package com.katoaapps.openminilaunch.features.messaging.integratedroutes

/** Exact recipient evidence held only long enough to derive privacy-preserving route tokens. */
internal sealed interface IntegratedMessageNotificationRecipientEvidence {
    data class PhoneAddress(val rawAddress: String) :
        IntegratedMessageNotificationRecipientEvidence
}

/**
 * Package-scoped adapter for reliable recipient metadata that is not part of Android's public
 * notification contract. An adapter must never infer identity from display names or message text.
 */
internal interface IntegratedMessageNotificationRecipientEvidenceAdapter {
    val supportedPackages: Set<String>

    fun exactDirectRecipient(
        stringExtra: (String) -> String?,
    ): IntegratedMessageNotificationRecipientEvidence?
}

/**
 * Resolves exact direct-message recipient evidence in trust order.
 *
 * Android-standard evidence always wins. Curated provider adapters are considered only for their
 * declared package names, and group conversations never collapse to one participant's identity.
 */
internal class IntegratedMessageNotificationRecipientEvidenceRegistry(
    adapters: List<IntegratedMessageNotificationRecipientEvidenceAdapter>,
) {
    private val adaptersByPackage = adapters
        .flatMap { adapter -> adapter.supportedPackages.map { packageName -> packageName to adapter } }
        .groupBy({ it.first }, { it.second })

    fun resolve(
        packageName: String,
        isGroupConversation: Boolean,
        standardEvidence: IntegratedMessageNotificationRecipientEvidence?,
        stringExtra: (String) -> String?,
    ): IntegratedMessageNotificationRecipientEvidence? {
        if (isGroupConversation) return null
        standardEvidence.normalized()?.let { return it }
        return adaptersByPackage[packageName]
            .orEmpty()
            .firstNotNullOfOrNull { adapter ->
                adapter.exactDirectRecipient(stringExtra).normalized()
            }
    }

    companion object {
        fun default(): IntegratedMessageNotificationRecipientEvidenceRegistry =
            IntegratedMessageNotificationRecipientEvidenceRegistry(
                adapters = listOf(GoogleMessagesNotificationRecipientEvidenceAdapter),
            )
    }
}

/** Google Messages exposes an exact normalized participant outside the public Android contract. */
private object GoogleMessagesNotificationRecipientEvidenceAdapter :
    IntegratedMessageNotificationRecipientEvidenceAdapter {
    override val supportedPackages = setOf("com.google.android.apps.messaging")

    override fun exactDirectRecipient(
        stringExtra: (String) -> String?,
    ): IntegratedMessageNotificationRecipientEvidence? = stringExtra(
        PARTICIPANT_NORMALIZED_DESTINATION_EXTRA,
    )?.let(IntegratedMessageNotificationRecipientEvidence::PhoneAddress)

    private const val PARTICIPANT_NORMALIZED_DESTINATION_EXTRA =
        "extra_im_notification_participant_normalized_destination"
}

private fun IntegratedMessageNotificationRecipientEvidence?.normalized():
    IntegratedMessageNotificationRecipientEvidence? = when (this) {
    is IntegratedMessageNotificationRecipientEvidence.PhoneAddress -> rawAddress
        .trim()
        .takeIf(String::isNotEmpty)
        ?.let(IntegratedMessageNotificationRecipientEvidence::PhoneAddress)
    null -> null
}
