package com.katoaapps.openminilaunch.ui.conversations

import android.content.ComponentName
import com.katoaapps.openminilaunch.features.messaging.MessagingProviderOption
import com.katoaapps.openminilaunch.features.messaging.MessagingSupportTier
import com.katoaapps.openminilaunch.model.LauncherAppTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoriteMessagingClientsTest {
    @Test fun providerCreatesOneExactClientForEachInstalledProfile() {
        val option = MessagingProviderOption(
            id = "whatsapp",
            label = "WhatsApp",
            preferencePackageName = "com.whatsapp",
            installedPackageName = "com.whatsapp",
            supportTier = MessagingSupportTier.CONTACT_AND_DRAFT,
            bundledIconRes = null,
            installed = true,
        )
        val clients = option.toFavoriteMessagingAppClients(
            listOf(
                app(serial = 0L, work = false),
                app(serial = 10L, work = true),
            ),
        )

        assertEquals(listOf(0L, 10L), clients.map { it.userSerial })
        assertFalse(clients.first().workProfile)
        assertTrue(clients.last().workProfile)
        assertEquals(2, clients.map { it.key }.toSet().size)
    }

    private fun app(serial: Long, work: Boolean) = LauncherAppTarget(
        label = "WhatsApp",
        packageName = "com.whatsapp",
        componentName = ComponentName("com.whatsapp", "com.whatsapp.Main"),
        userSerial = serial,
        isWorkProfile = work,
        selectionKey = "app:$serial:com.whatsapp/.Main",
    )
}
