const mongoose = require('mongoose');

const logSchema = new mongoose.Schema({
  userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', default: null },
  action: { type: String, required: true },
  details: { type: String, required: true },
  ipAddress: { type: String, default: null },
  previousHash: { type: String, required: true },
  currentHash: { type: String, required: true },
}, { timestamps: { createdAt: 'timestamp', updatedAt: false } });

module.exports = mongoose.models.Log || mongoose.model('Log', logSchema);
