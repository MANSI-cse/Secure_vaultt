const crypto = require('crypto');

const ALGORITHM = 'aes-256-cbc';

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

  const iv = crypto.randomBytes(16);
  const cipher = crypto.createCipheriv(ALGORITHM, getKey(), iv);
  const encrypted = Buffer.concat([cipher.update(text, 'utf8'), cipher.final()]);
  return `${iv.toString('hex')}:${encrypted.toString('hex')}`;
}

function decryptText(payload) {
  if (typeof payload !== 'string') {
    throw new TypeError('Encrypted data must be a string');
  }
  const parts = payload.split(':');
  if (parts.length !== 2 || !/^[0-9a-f]{32}$/i.test(parts[0]) ||
      !/^(?:[0-9a-f]{32})+$/i.test(parts[1])) {
    throw new Error('Encrypted data must contain a 16-byte IV and valid ciphertext');
  }

  const decipher = crypto.createDecipheriv(
    ALGORITHM,
    getKey(),
    Buffer.from(parts[0], 'hex'),
  );
  return Buffer.concat([
    decipher.update(parts[1], 'hex'),
    decipher.final(),
  ]).toString('utf8');
}

module.exports = { encryptText, decryptText };
