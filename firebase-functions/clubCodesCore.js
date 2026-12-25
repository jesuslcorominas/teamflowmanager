/**
 * Club creation and invitation code renewal, done on the server.
 *
 * The server picks the club id and the invitation code. Each code has one document in
 * invitationCodes/{code} pointing to its club, written in the same transaction as the
 * club, so a code belongs to a single club and joinClub resolves it without ambiguity.
 *
 * This module has no Firebase imports so it can be exercised against the local emulator
 * with injected dependencies; clubCodes.js wires the real Admin SDK.
 *
 * POST /createClub
 * Header: Authorization: Bearer <firebase id token>
 * Body: { name: string }
 * 200: { id, ownerId, name, invitationCode }
 * 400 invalid-argument | missing-profile, 401, 405, 500 internal
 *
 * POST /regenerateInvitationCode
 * Header: Authorization: Bearer <firebase id token>
 * Body: { clubId: string }
 * 200: { invitationCode }
 * 400 invalid-argument, 401, 403 forbidden (not the club owner), 404 not-found, 405, 500 internal
 * The previous code is kept in the index as revoked.
 */

const crypto = require('node:crypto');
const {
  authenticate,
  resolveProfile,
  isPlainId,
  HttpError,
  INVITATION_CODES_COLLECTION,
} = require('./joinClubCore');

// Readable characters, without the ambiguous 0, O, 1, I and l.
const CODE_ALPHABET = '23456789ABCDEFGHJKLMNPQRSTUVWXYZ';
const CODE_LENGTH = 8;
const MAX_CODE_ATTEMPTS = 5;

const MAX_NAME_LENGTH = 100;

const ROLE_PRESIDENTE = 'Presidente';

/**
 * A code of CODE_LENGTH characters of CODE_ALPHABET.
 *
 * @param {(max: number) => number} randomInt uniform integer in [0, max), cryptographic by default
 */
function generateInvitationCode(randomInt = crypto.randomInt) {
  let code = '';
  for (let i = 0; i < CODE_LENGTH; i += 1) {
    code += CODE_ALPHABET[randomInt(CODE_ALPHABET.length)];
  }
  return code;
}

/**
 * Build the createClub request handler.
 *
 * @param {object} deps
 * @param {() => FirebaseFirestore.Firestore} deps.getDb
 * @param {(token: string) => Promise<object>} deps.verifyIdToken decoded token with uid, name, email
 * @param {(uid: string) => Promise<object>} deps.getUser auth user record, used when the token lacks name or email
 * @param {() => string} [deps.generateCode]
 * @param {() => number} [deps.now]
 */
function createCreateClubHandler({
  getDb, verifyIdToken, getUser, generateCode = generateInvitationCode, now = Date.now,
}) {
  return handle(verifyIdToken, async (decoded, body) => {
    const name = clubName(body.name);
    const profile = await resolveProfile(decoded, getUser);
    const db = getDb();
    const uid = decoded.uid;
    const clubRef = db.collection('clubs').doc();
    const clubId = clubRef.id;

    return db.runTransaction(async (tx) => {
      const invitationCode = await pickFreeCode(tx, db, generateCode);

      // No `id` field: the Android models take the id from the document (@DocumentId),
      // and a stored `id` makes them fail to map the document.
      tx.create(clubRef, { ownerId: uid, name, invitationCode, homeGround: null });
      tx.create(db.collection(INVITATION_CODES_COLLECTION).doc(invitationCode), {
        clubId,
        createdAt: now(),
      });
      const memberId = `${uid}_${clubId}`;
      tx.set(db.collection('clubMembers').doc(memberId), {
        userId: uid,
        name: profile.name,
        email: profile.email,
        clubId,
        roles: [ROLE_PRESIDENTE],
      });

      return { id: clubId, ownerId: uid, name, invitationCode };
    });
  });
}

/**
 * Build the regenerateInvitationCode request handler. Only the club owner renews the
 * code; the previous code stops resolving.
 *
 * @param {object} deps
 * @param {() => FirebaseFirestore.Firestore} deps.getDb
 * @param {(token: string) => Promise<object>} deps.verifyIdToken
 * @param {() => string} [deps.generateCode]
 * @param {() => number} [deps.now]
 */
function createRegenerateInvitationCodeHandler({
  getDb, verifyIdToken, generateCode = generateInvitationCode, now = Date.now,
}) {
  return handle(verifyIdToken, async (decoded, body) => {
    const clubId = plainId(body.clubId);
    const db = getDb();
    const clubRef = db.collection('clubs').doc(clubId);

    return db.runTransaction(async (tx) => {
      const clubSnapshot = await tx.get(clubRef);
      if (!clubSnapshot.exists) {
        throw new HttpError(404, 'not-found');
      }
      const club = clubSnapshot.data();
      if (club.ownerId !== decoded.uid) {
        throw new HttpError(403, 'forbidden');
      }

      const previousRef = typeof club.invitationCode === 'string' && isPlainId(club.invitationCode)
        ? db.collection(INVITATION_CODES_COLLECTION).doc(club.invitationCode)
        : null;
      const previous = previousRef ? await tx.get(previousRef) : null;

      const invitationCode = await pickFreeCode(tx, db, generateCode);

      tx.update(clubRef, { invitationCode });
      tx.create(db.collection(INVITATION_CODES_COLLECTION).doc(invitationCode), {
        clubId,
        createdAt: now(),
      });
      // The previous code stays in the index, revoked, so it never resolves again: not even
      // when another club carries it in its field. A code without index document is revoked
      // too even if another club carries it: once this club drops it, that club would be its
      // only carrier and would receive whoever was invited to this one. An index document of
      // another club is left alone.
      if (previousRef && (!previous.exists || previous.data().clubId === clubId)) {
        tx.set(previousRef, { clubId, revokedAt: now() }, { merge: true });
      }

      return { invitationCode };
    });
  });
}

/**
 * A code that no club uses: not in the index and not on a club created before the index.
 * Reads only, so the caller can write after it inside the same transaction.
 */
async function pickFreeCode(tx, db, generateCode) {
  for (let attempt = 0; attempt < MAX_CODE_ATTEMPTS; attempt += 1) {
    const code = generateCode();
    const indexed = await tx.get(db.collection(INVITATION_CODES_COLLECTION).doc(code));
    if (indexed.exists) continue;
    const carriers = await tx.get(
      db.collection('clubs').where('invitationCode', '==', code).limit(1),
    );
    if (carriers.empty) return code;
  }
  throw new Error('No free invitation code after several attempts');
}

/**
 * Account deletion revokes the codes of a club it deletes: the ones in the index and the
 * club's current code when it has no index document yet. The index documents stay, with
 * only the club id and dates, so those codes are never handed out or resolved again.
 * The current code is revoked even if another club carries it, for the same reason as
 * when it is renewed; an index document of another club is left alone.
 */
async function revokeClubInvitationCodes(db, clubId, nowMs = Date.now()) {
  await db.runTransaction(async (tx) => {
    const indexed = await tx.get(
      db.collection(INVITATION_CODES_COLLECTION).where('clubId', '==', clubId),
    );
    const club = await tx.get(db.collection('clubs').doc(clubId));
    const code = club.exists ? club.data().invitationCode : null;
    const currentRef = isPlainId(code) ? db.collection(INVITATION_CODES_COLLECTION).doc(code) : null;
    const current = currentRef ? await tx.get(currentRef) : null;

    indexed.docs.forEach((doc) => {
      if (doc.data().revokedAt === undefined || doc.data().revokedAt === null) {
        tx.update(doc.ref, { revokedAt: nowMs });
      }
    });
    if (currentRef && !current.exists) {
      tx.set(currentRef, { clubId, revokedAt: nowMs });
    }
  });
}

/** Shared request plumbing: POST only, no CORS (native clients), bearer token, error mapping. */
function handle(verifyIdToken, work) {
  return async (req, res) => {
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
      const body = req.body && typeof req.body === 'object' ? req.body : {};
      const result = await work(decoded, body);
      return res.status(200).json(result);
    } catch (error) {
      if (error instanceof HttpError) {
        return res.status(error.status).json({ error: error.code });
      }
      console.error('[clubCodes] Failed for', decoded.uid, error);
      return res.status(500).json({ error: 'internal' });
    }
  };
}

function clubName(raw) {
  if (typeof raw !== 'string') {
    throw new HttpError(400, 'invalid-argument');
  }
  const name = raw.trim();
  // eslint-disable-next-line no-control-regex
  if (name.length === 0 || name.length > MAX_NAME_LENGTH || /[\u0000-\u001f\u007f]/.test(name)) {
    throw new HttpError(400, 'invalid-argument');
  }
  return name;
}

function plainId(raw) {
  if (!isPlainId(raw)) {
    throw new HttpError(400, 'invalid-argument');
  }
  return raw;
}

module.exports = {
  createCreateClubHandler,
  createRegenerateInvitationCodeHandler,
  revokeClubInvitationCodes,
  generateInvitationCode,
  CODE_ALPHABET,
  CODE_LENGTH,
  MAX_CODE_ATTEMPTS,
};
