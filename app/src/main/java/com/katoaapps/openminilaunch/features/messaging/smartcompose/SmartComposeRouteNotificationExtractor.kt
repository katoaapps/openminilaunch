package com.katoaapps.openminilaunch.features.messaging.smartcompose

/** Narrow semantic classification so route qualification remains JVM-testable. */
internal enum class SmartComposeReplySemantic {
    REPLY,
    NONE,
    OTHER,
}

internal data class SmartComposeReplyActionEvidence<Action : Any, Input : Any>(
    val action: Action,
    val freeFormInputs: List<Input>,
    val semantic: SmartComposeReplySemantic,
    val creatorPackageName: String?,
    val creatorUserSerial: Long?,
)

/**
 * Privacy-minimized notification facts used by both live ingestion and reconnect priming.
 * Human-readable route labels are presentation metadata only; message bodies remain absent.
 */
internal data class SmartComposeNotificationEvidence<Action : Any, Input : Any>(
    val integrationId: String,
    val packageName: String,
    val userSerial: Long,
    val notificationKey: String,
    val observedAtEpochMillis: Long,
    val isEmailCategory: Boolean,
    val isMessageCategory: Boolean,
    val hasStructuredMessages: Boolean,
    val isGroupSummary: Boolean,
    /** Stable provider-owned identifier, normally Notification.shortcutId. */
    val providerConversationIdentity: String?,
    /** Stable Mink contact lookup key, or the canonical endpoint when no contact is available. */
    val minkRecipientIdentity: String?,
    val endpointFingerprint: String?,
    val presentation: SmartComposeRoutePresentation = SmartComposeRoutePresentation.Empty,
    val replyActions: List<SmartComposeReplyActionEvidence<Action, Input>>,
    val observationSource: SmartComposeRouteObservationSource,
)

internal enum class SmartComposeRouteExtractionRejection {
    EMAIL,
    NOT_A_MESSAGE,
    GROUP_SUMMARY,
    MISSING_CONVERSATION_IDENTITY,
    NO_OWNED_REPLY_ACTION,
    AMBIGUOUS_REPLY_ACTION,
}

internal sealed interface SmartComposeRouteExtractionResult<Action : Any, Input : Any> {
    data class Qualified<Action : Any, Input : Any>(
        val candidate: SmartComposeRouteWriteCandidate<Action, Input>,
    ) : SmartComposeRouteExtractionResult<Action, Input>

    data class Rejected<Action : Any, Input : Any>(
        val reason: SmartComposeRouteExtractionRejection,
    ) : SmartComposeRouteExtractionResult<Action, Input>
}

/** Applies the stricter executable-route policy independently of the Conversations feed. */
internal class SmartComposeRouteNotificationExtractor<Action : Any, Input : Any>(
    private val identityFingerprinter: SmartComposeRouteIdentityFingerprinter,
) {
    fun extract(
        evidence: SmartComposeNotificationEvidence<Action, Input>,
    ): SmartComposeRouteExtractionResult<Action, Input> {
        if (evidence.isEmailCategory) {
            return rejected(SmartComposeRouteExtractionRejection.EMAIL)
        }
        if (!evidence.isMessageCategory && !evidence.hasStructuredMessages) {
            return rejected(SmartComposeRouteExtractionRejection.NOT_A_MESSAGE)
        }
        if (evidence.isGroupSummary) {
            return rejected(SmartComposeRouteExtractionRejection.GROUP_SUMMARY)
        }

        val conversationIdentity = evidence.providerConversationIdentity
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?: evidence.endpointFingerprint
            ?: return rejected(
                SmartComposeRouteExtractionRejection.MISSING_CONVERSATION_IDENTITY,
            )
        val recipientIdentity = evidence.minkRecipientIdentity
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?: conversationIdentity

        val validActions = evidence.replyActions.filter { action ->
            action.freeFormInputs.isNotEmpty() &&
                action.creatorPackageName == evidence.packageName &&
                action.creatorUserSerial == evidence.userSerial
        }
        val replyAction = validActions.firstOrNull {
            it.semantic == SmartComposeReplySemantic.REPLY
        } ?: run {
            // Some messaging apps expose the correct free-form RemoteInput but omit Android's
            // semantic Reply marker. One such action is unambiguous; several must fail closed.
            val unlabelledActions = validActions.filter {
                it.semantic == SmartComposeReplySemantic.NONE
            }
            unlabelledActions.singleOrNull() ?: return rejected(
                if (unlabelledActions.size > 1) {
                    SmartComposeRouteExtractionRejection.AMBIGUOUS_REPLY_ACTION
                } else {
                    SmartComposeRouteExtractionRejection.NO_OWNED_REPLY_ACTION
                },
            )
        }

        val key = SmartComposeRouteKey.create(
            minkRecipientFingerprint = identityFingerprinter.fingerprint(
                SmartComposeRouteFingerprintPurpose.MINK_RECIPIENT,
                recipientIdentity,
            ),
            integrationId = evidence.integrationId,
            packageName = evidence.packageName,
            userSerial = evidence.userSerial,
            providerAccountFingerprint = null,
            providerConversationFingerprint = identityFingerprinter.fingerprint(
                SmartComposeRouteFingerprintPurpose.PROVIDER_CONVERSATION,
                "${evidence.packageName}\u0000${evidence.userSerial}\u0000$conversationIdentity",
            ),
            endpointFingerprint = evidence.endpointFingerprint,
        ) ?: return rejected(
            SmartComposeRouteExtractionRejection.MISSING_CONVERSATION_IDENTITY,
        )

        return SmartComposeRouteExtractionResult.Qualified(
            SmartComposeRouteWriteCandidate(
                key = key,
                identityStrength = if (evidence.endpointFingerprint != null) {
                    SmartComposeRouteIdentityStrength.EXACT
                } else {
                    SmartComposeRouteIdentityStrength.PROVIDER_EXACT
                },
                replyAction = replyAction.action,
                freeFormInputs = replyAction.freeFormInputs.toList(),
                sourceNotificationKey = evidence.notificationKey,
                observedAtEpochMillis = evidence.observedAtEpochMillis,
                observationSource = evidence.observationSource,
                creatorPackageName = requireNotNull(replyAction.creatorPackageName),
                creatorUserSerial = requireNotNull(replyAction.creatorUserSerial),
                presentation = evidence.presentation,
            ),
        )
    }

    private fun rejected(
        reason: SmartComposeRouteExtractionRejection,
    ): SmartComposeRouteExtractionResult.Rejected<Action, Input> =
        SmartComposeRouteExtractionResult.Rejected(reason)
}
