package com.zegreatrob.coupling.server.entity.contribution

import com.zegreatrob.coupling.json.GqlContributionHashInput
import com.zegreatrob.coupling.json.GqlContributionsInput
import com.zegreatrob.coupling.json.toJson
import com.zegreatrob.coupling.model.ContributionQueryParams
import com.zegreatrob.coupling.server.action.contribution.PartyContributionQuery
import com.zegreatrob.coupling.server.action.contribution.perform
import com.zegreatrob.coupling.server.entity.boost.requiredInput
import com.zegreatrob.coupling.server.graphql.DispatcherProviders
import com.zegreatrob.coupling.server.graphql.GqlPartyNode
import com.zegreatrob.coupling.server.graphql.dispatch

val partyContributionReportResolver = dispatch(
    dispatcherFunc = DispatcherProviders.command(),
    commandFunc = { party: GqlPartyNode, input: GqlContributionsInput? ->
        PartyContributionQuery(ContributionQueryParams(party.id, input?.window?.toModel(), input?.limit))
    },
    fireFunc = ::perform,
    toSerializable = { it.toJson() },
)

val partyContributionReportByHashResolver = dispatch(
    dispatcherFunc = DispatcherProviders.command(),
    commandFunc = requiredInput { party: GqlPartyNode, input: GqlContributionHashInput ->
        if (input.hash.isBlank()) null else PartyContributionQuery(ContributionQueryParams(party.id, hash = input.hash))
    },
    fireFunc = ::perform,
    toSerializable = { it.toJson() },
)
