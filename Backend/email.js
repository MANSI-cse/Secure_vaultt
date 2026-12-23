const nodemailer = require('nodemailer');

exports.sendOTP = async (email, otp) => {
  if (process.env.MOCK_EMAIL === 'true') {
    console.log(`[MOCK EMAIL] To: ${email} | OTP: ${otp}`);
    return true;
  }

  try {
    const transporter = nodemailer.createTransport({
      service: 'gmail',
      auth: {
        user: process.env.EMAIL_USER,
        pass: process.env.EMAIL_PASS
      }
    });

    const mailOptions = {
      from: process.env.EMAIL_USER,
      to: email,
      subject: 'SecureVault - Authentication OTP',
      html: `<h2>SecureVault Login Verification</h2><p>Your OTP is: <strong>${otp}</strong></p><p>This is valid for 10 minutes.</p>`
    };

    await transporter.sendMail(mailOptions);
    return true;
  } catch (err) {
    console.error('Error sending email:', err);
    return false;
  }
};
