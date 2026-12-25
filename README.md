<div align="center">

# SecureVault

![Tests](https://github.com/MANSI-cse/Secure_vaultt/actions/workflows/tests.yml/badge.svg)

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
| Text encryption API | AES-256-GCM with a random nonce, authentication tag, and QR-code response |
| Audio service | Embeds and extracts UTF-8 text in uncompressed PCM WAV sample LSBs |
| DNA service | AES-256-GCM encrypts text with a password, then encodes the result as A/C/G/T bases |
| Authentication API | MongoDB-backed bcrypt password hashes, email OTP verification, JWTs, login lockout, and request limits |
| Audit log | MongoDB-backed records with SHA-256 hash chaining |
| Chat server | Persistent conversations and ciphertext-only messages, with membership-checked Socket.IO rooms |
| React client | API-connected sign-in, AES-GCM, audio hiding, audit logs, and ECDH/AES-GCM encrypted chat |
| Image routes | Append/extract a marker in a PNG file; this is not pixel-level steganography |

## Audio, DNA and emotion features

| Route (Flask, port 5001) | Purpose |
|---|---|
| `/api/stego/audio-encode`, `audio-decode` | LSB steganography with per-sample MSE and PSNR |
| `/api/stego/dna-encode`, `dna-decode` | AES-256-GCM encryption, then ACGT encoding |
| `/api/stego/ultrasonic-encode`, `ultrasonic-decode` | FSK at 18.5/19.5 kHz in 48 kHz mono WAV, tested file-to-file only |
| `/api/ai/emotion` | Speech emotion classifier; returns 503 until you train it |

Train the classifier on the RAVDESS speech set, then record the printed accuracy:

```bash
python -m ai_engine.train_emotion path/to/RAVDESS_speech
```

`java/.../AudioStego.java` is a Java version of 16-bit LSB hiding, compatible with the Python service.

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

Start MongoDB and set `MONGO_URI` in `backend/.env` (the example points to a local MongoDB database). The Flask process must also receive the same `JWT_SECRET` and `FRONTEND_URL` values as the backend.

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

- Browser chat keys are held as non-extractable keys in IndexedDB. Losing browser data or changing devices can make old messages unreadable; there is no key recovery or multi-device key sync.
- Image routes append a marker to a PNG rather than embedding data in image pixels. They are not robust steganography.
- Audio encoding supports RIFF/WAVE files containing uncompressed 8-, 16-, 24-, or 32-bit PCM. Ultrasonic FSK is limited to 48 kHz, 16-bit, mono WAV and tested file-to-file only.
- Emotion inference requires a separately trained RAVDESS model; no pretrained model is included.
- DNA sequences use password-derived AES-256-GCM encryption, but password recovery and secret-key management remain application-level concerns.
- OTP email delivery depends on external SMTP configuration. `MOCK_EMAIL=true` skips delivery without exposing the OTP, so it is not a usable login flow.
- Production deployment, HTTPS termination, and production MongoDB provisioning are not configured.

## License

[MIT](LICENSE)
