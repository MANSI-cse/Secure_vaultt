const crypto = require('crypto');

const ALGORITHM = 'aes-256-gcm';
const IV_LENGTH = 12;
const TAG_LENGTH = 16;

function getKey() {
  const secret = process.env.AES_SECRET;
  if (!secret || Buffer.byteLength(secret, 'utf8') !== 32) {
    throw new Error('AES_SECRET must be exactly 32 UTF-8 bytes');
  }
  return Buffer.from(secret, 'utf8');
}

function encryptText(text) {
  if (typeof text !== 'string') {
    throw new TypeError('Text to encrypt must be a string');
  }

  const iv = crypto.randomBytes(IV_LENGTH);
  const cipher = crypto.createCipheriv(ALGORITHM, getKey(), iv);
  const encrypted = Buffer.concat([cipher.update(text, 'utf8'), cipher.final()]);
  const tag = cipher.getAuthTag();
  return `${iv.toString('hex')}:${tag.toString('hex')}:${encrypted.toString('hex')}`;
}

function decryptText(payload) {
  if (typeof payload !== 'string') {
    throw new TypeError('Encrypted data must be a string');
  }
  const parts = payload.split(':');
  if (parts.length !== 3 || !/^[0-9a-f]{24}$/i.test(parts[0]) ||
      !/^[0-9a-f]{32}$/i.test(parts[1]) ||
      !/^(?:[0-9a-f]{2})*$/i.test(parts[2])) {
    throw new Error('Encrypted data must contain a 12-byte IV, 16-byte tag, and valid ciphertext');
  }

  const decipher = crypto.createDecipheriv(
    ALGORITHM,
    getKey(),
    Buffer.from(parts[0], 'hex'),
  );
  decipher.setAuthTag(Buffer.from(parts[1], 'hex'));
  return Buffer.concat([
    decipher.update(parts[2], 'hex'),
    decipher.final(),
  ]).toString('utf8');
}

module.exports = { encryptText, decryptText };
