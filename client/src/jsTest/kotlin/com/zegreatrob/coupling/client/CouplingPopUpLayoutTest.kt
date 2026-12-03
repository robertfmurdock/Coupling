package com.zegreatrob.coupling.client

import com.zegreatrob.coupling.client.components.ContributionPopUpMenu
import com.zegreatrob.coupling.client.demo.AddPlayer
import com.zegreatrob.coupling.client.demo.DemoAnimationState
import com.zegreatrob.coupling.client.demo.DemoPageFrame
import com.zegreatrob.coupling.client.demo.MakeParty
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.stubmodel.stubPlayer
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.minreact.nfc
import com.zegreatrob.testmints.async.asyncSetup
import com.zegreatrob.wrapper.testinglibrary.react.RoleOptions
import emotion.react.css
import emotion.serialize.CSSObject
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.await
import org.w3c.dom.DOMRect
import org.w3c.dom.Element
import org.w3c.dom.HTMLElement
import react.Props
import react.dom.html.ReactHTML.button
import react.dom.html.ReactHTML.div
import react.useState
import web.cssom.Auto
import web.cssom.Position
import web.cssom.px
import web.dom.ElementId
import kotlin.math.abs
import kotlin.test.AfterTest
import kotlin.test.Test

class CouplingPopUpLayoutTest {
    @AfterTest
    fun cleanUp() = cleanup()

    @Test
    fun contributorMenuOpensBesideItsTriggerWithTheArrowFacingIt() = asyncSetup(object {
        val actor = userEvent.setup()
    }) {
        renderContributorMenu {
            left = 20.px
            top = 100.px
        }
    } exercise {
        actor.click(screen.getByRole("button", RoleOptions(name = "Participant"))).await()
    } verify {
        waitFor {
            val trigger = screen.getByRole("button", RoleOptions(name = "Participant")).getBoundingClientRect()
            val popup = contributorPopup().getBoundingClientRect()
            (abs(popup.left - (trigger.right + 10)) < 1)
                .assertIsEqualTo(true, "Popup ${popup.describe()} opens 10px right of trigger ${trigger.describe()}")
            contributorPopup().arrowFacing(trigger).assertIsEqualTo(Side.Left, contributorPopup().arrowGeometry(trigger))
        }.await()
    }

    @Test
    fun contributorMenuFlipsFromATriggerAtTheRightEdgeAndMovesItsArrow() = asyncSetup(object {
        val actor = userEvent.setup()
    }) {
        renderContributorMenu {
            right = 0.px
            top = 100.px
        }
    } exercise {
        actor.click(screen.getByRole("button", RoleOptions(name = "Participant"))).await()
    } verify {
        waitFor {
            val trigger = screen.getByRole("button", RoleOptions(name = "Participant")).getBoundingClientRect()
            val popup = contributorPopup().getBoundingClientRect()
            (abs(popup.right - (trigger.left - 10)) < 1)
                .assertIsEqualTo(true, "Popup ${popup.describe()} opens 10px left of trigger ${trigger.describe()}")
            contributorPopup().arrowFacing(trigger).assertIsEqualTo(Side.Right, contributorPopup().arrowGeometry(trigger))
        }.await()
    }

    @Test
    fun contributorMenuStaysBesideItsTriggerWhenItsContainerScrolls() = asyncSetup(object {
        val actor = userEvent.setup()
    }) {
        renderScrollingContributorMenu()
        actor.click(screen.getByRole("button", RoleOptions(name = "Participant"))).await()
    } exercise {
        document.getElementById("scrolling-contributors")!!.scrollTop = 40.0
    } verify {
        document.getElementById("scrolling-contributors")!!.scrollTop.assertIsEqualTo(40.0)
        waitFor {
            val trigger = screen.getByRole("button", RoleOptions(name = "Participant")).getBoundingClientRect()
            contributorPopup().arrowFacing(trigger).assertIsEqualTo(Side.Left, contributorPopup().arrowGeometry(trigger))
        }.await()
    }

    @Test
    fun dismissingTheContributorMenuStopsTrackingItsTrigger() = asyncSetup(object {
        val actor = userEvent.setup()
        lateinit var activeScrollListeners: () -> Int
        var listenersWhileOpen = 0
    }) {
        renderScrollingContributorMenu()
        activeScrollListeners = trackScrollListeners(document.getElementById("scrolling-contributors")!!)
        actor.click(screen.getByRole("button", RoleOptions(name = "Participant"))).await()
        waitFor { (activeScrollListeners() > 0).assertIsEqualTo(true, "Open menu tracks its scrolling container") }.await()
        listenersWhileOpen = activeScrollListeners()
    } exercise {
        actor.keyboard("{Escape}").await()
    } verify {
        (listenersWhileOpen > 0).assertIsEqualTo(true)
        waitFor { activeScrollListeners().assertIsEqualTo(0) }.await()
    }

    @Test
    fun demoPartyCalloutPointsAtTheNameField() = asyncSetup(object {
        val makeParty = DemoAnimationState.generateSequence().map { it.data }.filterIsInstance<MakeParty>().first()
    }) exercise {
        renderNavigation { DemoPageFrame(makeParty) }
    } verify {
        waitFor {
            val reference = document.querySelector(makeParty.descriptionSelector)!!.getBoundingClientRect()
            val popup = demoPopup("First, we configure a new party.")
            (popup.arrowFacing(reference) != null).assertIsEqualTo(true, popup.arrowGeometry(reference))
        }.await()
    }

    @Test
    fun demoCalloutMovesToTheNextHighlightedElement() = asyncSetup(object {
        val actor = userEvent.setup()
        val frames = DemoAnimationState.generateSequence().map { it.data }.toList()
        val makeParty = frames.filterIsInstance<MakeParty>().first()
        val addPlayer = frames.filterIsInstance<AddPlayer>().last()
        val demoFrames by nfc<Props> {
            val (state, setState) = useState<DemoAnimationState>(makeParty)
            button {
                onClick = { setState(addPlayer) }
                +"Next frame"
            }
            DemoPageFrame(state)
        }
    }) {
        renderNavigation { demoFrames {} }
        waitFor { screen.getByRole("heading", RoleOptions(name = "First, we configure a new party.")) }.await()
    } exercise {
        actor.click(screen.getByRole("button", RoleOptions(name = "Next frame"))).await()
    } verify {
        waitFor {
            val reference = document.querySelector(addPlayer.descriptionSelector)!!.getBoundingClientRect()
            val popup = demoPopup("Now we'll add a few players.")
            (popup.arrowFacing(reference) != null).assertIsEqualTo(true, popup.arrowGeometry(reference))
        }.await()
    }

    private fun renderScrollingContributorMenu() = renderNavigation {
        val participant = stubPlayer().copy(name = "Participant")
        div {
            css {
                position = Position.fixed
                left = 20.px
                top = 100.px
            }
            div {
                id = ElementId("scrolling-contributors")
                css {
                    height = 120.px
                    overflowY = Auto.auto
                }
                ContributionPopUpMenu(PartyId("popup-layout-party"), listOf(participant), { {} }) { selectPlayer ->
                    div { css { height = 60.px } }
                    button {
                        onClick = { event -> selectPlayer(event.currentTarget, participant) }
                        +"Participant"
                    }
                    div { css { height = 400.px } }
                }
            }
        }
    }

    private fun renderContributorMenu(hostCss: CSSObject.() -> Unit) = renderNavigation {
        val participant = stubPlayer().copy(name = "Participant")
        div {
            css {
                position = Position.fixed
                hostCss()
            }
            ContributionPopUpMenu(PartyId("popup-layout-party"), listOf(participant), { {} }) { selectPlayer ->
                button {
                    onClick = { event -> selectPlayer(event.currentTarget, participant) }
                    +"Participant"
                }
            }
        }
    }

    private fun contributorPopup() = screen.getByRole("dialog", RoleOptions(name = "Contributor actions for Participant"))
        .parentElement!!

    private fun demoPopup(heading: String) = screen.getByRole("heading", RoleOptions(name = heading))
        .parentElement!!
        .parentElement!!
}

private val trackScrollListeners: (Element) -> () -> Int = js(
    """(element => {
        const active = new Set();
        const add = element.addEventListener.bind(element);
        const remove = element.removeEventListener.bind(element);
        element.addEventListener = (type, listener, options) => {
            if (type === 'scroll') active.add(listener);
            add(type, listener, options);
        };
        element.removeEventListener = (type, listener, options) => {
            if (type === 'scroll') active.delete(listener);
            remove(type, listener, options);
        };
        return () => active.size;
    })""",
)

private enum class Side { Top, Right, Bottom, Left }

private fun Element.arrowFacing(trigger: DOMRect): Side? {
    val popup = getBoundingClientRect()
    val arrow = lastElementChild!!.getBoundingClientRect()
    val centerX = arrow.left + arrow.width / 2
    val centerY = arrow.top + arrow.height / 2
    val withinTriggerRows = centerY >= trigger.top && centerY <= trigger.bottom
    val withinTriggerColumns = centerX >= trigger.left && centerX <= trigger.right
    return when {
        abs(centerX - popup.left) < 1 && popup.left >= trigger.right && withinTriggerRows -> Side.Left
        abs(centerX - popup.right) < 1 && popup.right <= trigger.left && withinTriggerRows -> Side.Right
        abs(centerY - popup.top) < 1 && popup.top >= trigger.bottom && withinTriggerColumns -> Side.Top
        abs(centerY - popup.bottom) < 1 && popup.bottom <= trigger.top && withinTriggerColumns -> Side.Bottom
        else -> null
    }
}

private fun Element.arrowGeometry(trigger: DOMRect) = "popup ${getBoundingClientRect().describe()}, arrow ${lastElementChild!!.getBoundingClientRect().describe()}, trigger ${trigger.describe()}"

private fun DOMRect.describe() = "(left=$left, top=$top, right=$right, bottom=$bottom)"
