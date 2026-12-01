package com.katoaapps.openminilaunch.features.messaging.integratedroutes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IntegratedMessageRouteNotificationExtractorTest {
    private val extractor = IntegratedMessageRouteNotificationExtractor<String, String>(
        IntegratedMessageRouteIdentityFingerprinter { purpose, value ->
            "${purpose.domain}:$value"
        },
    )

    @Test fun messagesSemanticReplyProducesExactDirectRoute() {
        val result = extractor.extract(
            evidence(
                integration = "system_sms",
                packageName = "com.google.android.apps.messaging",
                endpoint = "endpoint-hash",
                recipient = "contact-lookup",
                actions = listOf(action(semantic = IntegratedMessageReplySemantic.REPLY)),
            ),
        ) as IntegratedMessageRouteExtractionResult.Qualified

        assertEquals(IntegratedMessageRouteIdentityStrength.EXACT, result.candidate.identityStrength)
        assertEquals("reply", result.candidate.replyAction)
    }

    @Test fun whatsappVerifiedFallbackAcceptsLegacyFreeFormReply() {
        val result = extractor.extract(
            evidence(
                integration = "whatsapp",
                packageName = "com.whatsapp",
                allowFallback = true,
                actions = listOf(action(semantic = IntegratedMessageReplySemantic.NONE)),
            ),
        )

        assertTrue(result is IntegratedMessageRouteExtractionResult.Qualified)
    }

    @Test fun whatsappBusinessRejectsReplyOwnedByAnotherPackage() {
        val result = extractor.extract(
            evidence(
                integration = "whatsapp_business",
                packageName = "com.whatsapp.w4b",
                actions = listOf(
                    action(
                        semantic = IntegratedMessageReplySemantic.REPLY,
                        creatorPackage = "com.whatsapp",
                    ),
                ),
            ),
        ) as IntegratedMessageRouteExtractionResult.Rejected

        assertEquals(IntegratedMessageRouteExtractionRejection.NO_OWNED_REPLY_ACTION, result.reason)
    }

    @Test fun anotherCuratedProviderWorksWhenItDeclaresSemanticReply() {
        val result = extractor.extract(
            evidence(
                integration = "signal",
                packageName = "org.thoughtcrime.securesms",
                actions = listOf(action(semantic = IntegratedMessageReplySemantic.REPLY)),
            ),
        )

        assertTrue(result is IntegratedMessageRouteExtractionResult.Qualified)
    }

    @Test fun emailIsNeverAnExecutableMessageRoute() {
        val result = extractor.extract(evidence(isEmail = true))
            as IntegratedMessageRouteExtractionResult.Rejected

        assertEquals(IntegratedMessageRouteExtractionRejection.EMAIL, result.reason)
    }

    @Test fun unrelatedFreeFormNotificationIsNotAMessageRoute() {
        val result = extractor.extract(
            evidence(isMessage = false, hasStructuredMessages = false),
        ) as IntegratedMessageRouteExtractionResult.Rejected

        assertEquals(IntegratedMessageRouteExtractionRejection.NOT_A_MESSAGE, result.reason)
    }

    @Test fun groupSummaryIsNeverAnExecutableMessageRoute() {
        val result = extractor.extract(
            evidence(kind = IntegratedMessageRouteKind.GROUP, isGroupSummary = true),
        ) as IntegratedMessageRouteExtractionResult.Rejected

        assertEquals(IntegratedMessageRouteExtractionRejection.GROUP_SUMMARY, result.reason)
    }

    @Test fun replyActionFromAnotherProfileIsRejected() {
        val result = extractor.extract(
            evidence(
                actions = listOf(
                    action(
                        semantic = IntegratedMessageReplySemantic.REPLY,
                        creatorUserSerial = 11L,
                    ),
                ),
            ),
        ) as IntegratedMessageRouteExtractionResult.Rejected

        assertEquals(IntegratedMessageRouteExtractionRejection.NO_OWNED_REPLY_ACTION, result.reason)
    }

    @Test fun groupRequiresProviderConversationIdentity() {
        val result = extractor.extract(
            evidence(
                kind = IntegratedMessageRouteKind.GROUP,
                conversation = null,
                recipient = null,
            ),
        ) as IntegratedMessageRouteExtractionResult.Rejected

        assertEquals(
            IntegratedMessageRouteExtractionRejection.MISSING_CONVERSATION_IDENTITY,
            result.reason,
        )
    }

    @Test fun displayOnlyDirectMessageCannotBecomeARoute() {
        val result = extractor.extract(
            evidence(conversation = null, recipient = null, endpoint = null),
        ) as IntegratedMessageRouteExtractionResult.Rejected

        assertEquals(
            IntegratedMessageRouteExtractionRejection.MISSING_CONVERSATION_IDENTITY,
            result.reason,
        )
    }

    @Test fun semanticReplyWinsOverEarlierFallbackAction() {
        val result = extractor.extract(
            evidence(
                allowFallback = true,
                actions = listOf(
                    action(name = "fallback", semantic = IntegratedMessageReplySemantic.NONE),
                    action(name = "semantic", semantic = IntegratedMessageReplySemantic.REPLY),
                ),
            ),
        ) as IntegratedMessageRouteExtractionResult.Qualified

        assertEquals("semantic", result.candidate.replyAction)
    }

    private fun evidence(
        integration: String = "whatsapp",
        packageName: String = "com.whatsapp",
        isEmail: Boolean = false,
        isMessage: Boolean = true,
        hasStructuredMessages: Boolean = true,
        isGroupSummary: Boolean = false,
        kind: IntegratedMessageRouteKind = IntegratedMessageRouteKind.DIRECT,
        conversation: String? = "shortcut-123",
        recipient: String? = "contact-123",
        endpoint: String? = "endpoint-123",
        allowFallback: Boolean = false,
        actions: List<IntegratedMessageReplyActionEvidence<String, String>> = listOf(
            action(semantic = IntegratedMessageReplySemantic.REPLY),
        ),
    ) = IntegratedMessageNotificationEvidence(
        integrationId = integration,
        packageName = packageName,
        userSerial = 10L,
        notificationKey = "notification-key",
        observedAtEpochMillis = 1_000L,
        isEmailCategory = isEmail,
        isMessageCategory = isMessage,
        hasStructuredMessages = hasStructuredMessages,
        isGroupSummary = isGroupSummary,
        routeKind = kind,
        providerConversationIdentity = conversation,
        minkRecipientIdentity = recipient,
        endpointFingerprint = endpoint,
        allowNonSemanticReplyFallback = allowFallback,
        replyActions = actions.map { action ->
            action.copy(
                creatorPackageName = action.creatorPackageName ?: packageName,
                creatorUserSerial = action.creatorUserSerial ?: 10L,
            )
        },
        observationSource = IntegratedMessageRouteObservationSource.LIVE,
    )

    private fun action(
        name: String = "reply",
        semantic: IntegratedMessageReplySemantic,
        creatorPackage: String? = null,
        creatorUserSerial: Long? = null,
    ) = IntegratedMessageReplyActionEvidence(
        action = name,
        freeFormInputs = listOf("input"),
        semantic = semantic,
        creatorPackageName = creatorPackage,
        creatorUserSerial = creatorUserSerial,
    )
}
