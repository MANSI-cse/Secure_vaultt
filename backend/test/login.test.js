const assert = require('node:assert/strict');
const crypto = require('node:crypto');
const express = require('express');
const http = require('node:http');
const { after, before, test } = require('node:test');
const jwt = require('jsonwebtoken');
const mongoose = require('mongoose');
const { MongoMemoryServer } = require('mongodb-memory-server');

process.env.JWT_SECRET = crypto.randomBytes(32).toString('hex');
process.env.JWT_EXPIRE = '1h';

let mongoServer;
let capturedOTP;
before(async () => {
  mongoServer = await MongoMemoryServer.create();
  await mongoose.connect(mongoServer.getUri());
});

after(async () => {
  await mongoose.disconnect();
  await mongoServer.stop();
});

require('../utils/email').sendOTP = async (_email, otp) => {
  capturedOTP = otp;
  return true;
};

const app = express();
app.use(express.json());
app.use('/api/auth', require('../routes/auth'));

test('registration, login and OTP verification issue an authenticated session', async (t) => {
  const server = http.createServer(app);
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  t.after(() => new Promise((resolve, reject) => {
    server.close((error) => error ? reject(error) : resolve());
  }));

  const baseUrl = `http://127.0.0.1:${server.address().port}/api/auth`;
  const email = `test-${crypto.randomUUID()}@example.test`;
  const password = 'correct test password';
  const post = (route, body) => fetch(`${baseUrl}/${route}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  });

  const registration = await post('register', { email, password });
  assert.equal(registration.status, 201);

  const rejected = await post('login', { email, password: 'wrong password' });
  assert.equal(rejected.status, 400);

  const login = await post('login', { email, password });
  assert.equal(login.status, 200);
  assert.equal(capturedOTP.length, 6);

  const incorrectOtp = capturedOTP === '000000' ? '000001' : '000000';
  for (let attempt = 0; attempt < 5; attempt += 1) {
    const invalidOtp = await post('verify-otp', { email, otp: incorrectOtp });
    assert.equal(invalidOtp.status, 400);
  }
  const lockedOtp = await post('verify-otp', { email, otp: capturedOTP });
  assert.equal(lockedOtp.status, 403);

  const secondLogin = await post('login', { email, password });
  assert.equal(secondLogin.status, 200);
  const verification = await post('verify-otp', { email, otp: capturedOTP });
  assert.equal(verification.status, 200);
  const result = await verification.json();
  assert.equal(jwt.verify(result.token, process.env.JWT_SECRET).id.length > 0, true);
  assert.equal(result.user.email, email);
  assert.ok(result.user.id);
  const replay = await post('verify-otp', { email, otp: capturedOTP });
  assert.equal(replay.status, 400);
});
