package com.zegreatrob.coupling.client

import com.zegreatrob.coupling.client.components.Editor
import com.zegreatrob.coupling.client.components.configInput
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.setup
import react.create
import react.dom.html.ReactHTML.li
import react.dom.html.ReactHTML.span
import web.html.InputType
import web.html.text
import kotlin.test.AfterTest
import kotlin.test.Test

class EditorContrastTest {
    @AfterTest
    fun cleanUp() = cleanup()

    @Test
    fun labelsAndHintsMeetNormalTextContrast() = setup() exercise {
        render(
            Editor.create {
                li {
                    configInput("Name", "contrast-name", "name", "", InputType.text, {})
                    span { +"The full party name!" }
                }
            },
        )
        listOf("Name", "The full party name!").associateWith { text ->
            screen.getByText(text).textContrast()
        }
    } verify { ratios ->
        ratios.forEach { (text, ratio) ->
            (ratio >= 4.5).assertIsEqualTo(true, "$text contrast is $ratio; normal text requires at least 4.5:1. Rendered ratios: $ratios")
        }
    }
}
