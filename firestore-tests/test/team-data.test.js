'use strict';

// Writes a coach makes on their own team data, as the app data sources do them: every write
// stamps teamId with the coach's team.

const { describe, it, before, beforeEach, after } = require('node:test');
const { deleteDoc, doc, getDoc, setDoc, updateDoc } = require('firebase/firestore');
const {
  createEnv, seed, dbAs, assertFails, assertSucceeds,
  player, match, U, standardWorld, TEAM_SCOPED,
} = require('./helpers');

describe('team data written by its coach', () => {
  let env;
  before(async () => { env = await createEnv(); });
  beforeEach(async () => {
    await env.clearFirestore();
    const world = standardWorld();
    for (const [col, build] of Object.entries(TEAM_SCOPED)) {
      world[`${col}/existingA`] = build('existingA', 'teamA');
    }
    // The match the builders point to belongs to teamA.
    world['matches/m1'] = match('m1', 'teamA');
    await seed(env, world);
  });
  after(async () => { await env.cleanup(); });

  for (const [col, build] of Object.entries(TEAM_SCOPED)) {
    // A player time id is teamId_playerId; the builder's player is p1.
    const newId = col === 'playerTimes' ? 'teamA_p1' : 'new1';

    describe(col, () => {
      it('coach creates a document for their team', async () => {
        await assertSucceeds(setDoc(doc(dbAs(env, U.coachA), `${col}/${newId}`), build(newId, 'teamA')));
      });

      it('coach rewrites an existing document of their team keeping teamId', async () => {
        await assertSucceeds(setDoc(doc(dbAs(env, U.coachA), `${col}/existingA`), build('existingA', 'teamA')));
      });

      it('denies creating a document for a team the user does not coach', async () => {
        await assertFails(setDoc(doc(dbAs(env, U.coachB), `${col}/${newId}`), build(newId, 'teamA')));
      });

      it('denies writes by a signed-in user without team', async () => {
        await assertFails(setDoc(doc(dbAs(env, U.outsider), `${col}/${newId}`), build(newId, 'teamA')));
      });
    });
  }

  it('saving a player reads it first and then rewrites it (PlayerFirestoreDataSourceImpl.updatePlayer)', async () => {
    const db = dbAs(env, U.coachA);
    await assertSucceeds(getDoc(doc(db, 'players/existingA')));
    await assertSucceeds(setDoc(doc(db, 'players/existingA'), player('existingA', 'teamA', { number: 10 })));
  });

  it('coach soft-deletes a player with a partial update', async () => {
    await assertSucceeds(updateDoc(doc(dbAs(env, U.coachA), 'players/existingA'), { deleted: true }));
  });

  it('coach updates match fields with a partial update', async () => {
    await assertSucceeds(updateDoc(doc(dbAs(env, U.coachA), 'matches/existingA'), { status: 'IN_PROGRESS' }));
  });

  it('coach deletes a player, a match and a player time of their team', async () => {
    const db = dbAs(env, U.coachA);
    await assertSucceeds(deleteDoc(doc(db, 'players/existingA')));
    await assertSucceeds(deleteDoc(doc(db, 'matches/existingA')));
    await assertSucceeds(deleteDoc(doc(db, 'playerTimes/existingA')));
  });

  it('denies deleting a match of another team', async () => {
    await assertFails(deleteDoc(doc(dbAs(env, U.coachB), 'matches/existingA')));
  });

  it('coach writes in a subcollection of their match; other coaches cannot', async () => {
    await assertSucceeds(setDoc(doc(dbAs(env, U.coachA), 'matches/existingA/events/e1'), { type: 'NOTE' }));
    await assertFails(setDoc(doc(dbAs(env, U.coachB), 'matches/existingA/events/e1'), { type: 'NOTE' }));
  });

  it('president who coaches no team cannot write team data', async () => {
    await assertFails(setDoc(doc(dbAs(env, U.president), 'matches/new1'), match('new1', 'teamA')));
  });
});
