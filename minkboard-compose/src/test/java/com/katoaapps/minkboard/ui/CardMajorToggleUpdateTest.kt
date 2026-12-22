package com.katoaapps.minkboard.ui

import com.katoaapps.minkboard.model.BoardCard
import com.katoaapps.minkboard.model.CardId
import com.katoaapps.minkboard.model.StatusId
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CardMajorToggleUpdateTest {
    @Test
    fun toggleToImportantPreservesAllEditableCardFields() {
        val card = testCard(isMajor = false)

        val update = card.toMajorToggleUpdate()

        assertEquals(card.title, update.title)
        assertEquals(card.details, update.details)
        assertEquals(card.dueDate, update.dueDate)
        assertTrue(update.isMajor)
    }

    @Test
    fun toggleFromImportantClearsOnlyTheImportantState() {
        val card = testCard(isMajor = true)

        val update = card.toMajorToggleUpdate()

        assertEquals(card.title, update.title)
        assertEquals(card.details, update.details)
        assertEquals(card.dueDate, update.dueDate)
        assertFalse(update.isMajor)
    }

    private fun testCard(isMajor: Boolean) = BoardCard(
        id = CardId("card"),
        statusId = StatusId("status"),
        title = "Ship the release",
        details = "Keep every field",
        dueDate = LocalDate.of(2026, 12, 31),
        isMajor = isMajor,
        position = 4,
        createdAtEpochMillis = 1L,
        updatedAtEpochMillis = 1L,
    )
}
