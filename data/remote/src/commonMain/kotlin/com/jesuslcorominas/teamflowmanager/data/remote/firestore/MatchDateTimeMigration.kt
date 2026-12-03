package com.jesuslcorominas.teamflowmanager.data.remote.firestore

import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/**
 * Resolves the `dateTime` stored in a match document into a real instant.
 *
 * Match documents written before #510 store the local wall-clock time encoded as if it were UTC
 * and have no `dateTimeIsInstant` marker. That wall-clock time is reinterpreted in [timeZone],
 * assuming the match is read in the same zone where it was created. Documents with the marker
 * already store an instant and are returned unchanged. Saving the match again writes the instant
 * with the marker, so each document migrates itself on its next save.
 */
internal fun resolveMatchDateTime(
    dateTime: Long?,
    dateTimeIsInstant: Boolean,
    timeZone: TimeZone,
): Long? {
    if (dateTime == null || dateTimeIsInstant) return dateTime
    return Instant.fromEpochMilliseconds(dateTime)
        .toLocalDateTime(TimeZone.UTC)
        .toInstant(timeZone)
        .toEpochMilliseconds()
}
