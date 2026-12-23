'use strict';

// Updates on team-scoped collections: only the coach of the document's current team may
// update it, and teamId never changes.

const { describe, it, before, beforeEach, after } = require('node:test');
const { deleteDoc, doc, setDoc, updateDoc } = require('firebase/firestore');
const {
  createEnv, seed, dbAs, assertFails, assertSucceeds, team, match, U, standardWorld, TEAM_SCOPED,
} = require('./helpers');

const TWO_TEAM_COACH = 'twoTeamCoach';

describe('team-scoped updates', () => {
  let env;
  before(async () => { env = await createEnv(); });
  beforeEach(async () => {
    await env.clearFirestore();
    const world = {
      ...standardWorld(),
      'teams/teamX': team('teamX', { clubId: 'club1', assignedCoachId: TWO_TEAM_COACH }),
      'teams/teamY': team('teamY', { clubId: 'club1', assignedCoachId: TWO_TEAM_COACH }),
      // The match the builders point to; operations are only updated for a match of their team.
      'matches/m1': match('m1', 'teamX'),
    };
    for (const [col, build] of Object.entries(TEAM_SCOPED)) {
      world[`${col}/docA`] = build('docA', 'teamA');
      world[`${col}/docX`] = build('docX', 'teamX');
      const withoutTeam = build('noTeam', 'teamA');
      delete withoutTeam.teamId;
      world[`${col}/noTeam`] = withoutTeam;
      world[`${col}/emptyTeam`] = build('emptyTeam', '');
    }
    await seed(env, world);
  });
  after(async () => { await env.cleanup(); });

  describe('playerTimes keyed by player', () => {
    it('an existing player time keeps its teamId for the coach of another team', async () => {
      await seed(env, { 'playerTimes/player_p9': TEAM_SCOPED.playerTimes('player_p9', 'teamC') });
      const db = dbAs(env, U.coachA);
      await assertFails(setDoc(doc(db, 'playerTimes/player_p9'), TEAM_SCOPED.playerTimes('player_p9', 'teamA')));
      await assertFails(deleteDoc(doc(db, 'playerTimes/player_p9')));
    });
  });

  for (const [col, build] of Object.entries(TEAM_SCOPED)) {
    describe(col, () => {
      it('only the coach of the current team can rewrite a document', async () => {
        await assertFails(setDoc(doc(dbAs(env, U.coachB), `${col}/docA`), build('docA', 'teamB')));
      });

      it('only the coach of the current team can update teamId', async () => {
        await assertFails(updateDoc(doc(dbAs(env, U.coachB), `${col}/docA`), { teamId: 'teamB' }));
      });

      it('teamId is immutable, even between two teams of the same coach', async () => {
        await assertFails(setDoc(doc(dbAs(env, TWO_TEAM_COACH), `${col}/docX`), build('docX', 'teamY')));
      });

      it('teamId cannot move to a team the coach does not coach', async () => {
        await assertFails(updateDoc(doc(dbAs(env, TWO_TEAM_COACH), `${col}/docX`), { teamId: 'teamA' }));
      });

      it('a document without teamId cannot be updated', async () => {
        await assertFails(setDoc(doc(dbAs(env, U.coachA), `${col}/noTeam`), build('noTeam', 'teamA')));
      });

      it('a document with an empty teamId cannot be updated', async () => {
        await assertFails(setDoc(doc(dbAs(env, U.coachA), `${col}/emptyTeam`), build('emptyTeam', 'teamA')));
      });

      it('the coach of the current team still updates it keeping teamId', async () => {
        await assertSucceeds(setDoc(doc(dbAs(env, TWO_TEAM_COACH), `${col}/docX`), { ...build('docX', 'teamX'), updatedField: 1 }));
      });
    });
  }
});
