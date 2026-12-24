package com.zegreatrob.coupling.client.components.party

import com.zegreatrob.coupling.client.components.CouplingImages
import com.zegreatrob.coupling.client.components.Paths.currentPairsPath
import com.zegreatrob.coupling.client.components.gravatar.GravatarOptions
import com.zegreatrob.coupling.client.components.gravatar.gravatarImage
import com.zegreatrob.coupling.client.components.pin.PinButton
import com.zegreatrob.coupling.client.components.pin.PinButtonScale
import com.zegreatrob.coupling.client.components.visuallyHidden
import com.zegreatrob.coupling.model.Boost
import com.zegreatrob.coupling.model.party.PartyDetails
import com.zegreatrob.coupling.model.pin.Pin
import com.zegreatrob.coupling.model.pin.PinId
import com.zegreatrob.minreact.ReactFunc
import com.zegreatrob.minreact.nfc
import emotion.react.css
import emotion.serialize.CSSObject
import kotools.types.text.toNotBlankString
import react.ChildrenBuilder
import react.Props
import react.dom.html.ReactHTML.div
import react.dom.html.ReactHTML.img
import react.dom.html.ReactHTML.span
import react.router.dom.Link
import web.cssom.`&:hover`
import web.cssom.AnimationIterationCount
import web.cssom.BoxShadow
import web.cssom.Color
import web.cssom.Display
import web.cssom.Flex
import web.cssom.Float
import web.cssom.LineStyle
import web.cssom.Margin
import web.cssom.Position
import web.cssom.TextAlign
import web.cssom.center
import web.cssom.color.black
import web.cssom.color.lightsteelblue
import web.cssom.constants.auto
import web.cssom.constants.none
import web.cssom.functions.rgb
import web.cssom.ident
import web.cssom.infinite
import web.cssom.inlineBlock
import web.cssom.integer
import web.cssom.invoke
import web.cssom.number
import web.cssom.outset
import web.cssom.px
import web.cssom.relative
import web.cssom.right
import web.cssom.s

external interface PartyCardProps : Props {
    var party: PartyDetails
    var size: Int?
    var boost: Boost?
    var navigable: Boolean?
}

private val boostPin = Pin(
    id = PinId("fake".toNotBlankString().getOrThrow()),
    name = "Boost!",
    icon = "fa-bolt-lightning",
)

@ReactFunc
val PartyCard by nfc<PartyCardProps> { props ->
    if (props.navigable == false) {
        partyCardContent(props)
    } else {
        Link {
            to = props.party.id.currentPairsPath()
            visuallyHidden { +"${props.party.name?.takeIf { it.isNotBlank() } ?: props.party.id.value} home page" }
            partyCardContent(props)
        }
    }
}

private fun ChildrenBuilder.partyCardContent(props: PartyCardProps) {
    val party = props.party
    val size = props.size ?: 150
    span {
        css {
            staticCardStyles()
            partyCardCss(size)
        }
        asDynamic()["data-party-id"] = party.id.value
        ariaHidden = props.navigable != false
        div {
            css { margin = ((size * 0.02).px) }
            PartyCardHeader(party, size)
            props.boost?.let { boostIndicator(it) }
            partyGravatar(party, size)
        }
    }
}

private fun ChildrenBuilder.boostIndicator(boost: Boost) {
    span {
        css {
            float = Float.right
            zIndex = integer(100)
            position = Position.relative
            animationName = ident("pulsate")
            animationDuration = 0.75.s
            animationIterationCount = AnimationIterationCount.infinite
            `&:hover` {
                animationDuration = 0.25.s
            }
        }
        boostPinButton(boost)
    }
}

private fun ChildrenBuilder.boostPinButton(boost: Boost) {
    PinButton(
        pin = boostPin,
        scale = PinButtonScale.Small,
        tooltipMessage = "You've been boosted by user ${boost.userId}!",
    )
}

private fun CSSObject.staticCardStyles() {
    display = Display.inlineBlock
    borderStyle = LineStyle.outset
    borderColor = Color("#f5f5f5")
    backgroundColor = lightsteelblue
    textAlign = TextAlign.center
    textDecoration = none
    boxShadow = BoxShadow(0.px, 1.px, 3.px, rgb(0, 0, 0, 0.6))
    color = black
    margin = Margin(0.px, 2.px, 4.px, 2.px)

    "img" {
        zIndex = integer(0)
        asDynamic()["-webkit-filter"] = "drop-shadow(4px 4px 5px rgba(0, 0, 0, 0.5));"
    }
}

private fun CSSObject.partyCardCss(size: Int) {
    val totalExtraMarginNeededForImage = 2 * (size * 0.02)
    width = (size + totalExtraMarginNeededForImage).px
    height = (size * 1.4).px
    borderWidth = (size * 0.01).px
    borderRadius = (size * 10.0 / 150).px
    flex = Flex(number(0.0), number(0.0), auto)
}

private fun ChildrenBuilder.partyGravatar(party: PartyDetails, size: Int) = if (party.imageURL != null) {
    img {
        this.src = party.imageURL
        alt = "icon"
        this.width = size.toDouble()
        this.height = size.toDouble()
    }
} else {
    gravatarImage(
        email = party.email,
        alt = "party-img",
        fallback = CouplingImages.images.noPartyImagePath,
        options = GravatarOptions(
            size = size,
            default = "identicon",
        ),
    )
}
