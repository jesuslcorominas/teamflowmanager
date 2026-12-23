/**
 * HTTP entry point for joining a club with its invitation code. The logic and
 * its documentation live in joinClubCore.js; this file only wires the Admin SDK.
 */

const { onRequest } = require('firebase-functions/v2/https');
const admin = require('firebase-admin');
const { createJoinClubHandler } = require('./joinClubCore');

// Resolved per request: index.js initializes the Admin app before loading this module.
const handler = createJoinClubHandler({
  getDb: () => admin.firestore(),
  // checkRevoked: a deleted, disabled or signed-out account cannot join with a token still alive.
  verifyIdToken: (token) => admin.auth().verifyIdToken(token, true),
  getUser: (uid) => admin.auth().getUser(uid),
});

exports.joinClub = onRequest({ timeoutSeconds: 30, maxInstances: 10 }, handler);
