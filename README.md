<div align="center">

# SecureVault

**A prototype with Express APIs for authentication and cryptography, a Flask audio/DNA encoding service, and a minimal React client.**

![React](https://img.shields.io/badge/Frontend-React%20%2B%20Vite-61DAFB?logo=react&logoColor=black)
![Node](https://img.shields.io/badge/Backend-Node%20%2B%20Express-339933?logo=nodedotjs&logoColor=white)
![Python](https://img.shields.io/badge/Services-Flask-3776AB?logo=python&logoColor=white)
![License](https://img.shields.io/badge/License-MIT-blue)

[GitHub repository](https://github.com/MANSI-cse/Secure_vaultt) · [Quick start](#quick-start) · [API documentation](docs/DOCUMENTATION.md) · [Flowcharts](docs/FLOWCHARTS.md)

</div>

**Tech stack:** Python, Flask, React, Node.js, Express; Java AES utility.

## What is implemented

| Component | Current behavior |
|---|---|
| Text encryption API | AES-256-CBC with a random IV and QR-code response |
| Audio service | Embeds and extracts UTF-8 text in uncompressed PCM WAV sample LSBs |
| DNA service | Reversible UTF-8 to A/C/G/T encoding; it is not encryption |
| Authentication API | bcrypt password hashes, email OTP verification, JWTs, and login lockout |
| Audit log | In-memory records with SHA-256 hash chaining |
| Chat server | JWT-authenticated Socket.IO connections and per-user rooms |
| React client | Minimal routed shell; most pages are placeholders and do not call the APIs |
| Image routes | Append/extract a marker in a PNG file; this is not pixel-level steganography |

## Project Demo

![SecureVault project demo: dashboard with personal details redacted](images/Screenshot%20%2893%29%20-%20redacted.png)

## More Screenshots

![SecureVault encrypt and decrypt interface](images/Screenshot%20%2896%29.png)
![SecureVault steganography interface](images/Screenshot%20%2897%29.png)
![SecureVault audit logs with sensitive details redacted](images/Screenshot%20%2899%29%20-%20redacted.png)
![SecureVault chat with identifying details redacted](images/Screenshot%20%28100%29%20-%20redacted.png)
![SecureVault encryption interface](images/Screenshot%20%28101%29.png)

## Quick start

**Requirements:** Node.js 20.19+, Python 3.10+, and npm. Email OTP delivery requires SMTP credentials; `MOCK_EMAIL=true` only skips delivery and does not expose an OTP for completing login.

```bash
git clone https://github.com/MANSI-cse/Secure_vaultt.git
cd Secure_vaultt
cp .env.example backend/.env
```

Set `JWT_SECRET` and `AES_SECRET` in `backend/.env` to fresh random values; `AES_SECRET` must be exactly 32 UTF-8 bytes. For example, generate candidate values with `openssl rand -hex 32` and `openssl rand -hex 16`, respectively. Set `FRONTEND_URL` to the exact origin serving the frontend (default `http://localhost:3000`). If using a non-default origin, also provide that environment variable to the separately launched Flask process. Configure `EMAIL_USER` and `EMAIL_PASS` for real OTP delivery.

Start the backend:

```bash
cd backend
npm install
npm run dev
```

Start the Flask service from the repository root:

```bash
python -m pip install -r ai_engine/requirements.txt
python -m ai_engine.app
```

Start the React development server:

```bash
cd frontend
npm install
npm run dev
```

The development frontend is served at http://localhost:3000. The services listen on ports 5000 (Express) and 5001 (Flask).

## Tests

```bash
cd backend && npm test
cd ..
python -m unittest discover -s ai_engine/tests -v
```

GitHub Actions runs both test suites on pushes and pull requests.

## Limitations

- The React pages are mostly placeholders: the login button does not authenticate, and the client is not wired to the service APIs.
- Image routes append a marker to a PNG rather than embedding data in image pixels. They are not robust steganography.
- Audio encoding supports only RIFF/WAVE files containing uncompressed 8-, 16-, 24-, or 32-bit PCM. No emotion detection, ultrasonic mode, or AI model is implemented.
- DNA base mapping is reversible encoding, not encryption or secure storage.
- AES-CBC does not authenticate ciphertext; do not use it for production secrets.
- OTP email delivery depends on external SMTP configuration. `MOCK_EMAIL=true` skips delivery without exposing the OTP, so it is not a usable login flow. In-memory users and audit logs are lost when the backend restarts; MongoDB persistence is not implemented.
- Chat messages are not end-to-end encrypted. HTTPS, production deployment hardening, and persistent storage are not configured.

## License

[MIT](LICENSE)
