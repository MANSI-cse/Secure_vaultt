const express = require('express');
const http = require('http');
const cors = require('cors');
const dotenv = require('dotenv');
const { Server } = require('socket.io');
const path = require('path');
const fs = require('fs');
const jwt = require('jsonwebtoken');
const multer = require('multer');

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
app.use(express.json({ limit: '10mb' }));
app.use(cors({ origin: frontendUrl }));

// Routes
app.use('/api/auth', authRoutes);
app.use('/api/crypto', cryptoRoutes);
app.use('/api/stego', stegoRoutes);
app.use('/api/logs', logsRoutes);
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
  
  socket.on('join_room', (room) => {
    if (room !== socket.data.userId) {
      socket.emit('room_error', { msg: 'You cannot join this room' });
      return;
    }
    socket.join(room);
  });

  socket.on('send_message', (data) => {
    if (!data?.room || data.room !== socket.data.userId) {
      socket.emit('room_error', { msg: 'You cannot send to this room' });
      return;
    }
    socket.to(data.room).emit('receive_message', {
      room: data.room,
      message: data.message,
      senderId: socket.data.userId
    });
  });

  socket.on('disconnect', () => {
    console.log(`User disconnected: ${socket.id}`);
  });
});

// Start server (no MongoDB needed - using in-memory storage)
const PORT = process.env.PORT || 5000;
server.listen(PORT, () => {
  console.log(`Server running on port ${PORT}`);
  console.log('Using in-memory storage (no MongoDB required)');
});
