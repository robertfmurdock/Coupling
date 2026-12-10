package com.zegreatrob.coupling.e2e.test

internal data class PlayerConfigView(
    val name: String?,
    val cardName: String?,
    val callSign: CallSign?,
    val badgeOptions: List<String>,
    val selectedBadge: String?,
    val rosterNames: List<String>,
)

internal data class CallSign(val adjective: String, val noun: String)

internal suspend fun E2eBrowser.readPlayerConfig() = evaluate(readPlayerConfigSnapshot).toView()

private external interface PlayerConfigSnapshot {
    val name: String?
    val cardName: String?
    val adjective: String?
    val noun: String?
    val badgeOptions: Array<String>
    val selectedBadge: String?
    val rosterNames: Array<String>
}

private fun PlayerConfigSnapshot.toView() = PlayerConfigView(
    name = name,
    cardName = cardName,
    callSign = adjective?.let { adjective -> noun?.let { noun -> CallSign(adjective, noun) } },
    badgeOptions = badgeOptions.toList(),
    selectedBadge = selectedBadge,
    rosterNames = rosterNames.toList(),
)

private val readPlayerConfigSnapshot: () -> PlayerConfigSnapshot = js(
    """(function() {
        const value = id => { const input = document.getElementById(id); return input ? input.value : null; };
        const badge = document.getElementById('badge');
        const badgeOptions = badge ? Array.from(badge.options) : [];
        const selected = badgeOptions.find(option => option.selected);
        const card = document.querySelector('[data-player-id]');
        const rosterCards = Array.from(document.querySelectorAll('[data-player-roster="Players"] [data-player-id]'));
        return {
            name: value('player-name'),
            cardName: card ? card.innerText : null,
            adjective: value('adjective-input'),
            noun: value('noun-input'),
            badgeOptions: badgeOptions.map(option => option.textContent),
            selectedBadge: selected ? selected.textContent : null,
            rosterNames: rosterCards.map(rosterCard => rosterCard.innerText),
        };
    })""",
)
