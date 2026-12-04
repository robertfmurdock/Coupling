package com.zegreatrob.coupling.client.routing

import com.zegreatrob.coupling.client.ClientDispatcher
import com.zegreatrob.coupling.client.DecoratedDispatchFunc
import com.zegreatrob.coupling.client.components.DispatchFunc
import com.zegreatrob.coupling.client.demo.LoadingPage
import com.zegreatrob.minreact.ReactFunc
import com.zegreatrob.minreact.nfc
import com.zegreatrob.react.dataloader.DataLoadState
import com.zegreatrob.react.dataloader.DataLoader
import com.zegreatrob.react.dataloader.DataLoaderTools
import com.zegreatrob.react.dataloader.EmptyState
import com.zegreatrob.react.dataloader.PendingState
import com.zegreatrob.react.dataloader.ResolvedState
import com.zegreatrob.testmints.action.DispatcherPipeCannon
import com.zegreatrob.testmints.action.async.SuspendAction
import react.Props
import react.PropsWithValue
import react.ReactNode
import react.create
import react.useCallback
import kotlin.uuid.Uuid

external interface CouplingQueryProps<R> : Props {
    var query: SuspendAction<ClientDispatcher, R?>
    var children: (() -> Unit, DispatchFunc<ClientDispatcher>, R) -> ReactNode?
    var commander: Commander
    var routeTraceId: Uuid?
    var onRouteQueryUnavailable: ((Throwable?) -> Unit)?
}

@ReactFunc
val CouplingQuery by nfc<CouplingQueryProps<Any>> { props ->
    val (query, toNode, commander, routeTraceId, onRouteQueryUnavailable) = props

    val getDataAsync: suspend (DataLoaderTools) -> ReactNode? = useCallback(query, toNode, commander, routeTraceId, onRouteQueryUnavailable) { tools ->
        val cannon = routeTraceId?.let { commander.clientCannon(it) }
            ?: commander.tracingCannon()
        runRouteQuery(onRouteQueryUnavailable) { cannon.fire(query) }?.let { response ->
            PageFunctionsContext.Provider.create {
                val dispatchFunc = DecoratedDispatchFunc({ commander.tracingCannon() }, tools)
                this.value = PageFunctions(tools.reloadData, dispatchFunc)
                +toNode(tools.reloadData, dispatchFunc, response)
            }
        }
    }
    DataLoader(getDataAsync, { null }, child = { CouplingQueryLoadState.create { value = it } })
}

private fun Commander.clientCannon(traceId: Uuid) = tracingCannon(traceId)
    .let { DispatcherPipeCannon(ClientDispatcher(it.dispatcher), it.pipe) }

val CouplingQueryLoadState by nfc<PropsWithValue<DataLoadState<ReactNode?>>> { props ->
    when (val state = props.value) {
        is EmptyState -> LoadingPage()
        is PendingState -> LoadingPage()
        is ResolvedState -> state.result?.let { result -> animationFrame(state) { +result } } ?: notFoundContent()
    }
}
