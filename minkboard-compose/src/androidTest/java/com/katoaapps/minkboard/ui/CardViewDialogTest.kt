package com.katoaapps.minkboard.ui

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.katoaapps.minkboard.model.Board
import com.katoaapps.minkboard.model.BoardCard
import com.katoaapps.minkboard.model.BoardId
import com.katoaapps.minkboard.model.BoardSnapshot
import com.katoaapps.minkboard.model.BoardStatus
import com.katoaapps.minkboard.model.CardId
import com.katoaapps.minkboard.model.CardUpdate
import com.katoaapps.minkboard.model.StatusId
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CardViewDialogTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun overflowListsCardActionsInProductOrder() {
        val status = testStatus()
        val card = testCard(status = status)

        composeRule.setContent {
            MaterialTheme {
                CardViewDialog(
                    card = card,
                    status = status,
                    isFocusRunningForCard = false,
                    onDismiss = {},
                    onToggleMajor = {},
                    onEdit = {},
                    onManageSubtasks = {},
                    onFocus = {},
                    canMarkDone = true,
                    onMarkDone = {},
                    canSendToTop = true,
                    canSendToBottom = true,
                    onSendToTop = {},
                    onSendToBottom = {},
                    onDuplicate = {},
                    onDelete = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Card options").performClick()

        val actionTops = listOf(
            "Mark done",
            "Subtasks",
            "Start focus timer",
            "Send to top",
            "Send to bottom",
            "Duplicate card",
            "Delete",
        ).map { label ->
            composeRule.onNodeWithText(label).fetchSemanticsNode().boundsInRoot.top
        }
        assertTrue(actionTops.zipWithNext().all { (first, second) -> first < second })
    }

    @Test
    fun titleActionsAreOrderedStarEditOverflowAndStarIsAlwaysToggleable() {
        val status = testStatus()
        val card = testCard(status = status)
        var toggleCount = 0

        composeRule.setContent {
            MaterialTheme {
                CardViewDialog(
                    card = card,
                    status = status,
                    isFocusRunningForCard = false,
                    onDismiss = {},
                    onToggleMajor = { toggleCount += 1 },
                    onEdit = {},
                    onManageSubtasks = {},
                    onFocus = {},
                    canMarkDone = true,
                    onMarkDone = {},
                    canSendToTop = false,
                    canSendToBottom = false,
                    onSendToTop = {},
                    onSendToBottom = {},
                    onDuplicate = {},
                    onDelete = {},
                )
            }
        }

        val actionLefts = listOf(
            "Mark as important",
            "Edit card",
            "Card options",
        ).map { description ->
            composeRule.onNodeWithContentDescription(description)
                .assertExists()
                .fetchSemanticsNode()
                .boundsInRoot
                .left
        }
        assertTrue(actionLefts.zipWithNext().all { (first, second) -> first < second })

        composeRule.onNodeWithContentDescription("Mark as important")
            .assertIsToggleable()
            .assertIsOff()
            .performClick()
        composeRule.runOnIdle { assertEquals(1, toggleCount) }
    }

    @Test
    fun majorStarUsesTheUnmarkAction() {
        val status = testStatus()

        composeRule.setContent {
            MaterialTheme {
                CardViewDialog(
                    card = testCard(status = status, isMajor = true),
                    status = status,
                    isFocusRunningForCard = false,
                    onDismiss = {},
                    onToggleMajor = {},
                    onEdit = {},
                    onManageSubtasks = {},
                    onFocus = {},
                    canMarkDone = true,
                    onMarkDone = {},
                    canSendToTop = false,
                    canSendToBottom = false,
                    onSendToTop = {},
                    onSendToBottom = {},
                    onDuplicate = {},
                    onDelete = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Mark as not important")
            .assertIsToggleable()
            .assertIsOn()
            .assertExists()
    }

    @Test
    fun majorActionUsesExistingUpdatePathWithoutChangingCardDestination() {
        val status = testStatus()
        val card = testCard(
            status = status,
            details = "Keep every field",
            dueDate = LocalDate.of(2026, 12, 31),
            position = 4,
        )
        val board = BoardSnapshot(
            board = Board(
                id = status.boardId,
                name = "Release",
                isLocked = false,
                position = 0,
                createdAtEpochMillis = 1L,
            ),
            statuses = listOf(status),
            cards = listOf(card),
        )
        var updatedCardId: CardId? = null
        var update: CardUpdate? = null
        var destination: StatusId? = null

        composeRule.setContent {
            MaterialTheme {
                MinkBoardCardDialogHost(
                    board = board,
                    openCardId = card.id,
                    activeFocusSession = null,
                    editorState = MinkBoardEditorState.None,
                    onEditorStateChange = {},
                    actions = MinkBoardCardActions(
                        closeCard = {},
                        cloneCard = { _, _, _ -> },
                        updateCardAndMove = { cardId, requestedUpdate, statusId, onSuccess ->
                            updatedCardId = cardId
                            update = requestedUpdate
                            destination = statusId
                            onSuccess(null)
                        },
                        moveCard = { _, _, _, _ -> },
                        deleteCard = { _, _ -> },
                        addSubtask = { _, _, _ -> },
                        updateSubtask = { _, _, _ -> },
                        setSubtaskCompleted = { _, _ -> },
                        deleteSubtask = {},
                        startFocus = { _, _, _, _ -> },
                        stopFocus = {},
                    ),
                )
            }
        }

        composeRule.onNodeWithContentDescription("Mark as important").performClick()

        composeRule.runOnIdle {
            assertEquals(card.id, updatedCardId)
            assertEquals(status.id, destination)
            assertNotNull(update)
            assertEquals(card.title, update?.title)
            assertEquals(card.details, update?.details)
            assertEquals(card.dueDate, update?.dueDate)
            assertTrue(update?.isMajor == true)
            assertEquals(4, card.position)
        }
    }

    private fun testStatus(): BoardStatus {
        val boardId = BoardId("board")
        return BoardStatus(
            id = StatusId("status"),
            boardId = boardId,
            name = "In progress",
            colorArgb = DEFAULT_STATUS_COLOR_ARGB,
            isDoneStatus = false,
            position = 0,
        )
    }

    private fun testCard(
        status: BoardStatus,
        details: String = "",
        dueDate: LocalDate? = null,
        isMajor: Boolean = false,
        position: Int = 0,
    ) = BoardCard(
        id = CardId("card"),
        statusId = status.id,
        title = "Ship the release",
        details = details,
        dueDate = dueDate,
        isMajor = isMajor,
        position = position,
        createdAtEpochMillis = 1L,
        updatedAtEpochMillis = 1L,
        subtasks = emptyList(),
    )
}
