package com.katoaapps.openminilaunch.features.messaging.integratedroutes

/** Narrow semantic classification so route qualification remains JVM-testable. */
internal enum class IntegratedMessageReplySemantic {
    REPLY,
    NONE,
    OTHER,
}

internal data class IntegratedMessageReplyActionEvidence<Action : Any, Input : Any>(
    val action: Action,
    val freeFormInputs: List<Input>,
    val semantic: IntegratedMessageReplySemantic,
    val creatorPackageName: String?,
    val creatorUserSerial: Long?,
)

/**
 * Privacy-minimized notification facts used by both live ingestion and reconnect priming.
 *
 * Human-readable titles, names, bodies, and arbitrary provider addresses are deliberately absent.
 */
internal data class IntegratedMessageNotificationEvidence<Action : Any, Input : Any>(
    val integrationId: String,
    val packageName: String,
    val userSerial: Long,
    val notificationKey: String,
    val observedAtEpochMillis: Long,
    val isEmailCategory: Boolean,
    val isMessageCategory: Boolean,
    val hasStructuredMessages: Boolean,
    val isGroupSummary: Boolean,
    val routeKind: IntegratedMessageRouteKind,
    /** Stable provider-owned identifier, normally Notification.shortcutId. */
    val providerConversationIdentity: String?,
    /** Stable Mink contact lookup key, or the canonical endpoint when no contact is available. */
    val minkRecipientIdentity: String?,
    val endpointFingerprint: String?,
    val allowNonSemanticReplyFallback: Boolean,
    val replyActions: List<IntegratedMessageReplyActionEvidence<Action, Input>>,
    val observationSource: IntegratedMessageRouteObservationSource,
)

internal enum class IntegratedMessageRouteExtractionRejection {
    EMAIL,
    NOT_A_MESSAGE,
    GROUP_SUMMARY,
    MISSING_CONVERSATION_IDENTITY,
    MISSING_RECIPIENT_IDENTITY,
    NO_OWNED_REPLY_ACTION,
}

internal sealed interface IntegratedMessageRouteExtractionResult<Action : Any, Input : Any> {
    data class Qualified<Action : Any, Input : Any>(
        val candidate: IntegratedMessageRouteWriteCandidate<Action, Input>,
    ) : IntegratedMessageRouteExtractionResult<Action, Input>

    data class Rejected<Action : Any, Input : Any>(
        val reason: IntegratedMessageRouteExtractionRejection,
    ) : IntegratedMessageRouteExtractionResult<Action, Input>
}

/** Applies the stricter executable-route policy independently of the Conversations feed. */
internal class IntegratedMessageRouteNotificationExtractor<Action : Any, Input : Any>(
    private val identityFingerprinter: IntegratedMessageRouteIdentityFingerprinter,
) {
    fun extract(
        evidence: IntegratedMessageNotificationEvidence<Action, Input>,
    ): IntegratedMessageRouteExtractionResult<Action, Input> {
        if (evidence.isEmailCategory) {
            return rejected(IntegratedMessageRouteExtractionRejection.EMAIL)
        }
        if (!evidence.isMessageCategory && !evidence.hasStructuredMessages) {
            return rejected(IntegratedMessageRouteExtractionRejection.NOT_A_MESSAGE)
        }
        if (evidence.isGroupSummary) {
            return rejected(IntegratedMessageRouteExtractionRejection.GROUP_SUMMARY)
        }

        val conversationIdentity = evidence.providerConversationIdentity
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?: evidence.endpointFingerprint
            ?: return rejected(
                IntegratedMessageRouteExtractionRejection.MISSING_CONVERSATION_IDENTITY,
            )
        if (evidence.routeKind == IntegratedMessageRouteKind.GROUP &&
            evidence.providerConversationIdentity.isNullOrBlank()
        ) {
            return rejected(IntegratedMessageRouteExtractionRejection.MISSING_CONVERSATION_IDENTITY)
        }
        val recipientIdentity = evidence.minkRecipientIdentity
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?: if (evidence.routeKind == IntegratedMessageRouteKind.GROUP) {
                conversationIdentity
            } else {
                null
            }
            ?: return rejected(IntegratedMessageRouteExtractionRejection.MISSING_RECIPIENT_IDENTITY)

        val validActions = evidence.replyActions.filter { action ->
            action.freeFormInputs.isNotEmpty() &&
                action.creatorPackageName == evidence.packageName &&
                action.creatorUserSerial == evidence.userSerial
        }
        val replyAction = validActions.firstOrNull {
            it.semantic == IntegratedMessageReplySemantic.REPLY
        } ?: validActions.firstOrNull {
            evidence.allowNonSemanticReplyFallback &&
                it.semantic == IntegratedMessageReplySemantic.NONE
        } ?: return rejected(IntegratedMessageRouteExtractionRejection.NO_OWNED_REPLY_ACTION)

        val key = IntegratedMessageRouteKey.create(
            minkRecipientFingerprint = identityFingerprinter.fingerprint(
                IntegratedMessageRouteFingerprintPurpose.MINK_RECIPIENT,
                recipientIdentity,
            ),
            integrationId = evidence.integrationId,
            packageName = evidence.packageName,
            userSerial = evidence.userSerial,
            providerAccountFingerprint = null,
            providerConversationFingerprint = identityFingerprinter.fingerprint(
                IntegratedMessageRouteFingerprintPurpose.PROVIDER_CONVERSATION,
                "${evidence.packageName}\u0000${evidence.userSerial}\u0000$conversationIdentity",
            ),
            kind = evidence.routeKind,
            endpointFingerprint = evidence.endpointFingerprint,
        ) ?: return rejected(
            IntegratedMessageRouteExtractionRejection.MISSING_CONVERSATION_IDENTITY,
        )

        return IntegratedMessageRouteExtractionResult.Qualified(
            IntegratedMessageRouteWriteCandidate(
                key = key,
                identityStrength = if (
                    evidence.routeKind == IntegratedMessageRouteKind.DIRECT &&
                    evidence.endpointFingerprint != null
                ) {
                    IntegratedMessageRouteIdentityStrength.EXACT
                } else {
                    IntegratedMessageRouteIdentityStrength.PROVIDER_EXACT
                },
                replyAction = replyAction.action,
                freeFormInputs = replyAction.freeFormInputs.toList(),
                sourceNotificationKey = evidence.notificationKey,
                observedAtEpochMillis = evidence.observedAtEpochMillis,
                observationSource = evidence.observationSource,
                creatorPackageName = requireNotNull(replyAction.creatorPackageName),
                creatorUserSerial = requireNotNull(replyAction.creatorUserSerial),
            ),
        )
    }

    private fun rejected(
        reason: IntegratedMessageRouteExtractionRejection,
    ): IntegratedMessageRouteExtractionResult.Rejected<Action, Input> =
        IntegratedMessageRouteExtractionResult.Rejected(reason)
}
