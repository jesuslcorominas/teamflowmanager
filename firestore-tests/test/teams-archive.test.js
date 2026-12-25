'use strict';

// Team rules: archive, unarchive, the club a team belongs to and edits by coaches and presidents.

const { describe, it, before, beforeEach, after } = require('node:test');
const { deleteDoc, doc, setDoc, updateDoc } = require('firebase/firestore');
const {
  createEnv, seed, dbAs, assertFails, assertSucceeds,
  club, member, team, legacyTeam, U, standardWorld,
} = require('./helpers');

const archive = (coachId) => ({ archived: true, assignedCoachId: null, archivedCoachId: coachId });

describe('teams: archive and edit', () => {
  let env;
  before(async () => { env = await createEnv(); });
  beforeEach(async () => {
    await env.clearFirestore();
    await seed(env, {
      ...standardWorld(),
      'teams/legacyA': legacyTeam('legacyA', { clubId: 'club1', assignedCoachId: U.coachA }),
      'teams/presidentTeam': team('presidentTeam', { clubId: 'club1', assignedCoachId: U.president }),
      'teams/archivedA': team('archivedA', {
        clubId: 'club1', assignedCoachId: null, archived: true, archivedCoachId: U.coachA,
      }),
      'teams/orphanA': team('orphanA', { assignedCoachId: U.coachA }),
    });
  });
  after(async () => { await env.cleanup(); });

  it('president archives a team without archive fields', async () => {
    await assertSucceeds(updateDoc(doc(dbAs(env, U.president), 'teams/legacyA'), archive(U.coachA)));
  });

  it('president who also coaches the team archives it', async () => {
    await assertSucceeds(updateDoc(doc(dbAs(env, U.president), 'teams/presidentTeam'), archive(U.president)));
  });

  it('president unarchives returning the coach', async () => {
    await assertSucceeds(updateDoc(doc(dbAs(env, U.president), 'teams/archivedA'), {
      archived: false, assignedCoachId: U.coachA, archivedCoachId: null,
    }));
  });

  it('president cannot assign a coach to an archived team', async () => {
    await assertFails(updateDoc(doc(dbAs(env, U.president), 'teams/archivedA'), { assignedCoachId: U.coachB }));
  });

  it('president of another club cannot archive', async () => {
    await assertFails(updateDoc(doc(dbAs(env, U.owner2), 'teams/teamA'), archive(U.coachA)));
  });

  it('coach cannot change archived or archivedCoachId', async () => {
    const db = dbAs(env, U.coachA);
    await assertFails(updateDoc(doc(db, 'teams/teamA'), archive(U.coachA)));
    await assertFails(updateDoc(doc(db, 'teams/teamA'), { archivedCoachId: U.coachA }));
  });

  it('coach on an older app version rewrites the team without archive fields', async () => {
    const data = legacyTeam('teamA', { clubId: 'club1', assignedCoachId: U.coachA });
    data.name = 'Renamed';
    await assertSucceeds(setDoc(doc(dbAs(env, U.coachA), 'teams/teamA'), data));
  });

  it('coach edits the name of a team without archive fields', async () => {
    await assertSucceeds(updateDoc(doc(dbAs(env, U.coachA), 'teams/legacyA'), { name: 'Renamed' }));
  });

  it('coach sets the club of a team that had none', async () => {
    await assertSucceeds(setDoc(doc(dbAs(env, U.coachA), 'teams/orphanA'), { clubId: 'club1' }, { merge: true }));
  });

  it('denies a coach linking their team without club to a club they do not belong to', async () => {
    const db = dbAs(env, U.coachA);
    await assertFails(setDoc(doc(db, 'teams/orphanA'), { clubId: 'club2' }, { merge: true }));
  });

  it('denies a user who is not a member linking their team to the club', async () => {
    await seed(env, { 'teams/joinerTeam': team('joinerTeam', { assignedCoachId: 'joiner' }) });
    const db = dbAs(env, 'joiner');
    // Same write as TeamFirestoreDataSourceImpl.updateTeamClubId.
    await assertFails(setDoc(doc(db, 'teams/joinerTeam'), { clubId: 'club1' }, { merge: true }));
  });

  it('owner links their team to the club they just created', async () => {
    await seed(env, {
      'clubs/newClub': club('newClub', 'founder'),
      'clubMembers/founder_newClub': member('founder', 'newClub', ['Presidente']),
      'teams/founderTeam': team('founderTeam', { assignedCoachId: 'founder' }),
    });
    const db = dbAs(env, 'founder');
    await assertSucceeds(setDoc(doc(db, 'teams/founderTeam'), { clubId: 'newClub' }, { merge: true }));
  });

  it('owner links their team to their club before their membership exists', async () => {
    await seed(env, {
      'clubs/newClub': club('newClub', 'founder'),
      'teams/founderTeam': team('founderTeam', { assignedCoachId: 'founder' }),
    });
    const db = dbAs(env, 'founder');
    await assertSucceeds(setDoc(doc(db, 'teams/founderTeam'), { clubId: 'newClub' }, { merge: true }));
  });

  describe('a team whose club is empty or missing', () => {
    beforeEach(async () => {
      const { clubId, ...withoutClub } = team('noClubField', { assignedCoachId: U.coachA });
      await seed(env, {
        'teams/emptyClub': team('emptyClub', { clubId: '', assignedCoachId: U.coachA }),
        'teams/noClubField': withoutClub,
      });
    });

    it('coach links it to a club they belong to', async () => {
      const db = dbAs(env, U.coachA);
      await assertSucceeds(updateDoc(doc(db, 'teams/emptyClub'), { clubId: 'club1' }));
      await assertSucceeds(updateDoc(doc(db, 'teams/noClubField'), { clubId: 'club1' }));
    });

    it('denies the coach linking it to a club they do not belong to', async () => {
      const db = dbAs(env, U.coachA);
      await assertFails(updateDoc(doc(db, 'teams/emptyClub'), { clubId: 'club2' }));
      await assertFails(updateDoc(doc(db, 'teams/noClubField'), { clubId: 'club2' }));
    });

    it('coach keeps it without club', async () => {
      const db = dbAs(env, U.coachA);
      await assertSucceeds(updateDoc(doc(db, 'teams/emptyClub'), { clubId: null }));
      await assertSucceeds(updateDoc(doc(db, 'teams/noClubField'), { name: 'Renamed' }));
    });
  });

  it('coach creates a team with an empty club', async () => {
    await assertSucceeds(setDoc(doc(dbAs(env, 'newCoach'), 'teams/newTeam'), team('newTeam', {
      clubId: '', assignedCoachId: 'newCoach',
    })));
  });

  it('coach creates a team in a club they belong to', async () => {
    await assertSucceeds(setDoc(doc(dbAs(env, U.coachA), 'teams/newTeam'), team('newTeam', {
      clubId: 'club1', assignedCoachId: U.coachA,
    })));
  });

  it('denies creating a team in a club the writer does not belong to', async () => {
    await assertFails(setDoc(doc(dbAs(env, U.outsider), 'teams/newTeam'), team('newTeam', {
      clubId: 'club1', assignedCoachId: U.outsider,
    })));
    await assertFails(setDoc(doc(dbAs(env, U.coachC), 'teams/newTeam'), team('newTeam', {
      clubId: 'club1', assignedCoachId: U.coachC,
    })));
  });

  it('coach cannot change or remove a club already set', async () => {
    const db = dbAs(env, U.coachA);
    await assertFails(updateDoc(doc(db, 'teams/teamA'), { clubId: 'club2' }));
    await assertFails(updateDoc(doc(db, 'teams/teamA'), { clubId: null }));
  });

  it('previous coach cannot edit the archived team', async () => {
    await assertFails(updateDoc(doc(dbAs(env, U.coachA), 'teams/archivedA'), { name: 'Renamed' }));
  });

  it('nobody deletes a team', async () => {
    await assertFails(deleteDoc(doc(dbAs(env, U.coachA), 'teams/teamA')));
    await assertFails(deleteDoc(doc(dbAs(env, U.owner), 'teams/teamA')));
  });

  it('president cannot archive without clearing assignedCoachId', async () => {
    await assertFails(updateDoc(doc(dbAs(env, U.president), 'teams/teamA'), {
      archived: true, archivedCoachId: U.coachA,
    }));
  });

  it('coach who is also president edits an active team with archived false', async () => {
    const data = team('presidentTeam', { clubId: 'club1', assignedCoachId: U.president });
    data.name = 'Renamed';
    await assertSucceeds(setDoc(doc(dbAs(env, U.president), 'teams/presidentTeam'), data));
  });

  it('nobody creates an already archived team', async () => {
    await assertFails(setDoc(doc(dbAs(env, U.coachA), 'teams/newArchived'), team('newArchived', {
      assignedCoachId: U.coachA, archived: true,
    })));
    await assertFails(setDoc(doc(dbAs(env, U.president), 'teams/newArchived'), team('newArchived', {
      clubId: 'club1', archived: true,
    })));
  });

  it('coach creates their own team without club', async () => {
    await assertSucceeds(setDoc(doc(dbAs(env, 'newCoach'), 'teams/newTeam'), team('newTeam', { assignedCoachId: 'newCoach' })));
  });

  it('president creates a team in their club without coach', async () => {
    await assertSucceeds(setDoc(doc(dbAs(env, U.president), 'teams/newTeam'), team('newTeam', { clubId: 'club1' })));
  });
});
