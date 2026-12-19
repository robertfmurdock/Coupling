package com.zegreatrob.coupling.client.demo

import com.zegreatrob.coupling.action.SpinCommand
import com.zegreatrob.coupling.action.pairassignmentdocument.DeletePairAssignmentsCommand
import com.zegreatrob.coupling.client.components.Controls
import com.zegreatrob.coupling.client.components.CouplingPopUp
import com.zegreatrob.coupling.client.components.CouplingPopUpPosition
import com.zegreatrob.coupling.client.components.DispatchFunc
import com.zegreatrob.coupling.client.components.aboutPageContent
import com.zegreatrob.coupling.client.components.external.marked.parse
import com.zegreatrob.coupling.client.components.pairassignments.PairAssignments
import com.zegreatrob.coupling.client.components.party.PartyConfigContent
import com.zegreatrob.coupling.client.components.pin.PinConfigContent
import com.zegreatrob.coupling.client.components.player.PlayerConfigContent
import com.zegreatrob.coupling.client.components.spin.PrepareSpinContent
import com.zegreatrob.coupling.client.components.useCouplingPopUpPosition
import com.zegreatrob.coupling.model.CouplingSocketMessage
import com.zegreatrob.coupling.model.pin.Pin
import com.zegreatrob.minreact.ReactFunc
import com.zegreatrob.minreact.nfc
import com.zegreatrob.testmints.action.ActionCannon
import emotion.react.css
import react.ChildrenBuilder
import react.Props
import react.dom.DangerouslySetInnerHTML
import react.dom.html.ReactHTML.div
import react.useEffect
import react.useState
import web.cssom.Color
import web.cssom.Position
import web.cssom.absolute
import web.cssom.constants.auto
import web.cssom.invoke
import web.cssom.px
import web.cssom.vw
import web.dom.Element
import web.dom.document
import web.html.HtmlSource
import web.timers.setTimeout
import kotlin.time.Duration.Companion.milliseconds

external interface DemoPageFrameProps : Props {
    var state: DemoAnimationState
}

@ReactFunc
val DemoPageFrame by nfc<DemoPageFrameProps> { (state) ->
    val (referenceElement, setReferenceElement) = useState<Element?>(null)
    val popUpPosition = useCouplingPopUpPosition(referenceElement, state.placement)

    useEffect(state) {
        setTimeout(20.milliseconds) {
            val selector = state.descriptionSelector
            setReferenceElement(selector.takeIf(String::isNotBlank)?.let(document::querySelector))
        }
    }

    div {
        if (referenceElement != null) {
            popUpDiv(popUpPosition, state)
        }
        div {
            css {
                position = Position.absolute
                backgroundColor = Color("#e3002b61")
                width = 100.vw
                marginLeft = auto
                marginRight = auto
            }
            +"-- DEMO MODE -- ALL BUTTONS WILL NOT WORK -- DON'T GET IT TWISTED --"
        }

        div {
            inert = state != Start && state != ShowIntro
            when (state) {
                is Start -> aboutPageContent {
                    div { dangerouslySetInnerHTML = DangerouslySetInnerHTML(HtmlSource(parse(state.text))) }
                }

                is ShowIntro -> aboutPageContent {
                    div { dangerouslySetInnerHTML = DangerouslySetInnerHTML(HtmlSource(parse(state.text))) }
                }

                is MakeParty -> partyConfigFrame(state)

                is AddPlayer -> playerConfigFrame(state)

                is AddPin -> pinConfigFrame(state)

                is CurrentPairs -> pairAssignmentsFrame(state)

                is PrepareToSpin -> prepareSpinFrame(state)
            }
        }
    }
}

fun ChildrenBuilder.popUpDiv(popUpPosition: CouplingPopUpPosition, state: DemoAnimationState) = div {
    css {
        "h2" {
            fontSize = 30.px
        }
        fontSize = 24.px
        "div" { maxWidth = 400.px }
    }
    CouplingPopUp(
        hide = state.description.isBlank(),
        popUpPosition = popUpPosition,
    ) {
        div { dangerouslySetInnerHTML = DangerouslySetInnerHTML(HtmlSource(parse(state.description))) }
        if (state.showReturnButton) {
            returnToCouplingButton()
        }
    }
}

private fun ChildrenBuilder.partyConfigFrame(state: MakeParty) {
    PartyConfigContent(party = state.party, boost = null, isNew = true, onChange = {}, onSave = {}, onDelete = {})
}

private fun ChildrenBuilder.prepareSpinFrame(state: PrepareToSpin) {
    val (party, players, pins) = state
    PrepareSpinContent(
        party = party,
        playerSelections = players,
        pins = pins,
        pinSelections = pins.map(Pin::id),
        setPlayerSelections = {},
        selectPin = { _, _ -> },
        onSpin = {},
    )
}

private fun ChildrenBuilder.playerConfigFrame(state: AddPlayer) = PlayerConfigContent(
    party = state.party,
    boost = null,
    player = state.newPlayer,
    players = state.players,
    onChange = {},
    onSubmit = {},
    onRemove = {},
    onPlayerChange = {},
)

private fun ChildrenBuilder.pinConfigFrame(state: AddPin) = PinConfigContent(
    party = state.party,
    boost = null,
    pin = state.newPin,
    pinList = state.pins,
    onChange = {},
    onSubmit = {},
    onRemove = {},
)

private fun ChildrenBuilder.pairAssignmentsFrame(state: CurrentPairs) = PairAssignments(
    party = state.party,
    players = state.players,
    pairs = state.pairAssignments,
    setPairs = { },
    controls = Controls(noOpDispatchFunc) {},
    message = CouplingSocketMessage("", emptySet()),
    allowSave = state.allowSave,
)

private val noOpDispatchFunc = NoOpDispatcherDispatchFunc()

class NoOpDispatcherDispatchFunc : DispatchFunc<NoOpDispatcher> {
    override fun invoke(block: suspend ActionCannon<NoOpDispatcher>.() -> Unit): () -> Unit = fun() {}
}

interface NoOpDispatcher :
    DeletePairAssignmentsCommand.Dispatcher,
    SpinCommand.Dispatcher
