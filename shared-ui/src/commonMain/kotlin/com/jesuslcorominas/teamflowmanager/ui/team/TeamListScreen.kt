package com.jesuslcorominas.teamflowmanager.ui.team

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jesuslcorominas.teamflowmanager.domain.analytics.ScreenName
import com.jesuslcorominas.teamflowmanager.domain.model.ClubRole
import com.jesuslcorominas.teamflowmanager.domain.model.Team
import com.jesuslcorominas.teamflowmanager.domain.model.resolveDisplayOrder
import com.jesuslcorominas.teamflowmanager.ui.analytics.TrackScreenView
import com.jesuslcorominas.teamflowmanager.ui.components.Loading
import com.jesuslcorominas.teamflowmanager.ui.components.card.AppCard
import com.jesuslcorominas.teamflowmanager.ui.main.LocalContentBottomPadding
import com.jesuslcorominas.teamflowmanager.ui.main.LocalSearchState
import com.jesuslcorominas.teamflowmanager.ui.theme.TFMSpacing
import com.jesuslcorominas.teamflowmanager.viewmodel.TeamListViewModel
import com.jesuslcorominas.teamflowmanager.viewmodel.TeamMatchInfo
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import teamflowmanager.shared_ui.generated.resources.Res
import teamflowmanager.shared_ui.generated.resources.archive_team
import teamflowmanager.shared_ui.generated.resources.archive_team_confirm
import teamflowmanager.shared_ui.generated.resources.archive_team_confirm_message
import teamflowmanager.shared_ui.generated.resources.archive_team_error_message
import teamflowmanager.shared_ui.generated.resources.archive_team_match_in_progress
import teamflowmanager.shared_ui.generated.resources.assign_coach_button
import teamflowmanager.shared_ui.generated.resources.cancel
import teamflowmanager.shared_ui.generated.resources.close
import teamflowmanager.shared_ui.generated.resources.coach_email
import teamflowmanager.shared_ui.generated.resources.coach_name
import teamflowmanager.shared_ui.generated.resources.delegate_name
import teamflowmanager.shared_ui.generated.resources.error_loading_teams
import teamflowmanager.shared_ui.generated.resources.match_live_badge
import teamflowmanager.shared_ui.generated.resources.next_match_label
import teamflowmanager.shared_ui.generated.resources.no_archived_teams
import teamflowmanager.shared_ui.generated.resources.no_club_membership_teams_error
import teamflowmanager.shared_ui.generated.resources.no_teams_message
import teamflowmanager.shared_ui.generated.resources.pending_coach_assignment
import teamflowmanager.shared_ui.generated.resources.reassign_coach_button
import teamflowmanager.shared_ui.generated.resources.remove_coach_button
import teamflowmanager.shared_ui.generated.resources.remove_coach_cancel
import teamflowmanager.shared_ui.generated.resources.remove_coach_confirm
import teamflowmanager.shared_ui.generated.resources.remove_coach_confirm_message
import teamflowmanager.shared_ui.generated.resources.remove_coach_confirm_title
import teamflowmanager.shared_ui.generated.resources.save_error_title
import teamflowmanager.shared_ui.generated.resources.team_filter_all
import teamflowmanager.shared_ui.generated.resources.team_filter_archived
import teamflowmanager.shared_ui.generated.resources.team_filter_with_coach
import teamflowmanager.shared_ui.generated.resources.team_filter_without_coach
import teamflowmanager.shared_ui.generated.resources.unarchive_team

private val LOADING_OVERLAY_ALPHA = 0.7f
private val LOADING_INDICATOR_SIZE = 48.dp
private val BUTTON_ICON_SIZE = 20.dp
private val BUTTON_ICON_SPACING = 8.dp
private val MATCH_BADGE_HORIZONTAL_PADDING = 6.dp
private val MATCH_BADGE_VERTICAL_PADDING = 2.dp

@Composable
fun TeamListScreen(
    viewModel: TeamListViewModel = koinViewModel(),
    onTeamClick: (Team) -> Unit = {},
) {
    TrackScreenView(screenName = ScreenName.TEAM, screenClass = "TeamListScreen")

    val uiState by viewModel.uiState.collectAsState()
    val assigningCoachToTeamId by viewModel.assigningCoachToTeamId.collectAsState()
    val currentUserRole by viewModel.currentUserRole.collectAsState()
    val coachFilter by viewModel.coachFilter.collectAsState()
    val assignCoachDialogTeam by viewModel.assignCoachDialogTeam.collectAsState()
    val clubMembers by viewModel.clubMembers.collectAsState()
    val assignCoachError by viewModel.assignCoachError.collectAsState()
    val matchStatusByTeam by viewModel.matchStatusByTeam.collectAsState()
    val assignedCoachIds by viewModel.assignedCoachIds.collectAsState()
    val archivingTeamIds by viewModel.archivingTeamIds.collectAsState()
    val archiveFailed by viewModel.archiveFailed.collectAsState()
    val searchState = LocalSearchState.current

    var removeCoachDialogTeam by remember { mutableStateOf<Team?>(null) }
    var archiveDialogTeam by remember { mutableStateOf<Team?>(null) }

    LaunchedEffect(searchState.query) {
        viewModel.onSearchQueryChanged(searchState.query)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (val state = uiState) {
            is TeamListViewModel.UiState.Loading -> {
                Loading()
            }
            is TeamListViewModel.UiState.Success -> {
                val isPresident = currentUserRole == ClubRole.PRESIDENT.roleName
                Column(modifier = Modifier.fillMaxSize()) {
                    if (isPresident) {
                        Row(
                            modifier =
                                Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = TFMSpacing.spacing04, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = coachFilter == TeamListViewModel.CoachFilter.ALL,
                                onClick = { viewModel.onCoachFilterChanged(TeamListViewModel.CoachFilter.ALL) },
                                label = { Text(stringResource(Res.string.team_filter_all)) },
                            )
                            FilterChip(
                                selected = coachFilter == TeamListViewModel.CoachFilter.WITH_COACH,
                                onClick = { viewModel.onCoachFilterChanged(TeamListViewModel.CoachFilter.WITH_COACH) },
                                label = { Text(stringResource(Res.string.team_filter_with_coach)) },
                            )
                            FilterChip(
                                selected = coachFilter == TeamListViewModel.CoachFilter.WITHOUT_COACH,
                                onClick = { viewModel.onCoachFilterChanged(TeamListViewModel.CoachFilter.WITHOUT_COACH) },
                                label = { Text(stringResource(Res.string.team_filter_without_coach)) },
                            )
                            FilterChip(
                                selected = coachFilter == TeamListViewModel.CoachFilter.ARCHIVED,
                                onClick = { viewModel.onCoachFilterChanged(TeamListViewModel.CoachFilter.ARCHIVED) },
                                label = { Text(stringResource(Res.string.team_filter_archived)) },
                            )
                        }
                    }
                    val coachEmailMap = clubMembers.associate { it.userId to it.email }
                    if (state.teams.isEmpty()) {
                        EmptyTeamsMessage(
                            showingArchived = coachFilter == TeamListViewModel.CoachFilter.ARCHIVED,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                    } else {
                        TeamsListContent(
                            teams = state.teams,
                            modifier = Modifier.weight(1f),
                            onTeamClick = onTeamClick,
                            onAssignCoach = { team -> viewModel.requestAssignCoach(team) },
                            onDeletePendingAssignment = { team -> viewModel.deletePendingAssignment(team) },
                            onRemoveCoach = { team -> removeCoachDialogTeam = team },
                            onArchive = { team -> archiveDialogTeam = team },
                            onUnarchive = { team -> viewModel.unarchiveTeam(team) },
                            coachEmailMap = coachEmailMap,
                            assigningCoachToTeamId = assigningCoachToTeamId,
                            archivingTeamIds = archivingTeamIds,
                            isPresident = isPresident,
                            matchStatusByTeam = matchStatusByTeam,
                        )
                    }
                }
            }
            is TeamListViewModel.UiState.Error -> {
                ErrorMessage(
                    message = stringResource(Res.string.error_loading_teams),
                    modifier = Modifier.fillMaxSize(),
                )
            }
            is TeamListViewModel.UiState.NoClubMembership -> {
                ErrorMessage(
                    message = stringResource(Res.string.no_club_membership_teams_error),
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        if (assigningCoachToTeamId != null) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = LOADING_OVERLAY_ALPHA))
                        .clickable(enabled = false) {},
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(LOADING_INDICATOR_SIZE),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }

    if (assignCoachDialogTeam != null) {
        AssignCoachDialog(
            team = assignCoachDialogTeam!!,
            members = clubMembers,
            assignedCoachIds = assignedCoachIds,
            error = assignCoachError,
            onDismiss = { viewModel.dismissAssignCoachDialog() },
            onAssignMember = { member -> viewModel.assignCoachByMember(member) },
            onAssignByEmail = { email -> viewModel.assignCoachByEmail(email) },
            onClearError = { viewModel.clearAssignCoachError() },
        )
    }

    archiveDialogTeam?.let { team ->
        ArchiveTeamDialog(
            hasUnfinishedMatch = matchStatusByTeam[team.id]?.hasUnfinishedMatch == true,
            onConfirm = {
                viewModel.archiveTeam(team)
                archiveDialogTeam = null
            },
            onDismiss = { archiveDialogTeam = null },
        )
    }

    if (archiveFailed) {
        AlertDialog(
            onDismissRequest = { viewModel.onArchiveErrorShown() },
            title = { Text(stringResource(Res.string.save_error_title)) },
            text = { Text(stringResource(Res.string.archive_team_error_message)) },
            confirmButton = {
                TextButton(onClick = { viewModel.onArchiveErrorShown() }) {
                    Text(stringResource(Res.string.close))
                }
            },
        )
    }

    removeCoachDialogTeam?.let { team ->
        AlertDialog(
            onDismissRequest = { removeCoachDialogTeam = null },
            title = { Text(stringResource(Res.string.remove_coach_confirm_title)) },
            text = { Text(stringResource(Res.string.remove_coach_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.removeCoach(team)
                        removeCoachDialogTeam = null
                    },
                ) {
                    Text(
                        text = stringResource(Res.string.remove_coach_confirm),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { removeCoachDialogTeam = null }) {
                    Text(stringResource(Res.string.remove_coach_cancel))
                }
            },
        )
    }
}

@Composable
internal fun ArchiveTeamDialog(
    hasUnfinishedMatch: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.archive_team)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(Res.string.archive_team_confirm_message))
                if (hasUnfinishedMatch) {
                    Text(
                        text = stringResource(Res.string.archive_team_match_in_progress),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(Res.string.archive_team_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.cancel))
            }
        },
    )
}

@Composable
private fun EmptyTeamsMessage(
    showingArchived: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(if (showingArchived) Res.string.no_archived_teams else Res.string.no_teams_message),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TeamsListContent(
    teams: List<Team>,
    modifier: Modifier = Modifier,
    onTeamClick: (Team) -> Unit,
    onAssignCoach: (Team) -> Unit,
    onDeletePendingAssignment: (Team) -> Unit,
    onRemoveCoach: (Team) -> Unit,
    onArchive: (Team) -> Unit,
    onUnarchive: (Team) -> Unit,
    coachEmailMap: Map<String, String>,
    assigningCoachToTeamId: String?,
    archivingTeamIds: Set<String>,
    isPresident: Boolean,
    matchStatusByTeam: Map<String, TeamMatchInfo>,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding =
            PaddingValues(
                bottom = LocalContentBottomPadding.current,
                top = TFMSpacing.spacing04,
                start = TFMSpacing.spacing04,
                end = TFMSpacing.spacing04,
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(teams, key = { it.id }) { team ->
            TeamCard(
                team = team,
                onClick = { onTeamClick(team) },
                onAssignCoach = { onAssignCoach(team) },
                onDeletePendingAssignment = { onDeletePendingAssignment(team) },
                onRemoveCoach = { onRemoveCoach(team) },
                onArchive = { onArchive(team) },
                onUnarchive = { onUnarchive(team) },
                coachEmail = team.coachId?.let { coachEmailMap[it] },
                isAssigning = team.id == assigningCoachToTeamId,
                isArchiving = team.id in archivingTeamIds,
                isPresident = isPresident,
                matchInfo = matchStatusByTeam[team.id],
            )
        }
    }
}

@Composable
internal fun TeamCard(
    team: Team,
    onClick: () -> Unit,
    onAssignCoach: () -> Unit,
    onDeletePendingAssignment: () -> Unit,
    onRemoveCoach: () -> Unit,
    onArchive: () -> Unit,
    onUnarchive: () -> Unit,
    coachEmail: String? = null,
    isAssigning: Boolean = false,
    isArchiving: Boolean = false,
    isPresident: Boolean = false,
    matchInfo: TeamMatchInfo? = null,
) {
    AppCard(
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = team.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (isPresident && !team.archived) {
                    IconButton(
                        onClick = onArchive,
                        enabled = !isArchiving,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Archive,
                            contentDescription = stringResource(Res.string.archive_team),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            if (team.coachName.isNotBlank()) {
                Row(
                    modifier = Modifier.padding(top = 8.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(Res.string.coach_name) + ": ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = team.coachName,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    if (isPresident && team.coachId != null) {
                        IconButton(
                            onClick = onRemoveCoach,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.LinkOff,
                                contentDescription = stringResource(Res.string.remove_coach_button),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            if (team.delegateName.isNotBlank()) {
                Row {
                    Text(
                        text = stringResource(Res.string.delegate_name) + ": ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = team.delegateName,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            if (!coachEmail.isNullOrBlank()) {
                Row {
                    Text(
                        text = stringResource(Res.string.coach_email) + ": ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = coachEmail,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            if (matchInfo != null) {
                MatchStatusSection(
                    matchInfo = matchInfo,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            val pendingEmail = team.pendingCoachEmail
            if (isPresident && team.archived) {
                Button(
                    onClick = onUnarchive,
                    enabled = !isArchiving,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Unarchive,
                        contentDescription = null,
                        modifier = Modifier.size(BUTTON_ICON_SIZE),
                    )
                    Spacer(modifier = Modifier.width(BUTTON_ICON_SPACING))
                    Text(text = stringResource(Res.string.unarchive_team))
                }
            } else if (isPresident && pendingEmail != null) {
                Row(modifier = Modifier.padding(top = 8.dp)) {
                    Text(
                        text = stringResource(Res.string.pending_coach_assignment) + ": ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = pendingEmail,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Button(
                    onClick = onDeletePendingAssignment,
                    enabled = !isAssigning,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Autorenew,
                        contentDescription = null,
                        modifier = Modifier.size(BUTTON_ICON_SIZE),
                    )
                    Spacer(modifier = Modifier.width(BUTTON_ICON_SPACING))
                    Text(text = stringResource(Res.string.reassign_coach_button))
                }
            } else if (isPresident && team.coachId == null) {
                Button(
                    onClick = onAssignCoach,
                    enabled = !isAssigning,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.PersonAdd,
                        contentDescription = null,
                        modifier = Modifier.size(BUTTON_ICON_SIZE),
                    )
                    Spacer(modifier = Modifier.width(BUTTON_ICON_SPACING))
                    Text(text = stringResource(Res.string.assign_coach_button))
                }
            }
        }
    }
}

@Composable
private fun MatchStatusSection(
    matchInfo: TeamMatchInfo,
    modifier: Modifier = Modifier,
) {
    val currentMatch = matchInfo.currentMatch
    val nextMatch = matchInfo.nextMatch
    when {
        currentMatch != null -> {
            Row(
                modifier = modifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .background(
                                color = MaterialTheme.colorScheme.error,
                                shape = MaterialTheme.shapes.extraSmall,
                            )
                            .padding(horizontal = MATCH_BADGE_HORIZONTAL_PADDING, vertical = MATCH_BADGE_VERTICAL_PADDING),
                ) {
                    Text(
                        text = stringResource(Res.string.match_live_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onError,
                        fontWeight = FontWeight.Bold,
                    )
                }
                val scoreDisplay =
                    resolveDisplayOrder(
                        isHome = currentMatch.isHome,
                        teamName = currentMatch.teamName,
                        opponent = currentMatch.opponent,
                        goals = currentMatch.goals,
                        opponentGoals = currentMatch.opponentGoals,
                    )
                Text(
                    text = "${scoreDisplay.leftGoals} – ${scoreDisplay.rightGoals}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = currentMatch.opponent,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        nextMatch != null -> {
            val dateText = nextMatch.dateTime?.let { formatMatchDate(it) } ?: ""
            Row(
                modifier = modifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(Res.string.next_match_label),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (dateText.isNotBlank()) "$dateText · ${nextMatch.opponent}" else nextMatch.opponent,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

private fun formatMatchDate(epochMillis: Long): String {
    val instant = Instant.fromEpochMilliseconds(epochMillis)
    val local = instant.toLocalDateTime(TimeZone.currentSystemDefault())
    val month =
        when (local.monthNumber) {
            1 -> "Jan"
            2 -> "Feb"
            3 -> "Mar"
            4 -> "Apr"
            5 -> "May"
            6 -> "Jun"
            7 -> "Jul"
            8 -> "Aug"
            9 -> "Sep"
            10 -> "Oct"
            11 -> "Nov"
            else -> "Dec"
        }
    return "${local.dayOfMonth} $month"
}

@Composable
private fun ErrorMessage(
    message: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.error,
        )
    }
}
