const bcrypt = require('bcryptjs');

let userStorage = [];

class MockUser {
  constructor(data) {
    this._id = Date.now().toString() + Math.floor(Math.random() * 10000);
    this.email = data.email;
    this.password = data.password;
    this.failedLoginAttempts = 0;
    this.accountLockedUntil = null;
    this.otpSecret = null;
    this.otpExpiry = null;
    this.otpFailedAttempts = 0;
    this.otpLockedUntil = null;
    this.lastLoginIP = data.lastLoginIP || null;
    this.riskScore = 'Low';
  }

  async matchPassword(enteredPassword) {
    return await bcrypt.compare(enteredPassword, this.password);
  }

  async save() {
    return this;
  }
}

const User = {
  findOne: async (query) => {
    return userStorage.find(u => u.email === query.email) || null;
  },
  findById: async (id) => {
    const user = userStorage.find(u => u._id === id);
    // Simulate mongoose .select('-password')
    if (user) {
      return {
        ...user,
        select: function() { return this; }
      };
    }
    return null;
  },
  create: async (data) => {
    const salt = await bcrypt.genSalt(10);
    const hashedPassword = await bcrypt.hash(data.password, salt);
    const newUser = new MockUser({ ...data, password: hashedPassword });
    userStorage.push(newUser);
    return newUser;
  }
};

module.exports = User;
