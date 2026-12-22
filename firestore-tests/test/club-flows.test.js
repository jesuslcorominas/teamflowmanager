'use strict';

// Club flows the app performs today (Android and iOS data sources share the same writes).

const { describe, it, before, beforeEach, after } = require('node:test');
const {
  collection, doc, getDocs, query, setDoc, updateDoc, where,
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

  describe('join by invitation code (JoinClubByCodeUseCaseImpl)', () => {
    it('finds the club by invitation code before being a member', async () => {
      const db = dbAs(env, 'joiner');
      await assertSucceeds(getDocs(query(collection(db, 'clubs'), where('invitationCode', '==', 'CODE-club1'))));
    });

    it('joins as Coach linking their team without club', async () => {
      await seed(env, { 'teams/orphanTeam': team('orphanTeam', { assignedCoachId: 'joiner' }) });
      const db = dbAs(env, 'joiner');
      // TeamFirestoreDataSourceImpl.updateTeamClubId: set merge with the club id.
      await assertSucceeds(setDoc(doc(db, 'teams/orphanTeam'), { clubId: 'club1' }, { merge: true }));
      await assertSucceeds(setDoc(doc(db, 'clubMembers/joiner_club1'), member('joiner', 'club1', ['Coach'])));
    });

    it('joins as Staff when they have no team', async () => {
      const db = dbAs(env, 'joiner');
      await assertSucceeds(setDoc(doc(db, 'clubMembers/joiner_club1'), member('joiner', 'club1', ['Staff'])));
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

    it('creates the invited user membership as Coach', async () => {
      const db = dbAs(env, 'invitee');
      await assertSucceeds(setDoc(doc(db, 'clubMembers/invitee_club1'), member('invitee', 'club1', ['Coach'])));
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
