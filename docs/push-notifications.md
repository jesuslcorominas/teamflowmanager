# Push Notifications — FCM Infrastructure

This document describes the Firebase Cloud Messaging (FCM) push notification infrastructure implemented for TeamFlowManager.

## Architecture

```
App (use case) → NotificationRequest (event + team, club or match id)
    ↓ POST notifyClubMember, Authorization: Bearer <Firebase ID token>
Cloud Function (Admin SDK)
    ├── verifies the caller and checks they may send this event
    ├── resolves the recipient and their fcmTokens
    └── builds the text from a server template and sends it
        ↓
TeamFlowFirebaseMessagingService (Android) / AppDelegate (iOS)
    ↓ shows the notification
```

The app never reads another user's tokens and never chooses the recipient: it names the
event and its context, and the server decides who receives it.

| Event | Sent by | Body sent by the app | Recipient |
|---|---|---|---|
| `ASSIGNED_AS_COACH` | A president of the team's club | `teamId` | The team's assigned coach (skipped if it is the caller) |
| `USER_WAITING_FOR_ASSIGNMENT` | A member of the club | `clubId` | The club owner |
| `MATCH_START` / `MATCH_END` / `GOAL` | The team's assigned coach | `matchId` + goals (0-99), minute (`12` or `45+2`), scorer flag | The owner of the team's club |

Team and opponent names come from Firestore, not from the request. Match notifications are
only sent when the president's notification preferences allow them (checked in the app).

## Permission and Token Lifecycle

### Login flow

```
1. User logs in successfully
2. Check IsNotificationPermissionGrantedUseCase
   ├── Granted → SyncFcmTokenUseCase(userId, platform, clubFirestoreId)
   └── Not granted → emit UiEvent.RequestNotificationPermission
                         └── UI shows system dialog
                               ├── Granted → SyncFcmTokenUseCase(...)
                               └── Denied  → no token saved, no subscription
```

### SyncFcmTokenUseCase internals

```
1. Get FCM token from device
2. If token is empty → return (Firebase not ready yet)
3. POST claimDeviceToken {token}: the server deletes the docs of other users with this token
   and unsubscribes it from their topics. Best effort: a failure is ignored and retried on the
   next sync.
4. Save new doc: {userId, token, platform, topic}
5. If clubFirestoreId != null → subscribeToTopic("club_{clubFirestoreId}")
```

Steps 3–4 always run, regardless of whether the user was granted permission — the
caller (LoginViewModel) decides whether to invoke the use case based on the permission check.

### Logout flow

```
DeleteFcmTokenUseCase:
1. Get FCM token
2. If empty → return
3. Read stored topic from Firestore doc
4. If topic exists → unsubscribeFromRawTopic(topic)
5. Delete Firestore doc
```

### Shared device scenario

```
User A (permission granted):
  Login  → doc {userA, token, platform, topic:"club_A"} + subscribed to club_A
  Logout → unsubscribe club_A + delete doc

User B on same device (permission denied):
  Login  → no doc created, no subscription

User A re-logs in → no leftover B doc to clean → saves A doc + subscribes to club_A ✓

---

No-logout scenario:
User A logged in → doc {userA, token, topic:"club_A"}
User B logs in (with permission) →
  claimDeviceToken removes A's doc and unsubscribes club_A → saves B doc ✓
User A re-logs in →
  No B doc found (B did not create one if denied) → saves A doc + subscribes ✓
```

## Layers

| Layer | Class | Responsibility |
|---|---|---|
| Domain | `SyncFcmTokenUseCase` | Save device FCM token + subscribe to club topic |
| Domain | `DeleteFcmTokenUseCase` | Unsubscribe + remove FCM token on sign-out |
| Domain | `IsNotificationPermissionGrantedUseCase` | Check if POST_NOTIFICATIONS is granted |
| Domain | `SubscribeToClubNotificationsUseCase` | Subscribe to club topic (standalone) |
| Domain | `UnsubscribeFromClubNotificationsUseCase` | Unsubscribe from club topic (standalone) |
| UseCase | `SyncFcmTokenUseCaseImpl` | Claim device (server) + save + subscribe |
| UseCase | `Notify*UseCaseImpl` | Build the `NotificationRequest` of each event |
| Data (common) | `NotificationFunctionsDataSourceImpl` | Calls `notifyClubMember` and `claimDeviceToken` with the ID token |
| UseCase (Android) | `DeleteFcmTokenUseCaseImpl` | Read topic → unsubscribe → delete |
| UseCase (Android) | `IsNotificationPermissionGrantedUseCaseImpl` | Delegates to repository |
| Data (Android) | `FcmTokenProviderDataSourceImpl` | Gets token via `FirebaseMessaging.getInstance().token.await()` |
| Data (Android) | `FcmTokenFirestoreDataSourceImpl` | CRUD on `fcmTokens` collection |
| Data (Android) | `FcmNotificationTopicDataSourceImpl` | Calls `FirebaseMessaging.subscribeToTopic` / `unsubscribeFromTopic` |
| Data (Android) | `NotificationPermissionDataSourceImpl` | `ContextCompat.checkSelfPermission(POST_NOTIFICATIONS)`. API < 33 always true. |
| Data (iOS) | `IosFcmTokenDataSourceImpl` | No-op stub |
| Data (iOS) | `IosFcmTokenProviderDataSourceImpl` | No-op stub — returns empty string |
| Data (iOS) | `IosNotificationTopicDataSourceImpl` | No-op stub |
| Data (iOS) | `IosNotificationPermissionDataSourceImpl` | Always returns `false` (APNs not configured) |
| App (Android) | `TeamFlowFirebaseMessagingService` | Extends `FirebaseMessagingService`, shows notifications via `NotificationChannel` |

## Firestore Schema

### Collection: `fcmTokens`

Document ID: `{userId}_{last16charsOfToken}`

```json
{
  "userId": "uid123",
  "token": "fcm_token_string",
  "platform": "android",
  "topic": "club_abc123",
  "updatedAt": 1711234567890
}
```

**`topic`** is nullable. Documents created before this field was added will have `null`.

### Firestore Index Required

Collection: `fcmTokens`
Fields: `token` (Ascending)

This index is used by `claimDeviceToken` (Admin SDK) to find the docs of a device token.
Create it in Firebase Console → Firestore → Indexes → Single field, or via `firestore.indexes.json`.

### Access

The app only creates, reads and deletes its own documents (`{userId}_...`). Reading the tokens
of a recipient and removing other users' documents happens in the Cloud Functions, with the
Admin SDK.

### FCM Topics

Topic name pattern: `club_{clubFirestoreId}`

Example: `club_abc123` for the club with Firestore ID `abc123`.

## Android Notification Channel

Channel ID: `push_notifications_channel`
Channel name: "Notificaciones"
Importance: `IMPORTANCE_DEFAULT`

The channel is created lazily in `TeamFlowFirebaseMessagingService.onMessageReceived`.

## When to call SyncFcmTokenUseCase

Currently called in `LoginViewModel.handlePostLogin` with `clubFirestoreId = null` (token saved
without topic subscription at login time).

**TODO**: Re-call `SyncFcmTokenUseCase` with the actual `clubFirestoreId` when:
- User joins a club (`JoinClubByCodeUseCase` success)
- User is assigned to a club
- User's club assignment is loaded on app startup (SplashViewModel)

This ensures the club topic subscription is always up to date after a club change.

## Activation Steps (DEV project)

The following was configured on the DEV Firebase project (`teamflow-manager-dev`):

1. **FCM enabled** — Firebase Cloud Messaging is enabled by default on any Firebase project.
2. **Firestore rules** — add the `fcmTokens` rules above to `firestore.rules`
3. **Firestore index** — create index on `fcmTokens.token` (Ascending)
4. **Android manifest** — `TeamFlowFirebaseMessagingService` registered with `MESSAGING_EVENT` intent-filter
5. **`google-services.json`** — already present for DEV flavor

## iOS — Current Status

iOS APNs integration is **not yet implemented**. All iOS datasources are no-op stubs and
`IosNotificationPermissionDataSourceImpl` returns `false`.

Requirements to activate on iOS:
- Apple Developer account with APNs key or certificate
- Upload APNs key to Firebase Console → Project Settings → Cloud Messaging → Apple app configuration
- Add `firebase-messaging` pod in `iosApp/Podfile`
- Request notification authorization (`UNUserNotificationCenter.requestAuthorization`)
- Register for remote notifications and forward token to FCM
- Replace iOS stub implementations with real ones

## PROD Project

When ready to activate in PROD:
1. Deploy Firestore rules and indexes to prod project
2. Deploy Cloud Functions (see below) to `teamflow-manager-prod`
3. Ensure `google-services.json` (prod flavor) points to the prod project

## Cloud Functions

Code in `firebase-functions/notifications.js` (HTTP wrappers) and `notificationsCore.js`
(logic, tested with `npm test` in `firebase-functions/`, no Firebase project needed). Both are
2nd generation HTTP functions that require `Authorization: Bearer <Firebase ID token>`.

- **`notifyClubMember`** — body `{type, teamId | clubId | matchId, ...}`; answers `{sent}`.
  401 without a valid token, 400 for an invalid body, 403 if the caller may not send that
  event, 404 if the team, club or match does not exist. Token documents FCM reports as no
  longer registered are deleted.
- **`claimDeviceToken`** — body `{token}`; answers `{released}`.

Templates (Spanish text, home team first) live in `notificationTemplates.js`. The older
`sendNotification` function stays deployed for app versions that still call it.

Deployment (never automatic, dev first):
```bash
firebase deploy --only functions:notifyClubMember,functions:claimDeviceToken --project teamflow-manager-dev
firebase deploy --only functions:notifyClubMember,functions:claimDeviceToken --project teamflow-manager-897a3
```

## Known Risks

- **Race condition on shared device**: if A and B log in simultaneously on the same device,
  each claim may run before the other's doc exists. Impact: transient duplicate subscription
  until the next sync. Low probability.
- **Claim failure**: if `claimDeviceToken` cannot be reached, the previous user's doc stays until
  the next successful sync; the current user's token is saved anyway.
- **Token empty on first login**: Firebase may take time to generate a token. If `getToken()`
  returns empty, the use case returns early. Subscription is deferred to next login or explicit
  re-sync call.
- **`topic` field absent on legacy docs**: documents created before this field was added will
  have `null` topic. `DeleteFcmTokenUseCaseImpl` handles `null` gracefully (skips unsubscribe).
