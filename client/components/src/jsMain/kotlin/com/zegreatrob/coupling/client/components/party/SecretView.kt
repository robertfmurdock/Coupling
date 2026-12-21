package com.zegreatrob.coupling.client.components.party

import com.zegreatrob.coupling.action.secret.DeleteSecretCommand
import com.zegreatrob.coupling.client.components.DispatchFunc
import com.zegreatrob.coupling.client.components.format
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.party.Secret
import com.zegreatrob.minreact.ReactFunc
import com.zegreatrob.minreact.nfc
import emotion.react.css
import kotlinx.coroutines.delay
import react.Props
import react.dom.html.ReactHTML.div
import react.dom.html.ReactHTML.h2
import react.dom.html.ReactHTML.p
import react.dom.html.ReactHTML.table
import react.dom.html.ReactHTML.tbody
import react.dom.html.ReactHTML.td
import react.dom.html.ReactHTML.th
import react.dom.html.ReactHTML.thead
import react.dom.html.ReactHTML.tr
import react.useEffect
import react.useState
import web.cssom.Display
import web.cssom.flex
import web.cssom.number
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

external interface SecretViewProps : Props {
    @Suppress("INLINE_CLASS_IN_EXTERNAL_DECLARATION_WARNING")
    var partyId: PartyId
    var secrets: List<Secret>
    var dispatcher: DispatchFunc<DeleteSecretCommand.Dispatcher>
    var reload: () -> Unit
    var showExpiration: Boolean?
}

@ReactFunc
val SecretView by nfc<SecretViewProps> { props ->
    div {
        h2 { +"These are secrets associated with this party." }
        p { +"The 'id' here is not the secret itself, which is only revealed at the moment of its creation." }
        p { +"If you know a secret is no longer in use, then you should remove it." }
        p { +"This ensures no nefarious agents mess with your party." }

        div {
            css { display = Display.flex }
            table {
                css { flexGrow = number(1.0) }
                thead {
                    tr {
                        th { +"Index" }
                        th { +"Id" }
                        th { +"Description" }
                        th { +"Access" }
                        th { +"Last Used" }
                        th { +"Delete" }
                    }
                }
                tbody {
                    props.secrets.forEachIndexed { index, secret ->
                        tr {
                            td { +"$index" }
                            td {
                                +secret.id.value.toString()
                                if (props.showExpiration == true) SecretExpiration(secret)
                            }
                            td { +secret.description }
                            td { +if (secret.readOnly) "Read-only" else "Full access" }
                            td { +(secret.lastUsedTimestamp?.format() ?: "Never used.") }
                            td {
                                DeleteSecretButton(
                                    partyId = props.partyId,
                                    secret = secret,
                                    dispatcher = props.dispatcher,
                                    onSuccess = props.reload,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

external interface SecretExpirationProps : Props {
    var secret: Secret
}

@ReactFunc
val SecretExpiration by nfc<SecretExpirationProps> { props ->
    val deadline = props.secret.expiresAt
    var now by useState { Clock.System.now() }
    useEffect(deadline) {
        var current = Clock.System.now()
        now = current
        while (deadline != null && current < deadline) {
            delay(minOf(deadline - current, 1.days))
            current = Clock.System.now()
            now = current
        }
    }
    div {
        if (deadline == null) {
            +"No expiration"
        } else {
            val status = if (deadline <= now) "Expired" else "Expires"
            +"$status ${deadline.toString().removeSuffix("Z").replace('T', ' ')} UTC"
        }
    }
}
