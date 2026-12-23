const { describe, it, beforeEach } = require('node:test');
const assert = require('node:assert/strict');
const { handleNotifyClubMember } = require('../notificationsCore');
const { FakeDb, FakeMessaging, fakeVerifyIdToken, fakeRequest, fakeResponse } = require('./fakes');

// owner: club owner. president: second president of the club. coach: coach of team1.
// otherCoach: coach of team2 in the same club. staff: plain member. outsider: no club.
// otherPresident: president of another club.
function seed() {
  return {
    clubs: {
      club1: { ownerId: 'owner', name: 'Club Uno' },
      club2: { ownerId: 'otherPresident', name: 'Club Dos' },
    },
    clubMembers: {
      owner_club1: { userId: 'owner', clubId: 'club1', roles: ['Presidente'] },
      president_club1: { userId: 'president', clubId: 'club1', roles: ['Presidente'] },
      coach_club1: { userId: 'coach', clubId: 'club1', roles: ['Coach'] },
      otherCoach_club1: { userId: 'otherCoach', clubId: 'club1', roles: ['Coach'] },
      staff_club1: { userId: 'staff', clubId: 'club1', roles: ['Staff'] },
      otherPresident_club2: { userId: 'otherPresident', clubId: 'club2', roles: ['Presidente'] },
    },
    teams: {
      team1: { name: 'Alevín A', clubId: 'club1', assignedCoachId: 'coach' },
      team2: { name: 'Benjamín B', clubId: 'club1', assignedCoachId: 'otherCoach' },
      orphan: { name: 'Sin club', assignedCoachId: 'coach' },
      noCoach: { name: 'Sin entrenador', clubId: 'club1' },
    },
    matches: {
      match1: { teamId: 'team1', opponent: 'Rival', isHome: false, goals: 0, opponentGoals: 0 },
      orphanMatch: { teamId: 'orphan', opponent: 'Rival' },
    },
    fcmTokens: {
      coach_aaaa: { userId: 'coach', token: 'device-coach-1', platform: 'android' },
      coach_bbbb: { userId: 'coach', token: 'device-coach-2', platform: 'ios' },
      owner_cccc: { userId: 'owner', token: 'device-owner', platform: 'android' },
    },
  };
}

describe('notifyClubMember', () => {
  let db;
  let messaging;

  beforeEach(() => {
    db = new FakeDb(seed());
    messaging = new FakeMessaging();
  });

  async function call(uid, body, { authorization } = {}) {
    const res = fakeResponse();
    const header = authorization !== undefined ? authorization : uid && `Bearer token-${uid}`;
    await handleNotifyClubMember(fakeRequest({ authorization: header, body }), res, {
      db,
      messaging,
      verifyIdToken: fakeVerifyIdToken,
    });
    return res;
  }

  describe('authentication', () => {
    for (const [label, authorization] of [
      ['without header', undefined],
      ['with a malformed header', 'token-owner'],
      ['with a token that does not verify', 'Bearer forged'],
    ]) {
      it(`rejects a request ${label} without reading data or sending`, async () => {
        let reads = 0;
        const original = db.collection.bind(db);
        db.collection = (name) => {
          reads += 1;
          return original(name);
        };
        const res = await call(null, { type: 'ASSIGNED_AS_COACH', teamId: 'team1' }, { authorization: authorization || '' });
        assert.equal(res.statusCode, 401);
        assert.equal(reads, 0);
        assert.equal(messaging.sent.length, 0);
      });
    }

    it('answers preflight and rejects other methods', async () => {
      const preflight = fakeResponse();
      await handleNotifyClubMember(fakeRequest({ method: 'OPTIONS' }), preflight, {});
      assert.equal(preflight.statusCode, 204);

      const get = fakeResponse();
      await handleNotifyClubMember(fakeRequest({ method: 'GET' }), get, {});
      assert.equal(get.statusCode, 405);
    });
  });

  describe('ASSIGNED_AS_COACH', () => {
    it('the club owner notifies every device of the assigned coach', async () => {
      const res = await call('owner', { type: 'ASSIGNED_AS_COACH', teamId: 'team1' });
      assert.equal(res.statusCode, 200);
      assert.deepEqual(res.body, { sent: 2 });
      assert.deepEqual(messaging.sent.map((m) => m.token).sort(), ['device-coach-1', 'device-coach-2']);
      assert.equal(messaging.sent[0].notification.body, 'Has sido asignado como entrenador del equipo Alevín A');
      assert.deepEqual(messaging.sent[0].data, { notificationType: 'ASSIGNED_AS_COACH', teamName: 'Alevín A' });
    });

    it('another president of the club can notify', async () => {
      const res = await call('president', { type: 'ASSIGNED_AS_COACH', teamId: 'team1' });
      assert.equal(res.statusCode, 200);
      assert.deepEqual(res.body, { sent: 2 });
    });

    for (const uid of ['coach', 'otherCoach', 'staff', 'otherPresident', 'outsider']) {
      it(`${uid} cannot notify`, async () => {
        const res = await call(uid, { type: 'ASSIGNED_AS_COACH', teamId: 'team1' });
        assert.equal(res.statusCode, 403);
        assert.equal(messaging.sent.length, 0);
      });
    }

    it('a membership row whose fields do not match the caller does not count', async () => {
      db.data.clubMembers.outsider_club1 = { userId: 'someoneElse', clubId: 'club1', roles: ['Presidente'] };
      const res = await call('outsider', { type: 'ASSIGNED_AS_COACH', teamId: 'team1' });
      assert.equal(res.statusCode, 403);
    });

    it('a president assigning themselves sends nothing', async () => {
      db.data.teams.team1.assignedCoachId = 'owner';
      const res = await call('owner', { type: 'ASSIGNED_AS_COACH', teamId: 'team1' });
      assert.equal(res.statusCode, 200);
      assert.deepEqual(res.body, { sent: 0 });
      assert.equal(messaging.sent.length, 0);
    });

    it('a team without coach sends nothing', async () => {
      const res = await call('owner', { type: 'ASSIGNED_AS_COACH', teamId: 'noCoach' });
      assert.deepEqual(res.body, { sent: 0 });
    });

    it('a team without club is forbidden and a missing team is not found', async () => {
      assert.equal((await call('owner', { type: 'ASSIGNED_AS_COACH', teamId: 'orphan' })).statusCode, 403);
      assert.equal((await call('owner', { type: 'ASSIGNED_AS_COACH', teamId: 'missing' })).statusCode, 404);
    });

    it('ignores a team name and free text sent by the caller', async () => {
      await call('owner', {
        type: 'ASSIGNED_AS_COACH', teamId: 'team1', teamName: 'Otro', title: 'Hola', body: 'Texto',
      });
      for (const message of messaging.sent) {
        assert.equal(message.notification.title, 'Has sido asignado como entrenador');
        assert.equal(message.data.teamName, 'Alevín A');
        assert.equal(message.data.title, undefined);
      }
    });
  });

  describe('USER_WAITING_FOR_ASSIGNMENT', () => {
    it('a member notifies the club owner without personal data', async () => {
      const res = await call('staff', {
        type: 'USER_WAITING_FOR_ASSIGNMENT', clubId: 'club1', userName: 'Ana', userEmail: 'ana@example.com',
      });
      assert.equal(res.statusCode, 200);
      assert.deepEqual(res.body, { sent: 1 });
      assert.equal(messaging.sent[0].token, 'device-owner');
      assert.deepEqual(messaging.sent[0].data, { notificationType: 'USER_WAITING_FOR_ASSIGNMENT' });
      assert.ok(!JSON.stringify(messaging.sent[0]).includes('ana@example.com'));
    });

    it('a non member cannot notify', async () => {
      assert.equal((await call('outsider', { type: 'USER_WAITING_FOR_ASSIGNMENT', clubId: 'club1' })).statusCode, 403);
      assert.equal((await call('otherPresident', { type: 'USER_WAITING_FOR_ASSIGNMENT', clubId: 'club1' })).statusCode, 403);
      assert.equal(messaging.sent.length, 0);
    });

    it('a missing club is not found', async () => {
      assert.equal((await call('staff', { type: 'USER_WAITING_FOR_ASSIGNMENT', clubId: 'nope' })).statusCode, 404);
    });
  });

  describe('match events', () => {
    it('the coach of the team notifies the club owner with names read from Firestore', async () => {
      const res = await call('coach', {
        type: 'GOAL', matchId: 'match1', teamGoals: 1, opponentGoals: 0, isOpponentGoal: false,
        minuteOfPlay: '25+2', teamName: 'Otro', opponentName: 'Falso', isHome: true,
      });
      assert.equal(res.statusCode, 200);
      assert.deepEqual(res.body, { sent: 1 });
      const [message] = messaging.sent;
      assert.equal(message.token, 'device-owner');
      assert.equal(message.notification.title, "Gol de Alevín A (min. 25+2')");
      assert.equal(message.notification.body, 'Rival 0-1 Alevín A');
      assert.deepEqual(message.android, { notification: { tag: 'match_event' } });
      assert.deepEqual(message.data, {
        notificationType: 'GOAL', teamName: 'Alevín A', opponentName: 'Rival', teamGoals: '1',
        opponentGoals: '0', isOpponentGoal: 'false', isHome: 'false', minuteOfPlay: '25+2',
      });
    });

    it('match start and end use the stored opponent and venue', async () => {
      await call('coach', { type: 'MATCH_START', matchId: 'match1', opponent: 'Falso' });
      await call('coach', { type: 'MATCH_END', matchId: 'match1', teamGoals: 2, opponentGoals: 3 });
      assert.equal(messaging.sent[0].notification.body, 'Rival vs Alevín A');
      assert.equal(messaging.sent[1].notification.title, 'Fin del partido — Rival 3-2 Alevín A');
    });

    for (const uid of ['otherCoach', 'staff', 'outsider', 'owner', 'president']) {
      it(`${uid} cannot send events of a team they do not coach`, async () => {
        const res = await call(uid, { type: 'MATCH_START', matchId: 'match1' });
        assert.equal(res.statusCode, 403);
        assert.equal(messaging.sent.length, 0);
      });
    }

    it('a missing match is not found and a team without club sends nothing', async () => {
      assert.equal((await call('coach', { type: 'MATCH_START', matchId: 'missing' })).statusCode, 404);
      assert.deepEqual((await call('coach', { type: 'MATCH_START', matchId: 'orphanMatch' })).body, { sent: 0 });
    });
  });

  describe('data read from Firestore', () => {
    it('a club id that points to another document is never followed', async () => {
      db.data.clubs.x = { ownerId: 'nobody' };
      db.data.teams.trap = { name: 'Trampa', clubId: 'x/notificationPreferences/coach', assignedCoachId: 'coach' };
      db.data.matches.trapMatch = { teamId: 'trap', opponent: 'Rival' };

      const res = await call('coach', { type: 'MATCH_START', matchId: 'trapMatch' });

      assert.equal(res.statusCode, 403);
      assert.equal(messaging.sent.length, 0);
    });

    it('a coach of a team placed in a club they do not belong to cannot notify its owner', async () => {
      db.data.teams.foreign = { name: 'Ajeno', clubId: 'club2', assignedCoachId: 'coach' };
      db.data.matches.foreignMatch = { teamId: 'foreign', opponent: 'Rival' };

      const res = await call('coach', { type: 'MATCH_START', matchId: 'foreignMatch' });

      assert.equal(res.statusCode, 403);
      assert.equal(messaging.sent.length, 0);
    });

    it('a coach who is not a member of the club is not notified of an assignment', async () => {
      db.data.teams.team1.assignedCoachId = 'outsider';
      db.data.fcmTokens.outsider_dddd = { userId: 'outsider', token: 'device-outsider' };

      const res = await call('owner', { type: 'ASSIGNED_AS_COACH', teamId: 'team1' });

      assert.deepEqual(res.body, { sent: 0 });
      assert.equal(messaging.sent.length, 0);
    });

    it('an owner id that is not a plain id is ignored', async () => {
      db.data.clubs.club1.ownerId = 'a/b';
      const res = await call('staff', { type: 'USER_WAITING_FOR_ASSIGNMENT', clubId: 'club1' });
      assert.deepEqual(res.body, { sent: 0 });
    });

    it('names are reduced to one short line of plain text', async () => {
      db.data.teams.team1.name = `Alevín\n\tA${'x'.repeat(300)}`;
      db.data.matches.match1.opponent = { not: 'text' };

      await call('coach', { type: 'MATCH_START', matchId: 'match1' });

      const [message] = messaging.sent;
      assert.equal(message.data.teamName.length, 100);
      assert.ok(message.data.teamName.startsWith('Alevín A'));
      assert.ok(!/[\n\t]/.test(message.notification.title));
      assert.equal(message.data.opponent, '');
    });
  });

  describe('validation', () => {
    const invalid = [
      ['an unknown type', { type: 'FREE_TEXT', title: 'Hola', body: 'Texto' }],
      ['no type', { title: 'Hola', body: 'Texto' }],
      ['a missing id', { type: 'MATCH_START' }],
      ['an id with a path', { type: 'ASSIGNED_AS_COACH', teamId: 'team1/players/x' }],
      ['negative goals', { type: 'MATCH_END', matchId: 'match1', teamGoals: -1, opponentGoals: 0 }],
      ['too many goals', { type: 'MATCH_END', matchId: 'match1', teamGoals: 100, opponentGoals: 0 }],
      ['goals as text', { type: 'MATCH_END', matchId: 'match1', teamGoals: '3', opponentGoals: 0 }],
      ['fractional goals', { type: 'MATCH_END', matchId: 'match1', teamGoals: 1.5, opponentGoals: 0 }],
      ['a free-text minute', {
        type: 'GOAL', matchId: 'match1', teamGoals: 1, opponentGoals: 0, isOpponentGoal: false, minuteOfPlay: 'hola',
      }],
      ['a missing scorer flag', { type: 'GOAL', matchId: 'match1', teamGoals: 1, opponentGoals: 0 }],
    ];
    for (const [label, body] of invalid) {
      it(`rejects ${label}`, async () => {
        const res = await call('coach', body);
        assert.equal(res.statusCode, 400);
        assert.equal(messaging.sent.length, 0);
      });
    }
  });

  describe('delivery', () => {
    it('removes tokens FCM reports as no longer valid and keeps the rest', async () => {
      messaging = new FakeMessaging({
        failures: {
          'device-coach-1': 'messaging/registration-token-not-registered',
          'device-coach-2': 'messaging/internal-error',
        },
      });
      const res = await call('owner', { type: 'ASSIGNED_AS_COACH', teamId: 'team1' });
      assert.deepEqual(res.body, { sent: 0 });
      assert.deepEqual(db.deleted, ['fcmTokens/coach_aaaa']);
      assert.ok(db.data.fcmTokens.coach_bbbb);
    });

    it('a recipient without devices answers with zero sent', async () => {
      delete db.data.fcmTokens.coach_aaaa;
      delete db.data.fcmTokens.coach_bbbb;
      const res = await call('owner', { type: 'ASSIGNED_AS_COACH', teamId: 'team1' });
      assert.equal(res.statusCode, 200);
      assert.deepEqual(res.body, { sent: 0 });
    });

    it('never returns tokens or recipient ids', async () => {
      const res = await call('owner', { type: 'ASSIGNED_AS_COACH', teamId: 'team1' });
      assert.deepEqual(Object.keys(res.body), ['sent']);
    });
  });
});
