'use strict';

// Server-side join by invitation code (firebase-functions/joinClubCore.js), run with the Admin
// SDK against the local Firestore emulator. Token verification is replaced by a fake: no Auth
// or Functions emulator is involved.

const assert = require('node:assert/strict');
const { describe, it, before, beforeEach, after } = require('node:test');
const admin = require('firebase-admin');
const {
  createJoinClubHandler,
  deleteJoinAttempts,
  MAX_FAILED_ATTEMPTS,
  ATTEMPT_WINDOW_MS,
} = require('../../firebase-functions/joinClubCore');
const {
  createEnv, seed, club, member, team, PROJECT_ID,
} = require('./helpers');

const NOW = 1_800_000_000_000;

// Fake tokens: "uid:<uid>" carries name and email, "bare:<uid>" carries neither.
async function fakeVerifyIdToken(token) {
  const [kind, uid] = token.split(':');
  if (kind === 'uid') return { uid, name: `User ${uid}`, email: `${uid}@example.test` };
  if (kind === 'bare') return { uid };
  throw new Error('invalid token');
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

// Runs `change` right before the join transaction (the second one: the first counts the
// attempt), after the code was looked up outside it, as a concurrent writer would.
function withChangeBeforeJoin(db, change) {
  let transactions = 0;
  return new Proxy(db, {
    get(target, prop) {
      if (prop === 'runTransaction') {
        return async (fn) => {
          transactions += 1;
          if (transactions === 2) await change();
          return target.runTransaction(fn);
        };
      }
      const value = target[prop];
      return typeof value === 'function' ? value.bind(target) : value;
    },
  });
}

describe('join club by invitation code (server)', () => {
  let env;
  let app;
  let db;
  let now;
  let getUserCalls;

  const handlerWith = (overrides = {}) => createJoinClubHandler({
    getDb: () => db,
    verifyIdToken: fakeVerifyIdToken,
    getUser: async (uid) => {
      getUserCalls.push(uid);
      return { uid };
    },
    now: () => now,
    ...overrides,
  });

  async function call(req, overrides) {
    const res = response();
    await handlerWith(overrides)(req, res);
    return res;
  }

  const join = (uid, invitationCode, extra = {}) => call(request({
    token: `uid:${uid}`,
    body: { invitationCode, ...extra },
  }));

  const read = async (path) => (await db.doc(path).get());

  before(async () => {
    env = await createEnv();
    app = admin.initializeApp({ projectId: PROJECT_ID }, 'join-club-tests');
    db = app.firestore();
  });

  beforeEach(async () => {
    now = NOW;
    getUserCalls = [];
    await env.clearFirestore();
    await seed(env, {
      'clubs/club1': { ...club('club1', 'owner'), invitationCode: 'ABCD2345' },
      'clubMembers/owner_club1': member('owner', 'club1', ['Presidente']),
    });
  });

  after(async () => {
    await app.delete();
    await env.cleanup();
  });

  describe('request checks', () => {
    it('rejects a request without bearer token and writes nothing', async () => {
      const res = await call(request({ body: { invitationCode: 'ABCD2345' } }));
      assert.equal(res.statusCode, 401);
      assert.equal((await db.collection('clubMembers').get()).size, 1);
    });

    it('rejects an invalid token', async () => {
      const res = await call(request({ token: 'forged', body: { invitationCode: 'ABCD2345' } }));
      assert.equal(res.statusCode, 401);
    });

    it('accepts only POST, without CORS headers', async () => {
      for (const method of ['GET', 'OPTIONS', 'PUT']) {
        const res = await call(request({ method, token: 'uid:joiner' }));
        assert.equal(res.statusCode, 405, method);
        assert.deepEqual(res.headers, {});
      }
    });

    it('rejects a malformed code before looking for the club', async () => {
      for (const invitationCode of [undefined, '', 'ABC', 'ABCDEFGHJKL', 'ABCD-234', 42]) {
        const res = await join('joiner', invitationCode);
        assert.equal(res.statusCode, 400, String(invitationCode));
        assert.deepEqual(res.body, { error: 'invalid-argument' });
      }
      assert.equal((await read('joinClubAttempts/joiner')).exists, false);
    });

    it('normalizes spaces and case of the code', async () => {
      const res = await join('joiner', '  abcd2345 ');
      assert.equal(res.statusCode, 200);
    });

    it('takes name and email from the auth record when the token lacks them', async () => {
      const res = await call(request({ token: 'bare:joiner', body: { invitationCode: 'ABCD2345' } }), {
        getUser: async (uid) => ({ uid, displayName: 'Record Name', email: 'record@example.test' }),
      });
      assert.equal(res.statusCode, 200);
      const data = (await read('clubMembers/joiner_club1')).data();
      assert.equal(data.name, 'Record Name');
      assert.equal(data.email, 'record@example.test');
    });

    it('rejects a user without name or email', async () => {
      const res = await call(request({ token: 'bare:joiner', body: { invitationCode: 'ABCD2345' } }));
      assert.equal(res.statusCode, 400);
      assert.deepEqual(res.body, { error: 'missing-profile' });
      assert.deepEqual(getUserCalls, ['joiner']);
      assert.equal((await read('clubMembers/joiner_club1')).exists, false);
    });

    it('ignores identity fields in the body', async () => {
      const res = await join('joiner', 'ABCD2345', {
        uid: 'someoneElse', userId: 'someoneElse', email: 'x@example.test', clubId: 'club2',
      });
      assert.equal(res.statusCode, 200);
      assert.equal((await read('clubMembers/someoneElse_club1')).exists, false);
      const data = (await read('clubMembers/joiner_club1')).data();
      assert.equal(data.userId, 'joiner');
      assert.equal(data.email, 'joiner@example.test');
    });
  });

  describe('unknown code', () => {
    it('answers invalid-code and writes no membership or team', async () => {
      await seed(env, { 'teams/orphan': team('orphan', { assignedCoachId: 'joiner' }) });
      const res = await join('joiner', 'ZZZZ9999');
      assert.equal(res.statusCode, 404);
      assert.deepEqual(res.body, { error: 'invalid-code' });
      assert.equal((await read('clubMembers/joiner_club1')).exists, false);
      assert.equal((await read('teams/orphan')).data().clubId, null);
    });
  });

  describe('new membership', () => {
    it('joins as Staff when the user has no team without club', async () => {
      await seed(env, { 'teams/clubTeam': team('clubTeam', { clubId: 'club1', assignedCoachId: 'joiner' }) });
      const res = await join('joiner', 'ABCD2345');
      assert.equal(res.statusCode, 200);
      assert.deepEqual(res.body, { clubId: 'club1', roles: ['Staff'], linkedTeamId: null });
      // No id field: the Android model reads the id from the document path.
      assert.deepEqual((await read('clubMembers/joiner_club1')).data(), {
        userId: 'joiner',
        name: 'User joiner',
        email: 'joiner@example.test',
        clubId: 'club1',
        roles: ['Staff'],
      });
    });

    it('joins as Coach and links the team without club', async () => {
      await seed(env, { 'teams/orphan': team('orphan', { assignedCoachId: 'joiner' }) });
      const res = await join('joiner', 'ABCD2345');
      assert.equal(res.statusCode, 200);
      assert.deepEqual(res.body, { clubId: 'club1', roles: ['Coach'], linkedTeamId: 'orphan' });
      assert.equal((await read('teams/orphan')).data().clubId, 'club1');
      assert.deepEqual((await read('clubMembers/joiner_club1')).data().roles, ['Coach']);
    });

    it('treats a team whose club field is absent or empty as without club', async () => {
      const { clubId, ...withoutField } = team('legacy', { assignedCoachId: 'joiner' });
      await seed(env, { 'teams/legacy': withoutField });
      const res = await join('joiner', 'ABCD2345');
      assert.equal(res.body.linkedTeamId, 'legacy');

      await seed(env, { 'teams/empty': team('empty', { assignedCoachId: 'other', clubId: '' }) });
      const other = await join('other', 'ABCD2345');
      assert.equal(other.body.linkedTeamId, 'empty');
    });

    it('never grants a role taken from the body', async () => {
      const res = await join('joiner', 'ABCD2345', { role: 'Presidente', roles: ['Presidente'] });
      assert.deepEqual(res.body.roles, ['Staff']);
      assert.deepEqual((await read('clubMembers/joiner_club1')).data().roles, ['Staff']);
    });

    it('leaves neither team nor membership when the membership write fails', async () => {
      await seed(env, { 'teams/orphan': team('orphan', { assignedCoachId: 'joiner' }) });
      const realDb = db;
      const res = await call(
        request({ token: 'uid:joiner', body: { invitationCode: 'ABCD2345' } }),
        { getDb: () => withFailingMemberWrites(realDb) },
      );
      assert.equal(res.statusCode, 500);
      assert.deepEqual(res.body, { error: 'internal' });
      assert.equal((await read('teams/orphan')).data().clubId, null);
      assert.equal((await read('clubMembers/joiner_club1')).exists, false);
    });
  });

  describe('existing membership', () => {
    it('adds Coach and keeps every existing role when linking a team', async () => {
      await seed(env, {
        'clubMembers/joiner_club1': member('joiner', 'club1', ['Presidente', 'Staff']),
        'teams/orphan': team('orphan', { assignedCoachId: 'joiner' }),
      });
      const res = await join('joiner', 'ABCD2345');
      assert.equal(res.statusCode, 200);
      assert.deepEqual(res.body, {
        clubId: 'club1', roles: ['Presidente', 'Staff', 'Coach'], linkedTeamId: 'orphan',
      });
      const data = (await read('clubMembers/joiner_club1')).data();
      assert.deepEqual(data.roles, ['Presidente', 'Staff', 'Coach']);
      assert.equal(data.name, 'User joiner');
      assert.equal((await read('teams/orphan')).data().clubId, 'club1');
    });

    it('answers already-member when there is nothing to add', async () => {
      await seed(env, { 'clubMembers/joiner_club1': member('joiner', 'club1', ['Staff']) });
      const res = await join('joiner', 'ABCD2345');
      assert.equal(res.statusCode, 409);
      assert.deepEqual(res.body, { error: 'already-member' });
      assert.deepEqual((await read('clubMembers/joiner_club1')).data().roles, ['Staff']);
    });
  });

  describe('attempt limit', () => {
    it('blocks after too many unknown codes, even with a valid one, until the window ends', async () => {
      for (let i = 0; i < MAX_FAILED_ATTEMPTS; i++) {
        assert.equal((await join('joiner', `ZZZZ${1000 + i}`)).statusCode, 404);
      }
      const blocked = await join('joiner', 'ABCD2345');
      assert.equal(blocked.statusCode, 429);
      assert.deepEqual(blocked.body, { error: 'too-many-attempts' });
      assert.equal((await read('clubMembers/joiner_club1')).exists, false);

      now = NOW + ATTEMPT_WINDOW_MS;
      assert.equal((await join('joiner', 'ABCD2345')).statusCode, 200);
    });

    it('keeps the limit with parallel requests', async () => {
      const results = await Promise.all(
        Array.from({ length: MAX_FAILED_ATTEMPTS * 2 }, (_, i) => join('joiner', `ZZZZ${2000 + i}`)),
      );
      // A request that loses the transaction race may end in 500 before looking up the code;
      // what matters is that no more than the limit ever reach the lookup.
      const looked = results.filter((res) => res.statusCode === 404).length;
      assert.ok(looked > 0 && looked <= MAX_FAILED_ATTEMPTS, `codes looked up: ${looked}`);
      assert.equal((await read('joinClubAttempts/joiner')).data().failures, looked);
    });

    it('gives the attempt back when the code matches, also on already-member', async () => {
      await seed(env, {
        'joinClubAttempts/joiner': { failures: 3, windowStart: NOW },
        'clubMembers/joiner_club1': member('joiner', 'club1', ['Staff']),
      });
      assert.equal((await join('joiner', 'ABCD2345')).statusCode, 409);
      assert.equal((await read('joinClubAttempts/joiner')).data().failures, 3);
    });

    it('counts attempts per user', async () => {
      await seed(env, { 'joinClubAttempts/joiner': { failures: MAX_FAILED_ATTEMPTS, windowStart: NOW } });
      assert.equal((await join('joiner', 'ABCD2345')).statusCode, 429);
      assert.equal((await join('other', 'ABCD2345')).statusCode, 200);
    });

    it('does not spend attempts on a successful join', async () => {
      assert.equal((await join('joiner', 'ABCD2345')).statusCode, 200);
      assert.equal((await read('joinClubAttempts/joiner')).exists, false);
    });
  });

  describe('changes between the code lookup and the join', () => {
    const joinWithChange = (change) => call(
      request({ token: 'uid:joiner', body: { invitationCode: 'ABCD2345' } }),
      { getDb: () => withChangeBeforeJoin(db, change) },
    );

    it('turns the code down when the club renews it in between', async () => {
      await seed(env, { 'invitationCodes/ABCD2345': { clubId: 'club1', createdAt: NOW } });
      const res = await joinWithChange(() => db.doc('clubs/club1').update({ invitationCode: 'NEWC2345' }));
      assert.equal(res.statusCode, 404);
      assert.deepEqual(res.body, { error: 'invalid-code' });
      assert.equal((await read('clubMembers/joiner_club1')).exists, false);
    });

    it('turns the code down when it is revoked in between', async () => {
      await seed(env, { 'invitationCodes/ABCD2345': { clubId: 'club1', createdAt: NOW } });
      const res = await joinWithChange(() => db.doc('invitationCodes/ABCD2345').update({ revokedAt: NOW }));
      assert.equal(res.statusCode, 404);
      assert.equal((await read('clubMembers/joiner_club1')).exists, false);
    });

    it('turns the code down when the index starts pointing to another club in between', async () => {
      await seed(env, {
        'invitationCodes/ABCD2345': { clubId: 'club1', createdAt: NOW },
        'clubs/other': { ...club('other', 'owner2'), invitationCode: 'ABCD2345' },
      });
      const res = await joinWithChange(() => db.doc('invitationCodes/ABCD2345').set({ clubId: 'other', createdAt: NOW }));
      assert.equal(res.statusCode, 404);
      assert.equal((await read('clubMembers/joiner_club1')).exists, false);
      assert.equal((await read('clubMembers/joiner_other')).exists, false);
    });

    it('turns an unindexed code down when a second club takes it in between, and indexes nothing', async () => {
      await seed(env, { 'teams/orphan': team('orphan', { assignedCoachId: 'joiner' }) });
      const res = await joinWithChange(() => db.doc('clubs/copycat').set({
        ...club('copycat', 'other'), invitationCode: 'ABCD2345',
      }));
      assert.equal(res.statusCode, 404);
      assert.equal((await read('clubMembers/joiner_club1')).exists, false);
      assert.equal((await read('invitationCodes/ABCD2345')).exists, false);
      assert.equal((await read('teams/orphan')).data().clubId, null);
    });

    it('turns an unindexed code down when the index appears for another club in between', async () => {
      const res = await joinWithChange(() => db.doc('invitationCodes/ABCD2345').set({ clubId: 'other', createdAt: NOW }));
      assert.equal(res.statusCode, 404);
      assert.equal((await read('clubMembers/joiner_club1')).exists, false);
    });
  });

  describe('code index', () => {
    it('joins the club the index points to when two clubs carry the same code', async () => {
      await seed(env, {
        'clubs/aaaClub': { ...club('aaaClub', 'other'), invitationCode: 'SHRD2345' },
        'clubs/zzzClub': { ...club('zzzClub', 'owner'), invitationCode: 'SHRD2345' },
        'invitationCodes/SHRD2345': { clubId: 'zzzClub', createdAt: NOW },
      });
      const res = await join('joiner', 'SHRD2345');
      assert.equal(res.statusCode, 200);
      assert.equal(res.body.clubId, 'zzzClub');
      assert.equal((await read('clubMembers/joiner_aaaClub')).exists, false);
    });

    it('indexes a club found by its code when no index document exists yet', async () => {
      assert.equal((await read('invitationCodes/ABCD2345')).exists, false);
      const res = await join('joiner', 'ABCD2345');
      assert.equal(res.statusCode, 200);
      assert.deepEqual((await read('invitationCodes/ABCD2345')).data(), { clubId: 'club1', createdAt: NOW });
    });

    it('answers invalid-code when two clubs without index carry the code, and writes nothing', async () => {
      await seed(env, {
        'clubs/aaaClub': { ...club('aaaClub', 'other'), invitationCode: 'ABCD2345' },
        'teams/orphan': team('orphan', { assignedCoachId: 'joiner' }),
      });
      const res = await join('joiner', 'ABCD2345');
      assert.equal(res.statusCode, 404);
      assert.deepEqual(res.body, { error: 'invalid-code' });
      assert.equal((await read('clubMembers/joiner_club1')).exists, false);
      assert.equal((await read('clubMembers/joiner_aaaClub')).exists, false);
      assert.equal((await read('invitationCodes/ABCD2345')).exists, false);
      assert.equal((await read('teams/orphan')).data().clubId, null);
    });

    it('answers invalid-code when the indexed club no longer carries the code', async () => {
      await seed(env, {
        'clubs/club1': { ...club('club1', 'owner'), invitationCode: 'NEWC2345' },
        'invitationCodes/ABCD2345': { clubId: 'club1', createdAt: NOW },
      });
      const res = await join('joiner', 'ABCD2345');
      assert.equal(res.statusCode, 404);
      assert.equal((await read('clubMembers/joiner_club1')).exists, false);
    });

    it('answers invalid-code for a revoked code, even when another club carries it', async () => {
      await seed(env, {
        'clubs/club1': { ...club('club1', 'owner'), invitationCode: 'NEWC2345' },
        'invitationCodes/ABCD2345': { clubId: 'club1', createdAt: NOW, revokedAt: NOW },
        'clubs/copycat': { ...club('copycat', 'other'), invitationCode: 'ABCD2345' },
        'teams/orphan': team('orphan', { assignedCoachId: 'joiner' }),
      });
      const res = await join('joiner', 'ABCD2345');
      assert.equal(res.statusCode, 404);
      assert.deepEqual(res.body, { error: 'invalid-code' });
      assert.equal((await read('clubMembers/joiner_copycat')).exists, false);
      assert.equal((await read('teams/orphan')).data().clubId, null);
      assert.equal((await read('invitationCodes/ABCD2345')).data().clubId, 'club1');
    });

    it('keeps the attempt counted when the code is turned down inside the join', async () => {
      await seed(env, {
        'clubs/club1': { ...club('club1', 'owner'), invitationCode: 'NEWC2345' },
        'invitationCodes/ABCD2345': { clubId: 'club1', createdAt: NOW },
      });
      assert.equal((await join('joiner', 'ABCD2345')).statusCode, 404);
      assert.equal((await read('joinClubAttempts/joiner')).data().failures, 1);
    });

    it('answers invalid-code when the index points to a missing club or to a path', async () => {
      for (const clubId of ['missing', 'clubs/club1', '']) {
        await seed(env, { 'invitationCodes/ABCD2345': { clubId, createdAt: NOW } });
        const res = await join('joiner', 'ABCD2345');
        assert.equal(res.statusCode, 404, clubId);
      }
      assert.equal((await read('clubMembers/joiner_club1')).exists, false);
    });
  });

  describe('account deletion', () => {
    it('removes only the attempt counter of the deleted user', async () => {
      await seed(env, {
        'joinClubAttempts/joiner': { failures: 3, windowStart: NOW },
        'joinClubAttempts/other': { failures: 1, windowStart: NOW },
      });
      await deleteJoinAttempts(db, 'joiner');
      assert.equal((await read('joinClubAttempts/joiner')).exists, false);
      assert.equal((await read('joinClubAttempts/other')).exists, true);
    });
  });
});
