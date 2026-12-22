package com.katoaapps.minklauncher.todos.home

import com.katoaapps.minkboard.model.BoardId
import com.katoaapps.minkboard.model.CardId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TodoCardRevealHandoffTest {
    private val todo = TodoAdded("New Todo", BoardId("board-1"), CardId("card-1"))

    @Test fun `only the snackbar action reveals the exact card and cannot replay from Recents`() {
        val handoff = TodoCardRevealHandoff()
        handoff.prepare(101, todo)

        assertNull(handoff.consume(0))
        assertEquals(TodoNavigationRequest(101, todo.boardId, todo.cardId, null), handoff.consume(101))
        assertNull(handoff.consume(101))
    }

    @Test fun `a stale launch cannot steal a newer target on another board`() {
        val handoff = TodoCardRevealHandoff()
        val newTodo = todo.copy(boardId = BoardId("board-2"), cardId = CardId("card-2"))
        handoff.prepare(101, todo)
        handoff.prepare(102, newTodo)

        assertNull(handoff.consume(101))
        assertNull(TodoCardRevealHandoff().consume(102)) // Process restart cannot replay it.
        assertEquals(
            TodoNavigationRequest(102, newTodo.boardId, newTodo.cardId, null),
            handoff.consume(102),
        )
    }
}
