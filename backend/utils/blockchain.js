const crypto = require('crypto');
const Log = require('../models/Log');

const INITIAL_HASH = '0000000000000000000000000000000000000000000000000000000000000000';

exports.addSecureLog = async (data) => {
  const previous = await Log.findOne().sort({ timestamp: -1 });
  const previousHash = previous?.currentHash || INITIAL_HASH;
  const timestamp = new Date();
  const inputStr = `${data.userId || 'system'}-${data.action}-${data.details}-${data.ipAddress}-${previousHash}-${timestamp.toISOString()}`;
  const currentHash = crypto.createHash('sha256').update(inputStr).digest('hex');

  return Log.create({
    userId: data.userId,
    action: data.action,
    details: data.details,
    ipAddress: data.ipAddress,
    previousHash,
    currentHash,
    timestamp,
  });
};
