const fs = require('fs');
const express = require('express');
const multer = require('multer');
const path = require('path');
const crypto = require('crypto');
const { protect } = require('../middleware/authMiddleware');

const router = express.Router();
const uploadDirectory = path.join(__dirname, '..', 'uploads');
const storage = multer.diskStorage({
  destination: uploadDirectory,
  filename: (_req, file, callback) => {
    const basename = path.basename(file.originalname.replace(/\\/g, '/'));
    const sanitized = basename
      .replace(/[^\w.-]/g, '_')
      .replace(/^\.+/, '') || 'upload';
    callback(null, `${crypto.randomUUID()}-${sanitized}`);
  },
});
const upload = multer({
  storage,
  limits: { fileSize: 10 * 1024 * 1024, files: 1 },
});

async function hideMessageInImage(inputPath, message) {
  try {
    const { Jimp } = require('jimp');
    const image = await Jimp.read(inputPath);
    const outputPath = `${inputPath}-stego.png`;
    await image.write(outputPath);
    fs.appendFileSync(outputPath, `||||STEGO:${message}:::|`);
    return outputPath;
  } catch (err) {
    throw new Error('Failed to hide message');
  }
}

async function extractMessageFromImage(inputPath) {
  try {
    const data = fs.readFileSync(inputPath, 'utf8');
    const match = data.match(/\|\|\|\|STEGO:([\s\S]*?):::\|/);
    return match ? match[1] : 'No hidden message found';
  } catch (err) {
    throw new Error('Failed to extract message');
  }
}

router.post('/hide', protect, upload.single('image'), async (req, res) => {
  try {
    if (!req.file || !req.body.message) {
      return res.status(400).json({ success: false, msg: 'Image and message are required' });
    }
    const outputPath = await hideMessageInImage(req.file.path, req.body.message);
    res.download(outputPath);
  } catch (err) {
    res.status(500).json({ success: false, msg: 'Failed to hide message' });
  }
});

router.post('/extract', protect, upload.single('image'), async (req, res) => {
  try {
    if (!req.file) {
      return res.status(400).json({ success: false, msg: 'Image is required' });
    }
    const message = await extractMessageFromImage(req.file.path);
    res.status(200).json({ success: true, message });
  } catch (err) {
    res.status(500).json({ success: false, msg: 'Failed to extract message' });
  }
});

module.exports = router;
