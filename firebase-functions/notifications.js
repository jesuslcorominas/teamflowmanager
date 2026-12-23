/**
 * Notification functions for Team Flow Manager (2nd generation).
 *
 * POST /notifyClubMember
 * Header: Authorization: Bearer <firebase id token>
 * Body: { type, teamId | clubId | matchId, ...bounded match numbers }
 * Response: { sent: <number of devices reached> }
 *
 * POST /claimDeviceToken
 * Header: Authorization: Bearer <firebase id token>
 * Body: { token: <this device's FCM token> }
 * Response: { released: <documents of other users removed> }
 *
 * The logic lives in notificationsCore.js; this file only binds it to the
 * Admin SDK.
 */

const { onRequest } = require('firebase-functions/v2/https');
const admin = require('firebase-admin');
const core = require('./notificationsCore');

function deps() {
  return {
    db: admin.firestore(),
    messaging: admin.messaging(),
    verifyIdToken: (token) => admin.auth().verifyIdToken(token),
  };
}

exports.notifyClubMember = onRequest({ timeoutSeconds: 30, maxInstances: 10 }, (req, res) =>
  core.handleNotifyClubMember(req, res, deps()),
);

exports.claimDeviceToken = onRequest({ timeoutSeconds: 30, maxInstances: 10 }, (req, res) =>
  core.handleClaimDeviceToken(req, res, deps()),
);
