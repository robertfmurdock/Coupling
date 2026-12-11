package com.zegreatrob.coupling.e2e.test

internal data class PlayerConfigView(
    val cardName: String?,
    val badgeOptions: List<String>,
    val selectedBadge: String?,
    val rosterNames: List<String>,
)

internal suspend fun E2eBrowser.readPlayerConfig() = evaluate(readPlayerConfigSnapshot).toView()

private external interface PlayerConfigSnapshot {
    val cardName: String?
    val badgeOptions: Array<String>
    val selectedBadge: String?
    val rosterNames: Array<String>
}

private fun PlayerConfigSnapshot.toView() = PlayerConfigView(
    cardName = cardName,
    badgeOptions = badgeOptions.toList(),
    selectedBadge = selectedBadge,
    rosterNames = rosterNames.toList(),
)

private val readPlayerConfigSnapshot: () -> PlayerConfigSnapshot = js(
    """(function() {
        const badge = document.getElementById('badge');
        const badgeOptions = badge ? Array.from(badge.options) : [];
        const selected = badgeOptions.find(option => option.selected);
        const card = document.querySelector('[data-player-id]');
        const rosterCards = Array.from(document.querySelectorAll('[data-player-roster="Players"] [data-player-id]'));
        return {
            cardName: card ? card.innerText : null,
            badgeOptions: badgeOptions.map(option => option.textContent),
            selectedBadge: selected ? selected.textContent : null,
            rosterNames: rosterCards.map(rosterCard => rosterCard.innerText),
        };
    })""",
)
