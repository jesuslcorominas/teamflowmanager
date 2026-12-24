# Clubs and invitation codes

How a club is created, how its invitation code is renewed and how a code takes a user into
its club. All three run on the server, in Cloud Functions that use the Admin SDK.

## Architecture

```
App (CreateClubUseCase / RegenerateInvitationCodeUseCase / JoinClubByCodeUseCase)
    ↓ POST createClub | regenerateInvitationCode | joinClub
    ↓ Authorization: Bearer <Firebase ID token>
Cloud Function (Admin SDK, one Firestore transaction per call)
    ├── clubs/{clubId}              the club; clubId picked by the server
    ├── clubMembers/{uid}_{clubId}  the creator as Presidente / the joiner as Coach or Staff
    └── invitationCodes/{code}      { clubId, createdAt, revokedAt? }: which club a code belongs to
```

| Function | Body | Who | Result |
|---|---|---|---|
| `createClub` | `{ name }` (1-100 characters) | Any signed-in user with name and email | `{ id, ownerId, name, invitationCode }` |
| `regenerateInvitationCode` | `{ clubId }` | The club owner | `{ invitationCode }` |
| `joinClub` | `{ invitationCode }` | Any signed-in user with name and email | `{ clubId, roles, linkedTeamId }` |

## Invitation codes

- 8 characters of `23456789ABCDEFGHJKLMNPQRSTUVWXYZ` (no `0`, `O`, `1`, `I` or `l`), drawn with
  `crypto.randomInt`.
- Each code has one document in `invitationCodes`, written in the same transaction as the club.
  A code already in the index, or already carried by a club, is never handed out again: the
  server draws another one (up to 5 times).
- Renewing a code replaces the club's `invitationCode` and marks the previous code revoked in
  the index. A revoked code never resolves, even if another club carries it in its field, and is
  never handed out again.
- `joinClub` resolves a code through the index and checks the club still carries it. A club
  created before the index existed is found by its `invitationCode` field when exactly one club
  carries that code, and gets its index document in the same transaction as the membership.
- Club and membership documents carry no `id` field: the Android models take the id from the
  document path (`@DocumentId`) and fail to map a document that stores one.
- Deleting an account that deletes a club revokes the club's codes.

## App

- `ClubFunctionsDataSourceImpl` (`data/remote/commonMain`, Ktor) calls `createClub` and
  `regenerateInvitationCode`; `ClubJoinDataSourceImpl` calls `joinClub`. Both are used on Android
  and iOS.
- `ClubFirestoreDataSourceImpl` only reads a club and edits its name and home ground.
- After creating the club, `CreateClubUseCase` links the user's team to it.

## Code

- `firebase-functions/clubCodesCore.js`: creation, renewal and the code index, with injected
  dependencies. `clubCodes.js` wires the Admin SDK.
- `firebase-functions/joinClubCore.js`: joining by code.
- Tests run with the Admin SDK against the local Firestore emulator:
  `firestore-tests/test/club-codes-function.test.js` and `join-club-function.test.js`.

## Deploying

The functions are not deployed by CI. Development first, then production:

```bash
firebase deploy --only functions:createClub,functions:regenerateInvitationCode,functions:joinClub,functions:deleteAccount --project teamflow-manager-dev
```

```bash
firebase deploy --only functions:createClub,functions:regenerateInvitationCode,functions:joinClub,functions:deleteAccount --project teamflow-manager-897a3
```

`joinClub` and `deleteAccount` are redeployed because they now use the code index.
