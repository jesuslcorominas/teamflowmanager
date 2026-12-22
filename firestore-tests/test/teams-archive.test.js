'use strict';

// Team rules, one test per case of the archive feature checklist (cases 1 to 15).

const { describe, it, before, beforeEach, after } = require('node:test');
const { deleteDoc, doc, setDoc, updateDoc } = require('firebase/firestore');
const {
  createEnv, seed, dbAs, assertFails, assertSucceeds,
  team, legacyTeam, U, standardWorld,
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

  it('case 1: president archives a team without archive fields', async () => {
    await assertSucceeds(updateDoc(doc(dbAs(env, U.president), 'teams/legacyA'), archive(U.coachA)));
  });

  it('case 2: president who also coaches the team archives it', async () => {
    await assertSucceeds(updateDoc(doc(dbAs(env, U.president), 'teams/presidentTeam'), archive(U.president)));
  });

  it('case 3: president unarchives returning the coach', async () => {
    await assertSucceeds(updateDoc(doc(dbAs(env, U.president), 'teams/archivedA'), {
      archived: false, assignedCoachId: U.coachA, archivedCoachId: null,
    }));
  });

  it('case 4: president cannot assign a coach to an archived team', async () => {
    await assertFails(updateDoc(doc(dbAs(env, U.president), 'teams/archivedA'), { assignedCoachId: U.coachB }));
  });

  it('case 5: president of another club cannot archive', async () => {
    await assertFails(updateDoc(doc(dbAs(env, U.owner2), 'teams/teamA'), archive(U.coachA)));
  });

  it('case 6: coach cannot change archived or archivedCoachId', async () => {
    const db = dbAs(env, U.coachA);
    await assertFails(updateDoc(doc(db, 'teams/teamA'), archive(U.coachA)));
    await assertFails(updateDoc(doc(db, 'teams/teamA'), { archivedCoachId: U.coachA }));
  });

  it('case 7: coach on an older app version rewrites the team without archive fields', async () => {
    const data = legacyTeam('teamA', { clubId: 'club1', assignedCoachId: U.coachA });
    data.name = 'Renamed';
    await assertSucceeds(setDoc(doc(dbAs(env, U.coachA), 'teams/teamA'), data));
  });

  it('case 8: coach edits the name of a team without archive fields', async () => {
    await assertSucceeds(updateDoc(doc(dbAs(env, U.coachA), 'teams/legacyA'), { name: 'Renamed' }));
  });

  it('case 9: coach sets the club of a team that had none', async () => {
    await assertSucceeds(setDoc(doc(dbAs(env, U.coachA), 'teams/orphanA'), { clubId: 'club1' }, { merge: true }));
  });

  it('case 10: coach cannot change or remove a club already set', async () => {
    const db = dbAs(env, U.coachA);
    await assertFails(updateDoc(doc(db, 'teams/teamA'), { clubId: 'club2' }));
    await assertFails(updateDoc(doc(db, 'teams/teamA'), { clubId: null }));
  });

  it('case 11: previous coach cannot edit the archived team', async () => {
    await assertFails(updateDoc(doc(dbAs(env, U.coachA), 'teams/archivedA'), { name: 'Renamed' }));
  });

  it('case 12: nobody deletes a team', async () => {
    await assertFails(deleteDoc(doc(dbAs(env, U.coachA), 'teams/teamA')));
    await assertFails(deleteDoc(doc(dbAs(env, U.owner), 'teams/teamA')));
  });

  it('case 13: president cannot archive without clearing assignedCoachId', async () => {
    await assertFails(updateDoc(doc(dbAs(env, U.president), 'teams/teamA'), {
      archived: true, archivedCoachId: U.coachA,
    }));
  });

  it('case 14: coach who is also president edits an active team with archived false', async () => {
    const data = team('presidentTeam', { clubId: 'club1', assignedCoachId: U.president });
    data.name = 'Renamed';
    await assertSucceeds(setDoc(doc(dbAs(env, U.president), 'teams/presidentTeam'), data));
  });

  it('case 15: nobody creates an already archived team', async () => {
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
