const jwt = require('jsonwebtoken');
const User = require('../models/User');

const protect = async (req, res, next) => {
  let token;
  if (req.headers.authorization && req.headers.authorization.startsWith('Bearer')) {
    token = req.headers.authorization.split(' ')[1];
  }

  if (!token) {
    return res.status(401).json({ success: false, msg: 'Not authorized' });
  }

  let decoded;
  try {
    decoded = jwt.verify(token, process.env.JWT_SECRET);
  } catch (err) {
    return res.status(401).json({ success: false, msg: 'Not authorized' });
  }

  try {
    const user = await User.findById(decoded.id).select('_id email riskScore');
    if (!user) {
      return res.status(401).json({ success: false, msg: 'Session expired. Please login again.' });
    }
    req.user = user;
    return next();
  } catch (error) {
    return next(error);
  }
};

module.exports = { protect };
