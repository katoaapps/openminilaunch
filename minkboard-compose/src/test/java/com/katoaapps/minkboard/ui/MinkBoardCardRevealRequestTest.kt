package com.katoaapps.minkboard.ui

import com.katoaapps.minkboard.model.Board
import com.katoaapps.minkboard.model.BoardCard
import com.katoaapps.minkboard.model.BoardId
import com.katoaapps.minkboard.model.BoardSnapshot
import com.katoaapps.minkboard.model.CardId
import com.katoaapps.minkboard.model.CardPlacement
import com.katoaapps.minkboard.model.StatusId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MinkBoardCardRevealRequestTest {
    private val boardId = BoardId("board")
    private val request = MinkBoardCardRevealRequest(1, boardId, CardId("new"))

    @Test fun `reveal uses the current status and position rather than guessing top of intake`() {
        val snapshot = board(
            card("other", "today", 30),
            card("new", "today", 10),
            card("older", "today", 0),
            card("inbox card", "inbox", 1),
        )
        assertEquals(CardPlacement(request.cardId, StatusId("today"), 1), request.resolveIn(snapshot))
    }

    @Test fun `reveal does not resolve against a different board or a missing card`() {
        val snapshot = board(card("new", "inbox", 0))
        assertNull(request.resolveIn(snapshot.copy(board = snapshot.board.copy(id = BoardId("other")))))
        assertNull(request.resolveIn(board(card("older", "inbox", 0))))
    }

    private fun board(vararg cards: BoardCard) = BoardSnapshot(
        board = Board(boardId, "Board", false, 0, 0),
        statuses = emptyList(),
        cards = cards.toList(),
    )

    private fun card(id: String, status: String, position: Int) = BoardCard(
        id = CardId(id),
        statusId = StatusId(status),
        title = id,
        details = "",
        dueDate = null,
        isMajor = false,
        position = position,
        createdAtEpochMillis = 0,
        updatedAtEpochMillis = 0,
    )
}
