'use strict';

const { describe, it, before, beforeEach, after } = require('node:test');
const {
  collection, deleteDoc, doc, getDoc, getDocs, query, setDoc, where,
} = require('firebase/firestore');
const { createEnv, seed, dbAs, assertFails, assertSucceeds } = require('./helpers');

// Document id as the app builds it: <uid>_<last 16 characters of the device token>.
function tokenId(uid, token) {
  return `${uid}_${token.slice(-16)}`;
}

// Same fields the app writes (AndroidFcmDataSourceImpl / FcmTokenFirestoreModel).
function tokenDoc(uid, token, topic = 'club_club1') {
  return { userId: uid, token, platform: 'android', topic, updatedAt: 1760000000000 };
}

const ALICE = 'aliceUid0000000000000000000a';
const BOB = 'bobUid000000000000000000000b';
const SHARED_TOKEN = 'device-token-shared-0123456789abcdef';
// FCM tokens may carry '_' anywhere, also in the last 16 characters.
const ALICE_TOKEN = 'device-token-alice-fedc_ba98:76543_10';

const aliceShared = `fcmTokens/${tokenId(ALICE, SHARED_TOKEN)}`;
const bobShared = `fcmTokens/${tokenId(BOB, SHARED_TOKEN)}`;
const aliceOwn = `fcmTokens/${tokenId(ALICE, ALICE_TOKEN)}`;

describe('fcmTokens', () => {
  let env;
  before(async () => { env = await createEnv(); });
  beforeEach(async () => {
    await env.clearFirestore();
    await seed(env, {
      [aliceShared]: tokenDoc(ALICE, SHARED_TOKEN),
      [bobShared]: tokenDoc(BOB, SHARED_TOKEN),
    });
  });
  after(async () => { await env.cleanup(); });

  describe('own documents', () => {
    it('the owner reads their document', async () => {
      await assertSucceeds(getDoc(doc(dbAs(env, ALICE), aliceShared)));
    });

    it('the owner reads their document id when it does not exist', async () => {
      await assertSucceeds(getDoc(doc(dbAs(env, ALICE), aliceOwn)));
    });

    it('the owner creates, overwrites and deletes their document', async () => {
      const ref = doc(dbAs(env, ALICE), aliceOwn);
      await assertSucceeds(setDoc(ref, tokenDoc(ALICE, ALICE_TOKEN)));
      await assertSucceeds(setDoc(ref, tokenDoc(ALICE, ALICE_TOKEN, null)));
      await assertSucceeds(deleteDoc(ref));
    });

    it('the owner deletes a document id that does not exist', async () => {
      await assertSucceeds(deleteDoc(doc(dbAs(env, ALICE), aliceOwn)));
    });

    it('the owner lists their documents by userId', async () => {
      const db = dbAs(env, ALICE);
      await assertSucceeds(getDocs(query(collection(db, 'fcmTokens'), where('userId', '==', ALICE))));
    });
  });

  describe('documents of other users', () => {
    it('a user only reads their own document', async () => {
      await assertFails(getDoc(doc(dbAs(env, ALICE), bobShared)));
    });

    it('a user only overwrites their own document', async () => {
      await assertFails(setDoc(doc(dbAs(env, ALICE), bobShared), tokenDoc(BOB, SHARED_TOKEN)));
      await assertFails(setDoc(doc(dbAs(env, ALICE), bobShared), tokenDoc(ALICE, SHARED_TOKEN)));
    });

    it('a user only deletes their own document', async () => {
      await assertFails(deleteDoc(doc(dbAs(env, ALICE), bobShared)));
    });

    it('a user lists only by their own userId', async () => {
      const db = dbAs(env, ALICE);
      await assertFails(getDocs(query(collection(db, 'fcmTokens'), where('userId', '==', BOB))));
    });

    it('a user cannot list documents by device token', async () => {
      const db = dbAs(env, ALICE);
      await assertFails(getDocs(query(collection(db, 'fcmTokens'), where('token', '==', SHARED_TOKEN))));
    });

    it('a user cannot list the whole collection', async () => {
      await assertFails(getDocs(collection(dbAs(env, ALICE), 'fcmTokens')));
    });
  });

  describe('document id and owner', () => {
    it('the document id must start with the uid of the writer', async () => {
      const ref = doc(dbAs(env, ALICE), `fcmTokens/${tokenId(BOB, ALICE_TOKEN)}`);
      await assertFails(setDoc(ref, tokenDoc(ALICE, ALICE_TOKEN)));
    });

    it('the userId field must be the uid of the writer', async () => {
      await assertFails(setDoc(doc(dbAs(env, ALICE), aliceOwn), tokenDoc(BOB, ALICE_TOKEN)));
    });

    it('an existing document keeps the uid of its owner as userId', async () => {
      await assertFails(setDoc(doc(dbAs(env, ALICE), aliceShared), tokenDoc(BOB, SHARED_TOKEN)));
    });

    it('an id that only shares a prefix with the uid is not the owner', async () => {
      const ref = doc(dbAs(env, ALICE), `fcmTokens/${ALICE}x_${ALICE_TOKEN.slice(-16)}`);
      await assertFails(setDoc(ref, tokenDoc(ALICE, ALICE_TOKEN)));
      await assertFails(getDoc(ref));
    });
  });

  describe('document fields', () => {
    // A token shaped like the ones FCM issues: <instance id>:<base64url payload>.
    const FCM_TOKEN = `cXyZ0123abcd:APA91b${'Ab_9-'.repeat(28)}`;
    const ref = (db, token) => doc(db, `fcmTokens/${tokenId(ALICE, token)}`);

    it('accepts the document the app writes, with and without a club topic', async () => {
      const db = dbAs(env, ALICE);
      await assertSucceeds(setDoc(ref(db, FCM_TOKEN), tokenDoc(ALICE, FCM_TOKEN)));
      await assertSucceeds(setDoc(ref(db, FCM_TOKEN), tokenDoc(ALICE, FCM_TOKEN, null)));
    });

    it('accepts a document with only userId and token', async () => {
      await assertSucceeds(setDoc(ref(dbAs(env, ALICE), FCM_TOKEN), { userId: ALICE, token: FCM_TOKEN }));
    });

    it('accepts a token shorter than 16 characters with the whole token in the id', async () => {
      const shortToken = 'short_token';
      await assertSucceeds(setDoc(ref(dbAs(env, ALICE), shortToken), tokenDoc(ALICE, shortToken)));
    });

    it('accepts a token of exactly 16 characters with the whole token in the id', async () => {
      const db = dbAs(env, ALICE);
      const token16 = 'abcdefgh_ij:klmn';
      await assertSucceeds(setDoc(ref(db, token16), tokenDoc(ALICE, token16)));
      await assertFails(setDoc(doc(db, `fcmTokens/${ALICE}_${token16.slice(-15)}`), tokenDoc(ALICE, token16)));
    });

    it('accepts platform and topic at their maximum length', async () => {
      const db = dbAs(env, ALICE);
      const base = tokenDoc(ALICE, FCM_TOKEN);
      await assertSucceeds(setDoc(ref(db, FCM_TOKEN), { ...base, platform: 'p'.repeat(16) }));
      await assertSucceeds(setDoc(ref(db, FCM_TOKEN), { ...base, topic: `club_${'c'.repeat(135)}` }));
    });

    it('the document id must end with the last 16 characters of its token', async () => {
      const db = dbAs(env, ALICE);
      await assertFails(setDoc(doc(db, aliceOwn), tokenDoc(ALICE, FCM_TOKEN)));
      await assertFails(setDoc(doc(db, `fcmTokens/${ALICE}_${FCM_TOKEN.slice(-15)}`), tokenDoc(ALICE, FCM_TOKEN)));
    });

    it('rejects fields the app does not write', async () => {
      await assertFails(setDoc(ref(dbAs(env, ALICE), FCM_TOKEN), { ...tokenDoc(ALICE, FCM_TOKEN), extra: true }));
    });

    it('rejects a document without a token', async () => {
      const db = dbAs(env, ALICE);
      const { token, ...withoutToken } = tokenDoc(ALICE, FCM_TOKEN);
      await assertFails(setDoc(ref(db, FCM_TOKEN), withoutToken));
      await assertFails(setDoc(doc(db, `fcmTokens/${ALICE}_`), tokenDoc(ALICE, '')));
    });

    it('the token is a string of at most 4096 characters', async () => {
      const db = dbAs(env, ALICE);
      const longToken = 'a'.repeat(4097);
      await assertFails(setDoc(ref(db, longToken), tokenDoc(ALICE, longToken)));
      const maxToken = 'a'.repeat(4096);
      await assertSucceeds(setDoc(ref(db, maxToken), tokenDoc(ALICE, maxToken)));
      await assertFails(setDoc(doc(db, `fcmTokens/${ALICE}_1234567890123456`), {
        userId: ALICE, token: 1234567890123456,
      }));
    });

    it('platform, topic and updatedAt keep their types', async () => {
      const db = dbAs(env, ALICE);
      const base = tokenDoc(ALICE, FCM_TOKEN);
      await assertFails(setDoc(ref(db, FCM_TOKEN), { ...base, platform: 1 }));
      await assertFails(setDoc(ref(db, FCM_TOKEN), { ...base, platform: 'p'.repeat(17) }));
      await assertFails(setDoc(ref(db, FCM_TOKEN), { ...base, topic: 7 }));
      await assertFails(setDoc(ref(db, FCM_TOKEN), { ...base, topic: `club_${'c'.repeat(136)}` }));
      await assertFails(setDoc(ref(db, FCM_TOKEN), { ...base, updatedAt: '1760000000000' }));
      await assertFails(setDoc(ref(db, FCM_TOKEN), { ...base, updatedAt: true }));
    });

    it('accepts updatedAt stored as an integer or as a double', async () => {
      const db = dbAs(env, ALICE);
      const base = tokenDoc(ALICE, FCM_TOKEN);
      await assertSucceeds(setDoc(ref(db, FCM_TOKEN), { ...base, updatedAt: 1760000000000 }));
      await assertSucceeds(setDoc(ref(db, FCM_TOKEN), { ...base, updatedAt: 1760000000000.5 }));
    });

    it('an update keeps the document valid', async () => {
      const db = dbAs(env, ALICE);
      await assertSucceeds(setDoc(ref(db, FCM_TOKEN), tokenDoc(ALICE, FCM_TOKEN)));
      await assertFails(setDoc(ref(db, FCM_TOKEN), { ...tokenDoc(ALICE, FCM_TOKEN), extra: true }));
      await assertFails(setDoc(ref(db, FCM_TOKEN), tokenDoc(ALICE, `${FCM_TOKEN}x`)));
    });
  });

  describe('signed out', () => {
    it('reads and writes nothing', async () => {
      const db = env.unauthenticatedContext().firestore();
      await assertFails(getDoc(doc(db, aliceShared)));
      await assertFails(setDoc(doc(db, aliceOwn), tokenDoc(ALICE, ALICE_TOKEN)));
      await assertFails(deleteDoc(doc(db, aliceShared)));
      await assertFails(getDocs(query(collection(db, 'fcmTokens'), where('userId', '==', ALICE))));
    });
  });
});
