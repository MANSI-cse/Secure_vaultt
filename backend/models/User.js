const bcrypt = require('bcryptjs');
const mongoose = require('mongoose');

const userSchema = new mongoose.Schema({
  email: { type: String, required: true, unique: true, lowercase: true, trim: true },
  password: { type: String, required: true },
  failedLoginAttempts: { type: Number, default: 0 },
  accountLockedUntil: { type: Date, default: null },
  otpSecret: { type: String, default: null },
  otpExpiry: { type: Date, default: null },
  otpFailedAttempts: { type: Number, default: 0 },
  otpLockedUntil: { type: Date, default: null },
  lastLoginIP: { type: String, default: null },
  riskScore: { type: String, default: 'Low' },
  publicKey: { type: mongoose.Schema.Types.Mixed, default: null },
}, { timestamps: true });

userSchema.pre('save', async function hashPassword() {
  if (!this.isModified('password')) return;
  this.password = await bcrypt.hash(this.password, 10);
});

userSchema.methods.matchPassword = function matchPassword(enteredPassword) {
  return bcrypt.compare(enteredPassword, this.password);
};

module.exports = mongoose.models.User || mongoose.model('User', userSchema);
