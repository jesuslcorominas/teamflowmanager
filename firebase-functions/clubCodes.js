/**
 * HTTP entry points for creating a club and renewing its invitation code. The logic and
 * its documentation live in clubCodesCore.js; this file only wires the Admin SDK.
 */

const { onRequest } = require('firebase-functions/v2/https');
const admin = require('firebase-admin');
const {
  createCreateClubHandler,
  createRegenerateInvitationCodeHandler,
} = require('./clubCodesCore');

// Resolved per request: index.js initializes the Admin app before loading this module.
const deps = {
  getDb: () => admin.firestore(),
  // checkRevoked: a deleted, disabled or signed-out account cannot act with a token still alive.
  verifyIdToken: (token) => admin.auth().verifyIdToken(token, true),
  getUser: (uid) => admin.auth().getUser(uid),
};

const options = { timeoutSeconds: 30, maxInstances: 10 };

exports.createClub = onRequest(options, createCreateClubHandler(deps));
exports.regenerateInvitationCode = onRequest(options, createRegenerateInvitationCodeHandler(deps));
