'use strict';

// Server-side acceptance of a coach invitation (firebase-functions/acceptCoachInvitationCore.js),
// run with the Admin SDK against the local Firestore emulator. Token verification is replaced by
// a fake: no Auth or Functions emulator is involved.

const assert = require('node:assert/strict');
const { describe, it, before, beforeEach, after } = require('node:test');
const admin = require('firebase-admin');
const { createAcceptCoachInvitationHandler } = require('../../firebase-functions/acceptCoachInvitationCore');
const {
  createEnv, seed, club, member, team, PROJECT_ID,
} = require('./helpers');

// Fake tokens:
// "uid:<uid>"        verified <uid>@example.test, with name
// "nameless:<uid>"   verified <uid>@example.test, without name
// "unverified:<uid>" same email, not verified
// "noemail:<uid>"    no email at all
async function fakeVerifyIdToken(token) {
  const [kind, uid] = token.split(':');
  const email = `${uid}@example.test`;
  switch (kind) {
    case 'uid': return { uid, name: `User ${uid}`, email, email_verified: true };
    case 'nameless': return { uid, email, email_verified: true };
    case 'unverified': return { uid, name: `User ${uid}`, email, email_verified: false };
    case 'noemail': return { uid, name: `User ${uid}` };
    default: throw new Error('invalid token');
  }
}

function request({ method = 'POST', token, body } = {}) {
  const headers = token ? { authorization: `Bearer ${token}` } : {};
  return {
    method,
    body,
    get: (name) => headers[name.toLowerCase()],
  };
}

function response() {
  const res = { statusCode: null, body: undefined, headers: {} };
  res.status = (code) => { res.statusCode = code; return res; };
  res.json = (payload) => { res.body = payload; return res; };
  res.send = (payload) => { res.body = payload; return res; };
  res.set = (name, value) => { res.headers[name] = value; return res; };
  return res;
}

function pendingAssignment(teamId, clubId, email) {
  return { teamId, clubId, email };
}

// Makes every transactional write to clubMembers fail, to check nothing is left half-written.
function withFailingMemberWrites(db) {
  const wrapTx = (tx) => new Proxy(tx, {
    get(target, prop) {
      const value = target[prop];
      if (prop === 'set' || prop === 'update') {
        return (ref, ...args) => {
          if (ref.path.startsWith('clubMembers/')) throw new Error('write failed');
          return value.call(target, ref, ...args);
        };
      }
      return typeof value === 'function' ? value.bind(target) : value;
    },
  });
  return new Proxy(db, {
    get(target, prop) {
      if (prop === 'runTransaction') {
        return (fn) => target.runTransaction((tx) => fn(wrapTx(tx)));
      }
      const value = target[prop];
      return typeof value === 'function' ? value.bind(target) : value;
    },
  });
}

describe('accept coach invitation (server)', () => {
  let env;
  let app;
  let db;
  let displayNames;

  const handlerWith = (overrides = {}) => createAcceptCoachInvitationHandler({
    getDb: () => db,
    verifyIdToken: fakeVerifyIdToken,
    getUser: async (uid) => ({ uid, displayName: displayNames[uid] }),
    ...overrides,
  });

  async function call(req, overrides) {
    const res = response();
    await handlerWith(overrides)(req, res);
    return res;
  }

  const accept = (uid, body = {}, kind = 'uid') => call(request({ token: `${kind}:${uid}`, body }));

  const data = async (path) => {
    const snapshot = await db.doc(path).get();
    return snapshot.exists ? snapshot.data() : null;
  };

  before(async () => {
    env = await createEnv();
    app = admin.initializeApp({ projectId: PROJECT_ID }, 'accept-coach-invitation-tests');
    db = app.firestore();
  });

  beforeEach(async () => {
    displayNames = {};
    await env.clearFirestore();
    await seed(env, {
      'clubs/club1': club('club1', 'owner'),
      'clubs/club2': club('club2', 'owner2'),
      'clubMembers/owner_club1': member('owner', 'club1', ['Presidente']),
      'teams/teamA': team('teamA', { clubId: 'club1', pendingCoachEmail: 'invited@example.test' }),
      'pendingCoachAssignments/teamA': pendingAssignment('teamA', 'club1', 'invited@example.test'),
    });
  });

  after(async () => {
    await app.delete();
    await env.cleanup();
  });

  describe('request checks', () => {
    it('accepts only POST, without CORS headers', async () => {
      for (const method of ['GET', 'OPTIONS', 'PUT']) {
        const res = await call(request({ method, token: 'uid:invited' }));
        assert.equal(res.statusCode, 405, method);
        assert.deepEqual(res.headers, {});
      }
    });

    it('rejects a request without bearer token and writes nothing', async () => {
      const res = await call(request({ body: { teamId: 'teamA' } }));
      assert.equal(res.statusCode, 401);
      assert.equal((await data('teams/teamA')).assignedCoachId, null);
    });

    it('rejects an invalid token', async () => {
      const res = await call(request({ token: 'forged', body: { teamId: 'teamA' } }));
      assert.equal(res.statusCode, 401);
    });

    it('rejects an email that is not verified and writes nothing', async () => {
      const res = await accept('invited', { teamId: 'teamA' }, 'unverified');
      assert.equal(res.statusCode, 403);
      assert.deepEqual(res.body, { error: 'unverified-email' });
      assert.equal((await data('teams/teamA')).assignedCoachId, null);
      assert.ok(await data('pendingCoachAssignments/teamA'));
    });

    it('rejects a token without email', async () => {
      const res = await accept('invited', { teamId: 'teamA' }, 'noemail');
      assert.equal(res.statusCode, 403);
    });

    it('rejects a malformed teamId', async () => {
      for (const teamId of ['', '  ', 'teams/teamA', 42, 'x'.repeat(129), '.', '..', '__teamA__']) {
        const res = await accept('invited', { teamId });
        assert.equal(res.statusCode, 400, String(teamId));
        assert.deepEqual(res.body, { error: 'invalid-argument' });
      }
    });

    it('takes the name from the auth record when the token has none', async () => {
      displayNames.invited = 'Invited Coach';
      const res = await accept('invited', { teamId: 'teamA' }, 'nameless');
      assert.equal(res.statusCode, 200);
      assert.equal((await data('clubMembers/invited_club1')).name, 'Invited Coach');
    });

    it('answers missing-profile without any name and writes nothing', async () => {
      const res = await accept('invited', { teamId: 'teamA' }, 'nameless');
      assert.equal(res.statusCode, 400);
      assert.deepEqual(res.body, { error: 'missing-profile' });
      assert.equal(await data('clubMembers/invited_club1'), null);
    });
  });

  describe('with teamId', () => {
    it('makes the invited user coach of the team, with a Coach membership and no pending invitation', async () => {
      const res = await accept('invited', { teamId: 'teamA' });

      assert.equal(res.statusCode, 200);
      assert.deepEqual(res.body, { acceptedTeamIds: ['teamA'], skippedTeamIds: [] });
      const teamData = await data('teams/teamA');
      assert.equal(teamData.assignedCoachId, 'invited');
      assert.equal(teamData.pendingCoachEmail, null);
      assert.deepEqual(await data('clubMembers/invited_club1'), {
        userId: 'invited',
        name: 'User invited',
        email: 'invited@example.test',
        clubId: 'club1',
        roles: ['Coach'],
      });
      assert.equal(await data('pendingCoachAssignments/teamA'), null);
    });

    it('never writes an id field in the membership', async () => {
      await accept('invited', { teamId: 'teamA' });
      assert.equal('id' in (await data('clubMembers/invited_club1')), false);
    });

    it('answers no-invitation for another user and writes nothing', async () => {
      const res = await accept('outsider', { teamId: 'teamA' });
      assert.equal(res.statusCode, 404);
      assert.deepEqual(res.body, { error: 'no-invitation' });
      assert.equal((await data('teams/teamA')).assignedCoachId, null);
      assert.equal(await data('clubMembers/outsider_club1'), null);
      assert.ok(await data('pendingCoachAssignments/teamA'));
    });

    it('answers no-invitation for a team without pending assignment', async () => {
      await seed(env, { 'teams/teamB': team('teamB', { clubId: 'club1' }) });
      const res = await accept('invited', { teamId: 'teamB' });
      assert.equal(res.statusCode, 404);
      assert.equal((await data('teams/teamB')).assignedCoachId, null);
    });

    it('matches an invitation stored with other capitals and spaces', async () => {
      await seed(env, {
        'pendingCoachAssignments/teamA': pendingAssignment('teamA', 'club1', '  Invited@Example.TEST '),
      });
      const res = await accept('invited', { teamId: 'teamA' });
      assert.deepEqual(res.body, { acceptedTeamIds: ['teamA'], skippedTeamIds: [] });
    });

    it('keeps existing roles and adds Coach', async () => {
      await seed(env, { 'clubMembers/invited_club1': member('invited', 'club1', ['Presidente']) });
      await accept('invited', { teamId: 'teamA' });
      assert.deepEqual((await data('clubMembers/invited_club1')).roles, ['Presidente', 'Coach']);
    });

    it('leaves a membership that already has Coach as it is', async () => {
      const existing = member('invited', 'club1', ['Coach']);
      await seed(env, { 'clubMembers/invited_club1': existing });
      await accept('invited', { teamId: 'teamA' });
      assert.deepEqual(await data('clubMembers/invited_club1'), existing);
    });

    it('accepts the invitation of the link even when the user belongs to another club', async () => {
      await seed(env, { 'clubMembers/invited_club2': member('invited', 'club2', ['Presidente']) });

      const res = await accept('invited', { teamId: 'teamA' });

      assert.deepEqual(res.body, { acceptedTeamIds: ['teamA'], skippedTeamIds: [] });
      assert.deepEqual((await data('clubMembers/invited_club1')).roles, ['Coach']);
    });

    it('takes the uid from the token, never from the body', async () => {
      await accept('invited', { teamId: 'teamA', uid: 'someoneElse', userId: 'someoneElse' });
      assert.equal((await data('teams/teamA')).assignedCoachId, 'invited');
      assert.equal(await data('clubMembers/someoneElse_club1'), null);
    });
  });

  describe('assignments that are skipped', () => {
    async function expectSkipped(world) {
      await seed(env, world);
      const before = await data('teams/teamA');
      const res = await accept('invited', { teamId: 'teamA' });
      assert.equal(res.statusCode, 200);
      assert.deepEqual(res.body, { acceptedTeamIds: [], skippedTeamIds: ['teamA'] });
      assert.deepEqual(await data('teams/teamA'), before);
      assert.equal(await data('clubMembers/invited_club1'), null);
      assert.ok(await data('pendingCoachAssignments/teamA'));
    }

    it('an archived team', async () => {
      await expectSkipped({
        'teams/teamA': team('teamA', { clubId: 'club1', archived: true, pendingCoachEmail: 'invited@example.test' }),
      });
    });

    it('a team of another club', async () => {
      await expectSkipped({
        'teams/teamA': team('teamA', { clubId: 'club2', pendingCoachEmail: 'invited@example.test' }),
      });
    });

    it('a team with another coach', async () => {
      await expectSkipped({
        'teams/teamA': team('teamA', { clubId: 'club1', assignedCoachId: 'coachA' }),
      });
    });

    it('a team that does not exist', async () => {
      await db.doc('teams/teamA').delete();
      const res = await accept('invited', { teamId: 'teamA' });
      assert.deepEqual(res.body, { acceptedTeamIds: [], skippedTeamIds: ['teamA'] });
      assert.equal(await data('clubMembers/invited_club1'), null);
      assert.ok(await data('pendingCoachAssignments/teamA'));
    });

    it('an assignment without club', async () => {
      await expectSkipped({
        'pendingCoachAssignments/teamA': { teamId: 'teamA', email: 'invited@example.test' },
      });
    });
  });

  it('removes the leftover invitation and completes the membership when the team is already theirs', async () => {
    await seed(env, {
      'teams/teamA': team('teamA', {
        clubId: 'club1', assignedCoachId: 'invited', pendingCoachEmail: 'invited@example.test',
      }),
    });
    const res = await accept('invited', { teamId: 'teamA' });
    assert.deepEqual(res.body, { acceptedTeamIds: ['teamA'], skippedTeamIds: [] });
    assert.equal((await data('teams/teamA')).pendingCoachEmail, null);
    assert.equal(await data('pendingCoachAssignments/teamA'), null);
    assert.deepEqual((await data('clubMembers/invited_club1')).roles, ['Coach']);
  });

  it('answers accepted when the invitation was already accepted by the same user', async () => {
    await accept('invited');
    const res = await accept('invited', { teamId: 'teamA' });
    assert.equal(res.statusCode, 200);
    assert.deepEqual(res.body, { acceptedTeamIds: ['teamA'], skippedTeamIds: [] });
  });

  it('stores the name trimmed and bounded', async () => {
    displayNames.invited = `  ${'N'.repeat(150)}  `;
    await accept('invited', { teamId: 'teamA' }, 'nameless');
    assert.equal((await data('clubMembers/invited_club1')).name, 'N'.repeat(100));
  });

  it('replaces roles that are not a list with Coach', async () => {
    await seed(env, { 'clubMembers/invited_club1': { ...member('invited', 'club1', []), roles: 'Staff' } });
    await accept('invited', { teamId: 'teamA' });
    assert.deepEqual((await data('clubMembers/invited_club1')).roles, ['Coach']);
  });

  describe('without teamId', () => {
    it('resolves every assignment of the email and reports the skipped ones', async () => {
      await seed(env, {
        'teams/teamB': team('teamB', { clubId: 'club1', pendingCoachEmail: 'invited@example.test' }),
        'pendingCoachAssignments/teamB': pendingAssignment('teamB', 'club1', 'invited@example.test'),
        'teams/teamC': team('teamC', { clubId: 'club1', assignedCoachId: 'coachC' }),
        'pendingCoachAssignments/teamC': pendingAssignment('teamC', 'club1', 'invited@example.test'),
        'teams/teamD': team('teamD', { clubId: 'club1', pendingCoachEmail: 'other@example.test' }),
        'pendingCoachAssignments/teamD': pendingAssignment('teamD', 'club1', 'other@example.test'),
      });

      const res = await accept('invited');

      assert.equal(res.statusCode, 200);
      assert.deepEqual(res.body.acceptedTeamIds.sort(), ['teamA', 'teamB']);
      assert.deepEqual(res.body.skippedTeamIds, ['teamC']);
      assert.equal((await data('teams/teamA')).assignedCoachId, 'invited');
      assert.equal((await data('teams/teamB')).assignedCoachId, 'invited');
      assert.equal((await data('teams/teamC')).assignedCoachId, 'coachC');
      assert.equal((await data('teams/teamD')).assignedCoachId, null);
      assert.deepEqual((await data('clubMembers/invited_club1')).roles, ['Coach']);
      assert.ok(await data('pendingCoachAssignments/teamC'));
      assert.ok(await data('pendingCoachAssignments/teamD'));
    });

    it('a new user invited by two clubs joins only the first one on sign-in', async () => {
      await seed(env, {
        'clubMembers/owner2_club2': member('owner2', 'club2', ['Presidente']),
        'teams/teamB': team('teamB', { clubId: 'club2', pendingCoachEmail: 'invited@example.test' }),
        'pendingCoachAssignments/teamB': pendingAssignment('teamB', 'club2', 'invited@example.test'),
      });

      const res = await accept('invited');

      assert.deepEqual(res.body, { acceptedTeamIds: ['teamA'], skippedTeamIds: ['teamB'] });
      assert.equal(await data('clubMembers/invited_club2'), null);
      assert.ok(await data('pendingCoachAssignments/teamB'));
    });

    it('answers an empty result when the email has no invitation', async () => {
      const res = await accept('outsider');
      assert.equal(res.statusCode, 200);
      assert.deepEqual(res.body, { acceptedTeamIds: [], skippedTeamIds: [] });
    });

    it('skips an invitation to a new club for a user who already belongs to another club', async () => {
      await seed(env, { 'clubMembers/invited_club2': member('invited', 'club2', ['Presidente']) });

      const res = await accept('invited');

      assert.deepEqual(res.body, { acceptedTeamIds: [], skippedTeamIds: ['teamA'] });
      assert.equal((await data('teams/teamA')).assignedCoachId, null);
      assert.equal(await data('clubMembers/invited_club1'), null);
      assert.ok(await data('pendingCoachAssignments/teamA'));
      assert.deepEqual((await data('clubMembers/invited_club2')).roles, ['Presidente']);
    });

    it('accepts an invitation to a club the user already belongs to', async () => {
      await seed(env, {
        'clubMembers/invited_club1': member('invited', 'club1', ['Staff']),
        'clubMembers/invited_club2': member('invited', 'club2', ['Coach']),
      });

      const res = await accept('invited');

      assert.deepEqual(res.body, { acceptedTeamIds: ['teamA'], skippedTeamIds: [] });
      assert.deepEqual((await data('clubMembers/invited_club1')).roles, ['Staff', 'Coach']);
    });

    it('accepts a null teamId as no teamId', async () => {
      const res = await accept('invited', { teamId: null });
      assert.deepEqual(res.body, { acceptedTeamIds: ['teamA'], skippedTeamIds: [] });
    });
  });

  it('leaves nothing half-written when a write fails', async () => {
    const res = await call(request({ token: 'uid:invited', body: { teamId: 'teamA' } }), {
      getDb: () => withFailingMemberWrites(db),
    });

    assert.equal(res.statusCode, 500);
    assert.deepEqual(res.body, { error: 'internal' });
    const teamData = await data('teams/teamA');
    assert.equal(teamData.assignedCoachId, null);
    assert.equal(teamData.pendingCoachEmail, 'invited@example.test');
    assert.equal(await data('clubMembers/invited_club1'), null);
    assert.ok(await data('pendingCoachAssignments/teamA'));
  });
});
