package com.zegreatrob.coupling.server.repository.cache

import com.zegreatrob.coupling.model.Contribution
import com.zegreatrob.coupling.model.ContributionQueryParams
import com.zegreatrob.coupling.model.PartyRecord
import com.zegreatrob.coupling.repository.contribution.ContributionRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class CachedContributionRepository(private val repository: ContributionRepository) : ContributionRepository by repository {
    private val mutex = Mutex()
    private val cache = mutableMapOf<ContributionQueryParams, List<PartyRecord<Contribution>>>()

    override suspend fun get(params: ContributionQueryParams): List<PartyRecord<Contribution>> = mutex.withLock {
        cache.getOrPut(params) { repository.get(params) }
    }
}
