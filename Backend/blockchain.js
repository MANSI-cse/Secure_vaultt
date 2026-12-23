const crypto = require('crypto');
const Log = require('../models/Log');
const { MockLog } = require('../models/Log');

let lastHash = '0000000000000000000000000000000000000000000000000000000000000000';

exports.addSecureLog = async (data) => {
  try {
    const inputStr = `${data.userId || 'system'}-${data.action}-${data.details}-${data.ipAddress}-${lastHash}-${Date.now()}`;
    const currentHash = crypto.createHash('sha256').update(inputStr).digest('hex');

    const newLog = new MockLog({
      userId: data.userId,
      action: data.action,
      details: data.details,
      ipAddress: data.ipAddress,
      previousHash: lastHash,
      currentHash: currentHash
    });

    await newLog.save();
    lastHash = currentHash;
    return newLog;
  } catch (err) {
    console.error('Error adding secure log:', err);
    return null;
  }
};
