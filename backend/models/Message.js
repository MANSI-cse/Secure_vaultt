const mongoose = require('mongoose');

const messageSchema = new mongoose.Schema({
  conversationId: {
    type: mongoose.Schema.Types.ObjectId,
    ref: 'Conversation',
    required: true,
    index: true,
  },
  senderId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
  encryptedPayload: {
    type: new mongoose.Schema({
      version: { type: Number, enum: [1], required: true },
      iv: { type: String, required: true },
      ciphertext: { type: String, required: true },
    }, { _id: false }),
    required: true,
  },
}, { timestamps: { createdAt: 'createdAt', updatedAt: false } });

module.exports = mongoose.models.Message || mongoose.model('Message', messageSchema);
