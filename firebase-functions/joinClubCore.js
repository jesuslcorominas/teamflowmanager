/**
 * Joining a club with its invitation code, done on the server.
 *
 * The caller proves who they are with their ID token and which club they want
 * with the code; the server looks the club up and writes the membership (and
 * links the caller's team without club) in one transaction. The client never
 * needs to read clubs it does not belong to.
 *
 * This module has no Firebase imports so it can be exercised against the local
 * emulator with injected dependencies; joinClub.js wires the real Admin SDK.
 *
 * POST /joinClub
 * Header: Authorization: Bearer <firebase id token>
 * Body: { invitationCode: string }
 * 200: { clubId, roles, linkedTeamId }
 * 400 invalid-argument | missing-profile, 401, 404 invalid-code, 405,
 * 409 already-member, 429 too-many-attempts, 500 internal
 */

const ROLE_COACH = 'Coach';
const ROLE_STAFF = 'Staff';

const MIN_CODE_LENGTH = 6;
const MAX_CODE_LENGTH = 10;

const MAX_FAILED_ATTEMPTS = 10;
const ATTEMPT_WINDOW_MS = 60 * 60 * 1000;

const ATTEMPTS_COLLECTION = 'joinClubAttempts';

class HttpError extends Error {
  constructor(status, code) {
    super(code);
    this.status = status;
    this.code = code;
  }
}

/**
 * Build the request handler.
 *
 * @param {object} deps
 * @param {() => FirebaseFirestore.Firestore} deps.getDb
 * @param {(token: string) => Promise<object>} deps.verifyIdToken decoded token with uid, name, email
 * @param {(uid: string) => Promise<object>} deps.getUser auth user record, used when the token lacks name or email
 * @param {() => number} [deps.now]
 */
function createJoinClubHandler({ getDb, verifyIdToken, getUser, now = Date.now }) {
  return async (req, res) => {
    // Native clients only: no CORS headers, so browsers cannot call this cross-origin.
    if (req.method !== 'POST') {
      return res.status(405).json({ error: 'method-not-allowed' });
    }

    let decoded;
    try {
      decoded = await authenticate(req, verifyIdToken);
    } catch (error) {
      return res.status(401).json({ error: 'unauthorized' });
    }

    try {
      const code = normalizeCode(req.body && req.body.invitationCode);
      const profile = await resolveProfile(decoded, getUser);
      const db = getDb();

      // The attempt is counted before the lookup, in the same transaction that checks the
      // limit, so parallel requests cannot all slip past it. Only an unknown code keeps it.
      await reserveAttempt(db, decoded.uid, now());

      const club = await findClubByCode(db, code);
      if (!club) {
        throw new HttpError(404, 'invalid-code');
      }

      try {
        const result = await joinInTransaction(db, decoded.uid, profile, club.id);
        return res.status(200).json(result);
      } finally {
        await releaseAttempt(db, decoded.uid);
      }
    } catch (error) {
      if (error instanceof HttpError) {
        return res.status(error.status).json({ error: error.code });
      }
      console.error('[joinClub] Failed for', decoded.uid, error);
      return res.status(500).json({ error: 'internal' });
    }
  };
}

/** The uid comes from the verified token, never from the request body. */
async function authenticate(req, verifyIdToken) {
  const header = (typeof req.get === 'function' ? req.get('Authorization') : null) || '';
  const match = header.match(/^Bearer (.+)$/);
  if (!match) {
    throw new Error('Missing bearer token');
  }
  const decoded = await verifyIdToken(match[1]);
  if (!decoded || !decoded.uid) {
    throw new Error('Token without uid');
  }
  return decoded;
}

function normalizeCode(raw) {
  if (typeof raw !== 'string') {
    throw new HttpError(400, 'invalid-argument');
  }
  const code = raw.trim().toUpperCase();
  if (
    code.length < MIN_CODE_LENGTH ||
    code.length > MAX_CODE_LENGTH ||
    !/^[A-Z0-9]+$/.test(code)
  ) {
    throw new HttpError(400, 'invalid-argument');
  }
  return code;
}

/** Name and email for the membership: from the token, else from the auth record. */
async function resolveProfile(decoded, getUser) {
  let name = nonBlank(decoded.name);
  let email = nonBlank(decoded.email);
  if (!name || !email) {
    try {
      const record = await getUser(decoded.uid);
      name = name || nonBlank(record && record.displayName);
      email = email || nonBlank(record && record.email);
    } catch (error) {
      // Treated as a missing profile below.
    }
  }
  if (!name || !email) {
    throw new HttpError(400, 'missing-profile');
  }
  return { name, email };
}

function nonBlank(value) {
  return typeof value === 'string' && value.trim() !== '' ? value : null;
}

/** Check the limit and count one attempt, atomically. */
async function reserveAttempt(db, uid, nowMs) {
  const ref = db.collection(ATTEMPTS_COLLECTION).doc(uid);
  await db.runTransaction(async (tx) => {
    const snapshot = await tx.get(ref);
    const data = snapshot.exists ? snapshot.data() : null;
    if (!data || nowMs - (data.windowStart || 0) >= ATTEMPT_WINDOW_MS) {
      tx.set(ref, { failures: 1, windowStart: nowMs });
      return;
    }
    const failures = data.failures || 0;
    if (failures >= MAX_FAILED_ATTEMPTS) {
      throw new HttpError(429, 'too-many-attempts');
    }
    tx.set(ref, { failures: failures + 1, windowStart: data.windowStart });
  });
}

/**
 * Give back the attempt of a request whose code matched a club. Best effort: if it
 * fails, the attempt stays counted, which errs on the side of the limit.
 */
async function releaseAttempt(db, uid) {
  const ref = db.collection(ATTEMPTS_COLLECTION).doc(uid);
  try {
    await db.runTransaction(async (tx) => {
      const snapshot = await tx.get(ref);
      if (!snapshot.exists) return;
      const remaining = (snapshot.data().failures || 0) - 1;
      if (remaining <= 0) {
        tx.delete(ref);
      } else {
        tx.update(ref, { failures: remaining });
      }
    });
  } catch (error) {
    console.warn('[joinClub] Could not release attempt for', uid, error.message);
  }
}

async function findClubByCode(db, code) {
  const snapshot = await db.collection('clubs').where('invitationCode', '==', code).limit(1).get();
  return snapshot.empty ? null : snapshot.docs[0];
}

function hasNoClub(teamData) {
  const clubId = teamData.clubId;
  return clubId === undefined || clubId === null || clubId === '';
}

/**
 * Membership and team link are written together or not at all. The role is
 * decided here: Coach when the caller has a team without club, Staff otherwise.
 * Existing roles are kept, Presidente included.
 */
async function joinInTransaction(db, uid, profile, clubId) {
  const memberId = `${uid}_${clubId}`;
  const memberRef = db.collection('clubMembers').doc(memberId);
  const teamsQuery = db.collection('teams').where('assignedCoachId', '==', uid);

  return db.runTransaction(async (tx) => {
    const memberSnapshot = await tx.get(memberRef);
    const teamsSnapshot = await tx.get(teamsQuery);

    const teamWithoutClub = teamsSnapshot.docs.find((doc) => hasNoClub(doc.data())) || null;

    if (memberSnapshot.exists && !teamWithoutClub) {
      throw new HttpError(409, 'already-member');
    }

    if (teamWithoutClub) {
      tx.update(teamWithoutClub.ref, { clubId });
    }

    let roles;
    if (memberSnapshot.exists) {
      const existing = memberSnapshot.data().roles || [];
      roles = existing.includes(ROLE_COACH) ? existing : [...existing, ROLE_COACH];
      tx.update(memberRef, { roles });
    } else {
      roles = [teamWithoutClub ? ROLE_COACH : ROLE_STAFF];
      tx.set(memberRef, {
        id: memberId,
        userId: uid,
        name: profile.name,
        email: profile.email,
        clubId,
        roles,
      });
    }

    return {
      clubId,
      roles,
      linkedTeamId: teamWithoutClub ? teamWithoutClub.id : null,
    };
  });
}

/** Account deletion removes the caller's attempt counter with the rest of their data. */
async function deleteJoinAttempts(db, uid) {
  await db.collection(ATTEMPTS_COLLECTION).doc(uid).delete();
}

module.exports = {
  createJoinClubHandler,
  deleteJoinAttempts,
  MAX_FAILED_ATTEMPTS,
  ATTEMPT_WINDOW_MS,
  ATTEMPTS_COLLECTION,
};
