package com.katoaapps.minkboard.ui

import com.katoaapps.minkboard.model.BoardId
import com.katoaapps.minkboard.model.BoardSnapshot
import com.katoaapps.minkboard.model.CardId
import com.katoaapps.minkboard.model.CardPlacement

/** Scrolls to and highlights a card on the supplied board without opening its detail dialog. */
data class MinkBoardCardRevealRequest(
    val token: Long,
    val boardId: BoardId,
    val cardId: CardId,
)

internal fun MinkBoardCardRevealRequest.resolveIn(board: BoardSnapshot): CardPlacement? {
    if (board.board.id != boardId) return null
    val card = board.cards.firstOrNull { it.id == cardId } ?: return null
    val index = board.cardsIn(card.statusId).indexOfFirst { it.id == cardId }
    return if (index >= 0) CardPlacement(cardId, card.statusId, index) else null
}
