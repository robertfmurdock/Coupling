package com.zegreatrob.coupling.client.party

import com.zegreatrob.coupling.client.components.CouplingLink
import com.zegreatrob.coupling.client.components.DemoButton
import com.zegreatrob.coupling.client.components.GqlButton
import com.zegreatrob.coupling.client.components.LogoutButton
import com.zegreatrob.coupling.client.components.green
import com.zegreatrob.coupling.client.components.party.CouplingLogo
import com.zegreatrob.coupling.client.components.party.GeneralControlBar
import com.zegreatrob.coupling.client.components.party.PartyCard
import com.zegreatrob.coupling.client.components.supersize
import com.zegreatrob.coupling.model.party.PartyDetails
import com.zegreatrob.minreact.ReactFunc
import com.zegreatrob.minreact.nfc
import react.Fragment
import react.Key
import react.Props
import react.create
import react.dom.html.ReactHTML.div

external interface PartyListProps : Props {
    var parties: List<PartyDetails>
    var onReady: (() -> Unit)?
}

@ReactFunc
val PartyList by nfc<PartyListProps> { props ->
    val parties = props.parties
    PartyListFrame {
        GeneralControlBar {
            title = "Party List"
            showNotifications = true
            splashComponent = Fragment.create { CouplingLogo(width = 72.0, height = 48.0) }
            AboutButton()
            DemoButton()
            LogoutButton()
            GqlButton()
        }
        div {
            parties.forEach { party ->
                PartyCard(party, key = Key(party.id.value.toString()))
            }
        }
        div {
            NewPartyButton {
                onReady = props.onReady
            }
        }
    }
}

external interface NewPartyButtonProps : Props {
    var onReady: (() -> Unit)?
}

val NewPartyButton by nfc<NewPartyButtonProps> { props ->
    val onReady = props.onReady
    react.useEffect(onReady) {
        onReady?.invoke()
    }
    CouplingLink {
        to = "/new-party/"
        sizeRuleSet = supersize
        colorRuleSet = green
        +"Form a new party!"
    }
}
