const mongoose = require('mongoose');

const conversationSchema = new mongoose.Schema({
  participants: {
    type: [{ type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true }],
    validate: (participants) => participants.length === 2,
  },
  participantKey: { type: String, required: true, unique: true },
  updatedAt: { type: Date, default: Date.now },
}, { timestamps: true });

module.exports = mongoose.models.Conversation || mongoose.model('Conversation', conversationSchema);
