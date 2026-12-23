<div align="center">

# 🔐 SecureVault

**A full-stack cybersecurity learning platform: encryption, steganography, MFA and hash-chained audit logs in one dashboard.**

![React](https://img.shields.io/badge/Frontend-React%20%2B%20Vite-61DAFB?logo=react&logoColor=black)
![Node](https://img.shields.io/badge/Backend-Node%20%2B%20Express-339933?logo=nodedotjs&logoColor=white)
![Python](https://img.shields.io/badge/AI%20Engine-Flask-3776AB?logo=python&logoColor=white)
![License](https://img.shields.io/badge/License-MIT-blue)

[Screenshots](#-screenshots) · [Quick start](#-quick-start) · [Documentation](docs/DOCUMENTATION.md) · [Flowcharts](docs/FLOWCHARTS.md)

</div>

## ✨ Features

| Module | What it does |
|---|---|
| Encrypt / Decrypt | AES-256-CBC with a random IV per message, plus QR export |
| Image steganography | Hides and extracts text in images, with PNG output |
| Advanced stego | Audio-based modes and DNA (A/C/G/T) encoding through a Flask service |
| Authentication | bcrypt password hashing, email OTP, JWT, lockout after 3 failures |
| Audit log | SHA-256 hash-chained, tamper-evident event records |
| Secure chat | Room-based real-time messaging with Socket.io |

## 📸 Screenshots

### Dashboard
![Dashboard with system status and threat charts](https://github.com/MANSI-cse/Secure_vaultt/blob/main/images/Screenshot%20(93).png)

### AES-256 encryption and QR export
![Encryption and decryption screen](https://github.com/MANSI-cse/Secure_vaultt/blob/main/images/Screenshot%20(101).png)

### Image steganography
![Hiding and extracting a message](https://github.com/MANSI-cse/Secure_vaultt/blob/main/images/Screenshot%20(97).png)

### Advanced steganography
![DNA, emotion and ultrasonic modes](https://github.com/MANSI-cse/Secure_vaultt/blob/main/images/Screenshot%20(98).png)

### Audit logs
![Hash-chained audit log table](https://github.com/MANSI-cse/Secure_vaultt/blob/main/images/Screenshot%20(99).png)

### Chat
![Real-time chat room](https://github.com/MANSI-cse/Secure_vaultt/blob/main/images/Screenshot%20(100).png)

## 🏗️ Architecture

```mermaid
flowchart LR
    U[Browser] --> F[React frontend :3000]
    F -->|REST + JWT| B[Express backend :5000]
    F <-->|Socket.io| B
    B -->|Proxy| A[Flask AI engine :5001]
    B --> D[(In-memory MongoDB)]
    B --> M[Gmail SMTP]
```

## 🚀 Quick start

**Requirements:** Node.js 18+, Python 3.10+, and a Gmail App Password for OTP email.

```bash
git clone https://github.com/MANSI-cse/SecureVault.git
cd SecureVault
cp .env.example backend/.env    # then edit the values

cd backend && npm install && npm run dev
# new terminal
cd ai_engine && pip install -r requirements.txt && python app.py
# new terminal
cd frontend && npm install && npm run dev
```

Open http://127.0.0.1:3000. On Windows you can run `start.bat` instead.

## ⚠️ Current limitations

This is a student demonstration project and is **not ready for production**.

- Emotion detection is simulated, and ultrasonic embedding is a proof of concept.
- Image hiding uses an append strategy in some paths, not true pixel-level LSB.
- DNA encoding is obfuscation, not encryption.
- Chat is not yet end-to-end encrypted.
- Development mode exposes OTPs (API response and logs).
- Data resets on restart, and HTTPS is not configured.

## 🗺️ Roadmap

- [ ] Remove OTPs from responses and logs
- [ ] True pixel-level LSB
- [ ] End-to-end encrypted chat
- [ ] Trained emotion model
- [ ] Persistent database, rate limiting, HTTPS
- [ ] Automated tests

## 👩‍💻 Author

**Mansi**, B.Tech CSE · [@MANSI-cse](https://github.com/MANSI-cse)

## 📄 License

[MIT](LICENSE)
