package com.katoaapps.openminilaunch.ui.magic.communication

import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreference
import com.katoaapps.openminilaunch.features.messaging.smartcompose.SmartComposeRoutePreferenceTarget
import com.katoaapps.openminilaunch.model.AndroidContactPhone
import com.katoaapps.openminilaunch.model.FavoriteAndroidContact
import com.katoaapps.openminilaunch.model.FavoriteContact
import com.katoaapps.openminilaunch.model.FavoriteContactActionRoutes
import com.katoaapps.openminilaunch.model.FavoriteContactId
import com.katoaapps.openminilaunch.model.FavoriteIntegratedContact
import com.katoaapps.openminilaunch.model.IntegratedContactEndpoint
import com.katoaapps.openminilaunch.model.ProviderAddressType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MagicFavoriteContactSelectionTest {
    @Test fun singlePhoneFavoriteBecomesAnAddressRecipient() {
        val contact = androidFavorite(phone("+15551230000", "Mobile"))

        val selection = resolve(contact)

        assertTrue(selection is MagicFavoriteContactSelection.Address)
        selection as MagicFavoriteContactSelection.Address
        assertEquals("+15551230000", selection.recipient.address)
        assertEquals("lookup", selection.recipient.contactLookupKey)
        assertEquals(false, selection.providerRouteOverridden)
    }

    @Test fun multiplePhoneFavoriteRequiresAnExplicitChoice() {
        val contact = androidFavorite(
            phone("+15551230000", "Mobile"),
            phone("+15559870000", "Work"),
        )

        val selection = resolve(contact)

        assertTrue(selection is MagicFavoriteContactSelection.ChoosePhone)
        assertEquals(2, (selection as MagicFavoriteContactSelection.ChoosePhone).phones.size)
    }

    @Test fun providerAddressFavoriteRetainsItsExplicitProvider() {
        val contact = FavoriteIntegratedContact(
            id = FavoriteContactId.Integrated("integrated"),
            displayName = "Kelsey",
            endpoints = listOf(
                IntegratedContactEndpoint.ProviderAddress(
                    providerId = "whatsapp",
                    packageName = "com.example.whatsapp",
                    addressType = ProviderAddressType.PHONE,
                    address = "+15551230000",
                ),
            ),
        )

        val selection = resolve(contact)

        assertTrue(selection is MagicFavoriteContactSelection.Address)
        selection as MagicFavoriteContactSelection.Address
        assertEquals("com.example.whatsapp", selection.providerPackage)
        assertTrue(selection.providerRouteOverridden)
    }

    @Test fun androidFavoriteAppCueUsesItsExplicitProvider() {
        val routes = FavoriteContactActionRoutes(
            message = SmartComposeRoutePreference.Integration(
                SmartComposeRoutePreferenceTarget(
                    integrationId = "messages",
                    packageName = "com.example.messages",
                ),
            ),
        )

        assertEquals(
            "com.example.messages",
            androidFavorite(phone("+15551230000", "Mobile")).magicMessageAppPackage(
                routes = routes,
                inheritedPackage = "com.example.discord",
                systemMessagingPackage = "com.example.sms",
            ),
        )
    }

    @Test fun systemMessagesFavoriteAppCueUsesTheDefaultSmsApp() {
        assertEquals(
            "com.example.sms",
            androidFavorite(phone("+15551230000", "Mobile")).magicMessageAppPackage(
                routes = FavoriteContactActionRoutes(
                    message = SmartComposeRoutePreference.SystemMessages,
                ),
                inheritedPackage = "com.example.discord",
                systemMessagingPackage = "com.example.sms",
            ),
        )
    }

    private fun resolve(
        favorite: FavoriteContact,
    ): MagicFavoriteContactSelection = resolveMagicFavoriteContact(
        favorite = favorite,
        routes = FavoriteContactActionRoutes(),
        resolveShortcut = { null },
        providerInstalled = { true },
        appLabel = { "Provider" },
    )

    private fun androidFavorite(
        vararg phones: AndroidContactPhone,
    ) = FavoriteAndroidContact(
        id = FavoriteContactId.Android("lookup"),
        contactUri = "content://contacts/lookup",
        displayName = "Kelsey",
        photoUri = null,
        organization = null,
        phones = phones.toList(),
    )

    private fun phone(number: String, label: String) = AndroidContactPhone(
        rawNumber = number,
        normalizedNumber = number,
        label = label,
        isPrimary = false,
        isSuperPrimary = false,
    )
}
