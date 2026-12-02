package com.jesuslcorominas.teamflowmanager.viewmodel

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/**
 * Converts between the match wizard values and the match instant stored in `Match.dateTime`.
 *
 * The wizard keeps the date as the UTC midnight returned by the date picker and the time as
 * milliseconds since local midnight. `Match.dateTime` is a real instant, so both values are
 * interpreted in [TimeZone] to build it, and recovered in that zone to edit it.
 */
object MatchDateTimeConverter {
    fun toInstantMillis(
        dateMillis: Long,
        timeOfDayMillis: Long,
        timeZone: TimeZone,
    ): Long {
        val date = Instant.fromEpochMilliseconds(dateMillis).toLocalDateTime(TimeZone.UTC).date
        val time = LocalTime.fromMillisecondOfDay(timeOfDayMillis.toInt())
        return LocalDateTime(date, time).toInstant(timeZone).toEpochMilliseconds()
    }

    /** Returns the picker date (UTC midnight) and the local time of day of [instantMillis]. */
    fun split(
        instantMillis: Long,
        timeZone: TimeZone,
    ): Pair<Long, Long> {
        val local = Instant.fromEpochMilliseconds(instantMillis).toLocalDateTime(timeZone)
        val dateMillis = local.date.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()
        val timeMillis = local.time.toMillisecondOfDay().toLong()
        return dateMillis to timeMillis
    }
}
