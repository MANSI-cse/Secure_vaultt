const express = require('express');
const router = express.Router();
const jwt = require('jsonwebtoken');
const crypto = require('crypto');
const User = require('../models/User');
const { sendOTP } = require('../utils/email');
const { addSecureLog } = require('../utils/blockchain');

const generateToken = (id) => {
  if (!process.env.JWT_SECRET) {
    throw new Error('JWT_SECRET is required');
  }
  return jwt.sign({ id }, process.env.JWT_SECRET, { expiresIn: process.env.JWT_EXPIRE });
};

// Register
router.post('/register', async (req, res) => {
  try {
    const email = String(req.body.email || '').trim().toLowerCase();
    const { password } = req.body;
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email) || typeof password !== 'string' || password.length < 8) {
      return res.status(400).json({ success: false, msg: 'A valid email and password of at least 8 characters are required' });
    }
    let user = await User.findOne({ email });
    if (user) {
      return res.status(400).json({ success: false, msg: 'User already exists' });
    }
    
    user = await User.create({ email, password, lastLoginIP: req.ip });
    await addSecureLog({ action: 'REGISTER', details: `User registered: ${email}`, ipAddress: req.ip });
    res.status(201).json({ success: true, msg: 'Registration successful! Please login.' });
  } catch (err) {
    console.error(err);
    res.status(500).json({ success: false, msg: 'Server error' });
  }
});

// Login
router.post('/login', async (req, res) => {
  try {
    const email = String(req.body.email || '').trim().toLowerCase();
    const { password } = req.body;
    let user = await User.findOne({ email });

    if (!user) {
      await addSecureLog({ action: 'LOGIN_FAILURE', details: 'Attempt with non-existent email', ipAddress: req.ip });
      return res.status(400).json({ success: false, msg: 'Invalid credentials' });
    }

    if (user.accountLockedUntil && user.accountLockedUntil > Date.now()) {
      return res.status(403).json({ success: false, msg: 'Account locked due to multiple failed attempts' });
    }

    const isMatch = await user.matchPassword(password);
    if (!isMatch) {
      user.failedLoginAttempts += 1;
      if (user.failedLoginAttempts >= 3) {
        user.accountLockedUntil = new Date(Date.now() + 15 * 60 * 1000);
        user.riskScore = 'High';
      }
      await user.save();
      await addSecureLog({ userId: user._id, action: 'LOGIN_FAILURE', details: `Failed attempt: ${user.failedLoginAttempts}`, ipAddress: req.ip });
      return res.status(400).json({ success: false, msg: 'Invalid credentials' });
    }

    const otp = crypto.randomInt(100000, 1000000).toString();
    user.otpSecret = crypto.createHash('sha256').update(otp).digest('hex');
    user.otpExpiry = new Date(Date.now() + 10 * 60 * 1000);
    user.otpFailedAttempts = 0;
    user.otpLockedUntil = null;
    await user.save();

    await sendOTP(user.email, otp);
    await addSecureLog({ userId: user._id, action: 'LOGIN_STAGE1', details: 'OTP sent', ipAddress: req.ip });
    
    const responseData = { 
      success: true, 
      msg: 'OTP sent. Please check your email.'
    };
    
    res.status(200).json(responseData);
  } catch (err) {
    console.error(err);
    res.status(500).json({ success: false, msg: 'Server error' });
  }
});

// Verify OTP
router.post('/verify-otp', async (req, res) => {
  try {
    const email = String(req.body.email || '').trim().toLowerCase();
    const { otp } = req.body;
    let user = await User.findOne({ email });

    if (!user) {
      await addSecureLog({ userId: user?._id, action: 'OTP_FAILURE', details: 'Invalid/Expired OTP', ipAddress: req.ip });
      return res.status(400).json({ success: false, msg: 'Invalid or Expired OTP' });
    }

    if (user.otpLockedUntil && user.otpLockedUntil > Date.now()) {
      return res.status(403).json({ success: false, msg: 'Too many OTP attempts. Please try again later.' });
    }

    const otpHash = crypto.createHash('sha256').update(String(otp)).digest('hex');
    const expectedHash = Buffer.from(user.otpSecret || '', 'hex');
    const actualHash = Buffer.from(otpHash, 'hex');
    const validOtp = expectedHash.length === actualHash.length &&
      crypto.timingSafeEqual(expectedHash, actualHash);
    if (!validOtp || !user.otpExpiry || user.otpExpiry < Date.now()) {
      user.otpFailedAttempts = (user.otpFailedAttempts || 0) + 1;
      if (user.otpFailedAttempts >= 5) {
        user.otpLockedUntil = new Date(Date.now() + 15 * 60 * 1000);
      }
      await user.save();
      await addSecureLog({ userId: user?._id, action: 'OTP_FAILURE', details: 'Invalid/Expired OTP', ipAddress: req.ip });
      return res.status(400).json({ success: false, msg: 'Invalid or Expired OTP' });
    }

    user.otpSecret = null;
    user.otpExpiry = null;
    user.otpFailedAttempts = 0;
    user.otpLockedUntil = null;
    user.failedLoginAttempts = 0;
    user.lastLoginIP = req.ip;
    await user.save();

    const token = generateToken(user._id);
    await addSecureLog({ userId: user._id, action: 'LOGIN_SUCCESS', details: 'Successful login', ipAddress: req.ip });

    res.status(200).json({
      success: true,
      token,
      user: { id: user._id, email: user.email, riskScore: user.riskScore },
    });
  } catch (err) {
    console.error(err);
    res.status(500).json({ success: false, msg: 'Server error' });
  }
});

module.exports = router;
