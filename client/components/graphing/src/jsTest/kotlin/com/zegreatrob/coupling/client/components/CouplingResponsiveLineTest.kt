package com.zegreatrob.coupling.client.components

import com.zegreatrob.coupling.client.components.graphing.CouplingResponsiveLine
import com.zegreatrob.minassert.assertIsNotEqualTo
import com.zegreatrob.testmints.async.asyncSetup
import com.zegreatrob.wrapper.testinglibrary.react.TestingLibraryReact.render
import com.zegreatrob.wrapper.testinglibrary.react.external.reactTestingLibrary
import js.objects.unsafeJso
import kotlinx.coroutines.await
import org.w3c.dom.HTMLElement
import react.ReactNode
import react.Suspense
import kotlin.js.Promise
import kotlin.test.Test

@ExperimentalWasmJsInterop
class CouplingResponsiveLineTest {

    @Test
    fun willNotExplodeWithNoData() = asyncSetup(object {
    }) exercise {
        render {
            Suspense {
                fallback = ReactNode("Loading CouplingResponsiveLine")
                CouplingResponsiveLine {
                    data = emptyArray()
                }
            }
        }
    } verify { result ->
        findLazyLoadedByTestId("coupling-responsive-line")
            .assertIsNotEqualTo(null)
    }
}

// The chart loads lazily, and a cold CI runner has exceeded testing-library's default one-second wait.
private suspend fun findLazyLoadedByTestId(testId: String): HTMLElement = reactTestingLibrary.screen
    .unsafeCast<TestIdQueriesWithWaitOptions>()
    .findByTestId(testId, unsafeJso(), unsafeJso { timeout = 5_000 })
    .await()

private external interface TestIdQueriesWithWaitOptions {
    fun findByTestId(testId: String, options: TestIdMatcherOptions, waitForOptions: WaitForOptions): Promise<HTMLElement>
}

private external interface TestIdMatcherOptions

private external interface WaitForOptions {
    var timeout: Int
}
