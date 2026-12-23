'use strict';

// Creating match data: the document's match belongs to the document's team, and a player time
// id is tied to its team and player.

const { describe, it, before, beforeEach, after } = require('node:test');
const { doc, setDoc, updateDoc } = require('firebase/firestore');
const {
  createEnv, seed, dbAs, assertFails, assertSucceeds,
  match, matchOperation, goal, substitution, playerTime, playerTimeHistory,
  U, standardWorld,
} = require('./helpers');

const MATCH_DATA = {
  matchOperations: (id, teamId, matchId) => matchOperation(id, teamId, matchId),
  goals: (id, teamId, matchId) => goal(id, teamId, matchId),
  substitutions: (id, teamId, matchId) => substitution(id, teamId, matchId),
  playerTimeHistory: (id, teamId, matchId) => playerTimeHistory(id, teamId, matchId, 'pA1'),
};

describe('creating match data', () => {
  let env;
  before(async () => { env = await createEnv(); });
  beforeEach(async () => {
    await env.clearFirestore();
    await seed(env, {
      ...standardWorld(),
      'matches/mA': match('mA', 'teamA'),
      'matches/mB': match('mB', 'teamB'),
    });
  });
  after(async () => { await env.cleanup(); });

  for (const [col, build] of Object.entries(MATCH_DATA)) {
    describe(col, () => {
      it('the coach creates it for a match of their team', async () => {
        await assertSucceeds(setDoc(doc(dbAs(env, U.coachA), `${col}/new1`), build('new1', 'teamA', 'mA')));
      });

      it('denies it for a match of another team', async () => {
        await assertFails(setDoc(doc(dbAs(env, U.coachA), `${col}/new1`), build('new1', 'teamA', 'mB')));
      });

      it('denies it for a match that does not exist', async () => {
        await assertFails(setDoc(doc(dbAs(env, U.coachA), `${col}/new1`), build('new1', 'teamA', 'none')));
      });
    });
  }

  describe('updating match data keeps its match', () => {
    for (const [col, build] of Object.entries(MATCH_DATA)) {
      describe(col, () => {
        beforeEach(async () => {
          await seed(env, { [`${col}/existing`]: build('existing', 'teamA', 'mA') });
        });

        it('the coach rewrites it keeping the match', async () => {
          await assertSucceeds(setDoc(doc(dbAs(env, U.coachA), `${col}/existing`), build('existing', 'teamA', 'mA')));
        });

        it('denies rewriting it with another match', async () => {
          await assertFails(setDoc(doc(dbAs(env, U.coachA), `${col}/existing`), build('existing', 'teamA', 'mB')));
        });

        it('denies a partial update of the match', async () => {
          await assertFails(updateDoc(doc(dbAs(env, U.coachA), `${col}/existing`), { matchId: 'mB' }));
        });
      });
    }
  });

  describe('an operation that points to another team\'s match', () => {
    beforeEach(async () => {
      // Written before matches were checked on create.
      await seed(env, { 'matchOperations/x': matchOperation('x', 'teamB', 'mA', { status: 'IN_PROGRESS' }) });
    });

    it('cannot be updated by the coach of its team', async () => {
      await assertFails(updateDoc(doc(dbAs(env, U.coachB), 'matchOperations/x'), { status: 'COMPLETED' }));
    });
  });

  describe('playerTimes', () => {
    const create = (uid, id, teamId, matchId, playerId) =>
      setDoc(doc(dbAs(env, uid), `playerTimes/${id}`), playerTime(id, teamId, matchId, playerId));

    it('the coach creates it with the id teamId_playerId', async () => {
      await assertSucceeds(create(U.coachA, 'teamA_pA1', 'teamA', 'mA', 'pA1'));
    });

    it('accepts the previous id format player_playerId, kept for released app versions', async () => {
      await assertSucceeds(create(U.coachA, 'player_pA1', 'teamA', 'mA', 'pA1'));
    });

    // Known limit until released app versions stop using player_<playerId>: the previous format
    // does not tie the id to a team, so it is accepted for any team's own match.
    it('accepts the previous id format for any team\'s own match', async () => {
      await assertSucceeds(create(U.coachB, 'player_pA1', 'teamB', 'mB', 'pA1'));
    });

    it('denies an id with another team', async () => {
      await assertFails(create(U.coachA, 'teamB_pA1', 'teamA', 'mA', 'pA1'));
    });

    it('denies an id with another player', async () => {
      await assertFails(create(U.coachA, 'teamA_pA2', 'teamA', 'mA', 'pA1'));
      await assertFails(create(U.coachA, 'player_pA2', 'teamA', 'mA', 'pA1'));
    });

    it('denies a free-form id', async () => {
      await assertFails(create(U.coachA, 'anything', 'teamA', 'mA', 'pA1'));
    });

    it('denies it for a match of another team', async () => {
      await assertFails(create(U.coachA, 'teamA_pA1', 'teamA', 'mB', 'pA1'));
    });

    it('another team\'s coach cannot create the id of this team\'s player', async () => {
      await assertFails(create(U.coachB, 'teamA_pA1', 'teamB', 'mB', 'pA1'));
      await assertFails(create(U.coachB, 'teamA_pA1', 'teamA', 'mA', 'pA1'));
    });

    it('the coach rewrites their player time with the new id', async () => {
      await assertSucceeds(create(U.coachA, 'teamA_pA1', 'teamA', 'mA', 'pA1'));
      await assertSucceeds(setDoc(doc(dbAs(env, U.coachA), 'playerTimes/teamA_pA1'),
        playerTime('teamA_pA1', 'teamA', 'mA', 'pA1', { elapsedTimeMillis: 60000 })));
    });
  });
});
