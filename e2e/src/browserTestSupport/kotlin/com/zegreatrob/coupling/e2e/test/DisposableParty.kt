package com.zegreatrob.coupling.e2e.test

import com.zegreatrob.coupling.action.VoidResult
import com.zegreatrob.coupling.action.party.DeletePartyCommand
import com.zegreatrob.coupling.action.party.SavePartyCommand
import com.zegreatrob.coupling.action.party.fire
import com.zegreatrob.coupling.model.party.PartyDetails
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.testmints.action.ActionCannon
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlin.uuid.Uuid

internal suspend fun <D, T> ActionCannon<D>.withDisposableParty(
    template: PartyDetails,
    use: suspend (PartyDetails) -> T,
): T where D : SavePartyCommand.Dispatcher, D : DeletePartyCommand.Dispatcher {
    val party = template.copy(id = PartyId("${template.id.value}-${Uuid.random()}"))
    val result = runCatching {
        check(fire(SavePartyCommand(party)) == VoidResult.Accepted) { "Could not save disposable fixture party" }
        use(party)
    }
    val cleanup = runCatching {
        withContext(NonCancellable) {
            check(fire(DeletePartyCommand(party.id)) == VoidResult.Accepted) { "Could not delete disposable fixture party" }
        }
    }
    return result.getOrElse { failure ->
        cleanup.exceptionOrNull()?.let(failure::addSuppressed)
        throw failure
    }.also { cleanup.getOrThrow() }
}
