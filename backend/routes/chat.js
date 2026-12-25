const express = require('express');
const crypto = require('crypto');
const mongoose = require('mongoose');
const { protect } = require('../middleware/authMiddleware');
const Conversation = require('../models/Conversation');
const Message = require('../models/Message');
const User = require('../models/User');

const router = express.Router();
const asyncRoute = (handler) => (req, res, next) =>
  Promise.resolve(handler(req, res, next)).catch(next);

function isParticipant(conversation, userId) {
  return conversation.participants.some((participant) => participant.toString() === userId.toString());
}

router.use(protect);

router.put('/keys', asyncRoute(async (req, res) => {
  const { publicKey } = req.body;
  if (
    !publicKey ||
    publicKey.kty !== 'EC' ||
    publicKey.crv !== 'P-256' ||
    typeof publicKey.x !== 'string' ||
    typeof publicKey.y !== 'string' ||
    Object.hasOwn(publicKey, 'd')
  ) {
    return res.status(400).json({ success: false, msg: 'A public P-256 key is required' });
  }
  try {
    crypto.createPublicKey({ key: publicKey, format: 'jwk' });
  } catch {
    return res.status(400).json({ success: false, msg: 'A valid public P-256 key is required' });
  }

  await User.updateOne({ _id: req.user._id }, { $set: { publicKey } });
  res.status(200).json({ success: true });
}));

router.get('/conversations', asyncRoute(async (req, res) => {
  const conversations = await Conversation.find({ participants: req.user._id })
    .sort({ updatedAt: -1 })
    .populate('participants', 'email publicKey');
  res.status(200).json({
    success: true,
    conversations: conversations.map((conversation) => ({
      id: conversation._id,
      participant: conversation.participants.find(
        (participant) => participant._id.toString() !== req.user._id.toString(),
      ),
      updatedAt: conversation.updatedAt,
    })),
  });
}));

router.post('/conversations', asyncRoute(async (req, res) => {
  const email = String(req.body.email || '').trim().toLowerCase();
  const recipient = await User.findOne({ email }).select('_id email publicKey');
  if (!recipient || recipient._id.equals(req.user._id)) {
    return res.status(404).json({ success: false, msg: 'A different registered recipient is required' });
  }
  if (!recipient.publicKey) {
    return res.status(409).json({ success: false, msg: 'The recipient has not set up an encryption key yet' });
  }

  const participants = [req.user._id, recipient._id].sort((left, right) =>
    left.toString().localeCompare(right.toString()),
  );
  const participantKey = participants.map((participant) => participant.toString()).join(':');
  let conversation = await Conversation.findOne({ participantKey });
  if (!conversation) {
    try {
      conversation = await Conversation.create({ participants, participantKey });
    } catch (error) {
      if (error.code !== 11000) throw error;
      conversation = await Conversation.findOne({ participantKey });
    }
  }

  res.status(200).json({
    success: true,
    conversation: {
      id: conversation._id,
      participant: { id: recipient._id, email: recipient.email, publicKey: recipient.publicKey },
    },
  });
}));

router.get('/conversations/:conversationId/messages', asyncRoute(async (req, res) => {
  if (!mongoose.isValidObjectId(req.params.conversationId)) {
    return res.status(404).json({ success: false, msg: 'Conversation not found' });
  }
  const conversation = await Conversation.findById(req.params.conversationId).select('_id participants');
  if (!conversation || !isParticipant(conversation, req.user._id)) {
    return res.status(404).json({ success: false, msg: 'Conversation not found' });
  }

  const messages = await Message.find({ conversationId: conversation._id })
    .sort({ createdAt: -1 })
    .limit(100);
  res.status(200).json({ success: true, messages: messages.reverse() });
}));

module.exports = { router, isParticipant };
