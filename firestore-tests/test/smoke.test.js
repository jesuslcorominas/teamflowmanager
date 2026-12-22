'use strict';

const { describe, it, before, after } = require('node:test');
const assert = require('node:assert/strict');
const { doc, getDoc } = require('firebase/firestore');
const { createEnv, dbAs, assertFails, assertSucceeds, PROJECT_ID } = require('./helpers');

describe('rules test environment', () => {
  let env;
  before(async () => { env = await createEnv(); });
  after(async () => { await env.cleanup(); });

  it('runs against a demo project on the local emulator', () => {
    assert.match(PROJECT_ID, /^demo-/);
    assert.ok(process.env.FIRESTORE_EMULATOR_HOST, 'FIRESTORE_EMULATOR_HOST must be set by the emulator');
  });

  it('lets a signed-in user read their own user document', async () => {
    await assertSucceeds(getDoc(doc(dbAs(env, 'alice'), 'users/alice')));
  });

  it('denies reading another user document', async () => {
    await assertFails(getDoc(doc(dbAs(env, 'alice'), 'users/bob')));
  });
});
