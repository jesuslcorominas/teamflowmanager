/**
 * HTTP entry point for accepting a coach invitation to a team. The logic and its
 * documentation live in acceptCoachInvitationCore.js; this file only wires the Admin SDK.
 */

const { onRequest } = require('firebase-functions/v2/https');
const admin = require('firebase-admin');
const { createAcceptCoachInvitationHandler } = require('./acceptCoachInvitationCore');

// Resolved per request: index.js initializes the Admin app before loading this module.
const handler = createAcceptCoachInvitationHandler({
  getDb: () => admin.firestore(),
  // checkRevoked: a deleted, disabled or signed-out account cannot accept with a token still alive.
  verifyIdToken: (token) => admin.auth().verifyIdToken(token, true),
  getUser: (uid) => admin.auth().getUser(uid),
});

exports.acceptCoachInvitation = onRequest({ timeoutSeconds: 30, maxInstances: 10 }, handler);
