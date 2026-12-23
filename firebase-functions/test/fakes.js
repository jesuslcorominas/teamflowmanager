/**
 * In-memory doubles for the subset of the Admin SDK the notification logic uses.
 */

class FakeDb {
  constructor(data = {}) {
    // { collection: { docId: data } }
    this.data = JSON.parse(JSON.stringify(data));
    this.deleted = [];
  }

  collection(name) {
    const db = this;
    const store = () => {
      db.data[name] = db.data[name] || {};
      return db.data[name];
    };
    const docRef = (id) => ({
      id,
      get: async () => {
        const value = store()[id];
        return { exists: value !== undefined, id, data: () => value };
      },
      delete: async () => {
        delete store()[id];
        db.deleted.push(`${name}/${id}`);
      },
    });
    return {
      doc: docRef,
      where: (field, op, value) => {
        if (op !== '==') throw new Error(`Unsupported operator ${op}`);
        return {
          get: async () => ({
            docs: Object.entries(store())
              .filter(([, doc]) => doc[field] === value)
              .map(([id, doc]) => ({ id, ref: docRef(id), data: () => doc })),
          }),
        };
      },
    };
  }
}

class FakeMessaging {
  constructor({ failures = {} } = {}) {
    // failures: { token: errorCode }
    this.failures = failures;
    this.sent = [];
    this.unsubscribed = [];
  }

  async sendEach(messages) {
    this.sent.push(...messages);
    const responses = messages.map((message) => {
      const code = this.failures[message.token];
      return code ? { success: false, error: { code } } : { success: true, messageId: 'id' };
    });
    return {
      responses,
      successCount: responses.filter((r) => r.success).length,
      failureCount: responses.filter((r) => !r.success).length,
    };
  }

  async unsubscribeFromTopic(token, topic) {
    this.unsubscribed.push({ token, topic });
    return { successCount: 1, failureCount: 0, errors: [] };
  }
}

// Accepts "token-<uid>" and resolves it to <uid>; anything else is rejected.
async function fakeVerifyIdToken(token) {
  if (!token.startsWith('token-')) {
    throw new Error('invalid token');
  }
  return { uid: token.slice('token-'.length) };
}

function fakeRequest({ method = 'POST', authorization, body } = {}) {
  return {
    method,
    body,
    get: (header) => (header.toLowerCase() === 'authorization' ? authorization : undefined),
  };
}

function fakeResponse() {
  const res = { statusCode: undefined, body: undefined, headers: {} };
  res.set = (key, value) => {
    res.headers[key] = value;
    return res;
  };
  res.status = (code) => {
    res.statusCode = code;
    return res;
  };
  res.json = (body) => {
    res.body = body;
    return res;
  };
  res.send = (body) => {
    res.body = body;
    return res;
  };
  return res;
}

module.exports = { FakeDb, FakeMessaging, fakeVerifyIdToken, fakeRequest, fakeResponse };
