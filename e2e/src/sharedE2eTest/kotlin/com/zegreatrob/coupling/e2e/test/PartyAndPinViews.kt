package com.zegreatrob.coupling.e2e.test

internal data class PartyCardView(val id: String, val name: String?)

internal data class PartyConfigView(
    val name: String?,
    val email: String?,
    val id: String?,
    val callSigns: Boolean,
    val badges: Boolean,
    val defaultBadge: String?,
    val altBadge: String?,
    val pairingRule: String?,
)

internal data class PinCardView(val id: String, val name: String)

internal data class PinConfigView(val name: String?, val icon: String?, val pins: List<PinCardView>)

internal suspend fun E2eBrowser.readPartyCards() = evaluate(partyCardsSnapshot).let { snapshot ->
    snapshot.ids.zip(snapshot.names).map { (id, name) -> PartyCardView(id, name) }
}

internal suspend fun E2eBrowser.readPartyConfig() = evaluate(partyConfigSnapshot).let { view ->
    PartyConfigView(
        name = view.name,
        email = view.email,
        id = view.id,
        callSigns = view.callSigns,
        badges = view.badges,
        defaultBadge = view.defaultBadge,
        altBadge = view.altBadge,
        pairingRule = view.pairingRule,
    )
}

internal suspend fun E2eBrowser.readPinConfig() = evaluate(pinConfigSnapshot).let { view ->
    PinConfigView(
        name = view.name,
        icon = view.icon,
        pins = view.pinIds.zip(view.pinNames).map { (id, name) -> PinCardView(id, name) },
    )
}

private external interface PartyCardsSnapshot {
    val ids: Array<String>
    val names: Array<String>
}

private external interface PartyConfigSnapshot {
    val name: String?
    val email: String?
    val id: String?
    val callSigns: Boolean
    val badges: Boolean
    val defaultBadge: String?
    val altBadge: String?
    val pairingRule: String?
}

private external interface PinConfigSnapshot {
    val name: String?
    val icon: String?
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

private val partyConfigSnapshot: () -> PartyConfigSnapshot = js(
    """(function() {
        const field = name => Array.from(document.querySelectorAll('input')).find(input =>
            input.labels && Array.from(input.labels).some(label => label.innerText.trim() === name));
        const value = name => { const input = field(name); return input ? input.value : null; };
        const checked = name => { const input = field(name); return input ? input.checked : false; };
        const rule = document.querySelector('#pairing-rule option:checked');
        return {
            name: value('Name'),
            email: value('Email'),
            id: value('Unique Id'),
            callSigns: checked('Enable Call Signs'),
            badges: checked('Enable Badges'),
            defaultBadge: value('Default Badge Name'),
            altBadge: value('Alt Badge Name'),
            pairingRule: rule ? rule.label : null,
        };
    })""",
)

private val pinConfigSnapshot: () -> PinConfigSnapshot = js(
    """(function() {
        const value = name => {
            const input = Array.from(document.querySelectorAll('input')).find(field =>
                field.labels && Array.from(field.labels).some(label => label.innerText.trim() === name));
            return input ? input.value : null;
        };
        const cards = Array.from(document.querySelectorAll('.pin-name'));
        return {
            name: value('Name'),
            icon: value('Icon'),
            pinIds: cards.map(card => card.closest('a').querySelector('[data-pin-button]').getAttribute('data-pin-button')),
            pinNames: cards.map(card => card.innerText),
        };
    })""",
)
