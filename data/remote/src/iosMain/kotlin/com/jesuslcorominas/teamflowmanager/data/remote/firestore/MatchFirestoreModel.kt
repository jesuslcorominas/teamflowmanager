package com.jesuslcorominas.teamflowmanager.data.remote.firestore

import com.jesuslcorominas.teamflowmanager.domain.model.Match
import com.jesuslcorominas.teamflowmanager.domain.model.MatchPeriod
import com.jesuslcorominas.teamflowmanager.domain.model.MatchStatus
import com.jesuslcorominas.teamflowmanager.domain.model.PeriodType
import kotlinx.datetime.TimeZone
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
data class MatchFirestoreModel(
    @Transient val id: String = "",
    val teamId: String = "",
    val teamName: String = "",
    val opponent: String = "",
    val location: String = "",
    val dateTime: Long? = null,
    val numberOfPeriods: Int = 2,
    val squadCallUpIds: List<String> = emptyList(),
    val captainId: String = "",
    val startingLineupIds: List<String> = emptyList(),
    val status: String = MatchStatus.SCHEDULED.name,
    val archived: Boolean = false,
    val pauseCount: Int = 0,
    val goals: Int = 0,
    val opponentGoals: Int = 0,
    val timeoutStartTimeMillis: Long = 0L,
    val periods: List<MatchPeriodFirestoreModel> = emptyList(),
    val lastCompletedOperationId: String? = null,
    // False (or missing) in documents written before #510, whose dateTime is local wall-clock
    // time encoded as UTC. See resolveMatchDateTime.
    val dateTimeIsInstant: Boolean = false,
    @SerialName("isHome")
    val isHome: Boolean = true,
)

@Serializable
data class MatchPeriodFirestoreModel(
    val periodNumber: Int = 0,
    val periodDuration: Long = 0L,
    val startTimeMillis: Long = 0L,
    val endTimeMillis: Long = 0L,
)

fun MatchFirestoreModel.toDomain(timeZone: TimeZone = TimeZone.currentSystemDefault()): Match {
    val periodType = PeriodType.fromNumberOfPeriods(numberOfPeriods)
    return Match(
        id = id,
        teamId = teamId,
        teamName = teamName,
        opponent = opponent,
        location = location,
        dateTime = resolveMatchDateTime(dateTime, dateTimeIsInstant, timeZone),
        periodType = periodType,
        squadCallUpIds = squadCallUpIds,
        captainId = captainId,
        startingLineupIds = startingLineupIds,
        status =
            try {
                MatchStatus.valueOf(status)
            } catch (_: Exception) {
                MatchStatus.SCHEDULED
            },
        archived = archived,
        pauseCount = pauseCount,
        goals = goals,
        opponentGoals = opponentGoals,
        timeoutStartTimeMillis = timeoutStartTimeMillis,
        periods =
            if (periods.isNotEmpty()) {
                periods.map { it.toDomain() }
            } else {
                (1..periodType.numberOfPeriods).map {
                    MatchPeriod(
                        periodNumber = it,
                        periodDuration = periodType.duration,
                    )
                }
            },
        lastCompletedOperationId = lastCompletedOperationId,
        isHome = isHome,
    )
}

fun MatchPeriodFirestoreModel.toDomain(): MatchPeriod =
    MatchPeriod(
        periodNumber = periodNumber,
        periodDuration = periodDuration,
        startTimeMillis = startTimeMillis,
        endTimeMillis = endTimeMillis,
    )

fun Match.toFirestoreModel(): MatchFirestoreModel =
    MatchFirestoreModel(
        id = id,
        teamId = teamId,
        teamName = teamName,
        opponent = opponent,
        location = location,
        dateTime = dateTime,
        numberOfPeriods = periodType.numberOfPeriods,
        squadCallUpIds = squadCallUpIds,
        captainId = captainId,
        startingLineupIds = startingLineupIds,
        status = status.name,
        archived = archived,
        pauseCount = pauseCount,
        goals = goals,
        opponentGoals = opponentGoals,
        timeoutStartTimeMillis = timeoutStartTimeMillis,
        periods = periods.map { it.toFirestoreModel() },
        lastCompletedOperationId = lastCompletedOperationId,
        dateTimeIsInstant = true,
        isHome = isHome,
    )

fun MatchPeriod.toFirestoreModel(): MatchPeriodFirestoreModel =
    MatchPeriodFirestoreModel(
        periodNumber = periodNumber,
        periodDuration = periodDuration,
        startTimeMillis = startTimeMillis,
        endTimeMillis = endTimeMillis,
    )

/**
 * Converts a [MatchPeriod] to a plain [Map] using the same field names as [MatchPeriodFirestoreModel]
 * so that a partial update written to Firestore is byte-for-byte identical to what a full
 * `.set(toFirestoreModel())` would store for the periods array.
 *
 * Both [MatchFirestoreDataSourceImpl] and [MatchOperationFirestoreDataSourceImpl] need this mapping;
 * keeping it here (next to [MatchPeriodFirestoreModel]) provides a single source of truth.
 */
internal fun MatchPeriod.toPeriodUpdateMap(): Map<String, Any> =
    mapOf(
        "periodNumber" to periodNumber,
        "periodDuration" to periodDuration,
        "startTimeMillis" to startTimeMillis,
        "endTimeMillis" to endTimeMillis,
    )
