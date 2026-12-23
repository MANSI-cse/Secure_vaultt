const express = require('express');
const router = express.Router();
const Log = require('../models/Log');
const { protect } = require('../middleware/authMiddleware');

router.get('/', protect, async (req, res) => {
  try {
    const logs = await Log.find().sort({ timestamp: -1 }).limit(100).populate('userId', 'email riskScore');
    res.status(200).json({ success: true, logs });
  } catch (err) {
    res.status(500).json({ success: false, msg: 'Error fetching logs' });
  }
});

module.exports = router;
