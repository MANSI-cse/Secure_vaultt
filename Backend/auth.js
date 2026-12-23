const express = require('express');
const router = express.Router();
const jwt = require('jsonwebtoken');
const User = require('../models/User');
const { sendOTP } = require('../utils/email');
const { addSecureLog } = require('../utils/blockchain');

const generateToken = (id) => {
  return jwt.sign({ id }, process.env.JWT_SECRET, { expiresIn: process.env.JWT_EXPIRE });
};

// Register
router.post('/register', async (req, res) => {
  try {
    const { email, password } = req.body;
    console.log(`[DEBUG] Registration attempt received for email: ${email}`);
    let user = await User.findOne({ email });
    if (user) {
      console.log(`[DEBUG] Registration failed: User already exists for email: ${email}`);
      return res.status(400).json({ success: false, msg: 'User already exists' });
    }
    
    user = await User.create({ email, password, lastLoginIP: req.ip });
    console.log(`[DEBUG] Registration success for email: ${email}`);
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
    const { email, password } = req.body;
    console.log(`[DEBUG] Login attempt received. Email: ${email}`);
    let user = await User.findOne({ email });

    if (!user) {
      console.log(`[DEBUG] Login failed: User not found for email: ${email}`);
      await addSecureLog({ action: 'LOGIN_FAILURE', details: 'Attempt with non-existent email', ipAddress: req.ip });
      return res.status(400).json({ success: false, msg: 'Invalid credentials' });
    }

    if (user.accountLockedUntil && user.accountLockedUntil > Date.now()) {
      console.log(`[DEBUG] Login failed: Account locked for email: ${email}`);
      return res.status(403).json({ success: false, msg: 'Account locked due to multiple failed attempts' });
    }

    const isMatch = await user.matchPassword(password);
    if (!isMatch) {
      console.log(`[DEBUG] Login failed: Password mismatch for email: ${email}`);
      user.failedLoginAttempts += 1;
      if (user.failedLoginAttempts >= 3) {
        user.accountLockedUntil = new Date(Date.now() + 15 * 60 * 1000);
        user.riskScore = 'High';
      }
      await user.save();
      await addSecureLog({ userId: user._id, action: 'LOGIN_FAILURE', details: `Failed attempt: ${user.failedLoginAttempts}`, ipAddress: req.ip });
      return res.status(400).json({ success: false, msg: 'Invalid credentials' });
    }

    // Generate OTP
    const otp = Math.floor(100000 + Math.random() * 900000).toString();
    user.otpSecret = otp;
    user.otpExpiry = new Date(Date.now() + 10 * 60 * 1000);
    await user.save();
    console.log(`[DEBUG] Login stage 1 success. User: ${email}, OTP generated: ${otp}`);

    await sendOTP(user.email, otp);
    await addSecureLog({ userId: user._id, action: 'LOGIN_STAGE1', details: `OTP Sent: ${otp}`, ipAddress: req.ip });
    
    // In dev/testing mode, we return the OTP to the frontend for easy access
    const responseData = { 
      success: true, 
      msg: 'OTP Sent. Please check your Gmail account.',
      otp: otp // Added for visibility "there only" 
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
    const { email, otp } = req.body;
    console.log(`[DEBUG] Verify-OTP attempt received. Email: ${email}, OTP entered: ${otp}`);
    let user = await User.findOne({ email });

    if (!user) {
      console.log(`[DEBUG] Verify-OTP failed: User not found for email: ${email}`);
      await addSecureLog({ userId: user?._id, action: 'OTP_FAILURE', details: 'Invalid/Expired OTP', ipAddress: req.ip });
      return res.status(400).json({ success: false, msg: 'Invalid or Expired OTP' });
    }

    console.log(`[DEBUG] Comparing OTPs. Stored: ${user.otpSecret}, Entered: ${otp}, Expiry: ${user.otpExpiry}, CurrentTime: ${new Date().toISOString()}`);

    if (user.otpSecret !== otp || user.otpExpiry < Date.now()) {
      console.log(`[DEBUG] Verify-OTP failed: OTP mismatch or expired. Stored: ${user.otpSecret}, Entered: ${otp}`);
      await addSecureLog({ userId: user?._id, action: 'OTP_FAILURE', details: 'Invalid/Expired OTP', ipAddress: req.ip });
      return res.status(400).json({ success: false, msg: 'Invalid or Expired OTP' });
    }

    user.otpSecret = null;
    user.otpExpiry = null;
    user.failedLoginAttempts = 0;
    user.lastLoginIP = req.ip;
    await user.save();

    const token = generateToken(user._id);
    console.log(`[DEBUG] Verify-OTP success. Generated token for user ID: ${user._id}`);
    await addSecureLog({ userId: user._id, action: 'LOGIN_SUCCESS', details: 'Successful login', ipAddress: req.ip });

    res.status(200).json({ success: true, token, user: { email: user.email, riskScore: user.riskScore } });
  } catch (err) {
    console.error(err);
    res.status(500).json({ success: false, msg: 'Server error' });
  }
});

module.exports = router;
