'use strict';

// Club creation and invitation code renewal on the server (firebase-functions/clubCodesCore.js),
// run with the Admin SDK against the local Firestore emulator. Token verification is replaced
// by a fake: no Auth or Functions emulator is involved.

const assert = require('node:assert/strict');
const { describe, it, before, beforeEach, after } = require('node:test');
const admin = require('firebase-admin');
const {
  createCreateClubHandler,
  createRegenerateInvitationCodeHandler,
  revokeClubInvitationCodes,
  generateInvitationCode,
  CODE_ALPHABET,
  CODE_LENGTH,
  MAX_CODE_ATTEMPTS,
} = require('../../firebase-functions/clubCodesCore');
const { createEnv, seed, club, member, PROJECT_ID } = require('./helpers');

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
  return { method, body, get: (name) => headers[name.toLowerCase()] };
}

function response() {
  const res = { statusCode: null, body: undefined, headers: {} };
  res.status = (code) => { res.statusCode = code; return res; };
  res.json = (payload) => { res.body = payload; return res; };
  res.send = (payload) => { res.body = payload; return res; };
  res.set = (name, value) => { res.headers[name] = value; return res; };
  return res;
}

// Returns the given codes in order, then keeps repeating the last one.
function codesInOrder(...codes) {
  let i = 0;
  return () => codes[Math.min(i++, codes.length - 1)];
}

const CODE_PATTERN = new RegExp(`^[${CODE_ALPHABET}]{${CODE_LENGTH}}$`);

describe('club creation and invitation codes (server)', () => {
  let env;
  let app;
  let db;

  const deps = (overrides = {}) => ({
    getDb: () => db,
    verifyIdToken: fakeVerifyIdToken,
    getUser: async (uid) => ({ uid }),
    now: () => NOW,
    ...overrides,
  });

  async function callCreate(req, overrides) {
    const res = response();
    await createCreateClubHandler(deps(overrides))(req, res);
    return res;
  }

  async function callRegenerate(req, overrides) {
    const res = response();
    await createRegenerateInvitationCodeHandler(deps(overrides))(req, res);
    return res;
  }

  const create = (uid, body, overrides) => callCreate(request({ token: `uid:${uid}`, body }), overrides);
  const regenerate = (uid, clubId, overrides) =>
    callRegenerate(request({ token: `uid:${uid}`, body: { clubId } }), overrides);

  const read = async (path) => db.doc(path).get();
  const count = async (collection) => (await db.collection(collection).get()).size;

  before(async () => {
    env = await createEnv();
    app = admin.initializeApp({ projectId: PROJECT_ID }, 'club-codes-tests');
    db = app.firestore();
  });

  beforeEach(async () => {
    await env.clearFirestore();
    await seed(env, {
      'clubs/club1': { ...club('club1', 'owner'), invitationCode: 'ABCD2345' },
      'clubMembers/owner_club1': member('owner', 'club1', ['Presidente']),
      'clubMembers/president_club1': member('president', 'club1', ['Presidente']),
      'invitationCodes/ABCD2345': { clubId: 'club1', createdAt: NOW },
    });
  });

  after(async () => {
    await app.delete();
    await env.cleanup();
  });

  describe('code generation', () => {
    it('builds codes of the readable alphabet and length', () => {
      for (let i = 0; i < 200; i += 1) {
        assert.match(generateInvitationCode(), CODE_PATTERN);
      }
    });

    it('takes every character from the injected random source', () => {
      const picks = [];
      const code = generateInvitationCode((max) => { picks.push(max); return picks.length - 1; });
      assert.equal(code, CODE_ALPHABET.slice(0, CODE_LENGTH));
      assert.deepEqual(picks, Array(CODE_LENGTH).fill(CODE_ALPHABET.length));
    });
  });

  describe('request checks', () => {
    it('rejects requests without a valid token and writes nothing', async () => {
      for (const token of [undefined, 'forged']) {
        const createRes = await callCreate(request({ token, body: { name: 'New club' } }));
        assert.equal(createRes.statusCode, 401);
        const regenerateRes = await callRegenerate(request({ token, body: { clubId: 'club1' } }));
        assert.equal(regenerateRes.statusCode, 401);
      }
      assert.equal(await count('clubs'), 1);
      assert.equal((await read('clubs/club1')).data().invitationCode, 'ABCD2345');
    });

    it('accepts only POST, without CORS headers', async () => {
      for (const method of ['GET', 'OPTIONS', 'PUT']) {
        const createRes = await callCreate(request({ method, token: 'uid:creator' }));
        assert.equal(createRes.statusCode, 405, method);
        assert.deepEqual(createRes.headers, {});
        const regenerateRes = await callRegenerate(request({ method, token: 'uid:owner' }));
        assert.equal(regenerateRes.statusCode, 405, method);
        assert.deepEqual(regenerateRes.headers, {});
      }
    });
  });

  describe('createClub', () => {
    it('creates the club, the creator membership and the code index together', async () => {
      const res = await create('creator', { name: '  New club  ' });
      assert.equal(res.statusCode, 200);
      const { id, ownerId, name, invitationCode } = res.body;
      assert.equal(ownerId, 'creator');
      assert.equal(name, 'New club');
      assert.match(invitationCode, CODE_PATTERN);

      // No id fields: the Android models read the id from the document path.
      assert.deepEqual((await read(`clubs/${id}`)).data(), {
        ownerId: 'creator', name: 'New club', invitationCode, homeGround: null,
      });
      assert.deepEqual((await read(`clubMembers/creator_${id}`)).data(), {
        userId: 'creator',
        name: 'User creator',
        email: 'creator@example.test',
        clubId: id,
        roles: ['Presidente'],
      });
      assert.deepEqual((await read(`invitationCodes/${invitationCode}`)).data(), { clubId: id, createdAt: NOW });
    });

    it('picks the club id and the code itself, whatever the body says', async () => {
      const res = await create('creator', {
        name: 'New club', id: 'club1', clubId: 'club1', invitationCode: 'ABCD2345', ownerId: 'owner',
      });
      assert.equal(res.statusCode, 200);
      assert.notEqual(res.body.id, 'club1');
      assert.notEqual(res.body.invitationCode, 'ABCD2345');
      assert.equal(res.body.ownerId, 'creator');
      assert.deepEqual((await read('clubs/club1')).data().ownerId, 'owner');
      assert.equal((await read('invitationCodes/ABCD2345')).data().clubId, 'club1');
    });

    it('rejects an invalid name and writes nothing', async () => {
      for (const name of [undefined, '', '   ', 42, 'x'.repeat(101), 'Club\nname']) {
        const res = await create('creator', { name });
        assert.equal(res.statusCode, 400, String(name));
        assert.deepEqual(res.body, { error: 'invalid-argument' });
      }
      assert.equal(await count('clubs'), 1);
      assert.equal(await count('invitationCodes'), 1);
    });

    it('takes name and email from the auth record when the token lacks them', async () => {
      const res = await callCreate(request({ token: 'bare:creator', body: { name: 'New club' } }), {
        getUser: async (uid) => ({ uid, displayName: 'Record Name', email: 'record@example.test' }),
      });
      assert.equal(res.statusCode, 200);
      const data = (await read(`clubMembers/creator_${res.body.id}`)).data();
      assert.equal(data.name, 'Record Name');
      assert.equal(data.email, 'record@example.test');
    });

    it('rejects a user without name or email and writes nothing', async () => {
      const res = await callCreate(request({ token: 'bare:creator', body: { name: 'New club' } }));
      assert.equal(res.statusCode, 400);
      assert.deepEqual(res.body, { error: 'missing-profile' });
      assert.equal(await count('clubs'), 1);
    });

    it('skips a code another club already has in the index', async () => {
      const res = await create('creator', { name: 'New club' }, { generateCode: codesInOrder('ABCD2345', 'WXYZ6789') });
      assert.equal(res.statusCode, 200);
      assert.equal(res.body.invitationCode, 'WXYZ6789');
      assert.equal((await read('invitationCodes/ABCD2345')).data().clubId, 'club1');
    });

    it('skips a code a club without index document already carries', async () => {
      await seed(env, { 'clubs/legacy': { ...club('legacy', 'owner2'), invitationCode: 'LGCY2345' } });
      const res = await create('creator', { name: 'New club' }, { generateCode: codesInOrder('LGCY2345', 'WXYZ6789') });
      assert.equal(res.statusCode, 200);
      assert.equal(res.body.invitationCode, 'WXYZ6789');
      assert.equal((await read('invitationCodes/LGCY2345')).exists, false);
    });

    it('fails without writing when no free code turns up', async () => {
      let draws = 0;
      const res = await create('creator', { name: 'New club' }, {
        generateCode: () => { draws += 1; return 'ABCD2345'; },
      });
      assert.equal(res.statusCode, 500);
      assert.equal(draws, MAX_CODE_ATTEMPTS);
      assert.equal(await count('clubs'), 1);
      assert.equal(await count('clubMembers'), 2);
    });

    it('gives each of two parallel creations its own code', async () => {
      const [a, b] = await Promise.all([
        create('creatorA', { name: 'Club A' }, { generateCode: codesInOrder('SAME2345', 'AAAA2345') }),
        create('creatorB', { name: 'Club B' }, { generateCode: codesInOrder('SAME2345', 'BBBB2345') }),
      ]);
      assert.equal(a.statusCode, 200);
      assert.equal(b.statusCode, 200);
      assert.notEqual(a.body.invitationCode, b.body.invitationCode);
      for (const { body } of [a, b]) {
        assert.equal((await read(`invitationCodes/${body.invitationCode}`)).data().clubId, body.id);
      }
    });
  });

  describe('regenerateInvitationCode', () => {
    it('gives the owner a new code and drops the previous one', async () => {
      const res = await regenerate('owner', 'club1', { generateCode: codesInOrder('NEWC2345') });
      assert.equal(res.statusCode, 200);
      assert.deepEqual(res.body, { invitationCode: 'NEWC2345' });
      assert.equal((await read('clubs/club1')).data().invitationCode, 'NEWC2345');
      assert.deepEqual((await read('invitationCodes/NEWC2345')).data(), { clubId: 'club1', createdAt: NOW });
      assert.deepEqual((await read('invitationCodes/ABCD2345')).data(), {
        clubId: 'club1', createdAt: NOW, revokedAt: NOW,
      });
    });

    it('never hands out a revoked code again', async () => {
      await regenerate('owner', 'club1', { generateCode: codesInOrder('NEWC2345') });
      const res = await create('creator', { name: 'New club' }, { generateCode: codesInOrder('ABCD2345', 'WXYZ6789') });
      assert.equal(res.body.invitationCode, 'WXYZ6789');
    });

    it('renews a club that had no index document yet', async () => {
      await seed(env, { 'clubs/legacy': { ...club('legacy', 'owner2'), invitationCode: 'LGCY2345' } });
      const res = await regenerate('owner2', 'legacy', { generateCode: codesInOrder('NEWC2345') });
      assert.equal(res.statusCode, 200);
      assert.equal((await read('clubs/legacy')).data().invitationCode, 'NEWC2345');
      assert.equal((await read('invitationCodes/NEWC2345')).data().clubId, 'legacy');
      assert.deepEqual((await read('invitationCodes/LGCY2345')).data(), { clubId: 'legacy', revokedAt: NOW });
    });

    it('revokes a previous code without index even when another club carries it', async () => {
      await seed(env, {
        'clubs/legacy': { ...club('legacy', 'owner2'), invitationCode: 'LGCY2345' },
        'clubs/copycat': { ...club('copycat', 'other'), invitationCode: 'LGCY2345' },
      });
      const res = await regenerate('owner2', 'legacy', { generateCode: codesInOrder('NEWC2345') });
      assert.equal(res.statusCode, 200);
      assert.deepEqual((await read('invitationCodes/LGCY2345')).data(), { clubId: 'legacy', revokedAt: NOW });
    });

    it('leaves alone the index of another club that carries the same previous code', async () => {
      await seed(env, { 'clubs/copycat': { ...club('copycat', 'owner2'), invitationCode: 'ABCD2345' } });
      const res = await regenerate('owner2', 'copycat', { generateCode: codesInOrder('NEWC2345') });
      assert.equal(res.statusCode, 200);
      assert.deepEqual((await read('invitationCodes/ABCD2345')).data(), { clubId: 'club1', createdAt: NOW });
    });

    it('only lets the owner renew the code', async () => {
      for (const uid of ['president', 'outsider']) {
        const res = await regenerate(uid, 'club1');
        assert.equal(res.statusCode, 403, uid);
        assert.deepEqual(res.body, { error: 'forbidden' });
      }
      assert.equal((await read('clubs/club1')).data().invitationCode, 'ABCD2345');
      assert.equal(await count('invitationCodes'), 1);
    });

    it('answers not-found for a club that does not exist', async () => {
      const res = await regenerate('owner', 'missing');
      assert.equal(res.statusCode, 404);
      assert.deepEqual(res.body, { error: 'not-found' });
      assert.equal(await count('invitationCodes'), 1);
    });

    it('rejects a club id that is not a plain id', async () => {
      for (const clubId of [undefined, '', 42, 'clubs/club1', '..', '__id__', 'x'.repeat(129)]) {
        const res = await regenerate('owner', clubId);
        assert.equal(res.statusCode, 400, String(clubId));
        assert.deepEqual(res.body, { error: 'invalid-argument' });
      }
    });

    it('never reuses a code another club has', async () => {
      await seed(env, {
        'clubs/club2': { ...club('club2', 'owner2'), invitationCode: 'QTHR2345' },
        'invitationCodes/QTHR2345': { clubId: 'club2', createdAt: NOW },
      });
      const res = await regenerate('owner', 'club1', { generateCode: codesInOrder('QTHR2345', 'NEWC2345') });
      assert.equal(res.statusCode, 200);
      assert.equal(res.body.invitationCode, 'NEWC2345');
      assert.equal((await read('invitationCodes/QTHR2345')).data().clubId, 'club2');
    });
  });

  describe('account deletion', () => {
    it('revokes the codes of a deleted club and keeps the others', async () => {
      await seed(env, {
        'invitationCodes/QTHR2345': { clubId: 'club2', createdAt: NOW },
        'invitationCodes/OLDC2345': { clubId: 'club1', createdAt: NOW - 1, revokedAt: NOW - 1 },
      });
      await revokeClubInvitationCodes(db, 'club1', NOW);
      assert.deepEqual((await read('invitationCodes/ABCD2345')).data(), { clubId: 'club1', createdAt: NOW, revokedAt: NOW });
      assert.equal((await read('invitationCodes/OLDC2345')).data().revokedAt, NOW - 1);
      assert.deepEqual((await read('invitationCodes/QTHR2345')).data(), { clubId: 'club2', createdAt: NOW });
      await revokeClubInvitationCodes(db, 'club1', NOW + 1);
      assert.equal((await read('invitationCodes/ABCD2345')).data().revokedAt, NOW);
    });

    it('writes nothing for a missing club or a code that is not a plain id', async () => {
      await seed(env, {
        'clubs/oddCode': { ...club('oddCode', 'owner2'), invitationCode: 'a/b' },
        'clubs/numberCode': { ...club('numberCode', 'owner2'), invitationCode: 42 },
      });
      for (const clubId of ['missing', 'oddCode', 'numberCode']) {
        await revokeClubInvitationCodes(db, clubId, NOW);
      }
      assert.equal(await count('invitationCodes'), 1);
    });

    it('revokes the current code of a deleted club that has no index document', async () => {
      await seed(env, {
        'clubs/legacy': { ...club('legacy', 'owner2'), invitationCode: 'LGCY2345' },
        'clubs/copycat': { ...club('copycat', 'other'), invitationCode: 'LGCY2345' },
      });
      await revokeClubInvitationCodes(db, 'legacy', NOW);
      assert.deepEqual((await read('invitationCodes/LGCY2345')).data(), { clubId: 'legacy', revokedAt: NOW });
    });

    it('leaves alone the index document of another club with the same code', async () => {
      await seed(env, { 'clubs/copycat': { ...club('copycat', 'other'), invitationCode: 'ABCD2345' } });
      await revokeClubInvitationCodes(db, 'copycat', NOW);
      assert.deepEqual((await read('invitationCodes/ABCD2345')).data(), { clubId: 'club1', createdAt: NOW });
    });
  });
});
