package com.zegreatrob.coupling.client.components.contribution

import com.zegreatrob.coupling.model.Contribution
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime

val contributionsByDate: (Contribution) -> LocalDate? = { contribution ->
    contribution.dateTime
        ?.toLocalDateTime(TimeZoneContext.System.currentTimeZone())
        ?.date
}
