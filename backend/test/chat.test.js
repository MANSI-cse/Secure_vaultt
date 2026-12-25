const assert = require('node:assert/strict');
const crypto = require('node:crypto');
const express = require('express');
const http = require('node:http');
const { after, before, test } = require('node:test');
const jwt = require('jsonwebtoken');
const mongoose = require('mongoose');
const { MongoMemoryServer } = require('mongodb-memory-server');
const Conversation = require('../models/Conversation');
const Message = require('../models/Message');
const User = require('../models/User');

process.env.JWT_SECRET = crypto.randomBytes(32).toString('hex');
let mongoServer;
let server;
let baseUrl;
let firstUser;
let secondUser;
let outsider;
let conversation;
let firstPublicKey;
let secondPublicKey;

before(async () => {
  mongoServer = await MongoMemoryServer.create();
  await mongoose.connect(mongoServer.getUri());

  firstPublicKey = crypto.generateKeyPairSync('ec', { namedCurve: 'prime256v1' }).publicKey.export({ format: 'jwk' });
  secondPublicKey = crypto.generateKeyPairSync('ec', { namedCurve: 'prime256v1' }).publicKey.export({ format: 'jwk' });
  firstUser = await User.create({ email: 'first@example.test', password: 'first password' });
  secondUser = await User.create({
    email: 'second@example.test',
    password: 'second password',
    publicKey: secondPublicKey,
  });
  outsider = await User.create({ email: 'outsider@example.test', password: 'outsider password' });
  const participants = [firstUser._id, secondUser._id]
    .sort((left, right) => left.toString().localeCompare(right.toString()));
  conversation = await Conversation.create({
    participants,
    participantKey: participants.map((participant) => participant.toString()).join(':'),
  });
  await Message.create({
    conversationId: conversation._id,
    senderId: firstUser._id,
    encryptedPayload: { version: 1, iv: 'AAAAAAAAAAAAAAAA', ciphertext: 'AAAAAAAAAAAAAAAAAAAAAA==' },
  });

  const app = express();
  app.use(express.json());
  app.use('/api/chat', require('../routes/chat').router);
  server = http.createServer(app);
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  baseUrl = `http://127.0.0.1:${server.address().port}/api/chat`;
});

after(async () => {
  if (server) await new Promise((resolve, reject) => {
    server.close((error) => error ? reject(error) : resolve());
  });
  await mongoose.disconnect();
  await mongoServer.stop();
});

function tokenFor(user) {
  return jwt.sign({ id: user._id.toString() }, process.env.JWT_SECRET, { expiresIn: '1h' });
}

function get(path, user) {
  return fetch(`${baseUrl}${path}`, {
    headers: { Authorization: `Bearer ${tokenFor(user)}` },
  });
}

function post(path, user, body) {
  return fetch(`${baseUrl}${path}`, {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${tokenFor(user)}`,
      'Content-Type': 'application/json',
    },
    body: JSON.stringify(body),
  });
}

test('only conversation participants can read its messages', async () => {
  const allowed = await get(`/conversations/${conversation._id}/messages`, firstUser);
  assert.equal(allowed.status, 200);
  assert.equal((await allowed.json()).messages.length, 1);

  const denied = await get(`/conversations/${conversation._id}/messages`, outsider);
  assert.equal(denied.status, 404);

  const malformed = await get('/conversations/not-an-id/messages', firstUser);
  assert.equal(malformed.status, 404);
});

test('conversation creation requires another registered user with a published key', async () => {
  const self = await post('/conversations', firstUser, { email: firstUser.email });
  assert.equal(self.status, 404);

  const noKey = await post('/conversations', firstUser, { email: outsider.email });
  assert.equal(noKey.status, 409);

  const created = await post('/conversations', firstUser, { email: secondUser.email });
  assert.equal(created.status, 200);
  const result = await created.json();
  assert.equal(result.conversation.id, conversation._id.toString());
  assert.equal(result.conversation.participant.email, secondUser.email);
});

test('chat key endpoint accepts public keys and rejects private keys', async () => {
  const publishKey = await fetch(`${baseUrl}/keys`, {
    method: 'PUT',
    headers: {
      Authorization: `Bearer ${tokenFor(firstUser)}`,
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({ publicKey: firstPublicKey }),
  });
  assert.equal(publishKey.status, 200);

  const privateKey = crypto.generateKeyPairSync('ec', { namedCurve: 'prime256v1' }).privateKey.export({ format: 'jwk' });
  const response = await fetch(`${baseUrl}/keys`, {
    method: 'PUT',
    headers: {
      Authorization: `Bearer ${tokenFor(firstUser)}`,
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({
      publicKey: privateKey,
    }),
  });
  assert.equal(response.status, 400);
});
