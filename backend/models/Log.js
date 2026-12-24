const crypto = require('crypto');

let logStorage = [];

class MockLog {
  constructor(data) {
    this._id = Date.now().toString() + Math.floor(Math.random() * 10000);
    this.userId = data.userId || null;
    this.action = data.action;
    this.details = data.details;
    this.ipAddress = data.ipAddress;
    this.previousHash = data.previousHash;
    this.currentHash = data.currentHash;
    this.timestamp = new Date();
  }

  async save() {
    logStorage.push(this);
    return this;
  }
}

const Log = {
  findOne: () => ({
    sort: (sortObj) => {
      if (logStorage.length === 0) return null;
      // Return the most recent log
      return logStorage[logStorage.length - 1];
    }
  }),
  find: () => ({
    sort: (sortObj) => ({
      limit: (num) => ({
        populate: (field, select) => {
          // Return a copy of logs, sorted by timestamp descending
          const sorted = [...logStorage].reverse().slice(0, num);
          return Promise.resolve(sorted);
        }
      })
    })
  }),
  create: (data) => {
    const log = new MockLog(data);
    logStorage.push(log);
    return log;
  }
};

// Export both the model-like object and the MockLog class
module.exports = Log;
module.exports.MockLog = MockLog;
