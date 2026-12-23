'use strict';

const { describe, it, before, beforeEach, after } = require('node:test');
const { deleteDoc, doc, getDoc, setDoc, updateDoc } = require('firebase/firestore');
const {
  createEnv, seed, dbAs, assertFails, assertSucceeds, U, standardWorld,
} = require('./helpers');

const notification = { type: 'MATCH_STARTED', matchId: 'm1', teamName: 'Team A', read: false, createdAt: 1760000000000 };

describe('notifications', () => {
  let env;
  before(async () => { env = await createEnv(); });
  beforeEach(async () => {
    await env.clearFirestore();
    await seed(env, standardWorld());
  });
  after(async () => { await env.cleanup(); });

  describe('presidentNotifications', () => {
    const path = 'presidentNotifications/club1/notifications/m1';

    it('a club member creates and overwrites a notification', async () => {
      const db = dbAs(env, U.coachA);
      await assertSucceeds(setDoc(doc(db, path), notification));
      await assertSucceeds(setDoc(doc(db, path), { ...notification, type: 'GOAL' }));
    });

    it('a non member cannot create a notification', async () => {
      await assertFails(setDoc(doc(dbAs(env, U.outsider), path), notification));
    });

    it('the president reads, marks as read and deletes', async () => {
      await seed(env, { [path]: notification });
      const db = dbAs(env, U.president);
      await assertSucceeds(getDoc(doc(db, path)));
      await assertSucceeds(updateDoc(doc(db, path), { read: true }));
      await assertSucceeds(deleteDoc(doc(db, path)));
    });

    it('a coach cannot read the president notifications', async () => {
      await seed(env, { [path]: notification });
      await assertFails(getDoc(doc(dbAs(env, U.coachA), path)));
    });
  });

  describe('notificationPreferences', () => {
    it('a member writes their own preferences with a merge', async () => {
      const db = dbAs(env, U.coachA);
      const ref = doc(db, `clubs/club1/notificationPreferences/${U.coachA}`);
      await assertSucceeds(setDoc(ref, { matchEvents: true }, { merge: true }));
      await assertSucceeds(setDoc(ref, { teams: { teamA: { goals: false } } }, { merge: true }));
    });

    it('a member reads the president preferences', async () => {
      await seed(env, { [`clubs/club1/notificationPreferences/${U.president}`]: { matchEvents: true } });
      await assertSucceeds(getDoc(doc(dbAs(env, U.coachA), `clubs/club1/notificationPreferences/${U.president}`)));
    });

    it('nobody writes the preferences of another user', async () => {
      await assertFails(setDoc(
        doc(dbAs(env, U.coachA), `clubs/club1/notificationPreferences/${U.president}`),
        { matchEvents: false },
      ));
    });
  });
});
