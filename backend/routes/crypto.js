const express = require('express');
const router = express.Router();
const QRCode = require('qrcode');
const { protect } = require('../middleware/authMiddleware');
const { addSecureLog } = require('../utils/blockchain');
const { encryptText, decryptText } = require('../utils/aes');

router.post('/encrypt', protect, async (req, res) => {
  try {
    const { text } = req.body;
    const result = encryptText(text);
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
    const decrypted = decryptText(encryptedData);

    await addSecureLog({ userId: req.user._id, action: 'DECRYPTION', details: 'Text decrypted manually', ipAddress: req.ip });
    res.status(200).json({ success: true, decryptedData: decrypted });
  } catch (err) {
    console.error('Decryption Controller Error:', err);
    res.status(400).json({ success: false, msg: 'Decryption failed. Hint: Session may have expired or data is malformed.' });
  }
});

module.exports = router;
