/**
 * Logic behind the notification functions, kept free of any Firebase import so
 * it can be tested with in-memory doubles. `notifications.js` wires it to the
 * Admin SDK.
 *
 * Callers say which event happened and in which context (team, club or match).
 * The server decides who receives the notification, checks that the caller is
 * allowed to notify that person, looks up their device tokens and builds the
 * text from a fixed template.
 */

const { resolveNotificationText } = require('./notificationTemplates');

// Same role name and bearer handling as accountDeletion.js and joinClubCore.js;
// kept local so this module stays free of Firebase imports and testable on its own.
const PRESIDENT_ROLE = 'Presidente';

const MATCH_EVENT_TYPES = ['MATCH_START', 'MATCH_END', 'GOAL'];
const NOTIFICATION_TYPES = ['ASSIGNED_AS_COACH', 'USER_WAITING_FOR_ASSIGNMENT', ...MATCH_EVENT_TYPES];

const MAX_GOALS = 99;
const MINUTE_OF_PLAY_PATTERN = /^\d{1,3}(\+\d{1,2})?$/;
const MAX_ID_LENGTH = 128;
const MAX_TOKEN_LENGTH = 4096;
const MAX_NAME_LENGTH = 100;
const TOPIC_PATTERN = /^club_[A-Za-z0-9_-]{1,128}$/;

// FCM answers that mean the token will never work again: the document is stale.
const STALE_TOKEN_ERRORS = [
  'messaging/registration-token-not-registered',
  'messaging/invalid-registration-token',
];

class HttpError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

/**
 * Resolve the caller from the bearer token. The uid always comes from the
 * verified token, never from the request body.
 */
async function authenticate(header, verifyIdToken) {
  const match = (header || '').match(/^Bearer (.+)$/);
  if (!match) {
    throw new HttpError(401, 'Missing bearer token');
  }
  try {
    const decoded = await verifyIdToken(match[1]);
    return decoded.uid;
  } catch (error) {
    throw new HttpError(401, 'Invalid bearer token');
  }
}

/**
 * Whether a value can be used as a single Firestore document id. Applied to ids
 * from the request and to ids read from documents alike, so no value can point
 * the lookup at another collection or a nested document.
 */
function isSafeId(value) {
  return (
    typeof value === 'string' &&
    value.length > 0 &&
    value.length <= MAX_ID_LENGTH &&
    !value.includes('/') &&
    value !== '.' &&
    value !== '..' &&
    !/^__.*__$/.test(value)
  );
}

function requireId(body, field) {
  const value = body[field];
  if (!isSafeId(value)) {
    throw new HttpError(400, `${field} is required`);
  }
  return value;
}

/**
 * Names stored in Firestore end up in the visible text: keep them to one short
 * line of plain text.
 */
function displayName(value) {
  if (typeof value !== 'string') {
    return '';
  }
  return value
    .replace(/[\u0000-\u001f\u007f-\u009f\u2028\u2029]+/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
    .slice(0, MAX_NAME_LENGTH);
}

function requireGoals(body, field) {
  const value = body[field];
  if (!Number.isInteger(value) || value < 0 || value > MAX_GOALS) {
    throw new HttpError(400, `${field} is out of range`);
  }
  return value;
}

/**
 * Validate the request body against the fields each notification type accepts.
 * Anything else in the body, free text included, is dropped here.
 */
function parseNotifyRequest(body) {
  if (!body || typeof body !== 'object') {
    throw new HttpError(400, 'Body is required');
  }
  const { type } = body;
  if (!NOTIFICATION_TYPES.includes(type)) {
    throw new HttpError(400, 'Unknown notification type');
  }

  switch (type) {
    case 'ASSIGNED_AS_COACH':
      return { type, teamId: requireId(body, 'teamId') };
    case 'USER_WAITING_FOR_ASSIGNMENT':
      return { type, clubId: requireId(body, 'clubId') };
    case 'MATCH_START':
      return { type, matchId: requireId(body, 'matchId') };
    case 'MATCH_END':
      return {
        type,
        matchId: requireId(body, 'matchId'),
        teamGoals: requireGoals(body, 'teamGoals'),
        opponentGoals: requireGoals(body, 'opponentGoals'),
      };
    case 'GOAL': {
      const request = {
        type,
        matchId: requireId(body, 'matchId'),
        teamGoals: requireGoals(body, 'teamGoals'),
        opponentGoals: requireGoals(body, 'opponentGoals'),
      };
      if (typeof body.isOpponentGoal !== 'boolean') {
        throw new HttpError(400, 'isOpponentGoal is required');
      }
      request.isOpponentGoal = body.isOpponentGoal;
      if (body.minuteOfPlay !== undefined && body.minuteOfPlay !== null) {
        if (typeof body.minuteOfPlay !== 'string' || !MINUTE_OF_PLAY_PATTERN.test(body.minuteOfPlay)) {
          throw new HttpError(400, 'minuteOfPlay has an invalid format');
        }
        request.minuteOfPlay = body.minuteOfPlay;
      }
      return request;
    }
    default:
      throw new HttpError(400, 'Unknown notification type');
  }
}

async function getData(db, collection, id) {
  if (!isSafeId(id)) {
    return null;
  }
  const snapshot = await db.collection(collection).doc(id).get();
  return snapshot.exists ? snapshot.data() : null;
}

/**
 * Whether the caller has a membership row in the club. The row's own fields are
 * checked, not only its id, so an id that merely looks like `uid_clubId` does
 * not count.
 */
async function getMembership(db, uid, clubId) {
  if (!isSafeId(uid) || !isSafeId(clubId)) {
    return null;
  }
  const member = await getData(db, 'clubMembers', `${uid}_${clubId}`);
  if (!member || member.userId !== uid || member.clubId !== clubId) {
    return null;
  }
  return member;
}

async function isPresidentOfClub(db, uid, clubId, club) {
  if (club && club.ownerId === uid) {
    return true;
  }
  const member = await getMembership(db, uid, clubId);
  return Boolean(member && Array.isArray(member.roles) && member.roles.includes(PRESIDENT_ROLE));
}

/**
 * Check that the caller may send this notification and resolve who receives it
 * and with which template parameters. Every visible name comes from Firestore.
 *
 * Returns `{ recipientId, params }`; a null recipient means there is nobody to
 * notify (no coach assigned, or the caller would notify themselves).
 */
async function resolveNotification(db, uid, request) {
  switch (request.type) {
    case 'ASSIGNED_AS_COACH': {
      const team = await getData(db, 'teams', request.teamId);
      if (!team) throw new HttpError(404, 'Not found');
      if (!isSafeId(team.clubId)) throw new HttpError(403, 'Forbidden');
      const club = await getData(db, 'clubs', team.clubId);
      if (!club || !(await isPresidentOfClub(db, uid, team.clubId, club))) {
        throw new HttpError(403, 'Forbidden');
      }
      const coachId = team.assignedCoachId;
      // Only a member of the club can be told they coach one of its teams.
      const recipientId =
        coachId && coachId !== uid && (await getMembership(db, coachId, team.clubId)) ? coachId : null;
      return { recipientId, params: { teamName: displayName(team.name) } };
    }

    case 'USER_WAITING_FOR_ASSIGNMENT': {
      const club = await getData(db, 'clubs', request.clubId);
      if (!club) throw new HttpError(404, 'Not found');
      if (!(await getMembership(db, uid, request.clubId))) {
        throw new HttpError(403, 'Forbidden');
      }
      const recipientId = isSafeId(club.ownerId) && club.ownerId !== uid ? club.ownerId : null;
      return { recipientId, params: {} };
    }

    case 'MATCH_START':
    case 'MATCH_END':
    case 'GOAL': {
      const match = await getData(db, 'matches', request.matchId);
      if (!match || !match.teamId) throw new HttpError(404, 'Not found');
      const team = await getData(db, 'teams', match.teamId);
      if (!team) throw new HttpError(404, 'Not found');
      if (team.assignedCoachId !== uid) throw new HttpError(403, 'Forbidden');
      if (!team.clubId) return { recipientId: null, params: {} };
      // Coaching the team is not enough: the caller must also belong to its club.
      if (!(await getMembership(db, uid, team.clubId))) throw new HttpError(403, 'Forbidden');

      const club = await getData(db, 'clubs', team.clubId);
      const recipientId = club && isSafeId(club.ownerId) ? club.ownerId : null;
      return { recipientId, params: matchParams(request, team, match) };
    }

    default:
      throw new HttpError(400, 'Unknown notification type');
  }
}

// Template parameters for a match event, as strings like any FCM data value.
function matchParams(request, team, match) {
  const teamName = displayName(team.name);
  const opponent = displayName(match.opponent);
  const isHome = String(match.isHome !== false);

  switch (request.type) {
    case 'MATCH_START':
      return { teamName, opponent, isHome };
    case 'MATCH_END':
      return {
        teamName,
        opponent,
        teamGoals: String(request.teamGoals),
        opponentGoals: String(request.opponentGoals),
        isHome,
      };
    default: {
      const params = {
        teamName,
        opponentName: opponent,
        teamGoals: String(request.teamGoals),
        opponentGoals: String(request.opponentGoals),
        isOpponentGoal: String(request.isOpponentGoal),
        isHome,
      };
      if (request.minuteOfPlay) {
        params.minuteOfPlay = request.minuteOfPlay;
      }
      return params;
    }
  }
}

function buildMessage(type, params, token) {
  const text = resolveNotificationText(type, params);
  const isMatchEvent = MATCH_EVENT_TYPES.includes(type);
  const message = {
    notification: { title: text.title, body: text.body },
    data: { notificationType: type, ...params },
    token,
  };
  if (isMatchEvent) {
    message.android = { notification: { tag: 'match_event' } };
    message.apns = { headers: { 'apns-collapse-id': 'match_event' } };
  }
  return message;
}

/**
 * Send the notification to every device of the recipient and drop the token
 * documents FCM reports as no longer valid. Returns how many were delivered.
 */
async function sendToUser(db, messaging, recipientId, type, params) {
  if (!isSafeId(recipientId)) {
    return 0;
  }
  const snapshot = await db.collection('fcmTokens').where('userId', '==', recipientId).get();
  const docs = snapshot.docs.filter((doc) => {
    const token = doc.data().token;
    return typeof token === 'string' && token.length > 0;
  });
  if (docs.length === 0) {
    return 0;
  }

  const response = await messaging.sendEach(docs.map((doc) => buildMessage(type, params, doc.data().token)));

  const stale = [];
  response.responses.forEach((result, index) => {
    if (!result.success && result.error && STALE_TOKEN_ERRORS.includes(result.error.code)) {
      stale.push(docs[index].ref.delete());
    }
  });
  await Promise.all(stale);

  return response.successCount;
}

async function notifyClubMember(deps, uid, body) {
  const request = parseNotifyRequest(body);
  const { recipientId, params } = await resolveNotification(deps.db, uid, request);
  if (!recipientId) {
    return { sent: 0 };
  }
  const sent = await sendToUser(deps.db, deps.messaging, recipientId, request.type, params);
  return { sent };
}

/**
 * Release a device token from every other user who registered it before on
 * this device, and unsubscribe it from their topics, so a shared device only
 * receives the notifications of whoever is signed in now. The caller's own
 * documents and every other token are left alone.
 */
async function claimDeviceToken(deps, uid, body) {
  const token = body && body.token;
  if (typeof token !== 'string' || token.length === 0 || token.length > MAX_TOKEN_LENGTH) {
    throw new HttpError(400, 'token is required');
  }

  const snapshot = await deps.db.collection('fcmTokens').where('token', '==', token).get();
  const others = snapshot.docs.filter((doc) => doc.data().userId !== uid);

  for (const doc of others) {
    const { topic } = doc.data();
    if (typeof topic === 'string' && TOPIC_PATTERN.test(topic)) {
      try {
        await deps.messaging.unsubscribeFromTopic(token, topic);
      } catch (error) {
        // The document still goes: a topic left behind is less harmful than
        // keeping another user's token attached to this device.
        console.warn('[claimDeviceToken] Topic unsubscribe failed:', error.code || error.message);
      }
    }
    await doc.ref.delete();
  }

  return { released: others.length };
}

/**
 * Shared HTTP plumbing: CORS, method check, authentication and error mapping.
 * Error responses carry a generic message only.
 */
async function handle(req, res, deps, name, run) {
  res.set('Access-Control-Allow-Origin', '*');
  res.set('Access-Control-Allow-Methods', 'POST, OPTIONS');
  res.set('Access-Control-Allow-Headers', 'Content-Type, Authorization');

  if (req.method === 'OPTIONS') {
    return res.status(204).send('');
  }
  if (req.method !== 'POST') {
    return res.status(405).json({ error: 'Method Not Allowed' });
  }

  let uid;
  try {
    uid = await authenticate(req.get('Authorization'), deps.verifyIdToken);
  } catch (error) {
    return res.status(401).json({ error: 'Unauthorized' });
  }

  try {
    const result = await run(deps, uid, req.body || {});
    return res.status(200).json(result);
  } catch (error) {
    if (error instanceof HttpError) {
      console.warn(`[${name}] Rejected request:`, error.status, error.message);
      return res.status(error.status).json({ error: error.message });
    }
    console.error(`[${name}] Failed:`, error);
    return res.status(500).json({ error: 'Internal error' });
  }
}

module.exports = {
  handleNotifyClubMember: (req, res, deps) => handle(req, res, deps, 'notifyClubMember', notifyClubMember),
  handleClaimDeviceToken: (req, res, deps) => handle(req, res, deps, 'claimDeviceToken', claimDeviceToken),
};
