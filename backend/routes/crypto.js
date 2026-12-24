const express = require('express');
const router = express.Router();
const crypto = require('crypto');
const QRCode = require('qrcode');
const { protect } = require('../middleware/authMiddleware');
const { addSecureLog } = require('../utils/blockchain');

const ALGORITHM = 'aes-256-cbc';
const aesSecret = process.env.AES_SECRET;
if (!aesSecret || Buffer.byteLength(aesSecret, 'utf8') !== 32) {
  throw new Error('AES_SECRET must be exactly 32 characters');
}
const SECRET_KEY = Buffer.from(aesSecret, 'utf8');

router.post('/encrypt', protect, async (req, res) => {
  try {
    const { text } = req.body;
    const iv = crypto.randomBytes(16);
    const cipher = crypto.createCipheriv(ALGORITHM, SECRET_KEY, iv);
    let encrypted = cipher.update(text, 'utf8', 'hex');
    encrypted += cipher.final('hex');

    const result = `${iv.toString('hex')}:${encrypted}`;
    const qrCode = await QRCode.toDataURL(result);

    await addSecureLog({ userId: req.user._id, action: 'ENCRYPTION', details: 'Text encrypted manually', ipAddress: req.ip });
    res.status(200).json({ success: true, encryptedData: result, qrCode });
  } catch (err) {
    console.error('Encryption Controller Error:', err);
    res.status(500).json({ success: false, msg: 'Encryption failed: ' + err.message });
  }
});

router.post('/decrypt', protect, async (req, res) => {
  try {
    const { encryptedData } = req.body;
    const [ivHex, encryptedHex] = encryptedData.split(':');
    if (!ivHex || !encryptedHex) return res.status(400).json({ success: false, msg: 'Invalid payload' });

    const iv = Buffer.from(ivHex, 'hex');
    const decipher = crypto.createDecipheriv(ALGORITHM, SECRET_KEY, iv);
    let decrypted = decipher.update(encryptedHex, 'hex', 'utf8');
    decrypted += decipher.final('utf8');

    await addSecureLog({ userId: req.user._id, action: 'DECRYPTION', details: 'Text decrypted manually', ipAddress: req.ip });
    res.status(200).json({ success: true, decryptedData: decrypted });
  } catch (err) {
    console.error('Decryption Controller Error:', err);
    res.status(400).json({ success: false, msg: 'Decryption failed. Hint: Session may have expired or data is malformed.' });
  }
});

module.exports = router;
