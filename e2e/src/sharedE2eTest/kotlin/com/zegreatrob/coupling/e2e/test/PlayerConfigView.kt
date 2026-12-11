package com.zegreatrob.coupling.e2e.test

internal data class PlayerConfigView(
    val cardName: String?,
    val rosterNames: List<String>,
)

internal suspend fun E2eBrowser.readPlayerConfig() = evaluate(readPlayerConfigSnapshot).toView()

private external interface PlayerConfigSnapshot {
    val cardName: String?
    val rosterNames: Array<String>
}

private fun PlayerConfigSnapshot.toView() = PlayerConfigView(
    cardName = cardName,
    rosterNames = rosterNames.toList(),
)

private val readPlayerConfigSnapshot: () -> PlayerConfigSnapshot = js(
    """(function() {
        const card = document.querySelector('[data-player-id]');
        const rosterCards = Array.from(document.querySelectorAll('[data-player-roster="Players"] [data-player-id]'));
        return {
            cardName: card && card.getClientRects().length > 0 && getComputedStyle(card).visibility !== 'hidden' ? card.innerText : null,
            rosterNames: rosterCards.map(rosterCard => rosterCard.innerText),
        };
    })""",
)
