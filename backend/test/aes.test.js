const assert = require('node:assert/strict');
const crypto = require('node:crypto');
const test = require('node:test');

process.env.AES_SECRET = crypto.randomBytes(16).toString('hex');
const { decryptText, encryptText } = require('../utils/aes');

test('AES encrypt/decrypt round trip preserves UTF-8 text', () => {
  const text = 'SecureVault test — café';
  const encrypted = encryptText(text);

  assert.match(encrypted, /^[0-9a-f]{32}:(?:[0-9a-f]{32})+$/i);
  assert.equal(decryptText(encrypted), text);
  assert.notEqual(encryptText(text), encrypted);
});

test('AES decryption rejects malformed payloads', () => {
  assert.throws(() => decryptText('not-an-iv:ciphertext'), /16-byte IV/);
});
