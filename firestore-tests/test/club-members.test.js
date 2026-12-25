'use strict';

// Club membership documents: who creates them, their id and immutable identity fields.

const { describe, it, before, beforeEach, after } = require('node:test');
const { doc, setDoc, updateDoc } = require('firebase/firestore');
const {
  createEnv, seed, dbAs, assertFails, assertSucceeds, member, U, standardWorld,
} = require('./helpers');

describe('clubMembers', () => {
  let env;
  before(async () => { env = await createEnv(); });
  beforeEach(async () => {
    await env.clearFirestore();
    await seed(env, standardWorld());
  });
  after(async () => { await env.cleanup(); });

  describe('a user cannot create their own membership', () => {
    const join = (roles) => setDoc(
      doc(dbAs(env, 'joiner'), 'clubMembers/joiner_club1'),
      { ...member('joiner', 'club1', []), roles },
    );

    it('rejects Coach', async () => { await assertFails(join(['Coach'])); });
    it('rejects Staff', async () => { await assertFails(join(['Staff'])); });
    it('rejects Coach and Staff together', async () => { await assertFails(join(['Coach', 'Staff'])); });
    it('rejects Presidente', async () => { await assertFails(join(['Presidente'])); });
    it('rejects Presidente mixed with Coach', async () => { await assertFails(join(['Coach', 'Presidente'])); });
    it('rejects an unknown role', async () => { await assertFails(join(['Admin'])); });
    it('rejects an empty role list', async () => { await assertFails(join([])); });
    it('rejects roles that are not a list', async () => { await assertFails(join('Coach')); });
  });

  describe('membership id is always userId_clubId', () => {
    it('owner cannot create a membership whose id names another club', async () => {
      await assertFails(setDoc(
        doc(dbAs(env, U.owner), `clubMembers/${U.owner}_club2`),
        member(U.owner, 'club1', ['Presidente']),
      ));
    });

    it('owner cannot create a membership whose id names another user', async () => {
      await assertFails(setDoc(
        doc(dbAs(env, U.owner), `clubMembers/${U.outsider}_club1`),
        member('someoneElse', 'club1', ['Staff']),
      ));
    });

    it('a non-owner cannot create a membership for another user', async () => {
      await assertFails(setDoc(
        doc(dbAs(env, U.coachA), `clubMembers/${U.outsider}_club1`),
        member(U.outsider, 'club1', ['Coach']),
      ));
    });

    it('a president who is not the owner cannot create a membership for another user', async () => {
      await assertFails(setDoc(
        doc(dbAs(env, U.president), `clubMembers/${U.outsider}_club1`),
        member(U.outsider, 'club1', ['Coach']),
      ));
    });

    it('owner creates a membership for another user with the matching id', async () => {
      await assertSucceeds(setDoc(
        doc(dbAs(env, U.owner), `clubMembers/${U.outsider}_club1`),
        member(U.outsider, 'club1', ['Staff']),
      ));
    });
  });

  describe('userId and clubId of a membership are immutable', () => {
    it('owner cannot move a membership to another club', async () => {
      await assertFails(updateDoc(doc(dbAs(env, U.owner), `clubMembers/${U.staff}_club1`), { clubId: 'club2' }));
    });

    it('owner cannot change the user of a membership', async () => {
      await assertFails(updateDoc(doc(dbAs(env, U.owner), `clubMembers/${U.staff}_club1`), { userId: U.outsider }));
    });

    it('president cannot change the club of their own membership', async () => {
      await assertFails(updateDoc(doc(dbAs(env, U.president), `clubMembers/${U.president}_club1`), { clubId: 'club2' }));
    });

    it('owner still changes the roles of a membership', async () => {
      await assertSucceeds(updateDoc(doc(dbAs(env, U.owner), `clubMembers/${U.staff}_club1`), { roles: ['Staff', 'Coach'] }));
    });
  });

  describe('members cannot raise their own role', () => {
    it('Coach cannot add Presidente to their own membership', async () => {
      await assertFails(updateDoc(doc(dbAs(env, U.coachA), `clubMembers/${U.coachA}_club1`), { roles: ['Coach', 'Presidente'] }));
    });

    it('Staff cannot add Presidente to their own membership', async () => {
      await assertFails(updateDoc(doc(dbAs(env, U.staff), `clubMembers/${U.staff}_club1`), { roles: ['Presidente'] }));
    });
  });
});
