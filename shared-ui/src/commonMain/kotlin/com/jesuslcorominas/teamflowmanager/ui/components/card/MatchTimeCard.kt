package com.jesuslcorominas.teamflowmanager.ui.components.card

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jesuslcorominas.teamflowmanager.domain.model.Match
import com.jesuslcorominas.teamflowmanager.domain.model.MatchPeriod
import com.jesuslcorominas.teamflowmanager.domain.model.MatchStatus
import com.jesuslcorominas.teamflowmanager.domain.model.PeriodType
import com.jesuslcorominas.teamflowmanager.domain.model.resolveDisplayOrder
import com.jesuslcorominas.teamflowmanager.ui.components.AppTitle
import com.jesuslcorominas.teamflowmanager.ui.components.TitleSize
import com.jesuslcorominas.teamflowmanager.ui.components.form.AnimatedText
import com.jesuslcorominas.teamflowmanager.ui.theme.TFMSpacing
import com.jesuslcorominas.teamflowmanager.ui.util.formatTime
import org.jetbrains.compose.resources.stringResource
import teamflowmanager.shared_ui.generated.resources.Res
import teamflowmanager.shared_ui.generated.resources.collapse
import teamflowmanager.shared_ui.generated.resources.expand
import teamflowmanager.shared_ui.generated.resources.export_match_report_description
import teamflowmanager.shared_ui.generated.resources.first_half
import teamflowmanager.shared_ui.generated.resources.first_quarter
import teamflowmanager.shared_ui.generated.resources.fourth_quarter
import teamflowmanager.shared_ui.generated.resources.match_finished
import teamflowmanager.shared_ui.generated.resources.match_next
import teamflowmanager.shared_ui.generated.resources.match_timeout
import teamflowmanager.shared_ui.generated.resources.paused_match_half_time
import teamflowmanager.shared_ui.generated.resources.paused_match_quarter_break
import teamflowmanager.shared_ui.generated.resources.period_label
import teamflowmanager.shared_ui.generated.resources.second_half
import teamflowmanager.shared_ui.generated.resources.second_quarter
import teamflowmanager.shared_ui.generated.resources.third_quarter

@Composable
fun MatchTimeCard(
    match: Match,
    currentTime: Long,
    onExport: (() -> Unit)? = null,
    onScoreBoardClick: (() -> Unit)? = null,
) {
    val periodName = getCurrentPeriodName(match)

    var expanded by remember { mutableStateOf(true) }

    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 300),
        label = "chevronRotation",
    )

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        AppCard(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
        ) {
            Column {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(
                                top = TFMSpacing.spacing04,
                                start = TFMSpacing.spacing04,
                                end = TFMSpacing.spacing04,
                            ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AnimatedVisibility(visible = expanded) {
                        AppTitle(title = periodName, size = TitleSize.LARGE)
                    }

                    AnimatedVisibility(visible = expanded) {
                        AppTitle(
                            modifier = Modifier.padding(vertical = TFMSpacing.spacing02),
                            title = match.location,
                            size = TitleSize.MEDIUM,
                            startIcon = Icons.Default.LocationOn,
                        )
                    }

                    ScoreBoard(
                        teamName = match.teamName,
                        opponent = match.opponent,
                        goals = match.goals,
                        opponentGoals = match.opponentGoals,
                        isHome = match.isHome,
                        expanded = expanded,
                        onClick = onScoreBoardClick,
                    )

                    Spacer(modifier = Modifier.padding(TFMSpacing.spacing01))

                    TimeBoard(
                        expanded = expanded,
                        currentTime = currentTime,
                        match = match,
                    )
                }

                AnimatedVisibility(
                    modifier = Modifier.align(Alignment.End).padding(end = TFMSpacing.spacing04),
                    visible = expanded && match.status == MatchStatus.FINISHED && onExport != null,
                ) {
                    IconButton(
                        onClick = { onExport?.invoke() },
                        modifier = Modifier.padding(top = TFMSpacing.spacing02),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = stringResource(Res.string.export_match_report_description),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp))
                            .padding(vertical = TFMSpacing.spacing02),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = stringResource(if (expanded) Res.string.collapse else Res.string.expand),
                        modifier = Modifier.rotate(rotation),
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeBoard(
    match: Match,
    currentTime: Long,
    expanded: Boolean,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        val periodName = getCurrentPeriodName(match)

        val currentPeriod =
            match.periods.firstOrNull { it.startTimeMillis > 0L && it.endTimeMillis == 0L }
                ?: match.periods.last()

        when (match.status) {
            MatchStatus.SCHEDULED, MatchStatus.PAUSED, MatchStatus.TIMEOUT ->
                AnimatedText(
                    text = periodName,
                    expanded = expanded,
                )

            MatchStatus.IN_PROGRESS -> {
                val elapsedTime = currentTime - currentPeriod.startTimeMillis
                val displayTime = currentPeriod.periodDuration - elapsedTime
                val additionalTime = if (displayTime < 0L) -displayTime else 0L

                if (additionalTime <= 0) {
                    AnimatedText(text = formatTime(displayTime), expanded = expanded)
                } else {
                    AnimatedText(
                        text = " + ",
                        color = MaterialTheme.colorScheme.error,
                        expanded = expanded,
                    )
                    AnimatedText(
                        text = formatTime(additionalTime),
                        color = MaterialTheme.colorScheme.error,
                        expanded = expanded,
                    )
                }
            }

            MatchStatus.FINISHED -> {
                if (expanded) {
                    Column(
                        modifier = Modifier.padding(horizontal = TFMSpacing.spacing04),
                        verticalArrangement = Arrangement.spacedBy(space = TFMSpacing.spacing02),
                    ) {
                        match.periods
                            .filter { it.periodDuration > 0L }
                            .forEach { period ->
                                val elapsedTime = calculateFinishedPeriodElapsedTime(period)
                                val displayTime =
                                    if (elapsedTime < period.periodDuration) elapsedTime else period.periodDuration
                                val additionalTime =
                                    if (elapsedTime > period.periodDuration) elapsedTime - period.periodDuration else 0L

                                Row(horizontalArrangement = Arrangement.Start) {
                                    AnimatedText(
                                        text = formatTime(displayTime),
                                        end = MaterialTheme.typography.displaySmall,
                                        expanded = true,
                                    )
                                    if (additionalTime > 0) {
                                        AnimatedText(
                                            text = " +",
                                            color = MaterialTheme.colorScheme.error,
                                            end = MaterialTheme.typography.displaySmall,
                                            expanded = true,
                                        )
                                        AnimatedText(
                                            text = formatTime(additionalTime),
                                            color = MaterialTheme.colorScheme.error,
                                            end = MaterialTheme.typography.displaySmall,
                                            expanded = true,
                                        )
                                    }
                                }
                            }
                    }
                } else {
                    AnimatedText(text = periodName, expanded = false)
                }
            }
        }
    }
}

@Composable
private fun ScoreBoard(
    teamName: String,
    opponent: String,
    goals: Int,
    opponentGoals: Int,
    isHome: Boolean = true,
    expanded: Boolean,
    onClick: (() -> Unit)? = null,
) {
    val order = resolveDisplayOrder(isHome, teamName, opponent, goals, opponentGoals)
    val leftIsOpponent = !isHome
    val clickModifier = if (onClick != null) Modifier.clickable { onClick() } else Modifier
    Row(
        modifier = Modifier.fillMaxWidth().then(clickModifier),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TeamScore(
            modifier = Modifier.weight(1F),
            teamName = order.leftName,
            goalsCount = order.leftGoals,
            isOpponent = leftIsOpponent,
            expanded = expanded,
        )

        Text(
            modifier =
                Modifier.padding(
                    start = TFMSpacing.spacing06,
                    end = TFMSpacing.spacing06,
                    top = if (expanded) TFMSpacing.spacing05 else 0.dp,
                ),
            text = "-",
            style = MaterialTheme.typography.displayMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )

        TeamScore(
            modifier = Modifier.weight(1F),
            teamName = order.rightName,
            goalsCount = order.rightGoals,
            isOpponent = !leftIsOpponent,
            expanded = expanded,
        )
    }
}

@Composable
private fun TeamScore(
    modifier: Modifier = Modifier,
    teamName: String,
    goalsCount: Int,
    isOpponent: Boolean = false,
    expanded: Boolean = true,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = if (isOpponent) Alignment.Start else Alignment.End,
    ) {
        AnimatedVisibility(visible = expanded) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(TFMSpacing.spacing05),
                contentAlignment = if (isOpponent) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                AppTitle(
                    title = teamName,
                    color = if (isOpponent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }
        }

        AnimatedText(
            text = "$goalsCount",
            start = MaterialTheme.typography.displaySmall,
            end = MaterialTheme.typography.displayLarge,
            color = if (isOpponent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            expanded = expanded,
        )
    }
}

@Composable
private fun getCurrentPeriodName(match: Match): String {
    val matchStatus = match.status
    val numberOfPeriods = match.periodType.numberOfPeriods
    val numberOfPauses = match.pauseCount

    val currentPeriod =
        match.periods
            .firstOrNull { it.startTimeMillis > 0L && it.endTimeMillis == 0L }
            ?: match.periods.last()

    return when {
        matchStatus == MatchStatus.SCHEDULED -> stringResource(Res.string.match_next)
        matchStatus == MatchStatus.FINISHED -> stringResource(Res.string.match_finished)
        matchStatus == MatchStatus.TIMEOUT -> stringResource(Res.string.match_timeout)
        matchStatus == MatchStatus.PAUSED &&
            (match.periodType == PeriodType.HALF_TIME || numberOfPauses == 2) ->
            stringResource(Res.string.paused_match_half_time)

        matchStatus == MatchStatus.PAUSED &&
            match.periodType == PeriodType.QUARTER_TIME &&
            (numberOfPauses == 1 || numberOfPauses == 3) ->
            stringResource(Res.string.paused_match_quarter_break)

        match.periodType == PeriodType.HALF_TIME &&
            currentPeriod.periodNumber == 1 -> stringResource(Res.string.first_half)

        match.periodType == PeriodType.HALF_TIME && currentPeriod.periodNumber == 2 ->
            stringResource(Res.string.second_half)

        match.periodType == PeriodType.QUARTER_TIME && currentPeriod.periodNumber == 1 ->
            stringResource(Res.string.first_quarter)

        match.periodType == PeriodType.QUARTER_TIME && currentPeriod.periodNumber == 2 ->
            stringResource(Res.string.second_quarter)

        match.periodType == PeriodType.QUARTER_TIME && currentPeriod.periodNumber == 3 ->
            stringResource(Res.string.third_quarter)

        match.periodType == PeriodType.QUARTER_TIME && currentPeriod.periodNumber == 4 ->
            stringResource(Res.string.fourth_quarter)

        else -> stringResource(Res.string.period_label, currentPeriod.periodNumber, numberOfPeriods)
    }
}

/**
 * Computes the elapsed time to display for a finished [MatchPeriod].
 *
 * Defensive fix for malformed periods that have a configured [MatchPeriod.periodDuration]
 * but zero start/end timestamps: falls back to the configured duration instead of rendering
 * nothing, so HALF_TIME still shows e.g. 25'/25' and QUARTER_TIME shows 12:30 x4.
 *
 * Only trusts the timestamp delta when both timestamps are present; a period that was started
 * but never closed (`endTimeMillis == 0`) or with an inverted delta falls back to the configured
 * duration and is clamped to be non-negative, mirroring the guard in `Match`.
 */
internal fun calculateFinishedPeriodElapsedTime(period: MatchPeriod): Long =
    if (period.startTimeMillis != 0L && period.endTimeMillis != 0L) {
        (period.endTimeMillis - period.startTimeMillis).coerceAtLeast(0L)
    } else {
        period.periodDuration
    }
