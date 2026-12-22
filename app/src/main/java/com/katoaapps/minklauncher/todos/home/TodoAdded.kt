package com.katoaapps.minklauncher.todos.home

import com.katoaapps.minkboard.model.BoardId
import com.katoaapps.minkboard.model.CardId

/** A committed Todo and its exact destination, shared by the launcher feedback hosts. */
internal data class TodoAdded(val title: String, val boardId: BoardId, val cardId: CardId)
