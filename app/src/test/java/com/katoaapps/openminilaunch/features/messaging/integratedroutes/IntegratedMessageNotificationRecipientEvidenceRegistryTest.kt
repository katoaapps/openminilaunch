package com.katoaapps.openminilaunch.features.messaging.integratedroutes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IntegratedMessageNotificationRecipientEvidenceRegistryTest {
    private val registry = IntegratedMessageNotificationRecipientEvidenceRegistry.default()

    @Test fun standardAndroidEvidenceRemainsTheProviderNeutralFirstChoice() {
        assertEquals(
            phone("+12225550100"),
            registry.resolve(
                packageName = GOOGLE_MESSAGES,
                isGroupConversation = false,
                standardEvidence = phone("+12225550100"),
                stringExtra = extras(GOOGLE_DESTINATION to "+12225550101"),
            ),
        )
    }

    @Test fun googleMessagesAdapterCanSupplyItsExactNormalizedParticipant() {
        assertEquals(
            phone("+12225550101"),
            registry.resolve(
                packageName = GOOGLE_MESSAGES,
                isGroupConversation = false,
                standardEvidence = null,
                stringExtra = extras(GOOGLE_DESTINATION to " +12225550101 "),
            ),
        )
    }

    @Test fun anotherPackageCannotUseTheGoogleMessagesPrivateExtra() {
        assertNull(
            registry.resolve(
                packageName = "example.untrusted.messaging",
                isGroupConversation = false,
                standardEvidence = null,
                stringExtra = extras(GOOGLE_DESTINATION to "+12225550101"),
            ),
        )
    }

    @Test fun groupConversationNeverUsesOneParticipantsIdentity() {
        assertNull(
            registry.resolve(
                packageName = GOOGLE_MESSAGES,
                isGroupConversation = true,
                standardEvidence = phone("+12225550100"),
                stringExtra = extras(GOOGLE_DESTINATION to "+12225550101"),
            ),
        )
    }

    @Test fun blankEvidenceIsIgnored() {
        assertNull(
            registry.resolve(
                packageName = GOOGLE_MESSAGES,
                isGroupConversation = false,
                standardEvidence = phone(" "),
                stringExtra = extras(GOOGLE_DESTINATION to " "),
            ),
        )
    }

    @Test fun registryAllowsAnotherCuratedAdapterWithoutChangingTheExtractor() {
        val additionalRegistry = IntegratedMessageNotificationRecipientEvidenceRegistry(
            adapters = listOf(
                object : IntegratedMessageNotificationRecipientEvidenceAdapter {
                    override val supportedPackages = setOf("example.future.provider")

                    override fun exactDirectRecipient(
                        stringExtra: (String) -> String?,
                    ): IntegratedMessageNotificationRecipientEvidence? =
                        stringExtra("future.recipient")?.let(::phone)
                },
            ),
        )

        assertEquals(
            phone("+442079460018"),
            additionalRegistry.resolve(
                packageName = "example.future.provider",
                isGroupConversation = false,
                standardEvidence = null,
                stringExtra = extras("future.recipient" to "+442079460018"),
            ),
        )
    }

    private fun phone(rawAddress: String) =
        IntegratedMessageNotificationRecipientEvidence.PhoneAddress(rawAddress)

    private fun extras(vararg values: Pair<String, String>): (String) -> String? {
        val extras = values.toMap()
        return extras::get
    }

    private companion object {
        const val GOOGLE_MESSAGES = "com.google.android.apps.messaging"
        const val GOOGLE_DESTINATION =
            "extra_im_notification_participant_normalized_destination"
    }
}
