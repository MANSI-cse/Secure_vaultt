const assert = require('node:assert/strict');
const crypto = require('node:crypto');
const test = require('node:test');

process.env.AES_SECRET = crypto.randomBytes(16).toString('hex');
const { decryptText, encryptText } = require('../utils/aes');

test('AES encrypt/decrypt round trip preserves UTF-8 text', () => {
  const text = 'SecureVault test — café';
  const encrypted = encryptText(text);

  assert.match(encrypted, /^[0-9a-f]{24}:[0-9a-f]{32}:(?:[0-9a-f]{2})*$/i);
  assert.equal(decryptText(encrypted), text);
  assert.notEqual(encryptText(text), encrypted);
});

test('AES decryption rejects malformed payloads', () => {
  assert.throws(() => decryptText('not-an-iv:ciphertext'), /12-byte IV/);
});

test('AES-GCM decryption rejects modified ciphertext and authentication tags', () => {
  const [iv, tag, ciphertext] = encryptText('tamper check').split(':');
  const changedTag = `${tag[0] === '0' ? '1' : '0'}${tag.slice(1)}`;
  const changedCiphertext = `${ciphertext[0] === '0' ? '1' : '0'}${ciphertext.slice(1)}`;

  assert.throws(() => decryptText(`${iv}:${changedTag}:${ciphertext}`));
  assert.throws(() => decryptText(`${iv}:${tag}:${changedCiphertext}`));
  assert.equal(decryptText(encryptText('')), '');
});
