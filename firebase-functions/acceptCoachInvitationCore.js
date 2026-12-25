/**
 * Accepting a coach invitation to a team, done on the server.
 *
 * A club president invites a coach by email: pendingCoachAssignments/{teamId}
 * holds { teamId, clubId, email } and the team keeps the address in
 * pendingCoachEmail. The invited user proves who they are with their ID token;
 * only a verified email that matches the pending assignment makes them the
 * team's coach. Each assignment is resolved in its own transaction, which
 * writes the team, the Coach membership and the removal of the assignment
 * together or not at all.
 *
 * This module has no Firebase imports so it can be exercised against the local
 * emulator with injected dependencies; acceptCoachInvitation.js wires the real
 * Admin SDK.
 *
 * POST /acceptCoachInvitation
 * Header: Authorization: Bearer <firebase id token>
 * Body: { teamId?: string }  without teamId, every assignment of the caller's email
 *
 * Without teamId the call is made on sign-in, with no action of the user: an invitation
 * to a club where the user has no membership is then skipped if they already belong to
 * another club, so nobody is moved into a club they did not choose. With teamId the
 * user opened that team's invitation link and it is accepted.
 * 200: { acceptedTeamIds: string[], skippedTeamIds: string[] }
 * 400 invalid-argument | missing-profile, 401, 403 unverified-email,
 * 404 no-invitation (only with teamId), 405, 500 internal
 */

const ROLE_COACH = 'Coach';

const ASSIGNMENTS_COLLECTION = 'pendingCoachAssignments';

const MAX_TEAM_ID_LENGTH = 128;

const MAX_NAME_LENGTH = 100;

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
 * @param {(token: string) => Promise<object>} deps.verifyIdToken decoded token with uid, email, email_verified, name
 * @param {(uid: string) => Promise<object>} deps.getUser auth user record, used when the token lacks a name
 */
function createAcceptCoachInvitationHandler({ getDb, verifyIdToken, getUser }) {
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
      const email = verifiedEmail(decoded);
      const teamId = parseTeamId(req.body);
      const profile = await resolveProfile(decoded, email, getUser);
      const db = getDb();

      const teamIds = await findAssignedTeamIds(db, email, decoded.email.trim(), teamId);
      if (teamId && teamIds.length === 0) {
        // Another request of the same user may have accepted it a moment ago.
        if (await isCoachOf(db, decoded.uid, teamId)) {
          return res.status(200).json({ acceptedTeamIds: [teamId], skippedTeamIds: [] });
        }
        throw new HttpError(404, 'no-invitation');
      }

      const acceptedTeamIds = [];
      const skippedTeamIds = [];
      for (const id of teamIds) {
        const accepted = await acceptInTransaction(db, decoded.uid, profile, id, teamId !== null);
        (accepted ? acceptedTeamIds : skippedTeamIds).push(id);
      }

      return res.status(200).json({ acceptedTeamIds, skippedTeamIds });
    } catch (error) {
      if (error instanceof HttpError) {
        return res.status(error.status).json({ error: error.code });
      }
      console.error('[acceptCoachInvitation] Failed for', decoded.uid, error);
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

/** Only an email the identity provider verified can match an invitation. */
function verifiedEmail(decoded) {
  const email = normalizeEmail(decoded.email);
  if (!email || decoded.email_verified !== true) {
    throw new HttpError(403, 'unverified-email');
  }
  return email;
}

function normalizeEmail(value) {
  return typeof value === 'string' && value.trim() !== '' ? value.trim().toLowerCase() : null;
}

/** An absent teamId means every assignment of the caller's email. */
function parseTeamId(body) {
  const raw = body ? body.teamId : undefined;
  if (raw === undefined || raw === null) {
    return null;
  }
  if (
    typeof raw !== 'string' ||
    raw.trim() === '' ||
    raw.length > MAX_TEAM_ID_LENGTH ||
    raw.includes('/') ||
    /^\.\.?$/.test(raw) ||
    /^__.*__$/.test(raw)
  ) {
    throw new HttpError(400, 'invalid-argument');
  }
  return raw;
}

/** Name for the membership: from the token, else from the auth record. */
async function resolveProfile(decoded, email, getUser) {
  let name = nonBlank(decoded.name);
  if (!name) {
    try {
      const record = await getUser(decoded.uid);
      name = nonBlank(record && record.displayName);
    } catch (error) {
      // Treated as a missing profile below.
    }
  }
  if (!name) {
    throw new HttpError(400, 'missing-profile');
  }
  return { name: name.trim().slice(0, MAX_NAME_LENGTH), email };
}

function nonBlank(value) {
  return typeof value === 'string' && value.trim() !== '' ? value : null;
}

/**
 * Teams whose pending assignment belongs to this email. With a teamId only that
 * assignment is read; otherwise the query covers the address as the token gives
 * it and in lower case, and the match is made on the normalized value. An address
 * stored with other capitals is only found through its teamId.
 */
async function findAssignedTeamIds(db, email, tokenEmail, teamId) {
  const collection = db.collection(ASSIGNMENTS_COLLECTION);
  if (teamId) {
    const snapshot = await collection.doc(teamId).get();
    return snapshot.exists && normalizeEmail(snapshot.data().email) === email ? [teamId] : [];
  }
  const snapshot = await collection.where('email', 'in', [...new Set([tokenEmail, email])]).get();
  return snapshot.docs
    .filter((doc) => normalizeEmail(doc.data().email) === email)
    .map((doc) => doc.id);
}

async function isCoachOf(db, uid, teamId) {
  const snapshot = await db.collection('teams').doc(teamId).get();
  return snapshot.exists && snapshot.data().assignedCoachId === uid;
}

function hasCoach(teamData) {
  const coachId = teamData.assignedCoachId;
  return coachId !== undefined && coachId !== null && coachId !== '';
}

/**
 * Resolve one assignment. Everything is read again inside the transaction, so a
 * change made since the lookup (assignment removed, coach assigned, team archived)
 * is respected. Returns true when the team ends up coached by the caller.
 */
async function acceptInTransaction(db, uid, profile, teamId, explicit) {
  const assignmentRef = db.collection(ASSIGNMENTS_COLLECTION).doc(teamId);
  const teamRef = db.collection('teams').doc(teamId);

  return db.runTransaction(async (tx) => {
    const assignmentSnapshot = await tx.get(assignmentRef);
    if (!assignmentSnapshot.exists) return false;
    const assignment = assignmentSnapshot.data();
    if (normalizeEmail(assignment.email) !== profile.email) return false;

    const teamSnapshot = await tx.get(teamRef);
    if (!teamSnapshot.exists) return false;
    const teamData = teamSnapshot.data();
    if (teamData.archived === true) return false;
    if (!assignment.clubId || teamData.clubId !== assignment.clubId) return false;

    if (hasCoach(teamData) && teamData.assignedCoachId !== uid) return false;

    const memberId = `${uid}_${assignment.clubId}`;
    const memberRef = db.collection('clubMembers').doc(memberId);
    const memberSnapshot = await tx.get(memberRef);

    if (!memberSnapshot.exists && !explicit) {
      // The membership in this club is missing, so any membership found is of another club.
      const otherMemberships = await tx.get(
        db.collection('clubMembers').where('userId', '==', uid).limit(1),
      );
      if (!otherMemberships.empty) return false;
    }

    // Also when the team is already theirs: the membership may still be missing.
    tx.update(teamRef, { assignedCoachId: uid, pendingCoachEmail: null });

    if (memberSnapshot.exists) {
      const roles = memberSnapshot.data().roles;
      const existing = Array.isArray(roles) ? roles : [];
      if (!existing.includes(ROLE_COACH)) {
        tx.update(memberRef, { roles: [...existing, ROLE_COACH] });
      }
    } else {
      // No id field: the apps read the document id instead.
      tx.set(memberRef, {
        userId: uid,
        name: profile.name,
        email: profile.email,
        clubId: assignment.clubId,
        roles: [ROLE_COACH],
      });
    }

    tx.delete(assignmentRef);
    return true;
  });
}

module.exports = {
  createAcceptCoachInvitationHandler,
  ASSIGNMENTS_COLLECTION,
};
