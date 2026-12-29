package com.zegreatrob.coupling.server.action.contribution

import com.zegreatrob.coupling.action.stats.halfwayValue
import com.zegreatrob.coupling.model.Contribution
import com.zegreatrob.coupling.model.ContributionQueryParams
import com.zegreatrob.coupling.model.ContributionReport
import com.zegreatrob.coupling.model.PartyRecord
import com.zegreatrob.coupling.model.elements
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.repository.contribution.ContributionGet
import com.zegreatrob.testmints.action.annotation.ActionMint

@ActionMint
data class PartyContributionQuery(val params: ContributionQueryParams) {
    interface Dispatcher {
        val contributionRepository: ContributionGet

        suspend fun perform(query: PartyContributionQuery): ContributionReport = contributionReport(
            contributionRepository.get(query.params),
            query.params.partyId,
        )
    }
}

fun contributionReport(
    contributions: List<PartyRecord<Contribution>>,
    partyId: PartyId,
): ContributionReport {
    val cycleTimeContributions = contributions.elements.mapNotNull(Contribution::cycleTime)
    return ContributionReport(
        partyId = partyId,
        contributions = contributions,
        count = contributions.size,
        medianCycleTime = cycleTimeContributions.sorted().halfwayValue(),
        withCycleTimeCount = cycleTimeContributions.size,
        contributors = emptyList(),
    )
}
