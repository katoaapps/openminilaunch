package com.katoaapps.openminilaunch.features.notifications

import android.app.Notification
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemNotificationCountStoreTest {
    @After
    fun clearStore() {
        SystemNotificationCountStore.clear()
    }

    @Test
    fun `replace counts distinct nonblank notification keys`() {
        SystemNotificationCountStore.replace(listOf("one", "two", "one", ""))

        assertEquals(2, SystemNotificationCountStore.count)
    }

    @Test
    fun `upsert and remove keep count aligned with active keys`() {
        SystemNotificationCountStore.upsert("one")
        SystemNotificationCountStore.upsert("one")
        SystemNotificationCountStore.upsert("two")
        SystemNotificationCountStore.remove("one")

        assertEquals(1, SystemNotificationCountStore.count)
    }

    @Test
    fun `replace reconciles earlier incremental changes`() {
        SystemNotificationCountStore.upsert("old")
        SystemNotificationCountStore.upsert("retained")

        SystemNotificationCountStore.replace(listOf("retained", "new"))

        assertEquals(2, SystemNotificationCountStore.count)
    }

    @Test
    fun `blank and repeated removals are idempotent`() {
        SystemNotificationCountStore.upsert("")
        SystemNotificationCountStore.upsert("one")

        SystemNotificationCountStore.remove("missing")
        SystemNotificationCountStore.remove("one")
        SystemNotificationCountStore.remove("one")

        assertEquals(0, SystemNotificationCountStore.count)
    }

    @Test
    fun `group summaries are not counted as extra shade entries`() {
        assertFalse(isCountedSystemNotification(Notification.FLAG_GROUP_SUMMARY))
        assertTrue(isCountedSystemNotification(Notification.FLAG_ONGOING_EVENT))
    }
}
