const { describe, it, beforeEach } = require('node:test');
const assert = require('node:assert/strict');
const { handleClaimDeviceToken } = require('../notificationsCore');
const { FakeDb, FakeMessaging, fakeVerifyIdToken, fakeRequest, fakeResponse } = require('./fakes');

function seed() {
  return {
    fcmTokens: {
      alice_shared: { userId: 'alice', token: 'shared-device', topic: 'club_club1' },
      bob_shared: { userId: 'bob', token: 'shared-device', topic: null },
      carol_shared: { userId: 'carol', token: 'shared-device', topic: 'club_club2' },
      alice_other: { userId: 'alice', token: 'alice-phone', topic: 'club_club1' },
      dave_shared: { userId: 'dave', token: 'shared-device', topic: 'club_club1' },
    },
  };
}

describe('claimDeviceToken', () => {
  let db;
  let messaging;

  beforeEach(() => {
    db = new FakeDb(seed());
    messaging = new FakeMessaging();
  });

  async function call(authorization, body) {
    const res = fakeResponse();
    await handleClaimDeviceToken(fakeRequest({ authorization, body }), res, {
      db,
      messaging,
      verifyIdToken: fakeVerifyIdToken,
    });
    return res;
  }

  it('releases the device from every other user and their topics', async () => {
    const res = await call('Bearer token-dave', { token: 'shared-device' });

    assert.equal(res.statusCode, 200);
    assert.deepEqual(res.body, { released: 3 });
    assert.deepEqual(db.deleted.sort(), ['fcmTokens/alice_shared', 'fcmTokens/bob_shared', 'fcmTokens/carol_shared']);
    assert.deepEqual(
      messaging.unsubscribed.sort((a, b) => a.topic.localeCompare(b.topic)),
      [
        { token: 'shared-device', topic: 'club_club1' },
        { token: 'shared-device', topic: 'club_club2' },
      ],
    );
  });

  it('keeps the caller documents and the documents of other tokens', async () => {
    await call('Bearer token-dave', { token: 'shared-device' });
    assert.ok(db.data.fcmTokens.dave_shared);
    assert.ok(db.data.fcmTokens.alice_other);
  });

  it('answers with zero when nobody else used the device', async () => {
    const res = await call('Bearer token-alice', { token: 'alice-phone' });
    assert.deepEqual(res.body, { released: 0 });
    assert.deepEqual(db.deleted, []);
  });

  it('still releases the document when a topic unsubscribe fails', async () => {
    messaging.unsubscribeFromTopic = async () => {
      throw Object.assign(new Error('boom'), { code: 'messaging/internal-error' });
    };
    const res = await call('Bearer token-dave', { token: 'shared-device' });
    assert.deepEqual(res.body, { released: 3 });
  });

  it('only unsubscribes from club topics', async () => {
    db.data.fcmTokens.alice_shared.topic = 'news';
    await call('Bearer token-dave', { token: 'shared-device' });
    assert.deepEqual(messaging.unsubscribed, [{ token: 'shared-device', topic: 'club_club2' }]);
    assert.ok(!db.data.fcmTokens.alice_shared);
  });

  it('returns only the count, never users or topics', async () => {
    const res = await call('Bearer token-dave', { token: 'shared-device' });
    assert.deepEqual(Object.keys(res.body), ['released']);
  });

  it('rejects a request without a valid caller', async () => {
    assert.equal((await call(undefined, { token: 'shared-device' })).statusCode, 401);
    assert.equal((await call('Bearer forged', { token: 'shared-device' })).statusCode, 401);
    assert.deepEqual(db.deleted, []);
  });

  it('rejects a request without token', async () => {
    assert.equal((await call('Bearer token-dave', {})).statusCode, 400);
    assert.equal((await call('Bearer token-dave', { token: '' })).statusCode, 400);
    assert.equal((await call('Bearer token-dave', { token: 42 })).statusCode, 400);
    assert.deepEqual(db.deleted, []);
  });
});
