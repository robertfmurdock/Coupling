package com.zegreatrob.coupling.e2e.test

internal enum class TouchDragSource(val selector: String) {
    Player("[data-player-id]"),
    Pin("[data-pin-button]"),
}

internal data class PairAssignmentsView(
    val players: List<Set<String>>,
    val pins: List<Set<String>>,
    val openActions: List<String>,
)

internal const val SWAP_ACTION = "Swap with…"
internal const val MOVE_ACTION = "Move to…"

internal external interface AssignedPairsSnapshot {
    val players: Array<Array<String>>
    val pins: Array<Array<String>>
}

internal fun AssignedPairsSnapshot.toView(openActions: List<String>) = PairAssignmentsView(
    players = players.map(Array<String>::toSet),
    pins = pins.map(Array<String>::toSet),
    openActions = openActions,
)

internal val readAssignedPairs: () -> AssignedPairsSnapshot = js(
    """(function() {
        const pairs = Array.from(document.querySelectorAll('[data-assigned-pair]'));
        const ids = (pair, selector, attribute) =>
            Array.from(pair.querySelectorAll(selector)).map(element => element.getAttribute(attribute));
        return {
            players: pairs.map(pair => ids(pair, '[data-player-id]', 'data-player-id')),
            pins: pairs.map(pair => ids(pair, '[data-pin-button]', 'data-pin-button')),
        };
    })""",
)
