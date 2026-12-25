'use strict';

// Club flows the app performs today (Android and iOS data sources share the same writes).

const assert = require('node:assert/strict');
const { describe, it, before, beforeEach, after } = require('node:test');
const {
  collection, doc, getDoc, getDocs, query, setDoc, updateDoc, where,
} = require('firebase/firestore');
const {
  createEnv, seed, dbAs, assertFails, assertSucceeds,
  club, member, team, U, standardWorld,
} = require('./helpers');

describe('club flows', () => {
  let env;
  before(async () => { env = await createEnv(); });
  beforeEach(async () => {
    await env.clearFirestore();
    await seed(env, standardWorld());
  });
  after(async () => { await env.cleanup(); });

  describe('create club (ClubFirestoreDataSourceImpl.createClub)', () => {
    it('creates the club and then the owner Presidente membership', async () => {
      const db = dbAs(env, 'founder');
      await assertSucceeds(setDoc(doc(db, 'clubs/newClub'), club('newClub', 'founder')));
      await assertSucceeds(setDoc(
        doc(db, 'clubMembers/founder_newClub'),
        member('founder', 'newClub', ['Presidente']),
      ));
    });

    it('denies creating a club owned by someone else', async () => {
      const db = dbAs(env, 'founder');
      await assertFails(setDoc(doc(db, 'clubs/newClub'), club('newClub', 'someoneElse')));
    });
  });

  describe('club documents are read by their owner and members', () => {
    it('owner reads the club', async () => {
      await assertSucceeds(getDoc(doc(dbAs(env, U.owner), 'clubs/club1')));
    });

    it('owner reads a club they just created before their membership exists', async () => {
      await seed(env, { 'clubs/newClub': club('newClub', 'founder') });
      await assertSucceeds(getDoc(doc(dbAs(env, 'founder'), 'clubs/newClub')));
    });

    it('a member reads the club', async () => {
      await assertSucceeds(getDoc(doc(dbAs(env, U.coachA), 'clubs/club1')));
      await assertSucceeds(getDoc(doc(dbAs(env, U.staff), 'clubs/club1')));
    });

    it('denies reading the club to a user who is not a member', async () => {
      await assertFails(getDoc(doc(dbAs(env, U.outsider), 'clubs/club1')));
    });

    it('denies reading a club to a member of another club', async () => {
      await assertFails(getDoc(doc(dbAs(env, U.coachC), 'clubs/club1')));
    });

    it('denies listing all clubs to a user who is not a member', async () => {
      await assertFails(getDocs(collection(dbAs(env, U.outsider), 'clubs')));
    });

    it('denies listing the clubs of another owner', async () => {
      const db = dbAs(env, U.outsider);
      await assertFails(getDocs(query(collection(db, 'clubs'), where('ownerId', '==', U.owner))));
    });

    it('denies reading a club that does not exist to a user who is not a member', async () => {
      await assertFails(getDoc(doc(dbAs(env, U.outsider), 'clubs/missingClub')));
    });

    it('a user who keeps a membership of a deleted club reads it as missing', async () => {
      await seed(env, { 'clubMembers/leftover_goneClub': member('leftover', 'goneClub', ['Coach']) });
      const snapshot = await assertSucceeds(getDoc(doc(dbAs(env, 'leftover'), 'clubs/goneClub')));
      assert.equal(snapshot.exists(), false);
    });
  });

  describe('join by invitation code (joinClub function)', () => {
    it('denies looking a club up by invitation code to a user who is not a member', async () => {
      const db = dbAs(env, 'joiner');
      await assertFails(getDocs(query(collection(db, 'clubs'), where('invitationCode', '==', 'CODE-club1'))));
    });

    it('denies creating their own Coach membership from the client', async () => {
      await seed(env, { 'teams/orphanTeam': team('orphanTeam', { assignedCoachId: 'joiner' }) });
      const db = dbAs(env, 'joiner');
      await assertFails(setDoc(doc(db, 'clubMembers/joiner_club1'), member('joiner', 'club1', ['Coach'])));
    });

    it('denies creating their own Staff membership from the client', async () => {
      const db = dbAs(env, 'joiner');
      await assertFails(setDoc(doc(db, 'clubMembers/joiner_club1'), member('joiner', 'club1', ['Staff'])));
    });

    it('a join attempt from the client fails at every step and leaves the team unchanged', async () => {
      await seed(env, { 'teams/orphanTeam': team('orphanTeam', { assignedCoachId: 'joiner' }) });
      const db = dbAs(env, 'joiner');
      // Client-side join: look the club up by code, link the team, create the membership.
      await assertFails(getDocs(query(collection(db, 'clubs'), where('invitationCode', '==', 'CODE-club1'))));
      await assertFails(setDoc(doc(db, 'teams/orphanTeam'), { clubId: 'club1' }, { merge: true }));
      await assertFails(setDoc(doc(db, 'clubMembers/joiner_club1'), member('joiner', 'club1', ['Coach'])));

      await env.withSecurityRulesDisabled(async (ctx) => {
        const teamSnap = await getDoc(doc(ctx.firestore(), 'teams/orphanTeam'));
        assert.equal(teamSnap.data().clubId, null);
        const memberSnap = await getDoc(doc(ctx.firestore(), 'clubMembers/joiner_club1'));
        assert.equal(memberSnap.exists(), false);
      });
    });

    it('keeps rejecting a full set over an existing membership of a non-owner (current behaviour)', async () => {
      // createOrUpdateClubMember uses set(); over an existing document it is evaluated as an update.
      const db = dbAs(env, U.staff);
      await assertFails(setDoc(doc(db, `clubMembers/${U.staff}_club1`), member(U.staff, 'club1', ['Staff'])));
    });
  });

  describe('accept team invitation (AcceptTeamInvitationUseCaseImpl)', () => {
    beforeEach(async () => {
      await seed(env, { 'teams/openTeam': team('openTeam', { clubId: 'club1' }) });
    });

    it('keeps rejecting the invited user setting themselves as team coach (current behaviour)', async () => {
      const db = dbAs(env, 'invitee');
      await assertFails(updateDoc(doc(db, 'teams/openTeam'), { assignedCoachId: 'invitee' }));
    });

    it('denies the invited user creating their own Coach membership', async () => {
      const db = dbAs(env, 'invitee');
      await assertFails(setDoc(doc(db, 'clubMembers/invitee_club1'), member('invitee', 'club1', ['Coach'])));
    });
  });

  describe('coach assignment by a president', () => {
    beforeEach(async () => {
      await seed(env, { 'teams/openTeam': team('openTeam', { clubId: 'club1' }) });
    });

    it('owner assigns a staff member as coach and adds the Coach role', async () => {
      const db = dbAs(env, U.owner);
      await assertSucceeds(updateDoc(doc(db, 'teams/openTeam'), { assignedCoachId: U.staff }));
      await assertSucceeds(updateDoc(doc(db, `clubMembers/${U.staff}_club1`), { roles: ['Staff', 'Coach'] }));
    });

    it('non-owner president assigns the coach on the team', async () => {
      const db = dbAs(env, U.president);
      await assertSucceeds(updateDoc(doc(db, 'teams/openTeam'), { assignedCoachId: U.staff }));
    });

    it('keeps rejecting a non-owner president changing another member roles (current behaviour)', async () => {
      const db = dbAs(env, U.president);
      await assertFails(updateDoc(doc(db, `clubMembers/${U.staff}_club1`), { roles: ['Staff', 'Coach'] }));
    });

    it('president stores a pending coach email', async () => {
      const db = dbAs(env, U.president);
      await assertSucceeds(updateDoc(doc(db, 'teams/openTeam'), { pendingCoachEmail: 'new@example.test' }));
    });

    it('president removes the coach of a team', async () => {
      const db = dbAs(env, U.president);
      await assertSucceeds(updateDoc(doc(db, 'teams/teamA'), { assignedCoachId: null }));
    });

    it('president self-assigns as coach and adds Coach to their own roles', async () => {
      const db = dbAs(env, U.president);
      await assertSucceeds(updateDoc(doc(db, 'teams/openTeam'), { assignedCoachId: U.president }));
      await assertSucceeds(updateDoc(doc(db, `clubMembers/${U.president}_club1`), { roles: ['Presidente', 'Coach'] }));
    });

    it('denies a president of another club assigning a coach', async () => {
      const db = dbAs(env, U.owner2);
      await assertFails(updateDoc(doc(db, 'teams/openTeam'), { assignedCoachId: U.owner2 }));
    });

    it('owner removes a member from the club', async () => {
      const { deleteDoc } = require('firebase/firestore');
      const db = dbAs(env, U.owner);
      await assertSucceeds(deleteDoc(doc(db, `clubMembers/${U.staff}_club1`)));
    });
  });
});
