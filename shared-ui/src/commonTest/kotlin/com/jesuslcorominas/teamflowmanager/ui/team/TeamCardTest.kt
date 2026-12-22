package com.jesuslcorominas.teamflowmanager.ui.team

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import com.jesuslcorominas.teamflowmanager.domain.model.Team
import com.jesuslcorominas.teamflowmanager.domain.model.TeamType
import com.jesuslcorominas.teamflowmanager.ui.test.ComposeUiTestBase
import org.jetbrains.compose.resources.stringResource
import teamflowmanager.shared_ui.generated.resources.Res
import teamflowmanager.shared_ui.generated.resources.archive_team
import teamflowmanager.shared_ui.generated.resources.archive_team_match_in_progress
import teamflowmanager.shared_ui.generated.resources.assign_coach_button
import teamflowmanager.shared_ui.generated.resources.reassign_coach_button
import teamflowmanager.shared_ui.generated.resources.remove_coach_button
import teamflowmanager.shared_ui.generated.resources.unarchive_team
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class TeamCardTest : ComposeUiTestBase() {
    private val activeTeam =
        Team(
            id = "team1",
            name = "Team A",
            coachName = "Coach",
            delegateName = "",
            teamType = TeamType.FOOTBALL_7,
            coachId = "coach1",
            clubId = "club1",
        )
    private val archivedTeam = activeTeam.copy(coachId = null, archived = true, archivedCoachId = "coach1")

    private lateinit var labels: Labels
    private var archiveClicks = 0
    private var unarchiveClicks = 0

    @Test
    fun `an active team can be archived but not unarchived`() =
        runComposeUiTest {
            setTeamCard(activeTeam, isPresident = true)

            onNodeWithContentDescription(labels.archive).performClick()

            assertEquals(1, archiveClicks)
            onAllNodesWithText(labels.unarchive).assertCountEquals(0)
        }

    @Test
    fun `an archived team only offers to unarchive it`() =
        runComposeUiTest {
            setTeamCard(archivedTeam.copy(pendingCoachEmail = "pending@test.com"), isPresident = true)

            onNodeWithText(labels.unarchive).performClick()

            assertEquals(1, unarchiveClicks)
            onAllNodesWithContentDescription(labels.archive).assertCountEquals(0)
            onAllNodesWithContentDescription(labels.removeCoach).assertCountEquals(0)
            onAllNodesWithText(labels.assignCoach).assertCountEquals(0)
            onAllNodesWithText(labels.reassignCoach).assertCountEquals(0)
        }

    @Test
    fun `a member who is not president cannot archive`() =
        runComposeUiTest {
            setTeamCard(activeTeam, isPresident = false)

            onAllNodesWithContentDescription(labels.archive).assertCountEquals(0)
        }

    @Test
    fun `the confirmation warns only when a match is unfinished`() {
        listOf(true to 1, false to 0).forEach { (hasUnfinishedMatch, warnings) ->
            runComposeUiTest {
                setContent {
                    labels = readLabels()
                    ArchiveTeamDialog(hasUnfinishedMatch = hasUnfinishedMatch, onConfirm = {}, onDismiss = {})
                }
                waitForIdle()

                onAllNodesWithText(labels.matchWarning).assertCountEquals(warnings)
            }
        }
    }

    private fun ComposeUiTest.setTeamCard(
        team: Team,
        isPresident: Boolean,
    ) {
        setContent {
            labels = readLabels()
            TeamCard(
                team = team,
                onClick = {},
                onAssignCoach = {},
                onDeletePendingAssignment = {},
                onRemoveCoach = {},
                onArchive = { archiveClicks++ },
                onUnarchive = { unarchiveClicks++ },
                isPresident = isPresident,
            )
        }
        waitForIdle()
    }

    // Read from the resources: the locale differs between Android and iOS runs.
    @Composable
    private fun readLabels() =
        Labels(
            archive = stringResource(Res.string.archive_team),
            unarchive = stringResource(Res.string.unarchive_team),
            removeCoach = stringResource(Res.string.remove_coach_button),
            assignCoach = stringResource(Res.string.assign_coach_button),
            reassignCoach = stringResource(Res.string.reassign_coach_button),
            matchWarning = stringResource(Res.string.archive_team_match_in_progress),
        )

    private data class Labels(
        val archive: String,
        val unarchive: String,
        val removeCoach: String,
        val assignCoach: String,
        val reassignCoach: String,
        val matchWarning: String,
    )
}
