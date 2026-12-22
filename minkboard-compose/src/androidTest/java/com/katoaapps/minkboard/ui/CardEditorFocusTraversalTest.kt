package com.katoaapps.minkboard.ui

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.withKeyDown
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.katoaapps.minkboard.model.BoardCard
import com.katoaapps.minkboard.model.BoardId
import com.katoaapps.minkboard.model.BoardStatus
import com.katoaapps.minkboard.model.CardId
import com.katoaapps.minkboard.model.StatusId
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class CardEditorFocusTraversalTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun newCardTraversesBetweenTextFieldsWithoutLosingMultilineDetails() {
        var draft by mutableStateOf(CardEditorDraft())

        composeRule.setContent {
            MaterialTheme {
                NewCardDialog(
                    draft = draft,
                    onDraftChange = { draft = it },
                    onDismiss = {},
                    onCreate = {},
                )
            }
        }

        val title = textField(CARD_TITLE_FIELD_TEST_TAG)
        val details = textField(CARD_DETAILS_FIELD_TEST_TAG)

        title.assertIsFocused()
        title.performKeyInput { pressKey(Key.Tab) }
        details.assertIsFocused()

        details.performTextReplacement("First line\nSecond line")
        details.performKeyInput {
            withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) }
        }
        title.assertIsFocused()

        title.performImeAction()
        details.assertIsFocused()
        composeRule.runOnIdle {
            assertEquals("First line\nSecond line", draft.details)
        }
    }

    @Test
    fun editCardSkipsNonTextControlsDuringForwardAndReverseTraversal() {
        val boardId = BoardId("board")
        val currentStatus = BoardStatus(
            id = StatusId("current"),
            boardId = boardId,
            name = "In progress",
            colorArgb = DEFAULT_STATUS_COLOR_ARGB,
            isDoneStatus = false,
            position = 0,
        )
        val otherStatus = currentStatus.copy(
            id = StatusId("other"),
            name = "Review",
            position = 1,
        )
        val card = BoardCard(
            id = CardId("card"),
            statusId = currentStatus.id,
            title = "Ship the release",
            details = "Original details",
            dueDate = null,
            isMajor = false,
            position = 0,
            createdAtEpochMillis = 1L,
            updatedAtEpochMillis = 1L,
        )
        var draft by mutableStateOf(
            CardEditorDraft(
                title = card.title,
                details = card.details,
                destinationStatusIdValue = currentStatus.id.value,
            ),
        )

        composeRule.setContent {
            MaterialTheme {
                EditCardDialog(
                    card = card,
                    draft = draft,
                    statuses = listOf(currentStatus, otherStatus),
                    currentStatus = currentStatus,
                    onDraftChange = { draft = it },
                    onDismiss = {},
                    onSave = { _, _ -> },
                )
            }
        }

        val title = textField(CARD_TITLE_FIELD_TEST_TAG)
        val details = textField(CARD_DETAILS_FIELD_TEST_TAG)

        title.assertIsFocused()
        title.performImeAction()
        details.assertIsFocused()

        details.performKeyInput {
            withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) }
        }
        title.assertIsFocused()

        title.performKeyInput { pressKey(Key.Tab) }
        details.assertIsFocused()
    }

    private fun textField(tag: String) =
        composeRule.onNode(hasTestTag(tag).and(hasSetTextAction()))
}
