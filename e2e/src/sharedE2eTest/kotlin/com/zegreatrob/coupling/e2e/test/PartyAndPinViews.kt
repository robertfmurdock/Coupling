package com.zegreatrob.coupling.e2e.test

internal data class PartyCardView(val id: String, val name: String?)

internal data class PinCardView(val id: String, val name: String)

internal suspend fun E2eBrowser.readPartyCards() = evaluate(partyCardsSnapshot).let { snapshot ->
    snapshot.ids.zip(snapshot.names).map { (id, name) -> PartyCardView(id, name) }
}

internal suspend fun E2eBrowser.readPinCards() = evaluate(pinCardsSnapshot).let { view ->
    view.pinIds.zip(view.pinNames).map { (id, name) -> PinCardView(id, name) }
}

private external interface PartyCardsSnapshot {
    val ids: Array<String>
    val names: Array<String>
}

private external interface PinCardsSnapshot {
    val pinIds: Array<String>
    val pinNames: Array<String>
}

private val partyCardsSnapshot: () -> PartyCardsSnapshot = js(
    """(function() {
        const cards = Array.from(document.querySelectorAll('[data-party-id]'));
        return {
            ids: cards.map(card => card.getAttribute('data-party-id')),
            names: cards.map(card => card.innerText),
        };
    })""",
)

private val pinCardsSnapshot: () -> PinCardsSnapshot = js(
    """(function() {
        const cards = Array.from(document.querySelectorAll('.pin-name'));
        return {
            pinIds: cards.map(card => card.closest('a').querySelector('[data-pin-button]').getAttribute('data-pin-button')),
            pinNames: cards.map(card => card.innerText),
        };
    })""",
)
