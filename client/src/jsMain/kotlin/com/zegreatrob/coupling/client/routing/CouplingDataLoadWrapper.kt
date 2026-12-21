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

class QueryFeedback<R>(
    val isUnavailable: (R) -> Boolean,
    val loading: ReactNode,
    val unavailable: ReactNode,
)

external interface CouplingQueryProps<R> : Props {
    var query: SuspendAction<ClientDispatcher, R?>
    var children: (() -> Unit, DispatchFunc<ClientDispatcher>, R) -> ReactNode?
    var commander: Commander
    var routeTraceId: Uuid?
    var feedback: QueryFeedback<R>?
    var onRouteQueryUnavailable: ((Throwable?) -> Unit)?
}

@ReactFunc
val CouplingQuery by nfc<CouplingQueryProps<Any>> { props ->
    val (query, toNode, commander, routeTraceId, feedback, onRouteQueryUnavailable) = props

    val getDataAsync: suspend (DataLoaderTools) -> ReactNode? = useCallback(query, toNode, commander, routeTraceId, feedback, onRouteQueryUnavailable) { tools ->
        val cannon = routeTraceId?.let { commander.clientCannon(it) }
            ?: commander.tracingCannon()
        runRouteQuery(onRouteQueryUnavailable) {
            val result = cannon.fire(query)
            if (result != null && feedback != null && feedback.isUnavailable(result)) null else result
        }?.let { response ->
            PageFunctionsContext.Provider.create {
                val dispatchFunc = DecoratedDispatchFunc({ commander.tracingCannon() }, tools)
                this.value = PageFunctions(tools.reloadData, dispatchFunc)
                +toNode(tools.reloadData, dispatchFunc, response)
            }
        }
    }
    DataLoader(getDataAsync, { null }, child = { state ->
        CouplingQueryLoadState.create {
            value = state
            this.feedback = feedback
        }
    })
}

private fun Commander.clientCannon(traceId: Uuid) = tracingCannon(traceId)
    .let { DispatcherPipeCannon(ClientDispatcher(it.dispatcher), it.pipe) }

external interface QueryLoadStateProps : PropsWithValue<DataLoadState<ReactNode?>> {
    var feedback: QueryFeedback<*>?
}

val CouplingQueryLoadState by nfc<QueryLoadStateProps> { props ->
    when (val state = props.value) {
        is EmptyState, is PendingState -> props.feedback?.let { +it.loading } ?: LoadingPage()

        is ResolvedState -> state.result?.let { result -> animationFrame(state) { +result } }
            ?: props.feedback?.let { +it.unavailable }
            ?: notFoundContent()
    }
}
