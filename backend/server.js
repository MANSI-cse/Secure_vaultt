const express = require('express');
const http = require('http');
const cors = require('cors');
const dotenv = require('dotenv');
const { Server } = require('socket.io');
const path = require('path');
const fs = require('fs');
const jwt = require('jsonwebtoken');
const multer = require('multer');
const mongoose = require('mongoose');
const { rateLimit } = require('express-rate-limit');
const Conversation = require('./models/Conversation');
const Message = require('./models/Message');
const { isParticipant, router: chatRoutes } = require('./routes/chat');

dotenv.config({ path: path.join(__dirname, '.env') });

const requiredEnv = ['JWT_SECRET', 'AES_SECRET'];
const missingEnv = requiredEnv.filter((name) => !process.env[name]);
if (missingEnv.length > 0) {
  throw new Error(`Missing required environment variables: ${missingEnv.join(', ')}`);
}

fs.mkdirSync(path.join(__dirname, 'uploads'), { recursive: true });

const authRoutes = require('./routes/auth');
const cryptoRoutes = require('./routes/crypto');
const stegoRoutes = require('./routes/stego');
const logsRoutes = require('./routes/logs');

const app = express();
const server = http.createServer(app);
const frontendUrl = process.env.FRONTEND_URL || 'http://localhost:3000';
const apiLimiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  limit: 200,
  standardHeaders: 'draft-8',
  legacyHeaders: false,
});
const authLimiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  limit: 20,
  standardHeaders: 'draft-8',
  legacyHeaders: false,
});
const io = new Server(server, {
  cors: { origin: frontendUrl }
});

io.use((socket, next) => {
  const token = socket.handshake.auth?.token;
  if (!token) {
    return next(new Error('Authentication required'));
  }

  try {
    const decoded = jwt.verify(token, process.env.JWT_SECRET);
    socket.data.userId = decoded.id;
    next();
  } catch (err) {
    next(new Error('Invalid authentication token'));
  }
});

// Middleware
app.use(cors({ origin: frontendUrl }));
app.use('/api', apiLimiter);
app.use(express.json({ limit: '10mb' }));

// Routes
app.use('/api/auth', authLimiter, authRoutes);
app.use('/api/crypto', cryptoRoutes);
app.use('/api/stego', stegoRoutes);
app.use('/api/logs', logsRoutes);
app.use('/api/chat', chatRoutes);
app.use((err, _req, res, _next) => {
  if (err instanceof multer.MulterError) {
    const status = err.code === 'LIMIT_FILE_SIZE' ? 413 : 400;
    return res.status(status).json({ success: false, msg: err.message });
  }
  if (err.type === 'entity.too.large') {
    return res.status(413).json({ success: false, msg: 'Request body exceeds the 10 MB limit' });
  }
  console.error('Unhandled request error:', err);
  return res.status(500).json({ success: false, msg: 'Request failed unexpectedly' });
});

// Socket.io for Secure Chat
io.on('connection', (socket) => {
  console.log(`User connected: ${socket.id}`);
  
  socket.on('join_room', async (conversationId) => {
    try {
      const conversation = await Conversation.findById(conversationId).select('_id participants');
      if (!conversation || !isParticipant(conversation, socket.data.userId)) {
        socket.emit('room_error', { msg: 'You are not a participant in this conversation' });
        return;
      }
      socket.join(`conversation:${conversation._id}`);
    } catch (error) {
      console.error('Unable to join chat conversation:', error);
      socket.emit('room_error', { msg: 'Unable to join this conversation' });
    }
  });

  socket.on('send_message', async (data, acknowledge) => {
    const reply = (result) => {
      if (typeof acknowledge === 'function') acknowledge(result);
    };
    try {
      const now = Date.now();
      const messageLimit = socket.data.messageLimit;
      if (!messageLimit || now - messageLimit.windowStart >= 60 * 1000) {
        socket.data.messageLimit = { windowStart: now, count: 0 };
      }
      if (socket.data.messageLimit.count >= 60) {
        const result = { success: false, msg: 'Message rate limit exceeded. Try again in a minute.' };
        reply(result);
        return;
      }
      socket.data.messageLimit.count += 1;

      const conversation = await Conversation.findById(data?.conversationId).select('_id participants');
      if (!conversation || !isParticipant(conversation, socket.data.userId)) {
        const result = { success: false, msg: 'You are not a participant in this conversation' };
        socket.emit('room_error', { msg: result.msg });
        reply(result);
        return;
      }

      const payload = data?.encryptedPayload;
      if (
        payload?.version !== 1 ||
        typeof payload.iv !== 'string' ||
        Buffer.from(payload.iv, 'base64').length !== 12 ||
        Buffer.from(payload.iv, 'base64').toString('base64') !== payload.iv ||
        typeof payload.ciphertext !== 'string' ||
        Buffer.from(payload.ciphertext, 'base64').length < 16 ||
        Buffer.from(payload.ciphertext, 'base64').length > 32 * 1024 ||
        Buffer.from(payload.ciphertext, 'base64').toString('base64') !== payload.ciphertext
      ) {
        const result = { success: false, msg: 'A valid encrypted message is required' };
        socket.emit('room_error', { msg: result.msg });
        reply(result);
        return;
      }

      const message = await Message.create({
        conversationId: conversation._id,
        senderId: socket.data.userId,
        encryptedPayload: payload,
      });
      await Conversation.updateOne({ _id: conversation._id }, { $set: { updatedAt: message.createdAt } });
      io.to(`conversation:${conversation._id}`).emit('receive_message', message);
      reply({ success: true });
    } catch (error) {
      console.error('Unable to send chat message:', error);
      const result = { success: false, msg: 'Unable to send this message' };
      socket.emit('room_error', { msg: result.msg });
      reply(result);
    }
  });

  socket.on('disconnect', () => {
    console.log(`User disconnected: ${socket.id}`);
  });
});

const PORT = process.env.PORT || 5000;
async function start() {
  await mongoose.connect(process.env.MONGO_URI || 'mongodb://127.0.0.1:27017/securevault');
  server.listen(PORT, () => {
    console.log(`Server running on port ${PORT}`);
  });
}

start().catch((error) => {
  console.error('Unable to connect to MongoDB:', error);
  process.exitCode = 1;
});

module.exports = { app, server };
