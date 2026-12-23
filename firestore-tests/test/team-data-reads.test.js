'use strict';

// Reads of team data, with the same filters the Android and iOS data sources use.
// A team's data is read by its assigned coach and by the presidents of the team's club.
// Every allowed query checks the ids it returns: a denied read reaches the app as an empty list,
// so "it did not fail" is not enough.

const { describe, it, before, beforeEach, after } = require('node:test');
const assert = require('node:assert/strict');
const {
  collection, doc, getDoc, getDocs, limit, query, where,
} = require('firebase/firestore');
const {
  createEnv, seed, dbAs, assertFails, assertSucceeds,
  team, player, match, matchOperation, goal, substitution, playerTime, playerTimeHistory,
  U, standardWorld,
} = require('./helpers');

function world() {
  return {
    ...standardWorld(),
    'teams/teamP': team('teamP', { clubId: 'club1', pendingCoachEmail: 'invited@example.test' }),
    'players/pA1': player('pA1', 'teamA', { isCaptain: true, captain: true }),
    'players/pA2': player('pA2', 'teamA'),
    'players/pB1': player('pB1', 'teamB'),
    'matches/mA': match('mA', 'teamA'),
    'matches/mA2': match('mA2', 'teamA', { archived: true, status: 'FINISHED' }),
    'matches/mB': match('mB', 'teamB'),
    'goals/gA': goal('gA', 'teamA', 'mA'),
    'goals/gB': goal('gB', 'teamB', 'mB'),
    'substitutions/sA': substitution('sA', 'teamA', 'mA'),
    'substitutions/sB': substitution('sB', 'teamB', 'mB'),
    'playerTimes/player_pA1': playerTime('player_pA1', 'teamA', 'mA', 'pA1'),
    'playerTimes/teamA_pA2': playerTime('teamA_pA2', 'teamA', 'mA', 'pA2'),
    'playerTimes/teamB_pB1': playerTime('teamB_pB1', 'teamB', 'mB', 'pB1'),
    'playerTimeHistory/hA': playerTimeHistory('hA', 'teamA', 'mA', 'pA1'),
    'playerTimeHistory/hB': playerTimeHistory('hB', 'teamB', 'mB', 'pB1'),
    'matchOperations/oA': matchOperation('oA', 'teamA', 'mA', { status: 'IN_PROGRESS' }),
    'matchOperations/oB': matchOperation('oB', 'teamB', 'mB', { status: 'IN_PROGRESS' }),
    'teams/teamA/teamStats/s1': { goals: 3 },
    'players/pA1/playerStats/s1': { minutes: 40 },
    'matches/mA/matchStats/s1': { shots: 4 },
    'matches/mA/events/e1': { type: 'NOTE' },
  };
}

// Queries on teamA's data, as the app builds them. `ids` is what the legitimate reader gets.
const TEAM_A_QUERIES = [
  ['players by team (Android)', 'players', [where('teamId', '==', 'teamA')], ['pA1', 'pA2']],
  ['players by team, not deleted (iOS)', 'players',
    [where('teamId', '==', 'teamA'), where('deleted', '==', false)], ['pA1', 'pA2']],
  ['captain (Android)', 'players',
    [where('teamId', '==', 'teamA'), where('isCaptain', '==', true), limit(1)], ['pA1']],
  ['captain (iOS)', 'players',
    [where('teamId', '==', 'teamA'), where('captain', '==', true), where('deleted', '==', false)], ['pA1']],
  ['matches by team', 'matches', [where('teamId', '==', 'teamA')], ['mA', 'mA2']],
  ['active matches', 'matches',
    [where('teamId', '==', 'teamA'), where('archived', '==', false)], ['mA']],
  ['archived matches', 'matches',
    [where('teamId', '==', 'teamA'), where('archived', '==', true)], ['mA2']],
  ['scheduled matches', 'matches',
    [where('teamId', '==', 'teamA'), where('archived', '==', false), where('status', '==', 'SCHEDULED')], ['mA']],
  ['match goals', 'goals', [where('teamId', '==', 'teamA'), where('matchId', '==', 'mA')], ['gA']],
  ['team goals', 'goals', [where('teamId', '==', 'teamA')], ['gA']],
  ['match substitutions', 'substitutions',
    [where('teamId', '==', 'teamA'), where('matchId', '==', 'mA')], ['sA']],
  ['match player times', 'playerTimes',
    [where('teamId', '==', 'teamA'), where('matchId', '==', 'mA')], ['player_pA1', 'teamA_pA2']],
  ['team player times', 'playerTimes', [where('teamId', '==', 'teamA')], ['player_pA1', 'teamA_pA2']],
  ['player time of one player', 'playerTimes',
    [where('teamId', '==', 'teamA'), where('playerId', '==', 'pA1')], ['player_pA1']],
  ['player time history of a player', 'playerTimeHistory',
    [where('teamId', '==', 'teamA'), where('playerId', '==', 'pA1')], ['hA']],
  ['player time history of a match', 'playerTimeHistory',
    [where('teamId', '==', 'teamA'), where('matchId', '==', 'mA')], ['hA']],
  ['team player time history', 'playerTimeHistory', [where('teamId', '==', 'teamA')], ['hA']],
  ['match operations by match and status', 'matchOperations',
    [where('matchId', '==', 'mA'), where('status', '==', 'IN_PROGRESS')], ['oA']],
];

const TEAM_A_DOCS = [
  'players/pA1',
  'matches/mA',
  'goals/gA',
  'substitutions/sA',
  'playerTimes/player_pA1',
  'playerTimes/teamA_pA2',
  'playerTimeHistory/hA',
  'matchOperations/oA',
  'teams/teamA',
  'teams/teamA/teamStats/s1',
  'players/pA1/playerStats/s1',
  'matches/mA/matchStats/s1',
  'matches/mA/events/e1',
];

const MISSING_DOCS = [
  'players/none',
  'matches/none',
  'goals/none',
  'substitutions/none',
  'playerTimes/player_none',
  'playerTimeHistory/none',
  'matchOperations/none',
  'teams/none',
];

const READERS = [['its coach', U.coachA], ['a president of its club', U.president], ['the club owner', U.owner]];
const OTHERS = [
  ['a coach of a different team', U.coachB],
  ['a staff member of the club', U.staff],
  ['a signed-in user without club', U.outsider],
  ['a coach of another club', U.coachC],
  ['the president of another club', U.owner2],
];

async function ids(promise) {
  const snapshot = await assertSucceeds(promise);
  return snapshot.docs.map((d) => d.id).sort();
}

describe('reads of team data', () => {
  let env;
  before(async () => { env = await createEnv(); });
  beforeEach(async () => {
    await env.clearFirestore();
    await seed(env, world());
  });
  after(async () => { await env.cleanup(); });

  for (const [name, col, constraints, expected] of TEAM_A_QUERIES) {
    describe(name, () => {
      for (const [who, uid] of READERS) {
        it(`returns the team's documents to ${who}`, async () => {
          const got = await ids(getDocs(query(collection(dbAs(env, uid), col), ...constraints)));
          assert.deepEqual(got, [...expected].sort());
        });
      }
      for (const [who, uid] of OTHERS) {
        it(`denies the query to ${who}`, async () => {
          await assertFails(getDocs(query(collection(dbAs(env, uid), col), ...constraints)));
        });
      }
    });
  }

  it('denies reading another team\'s players to a coach of a different team', async () => {
    await assertFails(getDocs(query(collection(dbAs(env, U.coachB), 'players'), where('teamId', '==', 'teamA'))));
  });

  it('denies a query on a collection without a team filter', async () => {
    await assertFails(getDocs(collection(dbAs(env, U.coachA), 'players')));
    await assertFails(getDocs(query(collection(dbAs(env, U.coachA), 'goals'), where('matchId', '==', 'mA'))));
  });

  describe('single documents', () => {
    for (const path of TEAM_A_DOCS) {
      for (const [who, uid] of READERS) {
        it(`${path} is readable by ${who}`, async () => {
          const snapshot = await assertSucceeds(getDoc(doc(dbAs(env, uid), path)));
          assert.equal(snapshot.exists(), true);
        });
      }
      for (const [who, uid] of OTHERS) {
        it(`${path} is not readable by ${who}`, async () => {
          await assertFails(getDoc(doc(dbAs(env, uid), path)));
        });
      }
    }
  });

  describe('documents that do not exist', () => {
    for (const path of MISSING_DOCS) {
      it(`${path} reads as missing, not as denied`, async () => {
        const snapshot = await assertSucceeds(getDoc(doc(dbAs(env, U.coachA), path)));
        assert.equal(snapshot.exists(), false);
      });
    }
  });

  describe('match operations whose match no longer exists', () => {
    beforeEach(async () => {
      await seed(env, { 'matchOperations/oGone': matchOperation('oGone', 'teamA', 'gone', { status: 'IN_PROGRESS' }) });
    });

    for (const [who, uid] of READERS) {
      it(`the operation is readable by ${who} through its own team`, async () => {
        const snapshot = await assertSucceeds(getDoc(doc(dbAs(env, uid), 'matchOperations/oGone')));
        assert.equal(snapshot.exists(), true);
      });
    }

    for (const [who, uid] of OTHERS) {
      it(`the operation is not readable by ${who}`, async () => {
        await assertFails(getDoc(doc(dbAs(env, uid), 'matchOperations/oGone')));
      });
    }

    it('a query by that match id alone is denied: no filter ties it to a team', async () => {
      await assertFails(getDocs(query(collection(dbAs(env, U.coachA), 'matchOperations'),
        where('matchId', '==', 'gone'), where('status', '==', 'IN_PROGRESS'))));
    });
  });

  describe('teams', () => {
    it('a coach finds their team by assigned coach (getTeam, limit 1)', async () => {
      const got = await ids(getDocs(query(collection(dbAs(env, U.coachA), 'teams'),
        where('assignedCoachId', '==', U.coachA), limit(1))));
      assert.deepEqual(got, ['teamA']);
    });

    it('a user without team gets no team by assigned coach', async () => {
      const got = await ids(getDocs(query(collection(dbAs(env, U.staff), 'teams'),
        where('assignedCoachId', '==', U.staff), limit(1))));
      assert.deepEqual(got, []);
    });

    it('denies looking up another user\'s team by assigned coach', async () => {
      await assertFails(getDocs(query(collection(dbAs(env, U.outsider), 'teams'),
        where('assignedCoachId', '==', U.coachA), limit(1))));
    });

    it('a president lists the teams of their club', async () => {
      const got = await ids(getDocs(query(collection(dbAs(env, U.president), 'teams'),
        where('clubId', '==', 'club1'))));
      assert.deepEqual(got, ['teamA', 'teamB', 'teamP']);
    });

    for (const [who, uid] of [['a coach', U.coachA], ['a staff member', U.staff],
      ['a signed-in user without club', U.outsider], ['the president of another club', U.owner2]]) {
      it(`denies listing the club's teams to ${who}`, async () => {
        await assertFails(getDocs(query(collection(dbAs(env, uid), 'teams'), where('clubId', '==', 'club1'))));
      });
    }

    it('the pending coach email is readable by a president of the club', async () => {
      const snapshot = await assertSucceeds(getDoc(doc(dbAs(env, U.president), 'teams/teamP')));
      assert.equal(snapshot.data().pendingCoachEmail, 'invited@example.test');
    });

    for (const [who, uid] of [['a coach of the club', U.coachA], ['a staff member', U.staff],
      ['a signed-in user without club', U.outsider]]) {
      it(`a team with a pending coach is not readable by ${who}`, async () => {
        await assertFails(getDoc(doc(dbAs(env, uid), 'teams/teamP')));
      });
    }
  });
});
