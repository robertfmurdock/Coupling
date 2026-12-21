package com.zegreatrob.coupling.client.components.party

import com.zegreatrob.coupling.action.secret.CreateSecretCommand
import com.zegreatrob.coupling.action.secret.fire
import com.zegreatrob.coupling.client.components.CouplingButton
import com.zegreatrob.coupling.client.components.DispatchFunc
import com.zegreatrob.coupling.client.components.large
import com.zegreatrob.coupling.client.components.lightGreen
import com.zegreatrob.coupling.client.components.stats.CouplingInput
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.party.Secret
import com.zegreatrob.minreact.ReactFunc
import com.zegreatrob.minreact.nfc
import js.objects.unsafeJso
import react.Props
import react.ReactNode
import react.dom.html.ReactHTML
import react.useRef
import react.useState
import web.aria.AriaLive
import web.clipboard.writeText
import web.cssom.ClassName
import web.dom.ElementId
import web.html.HTMLInputElement
import web.html.InputType
import web.html.datetimeLocal
import web.html.radio
import web.html.text
import web.navigator.navigator
import web.prompts.alert
import kotlin.time.Clock
import kotlin.time.Instant

external interface CreateSecretPanelProps : Props {
    @Suppress("INLINE_CLASS_IN_EXTERNAL_DECLARATION_WARNING")
    var partyId: PartyId
    var dispatcher: DispatchFunc<CreateSecretCommand.Dispatcher>
    var showExpiration: Boolean?
}

@ReactFunc
val CreateSecretPanel by nfc<CreateSecretPanelProps> { props ->
    var description by useState("")
    val expiration = useRef<HTMLInputElement>(null)
    var errorMessage by useState("")
    var readOnly by useState(false)
    var secretValue by useState("")
    var createdSecret by useState<Secret?>(null)
    ReactHTML.div {
        ReactHTML.h2 { +"Need another secret?" }
        ReactHTML.h4 { +"Enter a description and choose what this secret can do." }
        CouplingInput {
            label = ReactNode("Description")
            backgroundColor = partySecretBackgroundColor
            inputProps = unsafeJso {
                type = InputType.text
                onChange = { event -> description = event.target.value }
            }
        }

        ReactHTML.fieldset {
            ReactHTML.legend { +"Access" }
            ReactHTML.label {
                ReactHTML.input {
                    type = InputType.radio
                    name = "secretAccess"
                    checked = !readOnly
                    onChange = { readOnly = false }
                }
                +"Full access"
            }
            ReactHTML.label {
                ReactHTML.input {
                    type = InputType.radio
                    name = "secretAccess"
                    checked = readOnly
                    onChange = { readOnly = true }
                }
                +"Read-only"
            }
            ReactHTML.div { +"Both can read this party’s data, including email addresses and history." }
            ReactHTML.div { +"Only full access can change party data or create and delete secrets." }
        }

        if (props.showExpiration == true) {
            ReactHTML.fieldset {
                ReactHTML.legend { +"Optional time limit" }
                ReactHTML.label {
                    +"Expiration (UTC) "
                    ReactHTML.input {
                        ariaDescribedBy = ElementId("expiration-help")
                        ref = expiration
                        type = InputType.datetimeLocal
                        onChange = { errorMessage = "" }
                    }
                }
                ReactHTML.div {
                    id = ElementId("expiration-help")
                    +"Leave blank for no expiration."
                }
                ReactHTML.div {
                    ariaLive = "polite".unsafeCast<AriaLive>()
                    if (errorMessage.isNotEmpty()) ReactHTML.strong { +errorMessage }
                }
            }
        }
        CouplingButton {
            sizeRuleSet = large
            colorRuleSet = lightGreen
            onClick = props.dispatcher {
                val input = expiration.current
                val deadline = input?.utcDeadline()
                if (description.isBlank()) {
                    alert("Please enter a description for your secret.")
                } else if (input != null && !input.validDeadline(deadline)) {
                    errorMessage = "Choose a future UTC time or clear the expiration."
                    input.focus()
                } else {
                    val result = fire(CreateSecretCommand(props.partyId, description, readOnly, deadline))
                    errorMessage = if (result == null) "Could not create the secret. Check the expiration and try again." else ""
                    createdSecret = result?.first
                    secretValue = result?.second ?: ""
                }
            }
            ReactHTML.i { className = ClassName("fa fa-plus") }
            +"Create New Secret"
        }

        createdSecret?.let { secret ->
            ReactHTML.h4 { +if (secret.readOnly) "Created with read-only access." else "Created with full access." }
            if (props.showExpiration == true) SecretExpiration(secret)
        }
        ReactHTML.p { +"Copy the secret value now. You won’t see it again after leaving this page." }
        ReactHTML.div {
            CouplingInput {
                label = ReactNode("Secret ID")
                backgroundColor = partySecretBackgroundColor
                inputProps = unsafeJso {
                    type = InputType.text
                    disabled = true
                    value = createdSecret?.id?.value?.toString() ?: ""
                }
            }
        }
        ReactHTML.div {
            CouplingInput {
                label = ReactNode("Secret Value")
                backgroundColor = partySecretBackgroundColor
                inputProps = unsafeJso {
                    type = InputType.text
                    disabled = true
                    value = secretValue
                }
            }
            CouplingButton {
                onClick = props.dispatcher {
                    if (secretValue.isBlank()) {
                        alert("No secret to copy!")
                    } else {
                        navigator.clipboard.writeText(secretValue)
                    }
                }
                ReactHTML.i { className = ClassName("fa fa-clipboard") }
                +"Copy Secret Value"
            }
        }
    }
}

private fun HTMLInputElement.utcDeadline() = valueAsNumber.takeIf { it.isFinite() }
    ?.let { Instant.fromEpochMilliseconds(it.toLong()) }

private fun HTMLInputElement.validDeadline(deadline: Instant?) = checkValidity() &&
    (value.isEmpty() || (deadline != null && deadline > Clock.System.now()))
