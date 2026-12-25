<div align="center">

# SecureVault

![Tests](https://github.com/MANSI-cse/Secure_vaultt/actions/workflows/tests.yml/badge.svg)

**A prototype with a Java 21 / Spring Boot backend and a minimal React client.**

![React](https://img.shields.io/badge/Frontend-React%20%2B%20Vite-61DAFB?logo=react&logoColor=black)
![Java](https://img.shields.io/badge/Backend-Java%2021%20%2B%20Spring%20Boot-6DB33F?logo=spring&logoColor=white)
![License](https://img.shields.io/badge/License-MIT-blue)

[GitHub repository](https://github.com/MANSI-cse/Secure_vaultt) · [Quick start](#quick-start) · [API documentation](docs/DOCUMENTATION.md) · [Flowcharts](docs/FLOWCHARTS.md)

</div>

**Tech stack:** Java 21, Spring Boot 3, React, and Vite.

## What is implemented

| Component | Current behavior |
|---|---|
| Text encryption API | AES-256-GCM with a random nonce, authentication tag, and QR-code response |
| Audio service | Embeds and extracts UTF-8 text in uncompressed PCM WAV sample LSBs |
| DNA service | AES-256-GCM encrypts text with a password, then encodes the result as A/C/G/T bases |
| Authentication API | In-memory bcrypt password hashes, email OTP verification, JWTs, login lockout, and request limits |
| Audit log | Thread-safe in-memory records with SHA-256 hash chaining |
| Chat server | Thread-safe in-memory conversations and ciphertext-only messages, with membership-checked Socket.IO rooms |
| React client | API-connected sign-in, AES-GCM, audio hiding, audit logs, and ECDH/AES-GCM encrypted chat |
| Image routes | Append/extract a marker in a PNG file; this is not pixel-level steganography |

The Java app serves REST on port 5000 and Socket.IO on port 5001. Since storage is in memory, users, logs, conversations, and messages are lost when the app stops.

## Audio, DNA and emotion features

| Route (Spring Boot, port 5000) | Purpose |
|---|---|
| `/api/stego/audio-encode`, `audio-decode` | LSB steganography with per-sample MSE and PSNR |
| `/api/stego/dna-encode`, `dna-decode` | AES-256-GCM encryption, then ACGT encoding |
| `/api/stego/ultrasonic-encode`, `ultrasonic-decode` | FSK at 18.5/19.5 kHz in 48 kHz mono WAV, tested file-to-file only |
| `/api/ai/emotion` | Speech emotion classifier endpoint; returns 503 because no compatible trained model is installed |

No compatible emotion model or model-training utility is included in the Java backend, so this endpoint remains unavailable (503).

`java/.../AudioStego.java` is an earlier standalone Java prototype, not used by the Spring Boot service.

## Project Demo

![SecureVault project demo: dashboard with personal details redacted](images/Screenshot%20%2893%29%20-%20redacted.png)

## More Screenshots

![SecureVault encrypt and decrypt interface](images/Screenshot%20%2896%29.png)
![SecureVault steganography interface](images/Screenshot%20%2897%29.png)
![SecureVault audit logs with sensitive details redacted](images/Screenshot%20%2899%29%20-%20redacted.png)
![SecureVault chat with identifying details redacted](images/Screenshot%20%28100%29%20-%20redacted.png)
![SecureVault encryption interface](images/Screenshot%20%28101%29.png)

## Quick start

**Requirements:** Java 21+, Maven, Node.js 20.19+, and npm. Email OTP delivery requires Gmail SMTP credentials; `MOCK_EMAIL=true` only skips delivery and does not expose an OTP for completing login.

```bash
git clone https://github.com/MANSI-cse/Secure_vaultt.git
cd Secure_vaultt
```

Set these variables in your environment or secret manager. `JWT_SECRET` must be at least 32 UTF-8 bytes and `AES_SECRET` exactly 32 UTF-8 bytes. These commands generate sample values; do not commit them:

```bash
export JWT_SECRET="$(openssl rand -hex 32)"
export JWT_EXPIRE=1d
export AES_SECRET="$(openssl rand -hex 16)"
export FRONTEND_URL=http://localhost:3000
export EMAIL_USER=you@gmail.com
export EMAIL_PASS=your-gmail-app-password
export MOCK_EMAIL=false
```

Start the unified backend from the repository root:

```bash
mvn -f backend-java/pom.xml spring-boot:run
```

In a second terminal, start the React development server:

```bash
cd frontend
npm install
npm run dev
```

The development frontend is served at http://localhost:3000. REST listens on port 5000 and Socket.IO on port 5001. For a different frontend origin, set `FRONTEND_URL`; for separately hosted services, configure frontend `VITE_API_URL` and `VITE_SOCKET_URL`.

Build and run the backend container from the repository root, providing the same environment variables:

```bash
docker build -f backend-java/Dockerfile -t securevault-backend .
docker run --rm -p 5000:5000 -p 5001:5001 \
  -e JWT_SECRET -e AES_SECRET -e FRONTEND_URL -e EMAIL_USER -e EMAIL_PASS \
  securevault-backend
```

## Tests

```bash
mvn -f backend-java/pom.xml test
cd frontend && npm run build
```

GitHub Actions runs the Maven test suite, compiles the standalone Java prototypes, and builds the React frontend.

## Limitations

- Browser chat keys are held as non-extractable keys in IndexedDB. Losing browser data or changing devices can make old messages unreadable; there is no key recovery or multi-device key sync.
- Image routes append a marker to a PNG rather than embedding data in image pixels. They are not robust steganography.
- Audio encoding supports RIFF/WAVE files containing uncompressed 8-, 16-, 24-, or 32-bit PCM. Ultrasonic FSK is limited to 48 kHz, 16-bit, mono WAV and tested file-to-file only.
- Emotion inference requires a separately trained RAVDESS model; no pretrained model is included.
- DNA sequences use password-derived AES-256-GCM encryption, but password recovery and secret-key management remain application-level concerns.
- OTP email delivery depends on external SMTP configuration. `MOCK_EMAIL=true` skips delivery without exposing the OTP, so it is not a usable login flow.
- The Java store is in-memory and is not a persistent replacement for MongoDB; all application data is lost at process restart.
- Emotion inference returns 503 because no trained model is included, and the legacy Python joblib model format is not loaded by Java.
- Production deployment and HTTPS termination are not configured. The REST and Socket.IO ports must both be exposed or reverse-proxied.

## License

[MIT](LICENSE)
