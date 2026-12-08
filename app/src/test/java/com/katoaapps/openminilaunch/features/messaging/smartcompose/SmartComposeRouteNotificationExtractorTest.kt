package com.katoaapps.openminilaunch.features.messaging.smartcompose

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartComposeRouteNotificationExtractorTest {
    private val extractor = SmartComposeRouteNotificationExtractor<String, String>(
        SmartComposeRouteIdentityFingerprinter { purpose, value ->
            "${purpose.domain}:$value"
        },
    )

    @Test fun messagesSemanticReplyProducesExactEndpointRoute() {
        val result = extractor.extract(
            evidence(
                integration = "system_sms",
                packageName = "com.google.android.apps.messaging",
                endpoint = "endpoint-hash",
                recipient = "contact-lookup",
                actions = listOf(action(semantic = SmartComposeReplySemantic.REPLY)),
            ),
        ) as SmartComposeRouteExtractionResult.Qualified

        assertEquals(SmartComposeRouteIdentityStrength.EXACT, result.candidate.identityStrength)
        assertEquals("reply", result.candidate.replyAction)
    }

    @Test fun oneOwnedFreeFormActionAcceptsMissingSemanticMetadata() {
        val result = extractor.extract(
            evidence(
                integration = "whatsapp",
                packageName = "com.whatsapp",
                actions = listOf(action(semantic = SmartComposeReplySemantic.NONE)),
            ),
        )

        assertTrue(result is SmartComposeRouteExtractionResult.Qualified)
    }

    @Test fun whatsappBusinessRejectsReplyOwnedByAnotherPackage() {
        val result = extractor.extract(
            evidence(
                integration = "whatsapp_business",
                packageName = "com.whatsapp.w4b",
                actions = listOf(
                    action(
                        semantic = SmartComposeReplySemantic.REPLY,
                        creatorPackage = "com.whatsapp",
                    ),
                ),
            ),
        ) as SmartComposeRouteExtractionResult.Rejected

        assertEquals(SmartComposeRouteExtractionRejection.NO_OWNED_REPLY_ACTION, result.reason)
    }

    @Test fun anotherCuratedProviderWorksWhenItDeclaresSemanticReply() {
        val result = extractor.extract(
            evidence(
                integration = "signal",
                packageName = "org.thoughtcrime.securesms",
                actions = listOf(action(semantic = SmartComposeReplySemantic.REPLY)),
            ),
        )

        assertTrue(result is SmartComposeRouteExtractionResult.Qualified)
    }

    @Test fun emailIsNeverAnExecutableMessageRoute() {
        val result = extractor.extract(evidence(isEmail = true))
            as SmartComposeRouteExtractionResult.Rejected

        assertEquals(SmartComposeRouteExtractionRejection.EMAIL, result.reason)
    }

    @Test fun unrelatedFreeFormNotificationIsNotAMessageRoute() {
        val result = extractor.extract(
            evidence(isMessage = false, hasStructuredMessages = false),
        ) as SmartComposeRouteExtractionResult.Rejected

        assertEquals(SmartComposeRouteExtractionRejection.NOT_A_MESSAGE, result.reason)
    }

    @Test fun groupSummaryIsNeverAnExecutableMessageRoute() {
        val result = extractor.extract(
            evidence(isGroupSummary = true),
        ) as SmartComposeRouteExtractionResult.Rejected

        assertEquals(SmartComposeRouteExtractionRejection.GROUP_SUMMARY, result.reason)
    }

    @Test fun replyActionFromAnotherProfileIsRejected() {
        val result = extractor.extract(
            evidence(
                actions = listOf(
                    action(
                        semantic = SmartComposeReplySemantic.REPLY,
                        creatorUserSerial = 11L,
                    ),
                ),
            ),
        ) as SmartComposeRouteExtractionResult.Rejected

        assertEquals(SmartComposeRouteExtractionRejection.NO_OWNED_REPLY_ACTION, result.reason)
    }

    @Test fun aRouteRequiresProviderConversationIdentity() {
        val result = extractor.extract(
            evidence(
                conversation = null,
                recipient = null,
                endpoint = null,
            ),
        ) as SmartComposeRouteExtractionResult.Rejected

        assertEquals(
            SmartComposeRouteExtractionRejection.MISSING_CONVERSATION_IDENTITY,
            result.reason,
        )
    }

    @Test fun providerConversationWithOwnedReplyActionQualifies() {
        val result = extractor.extract(
            evidence(
                integration = "discord",
                packageName = "com.discord",
                recipient = null,
                endpoint = null,
                actions = listOf(action(semantic = SmartComposeReplySemantic.REPLY)),
            ),
        ) as SmartComposeRouteExtractionResult.Qualified

        assertEquals(
            SmartComposeRouteIdentityStrength.PROVIDER_EXACT,
            result.candidate.identityStrength,
        )
    }

    @Test fun providerConversationLabelsRemainPresentationOnly() {
        val presentation = SmartComposeRoutePresentation(
            shortcutLabel = "#chat",
            conversationTitle = "Mink Testers",
            notificationTitle = "Morgan",
            accountLabel = "Community",
            isGroupConversation = true,
        )
        val result = extractor.extract(
            evidence(
                integration = "discord",
                packageName = "com.discord",
                recipient = null,
                endpoint = null,
                presentation = presentation,
            ),
        ) as SmartComposeRouteExtractionResult.Qualified

        assertEquals(presentation, result.candidate.presentation)
        assertTrue("Mink Testers" !in result.candidate.key.toString())
    }

    @Test fun providerConversationWithOneUnlabelledFreeFormActionQualifies() {
        val result = extractor.extract(
            evidence(
                integration = "discord",
                packageName = "com.discord",
                recipient = null,
                endpoint = null,
                actions = listOf(action(semantic = SmartComposeReplySemantic.NONE)),
            ),
        )

        assertTrue(result is SmartComposeRouteExtractionResult.Qualified)
    }

    @Test fun providerConversationWithoutAFreeFormReplyActionIsRejected() {
        val result = extractor.extract(
            evidence(
                integration = "discord",
                packageName = "com.discord",
                recipient = null,
                endpoint = null,
                actions = emptyList(),
            ),
        ) as SmartComposeRouteExtractionResult.Rejected

        assertEquals(SmartComposeRouteExtractionRejection.NO_OWNED_REPLY_ACTION, result.reason)
    }

    @Test fun displayOnlyMessageCannotBecomeARoute() {
        val result = extractor.extract(
            evidence(conversation = null, recipient = null, endpoint = null),
        ) as SmartComposeRouteExtractionResult.Rejected

        assertEquals(
            SmartComposeRouteExtractionRejection.MISSING_CONVERSATION_IDENTITY,
            result.reason,
        )
    }

    @Test fun semanticReplyWinsOverEarlierFallbackAction() {
        val result = extractor.extract(
            evidence(
                actions = listOf(
                    action(name = "fallback", semantic = SmartComposeReplySemantic.NONE),
                    action(name = "semantic", semantic = SmartComposeReplySemantic.REPLY),
                ),
            ),
        ) as SmartComposeRouteExtractionResult.Qualified

        assertEquals("semantic", result.candidate.replyAction)
    }

    @Test fun severalNonSemanticFreeFormActionsFailClosed() {
        val result = extractor.extract(
            evidence(
                actions = listOf(
                    action(name = "first", semantic = SmartComposeReplySemantic.NONE),
                    action(name = "second", semantic = SmartComposeReplySemantic.NONE),
                ),
            ),
        ) as SmartComposeRouteExtractionResult.Rejected

        assertEquals(SmartComposeRouteExtractionRejection.AMBIGUOUS_REPLY_ACTION, result.reason)
    }

    private fun evidence(
        integration: String = "whatsapp",
        packageName: String = "com.whatsapp",
        isEmail: Boolean = false,
        isMessage: Boolean = true,
        hasStructuredMessages: Boolean = true,
        isGroupSummary: Boolean = false,
        conversation: String? = "shortcut-123",
        recipient: String? = "contact-123",
        endpoint: String? = "endpoint-123",
        presentation: SmartComposeRoutePresentation = SmartComposeRoutePresentation.Empty,
        actions: List<SmartComposeReplyActionEvidence<String, String>> = listOf(
            action(semantic = SmartComposeReplySemantic.REPLY),
        ),
    ) = SmartComposeNotificationEvidence(
        integrationId = integration,
        packageName = packageName,
        userSerial = 10L,
        notificationKey = "notification-key",
        observedAtEpochMillis = 1_000L,
        isEmailCategory = isEmail,
        isMessageCategory = isMessage,
        hasStructuredMessages = hasStructuredMessages,
        isGroupSummary = isGroupSummary,
        providerConversationIdentity = conversation,
        minkRecipientIdentity = recipient,
        endpointFingerprint = endpoint,
        presentation = presentation,
        replyActions = actions.map { action ->
            action.copy(
                creatorPackageName = action.creatorPackageName ?: packageName,
                creatorUserSerial = action.creatorUserSerial ?: 10L,
            )
        },
        observationSource = SmartComposeRouteObservationSource.LIVE,
    )

    private fun action(
        name: String = "reply",
        semantic: SmartComposeReplySemantic,
        creatorPackage: String? = null,
        creatorUserSerial: Long? = null,
    ) = SmartComposeReplyActionEvidence(
        action = name,
        freeFormInputs = listOf("input"),
        semantic = semantic,
        creatorPackageName = creatorPackage,
        creatorUserSerial = creatorUserSerial,
    )
}
