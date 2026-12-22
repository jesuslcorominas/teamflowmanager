package com.jesuslcorominas.teamflowmanager.viewmodel

import com.jesuslcorominas.teamflowmanager.domain.model.DateRange
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

sealed interface AnalysisPeriod {
    data object All : AnalysisPeriod

    data object LastMonth : AnalysisPeriod

    data object LastThreeMonths : AnalysisPeriod

    /** First and last day, as the UTC midnights returned by the date picker. */
    data class Custom(
        val startDateMillis: Long,
        val endDateMillis: Long,
    ) : AnalysisPeriod
}

/** Range of whole days in [timeZone] covered by the period, counting back from [nowMillis]. */
fun AnalysisPeriod.toDateRange(
    nowMillis: Long,
    timeZone: TimeZone,
): DateRange {
    val today = localDate(nowMillis, timeZone)
    return when (this) {
        AnalysisPeriod.All -> DateRange.ALL
        AnalysisPeriod.LastMonth -> wholeDays(today.minus(1, DateTimeUnit.MONTH), today, timeZone)
        AnalysisPeriod.LastThreeMonths -> wholeDays(today.minus(3, DateTimeUnit.MONTH), today, timeZone)
        is AnalysisPeriod.Custom ->
            wholeDays(localDate(startDateMillis, TimeZone.UTC), localDate(endDateMillis, TimeZone.UTC), timeZone)
    }
}

private fun localDate(
    epochMillis: Long,
    timeZone: TimeZone,
): LocalDate = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(timeZone).date

private fun wholeDays(
    firstDay: LocalDate,
    lastDay: LocalDate,
    timeZone: TimeZone,
): DateRange =
    DateRange(
        startMillis = firstDay.atStartOfDayIn(timeZone).toEpochMilliseconds(),
        endMillis = lastDay.plus(1, DateTimeUnit.DAY).atStartOfDayIn(timeZone).toEpochMilliseconds() - 1,
    )
