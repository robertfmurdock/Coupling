package com.zegreatrob.coupling.client.demo

import js.array.component1
import js.array.component2
import js.objects.unsafeJso
import react.FC
import react.dom.html.ReactHTML.button
import react.router.dom.SetURLSearchParams
import react.router.dom.useSearchParams

val LoadingPage = FC {
    val (searchParams, setSearchParams) = useSearchParams()
    val frameIndex = searchParams.get("frame")?.toIntOrNull()
    LoadingScreen {
        if (frameIndex != null) {
            button {
                onClick = { setFrame(setSearchParams, frameIndex - 1) }
                +"<"
            }
            button {
                onClick = { setFrame(setSearchParams, frameIndex + 1) }
                +">"
            }
            LoadingPageFrame(loadingSequence.toList()[frameIndex].data)
        }
    }
}

private fun setFrame(setSearchParams: SetURLSearchParams, frame: Int) {
    setSearchParams({ params ->
        params.set("frame", "$frame")
        params
    }, unsafeJso())
}
