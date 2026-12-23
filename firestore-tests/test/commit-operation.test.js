'use strict';

// MatchOperationFirestoreDataSourceImpl.commitOperation writes in one WriteBatch:
// a playerTimes document per player (set), the new substitutions (set), the operation (set)
// and a partial update of the match. Firestore allows 20 document access calls (get/exists)
// per batched write and 10 per operation; exceeding it denies the whole batch.
// The batch reads two documents: the coach's team and the match the new documents point to.
// https://firebase.google.com/docs/firestore/security/rules-conditions#access_call_limits

const { describe, it, before, beforeEach, after } = require('node:test');
const { doc, writeBatch } = require('firebase/firestore');
const {
  createEnv, seed, dbAs, assertFails, assertSucceeds,
  team, match, matchOperation, player, playerTime, substitution, standardWorld,
} = require('./helpers');

const COACH = 'multiCoach';
const SQUAD = 30;
const SUBSTITUTIONS = 5;
const EXTRA_TEAMS = 20;

// Released app versions key player times as player_<playerId>; newer ones as <teamId>_<playerId>.
function realCommitBatch(db, playerTimeId = (playerId) => `player_${playerId}`) {
  const batch = writeBatch(db);
  for (let i = 0; i < SQUAD; i += 1) {
    const id = playerTimeId(`p${i}`);
    batch.set(doc(db, `playerTimes/${id}`), playerTime(id, 'teamM', 'm1', `p${i}`, {
      status: i < 7 ? 'PLAYING' : 'ON_BENCH',
      elapsedTimeMillis: 1200000,
      lastOperationId: 'op2',
    }));
  }
  for (let i = 0; i < SUBSTITUTIONS; i += 1) {
    batch.set(doc(db, `substitutions/sub${i}`), substitution(`sub${i}`, 'teamM', 'm1'));
  }
  batch.set(doc(db, 'matchOperations/op2'), matchOperation('op2', 'teamM', 'm1', { type: 'PAUSE' }));
  batch.update(doc(db, 'matches/m1'), {
    lastCompletedOperationId: 'op2',
    status: 'PAUSED',
    periods: [{ periodNumber: 1, startTimeMillis: 1760000000000, endTimeMillis: 0 }],
    pauseCount: 1,
  });
  return batch;
}

// Adds one write per extra team, each forcing a read of a different team document.
function withExtraTeams(db, batch, count) {
  for (let i = 0; i < count; i += 1) {
    batch.set(doc(db, `players/extra${i}`), player(`extra${i}`, `extra${i}`));
  }
  return batch;
}

describe('commitOperation batch', () => {
  let env;
  before(async () => { env = await createEnv(); });
  beforeEach(async () => {
    await env.clearFirestore();
    const world = {
      ...standardWorld(),
      'teams/teamM': team('teamM', { clubId: 'club1', assignedCoachId: COACH }),
      'matches/m1': match('m1', 'teamM', { status: 'IN_PROGRESS' }),
      'matchOperations/op1': matchOperation('op1', 'teamM', 'm1'),
    };
    for (let i = 0; i < SQUAD; i += 1) {
      const id = `player_p${i}`;
      world[`playerTimes/${id}`] = playerTime(id, 'teamM', 'm1', `p${i}`);
    }
    for (let i = 0; i < EXTRA_TEAMS; i += 1) {
      world[`teams/extra${i}`] = team(`extra${i}`, { assignedCoachId: COACH });
    }
    await seed(env, world);
  });
  after(async () => { await env.cleanup(); });

  it(`commits a full-size batch (${SQUAD} player times, ${SUBSTITUTIONS} substitutions, operation, match)`, async () => {
    await assertSucceeds(realCommitBatch(dbAs(env, COACH)).commit());
  });

  it('20 writes on 20 different teams alone stay within the limit', async () => {
    const db = dbAs(env, COACH);
    await assertSucceeds(withExtraTeams(db, writeBatch(db), 20).commit());
  });

  it('21 writes on 21 different teams exceed the limit', async () => {
    await seed(env, { 'teams/extra20': team('extra20', { assignedCoachId: COACH }) });
    const db = dbAs(env, COACH);
    await assertFails(withExtraTeams(db, writeBatch(db), 21).commit());
  });

  it('commits a full-size batch with player time ids teamId_playerId, creating them', async () => {
    await assertSucceeds(realCommitBatch(dbAs(env, COACH), (playerId) => `teamM_${playerId}`).commit());
  });

  it('the full-size batch plus 18 writes on other teams stays within 20 document reads', async () => {
    const db = dbAs(env, COACH);
    await assertSucceeds(withExtraTeams(db, realCommitBatch(db), 18).commit());
  });

  it('the full-size batch plus 19 writes on other teams exceeds 20 document reads', async () => {
    const db = dbAs(env, COACH);
    await assertFails(withExtraTeams(db, realCommitBatch(db), 19).commit());
  });

  it('the full-size batch with new ids plus 18 writes on other teams stays within 20 document reads', async () => {
    const db = dbAs(env, COACH);
    await assertSucceeds(withExtraTeams(db, realCommitBatch(db, (playerId) => `teamM_${playerId}`), 18).commit());
  });

  it('denies the batch for a user who does not coach the team', async () => {
    await assertFails(realCommitBatch(dbAs(env, 'coachA')).commit());
  });
});
