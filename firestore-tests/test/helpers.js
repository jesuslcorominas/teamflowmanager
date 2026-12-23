'use strict';

// Shared setup for the Firestore security rules tests.
// Tests only ever talk to the local emulator started by `firebase emulators:exec`; the
// project id uses the `demo-` prefix, which the emulator never connects to a real project.

const fs = require('node:fs');
const path = require('node:path');
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require('@firebase/rules-unit-testing');
const { doc, setDoc } = require('firebase/firestore');

const PROJECT_ID = 'demo-teamflowmanager';

// RULES_FILE lets the same suite run against another version of the rules.
const RULES_FILE = process.env.RULES_FILE
  ? path.resolve(process.env.RULES_FILE)
  : path.resolve(__dirname, '..', '..', 'firestore.rules');

async function createEnv() {
  return initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules: fs.readFileSync(RULES_FILE, 'utf8') },
  });
}

// Writes every `path -> data` entry with rules disabled.
async function seed(env, docs) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    for (const [docPath, data] of Object.entries(docs)) {
      await setDoc(doc(db, docPath), data);
    }
  });
}

function dbAs(env, uid) {
  return env.authenticatedContext(uid).firestore();
}

// ---------------------------------------------------------------------------
// Document builders, shaped like the app's *FirestoreModel classes.
// ---------------------------------------------------------------------------

function club(id, ownerId) {
  return { id, ownerId, name: `Club ${id}`, invitationCode: `CODE-${id}` };
}

function member(userId, clubId, roles) {
  return {
    id: `${userId}_${clubId}`,
    userId,
    name: `User ${userId}`,
    email: `${userId}@example.test`,
    clubId,
    roles,
  };
}

function team(id, { clubId = null, assignedCoachId = null, ...rest } = {}) {
  return {
    id,
    name: `Team ${id}`,
    coachName: 'Coach',
    delegateName: '',
    captainId: null,
    teamType: 5,
    assignedCoachId,
    pendingCoachEmail: null,
    clubId,
    archived: false,
    archivedCoachId: null,
    ...rest,
  };
}

// Team document as written by app versions released before team archiving existed.
function legacyTeam(id, { clubId = null, assignedCoachId = null } = {}) {
  const data = team(id, { clubId, assignedCoachId });
  delete data.archived;
  delete data.archivedCoachId;
  return data;
}

function player(id, teamId, extra = {}) {
  return {
    id,
    firstName: 'First',
    lastName: 'Last',
    jerseyName: 'LAST',
    number: 7,
    positions: 'FORWARD',
    teamId,
    isCaptain: false,
    imageUri: null,
    deleted: false,
    ...extra,
  };
}

function match(id, teamId, extra = {}) {
  return {
    id,
    teamId,
    teamName: `Team ${teamId}`,
    opponent: 'Opponent',
    location: 'Home',
    dateTime: 1760000000000,
    numberOfPeriods: 2,
    squadCallUpIds: [],
    captainId: '',
    startingLineupIds: [],
    status: 'SCHEDULED',
    archived: false,
    pauseCount: 0,
    goals: 0,
    opponentGoals: 0,
    timeoutStartTimeMillis: 0,
    periods: [],
    lastCompletedOperationId: null,
    dateTimeIsInstant: true,
    isHome: true,
    ...extra,
  };
}

function matchOperation(id, teamId, matchId, extra = {}) {
  return {
    id,
    matchId,
    teamId,
    type: 'START',
    status: 'COMPLETED',
    createdAt: 1760000000000,
    ...extra,
  };
}

function goal(id, teamId, matchId, extra = {}) {
  return {
    id,
    teamId,
    matchId,
    scorerId: null,
    goalTimeMillis: 1760000000000,
    matchElapsedTimeMillis: 60000,
    isOpponentGoal: false,
    isOwnGoal: false,
    ...extra,
  };
}

function substitution(id, teamId, matchId, extra = {}) {
  return {
    id,
    teamId,
    matchId,
    playerOutId: 'p-out',
    playerInId: 'p-in',
    substitutionTimeMillis: 1760000000000,
    matchElapsedTimeMillis: 60000,
    ...extra,
  };
}

function playerTime(id, teamId, matchId, playerId, extra = {}) {
  return {
    id,
    teamId,
    matchId,
    playerId,
    elapsedTimeMillis: 0,
    isRunning: false,
    lastStartTimeMillis: null,
    status: 'ON_BENCH',
    lastOperationId: null,
    ...extra,
  };
}

function playerTimeHistory(id, teamId, matchId, playerId, extra = {}) {
  return {
    id,
    teamId,
    playerId,
    matchId,
    elapsedTimeMillis: 60000,
    savedAtMillis: 1760000000000,
    ...extra,
  };
}

// ---------------------------------------------------------------------------
// Standard world used by most tests.
// ---------------------------------------------------------------------------

const U = {
  owner: 'owner',           // owns club1, member with Presidente
  president: 'president',   // Presidente of club1 without being its owner
  coachA: 'coachA',         // coach of teamA (club1)
  coachB: 'coachB',         // coach of teamB (club1)
  staff: 'staff',           // Staff member of club1
  outsider: 'outsider',     // signed in, no club
  owner2: 'owner2',         // owns club2
  coachC: 'coachC',         // coach of teamC (club2)
};

function standardWorld() {
  return {
    'clubs/club1': club('club1', U.owner),
    'clubs/club2': club('club2', U.owner2),
    [`clubMembers/${U.owner}_club1`]: member(U.owner, 'club1', ['Presidente']),
    [`clubMembers/${U.president}_club1`]: member(U.president, 'club1', ['Presidente']),
    [`clubMembers/${U.coachA}_club1`]: member(U.coachA, 'club1', ['Coach']),
    [`clubMembers/${U.coachB}_club1`]: member(U.coachB, 'club1', ['Coach']),
    [`clubMembers/${U.staff}_club1`]: member(U.staff, 'club1', ['Staff']),
    [`clubMembers/${U.owner2}_club2`]: member(U.owner2, 'club2', ['Presidente']),
    [`clubMembers/${U.coachC}_club2`]: member(U.coachC, 'club2', ['Coach']),
    'teams/teamA': team('teamA', { clubId: 'club1', assignedCoachId: U.coachA }),
    'teams/teamB': team('teamB', { clubId: 'club1', assignedCoachId: U.coachB }),
    'teams/teamC': team('teamC', { clubId: 'club2', assignedCoachId: U.coachC }),
  };
}

// The seven team-scoped collections, with a builder for a document of each.
const TEAM_SCOPED = {
  players: (id, teamId) => player(id, teamId),
  matches: (id, teamId) => match(id, teamId),
  matchOperations: (id, teamId) => matchOperation(id, teamId, 'm1'),
  goals: (id, teamId) => goal(id, teamId, 'm1'),
  substitutions: (id, teamId) => substitution(id, teamId, 'm1'),
  playerTimeHistory: (id, teamId) => playerTimeHistory(id, teamId, 'm1', 'p1'),
  playerTimes: (id, teamId) => playerTime(id, teamId, 'm1', 'p1'),
};

module.exports = {
  PROJECT_ID,
  RULES_FILE,
  createEnv,
  seed,
  dbAs,
  assertFails,
  assertSucceeds,
  club,
  member,
  team,
  legacyTeam,
  player,
  match,
  matchOperation,
  goal,
  substitution,
  playerTime,
  playerTimeHistory,
  U,
  standardWorld,
  TEAM_SCOPED,
};
