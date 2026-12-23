const nodemailer = require('nodemailer');
const dotenv = require('dotenv');
dotenv.config();

async function testEmail() {
    console.log('Using Email:', process.env.EMAIL_USER);
    console.log('Using Pass:', process.env.EMAIL_PASS);

    const transporter = nodemailer.createTransport({
        service: 'gmail',
        auth: {
            user: process.env.EMAIL_USER,
            pass: process.env.EMAIL_PASS
        }
    });

    const mailOptions = {
        from: process.env.EMAIL_USER,
        to: process.env.EMAIL_USER,
        subject: 'SecureVault Test Email',
        text: 'This is a test email to verify your SecureVault setup.'
    };

    try {
        await transporter.sendMail(mailOptions);
        console.log('SUCCESS: Email sent successfully!');
    } catch (err) {
        console.log('FAILURE: Error sending email:');
        console.log(err.message);
    }
}

testEmail();
