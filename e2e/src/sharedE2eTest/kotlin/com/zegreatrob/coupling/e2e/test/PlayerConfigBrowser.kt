package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.player.PlayerId

/**
 * Drives the player configuration page. Navigation waits for the page title, [save] waits up to six seconds for the
 * saved name to reach the roster, and each departure waits up to five seconds for the path to change, accepting and
 * recording any dialog. A bounded wait that ends without the change leaves the current state for the assertion.
 */
internal interface PlayerConfigBrowser {
    suspend fun goTo(partyId: PartyId, playerId: PlayerId): PlayerConfigView
    suspend fun goToNew(partyId: PartyId): PlayerConfigView
    suspend fun enterName(name: String)
    suspend fun enterCallSign(adjective: String, noun: String)
    suspend fun selectBadge(name: String)
    suspend fun save(expectedRosterName: String)
    suspend fun retire(): Departure
    suspend fun leaveThroughPartyCard(): Departure
}

internal data class Departure(val path: String, val dialogs: List<String>)

internal data class PlayerConfigView(
    val name: String?,
    val cardName: String?,
    val callSign: Pair<String, String>?,
    val badgeOptions: List<String>,
    val selectedBadge: String?,
    val rosterNames: List<String>,
)

internal const val PLAYER_CONFIG_TITLE = "Player Configuration"
internal const val PLAYER_CONFIG_SAVE_TIMEOUT_MILLIS = 6_000
internal const val PLAYER_CONFIG_DEPARTURE_TIMEOUT_MILLIS = 5_000

internal external interface PlayerConfigSnapshot {
    val name: String?
    val cardName: String?
    val adjective: String?
    val noun: String?
    val badgeOptions: Array<String>
    val selectedBadge: String?
    val rosterNames: Array<String>
}

internal fun PlayerConfigSnapshot.toView() = PlayerConfigView(
    name = name,
    cardName = cardName,
    callSign = adjective?.let { adjective -> noun?.let { noun -> adjective to noun } },
    badgeOptions = badgeOptions.toList(),
    selectedBadge = selectedBadge,
    rosterNames = rosterNames.toList(),
)

internal val readPlayerConfig: () -> PlayerConfigSnapshot = js(
    """(function() {
        const value = id => { const input = document.getElementById(id); return input ? input.value : null; };
        const badge = document.getElementById('badge');
        const badgeOptions = badge ? Array.from(badge.options) : [];
        const selected = badgeOptions.find(option => option.selected);
        const card = document.querySelector('[data-player-id]');
        const rosterLabel = Array.from(document.querySelectorAll('div'))
            .find(div => div.children.length === 0 && div.textContent === 'Players');
        const rosterCards = rosterLabel ? Array.from(rosterLabel.parentElement.querySelectorAll('[data-player-id]')) : [];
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
