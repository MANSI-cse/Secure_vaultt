# SecureVault Documentation

## Project layout

| Folder | Contents |
|---|---|
| `backend-java/` | Java 21 / Spring Boot REST app, thread-safe in-memory stores, and netty-socketio server |
| `frontend/` | React + Vite client for authentication, crypto, audio hiding, logs, and chat |
| `java/` | Earlier standalone crypto/audio prototypes; not used by the Spring Boot app |

## Configuration

The Java app reads configuration from environment variables. Set a strong random `JWT_SECRET` and an `AES_SECRET` of exactly 32 UTF-8 bytes. Keep secrets in an untracked environment file or secret manager, never in source or tests. Set `FRONTEND_URL` to the frontend's exact origin (default `http://localhost:3000`).

REST listens on `PORT` (default `5000`) and netty-socketio listens on `SOCKET_PORT` (default `5001`). `JWT_EXPIRE` is optional; set it to a duration such as `1d` to add an expiration claim (the example environment sets `1d`). `EMAIL_USER`, `EMAIL_PASS`, and `MOCK_EMAIL` configure OTP delivery. Thread-safe in-memory repositories store app data only until the process stops. API requests are limited to 200 per IP per 15 minutes, auth requests to 20 per IP per 15 minutes, and chat sockets allow 60 messages per connection per minute.

## Upload limits

Express image uploads and Flask audio uploads are limited to 10 MiB. Express generates a random stored filename with a sanitized original-name suffix. Flask stores uploads under random names derived only from a sanitized extension and removes temporary input files after processing.

## HTTP API

The Spring Boot app serves the REST API on port 5000. Except where noted, its API routes require a bearer JWT.

| Method | Path | Behavior |
|---|---|---|
| POST | `/api/auth/register` | Register with an email and password |
| POST | `/api/auth/login` | Validate credentials and send an email OTP |
| POST | `/api/auth/verify-otp` | Verify the OTP and issue a JWT |
| POST | `/api/crypto/encrypt` | Encrypt text with AES-256-GCM; returns `IV:tag:ciphertext` and QR data |
| POST | `/api/crypto/decrypt` | Authenticate and decrypt an `IV:tag:ciphertext` payload |
| POST | `/api/stego/hide` | Append a text marker to a PNG-derived output file |
| POST | `/api/stego/extract` | Read an appended text marker |
| GET | `/api/logs` | Read recent in-memory audit records |
| PUT | `/api/chat/keys` | Publish the authenticated user's P-256 public key |
| GET | `/api/chat/conversations` | List conversations the authenticated user belongs to |
| POST | `/api/chat/conversations` | Create or retrieve a direct conversation by recipient email |
| GET | `/api/chat/conversations/:id/messages` | Read ciphertext history for a conversation member |
| GET | `/api/ai/health` | Report audio/DNA service health (requires bearer JWT) |
| POST | `/api/stego/audio-encode` | Embed UTF-8 text in PCM sample LSBs; returns metrics and a download URL |
| POST | `/api/stego/audio-decode` | Extract text embedded by audio LSB |
| POST | `/api/stego/dna-encode` | Encrypt a form `message` with a password, then encode as A/C/G/T |
| POST | `/api/stego/dna-decode` | Decrypt a form `dna_sequence` using the supplied password |
| POST | `/api/stego/ultrasonic-encode` | Embed form `message` in a 48 kHz mono WAV using ultrasonic FSK |
| POST | `/api/stego/ultrasonic-decode` | Decode an ultrasonic FSK WAV |
| POST | `/api/ai/emotion` | Emotion inference; returns 503 unless a compatible trained model is provided |
| GET | `/api/stego/download/:filename` | Download generated audio; requires bearer JWT |

JSON fields and route statuses follow the legacy interfaces. Validation errors are generally 400, protected-route auth errors 401, login/OTP lockouts 403, missing conversation/recipient 404, missing recipient key 409, upload size 413, and rate limits 429. Audio/DNA endpoints accept multipart form fields and return the legacy `{error}` format for errors; image routes use `{success, msg}` errors.

Socket.IO chat events are `join_room` (conversation ID) and `send_message` (`conversationId` plus `{version, iv, ciphertext}`). The server checks membership, acknowledges sends with `{success}` or `{success, msg}`, emits `room_error` on invalid room/message access, and broadcasts stored message records as `receive_message`. The browser derives a shared key using ECDH P-256 and holds its non-extractable private key in IndexedDB. netty-socketio uses port 5001; configure a reverse proxy or frontend `VITE_SOCKET_URL` when deploying elsewhere.

The frontend `VITE_API_URL`, `VITE_AUDIO_API_URL`, and `VITE_SOCKET_URL` variables can override the default same-host REST/audio and `5001` Socket.IO URLs. The frontend Vite dev server proxies `/api` to port 5000 and Socket.IO to port 5001.

Audio processing rejects invalid, truncated, unsupported, or over-capacity WAV data. LSB encoding walks RIFF chunks and supports 8/16/24/32-bit PCM. DNA encoding uses scrypt (`N=16384, r=8, p=1`) and AES-256-GCM, then maps each 2-bit pair to a DNA base.

## Tests

Run the Java tests with `mvn -f backend-java/pom.xml test`. GitHub Actions also compiles the standalone Java prototypes and builds the frontend.

## Limitations

- Image routes append a marker rather than changing image pixels, and are not robust steganography.
- Audio LSB supports uncompressed PCM at 8, 16, 24, or 32 bits per sample only. Ultrasonic FSK is limited to 48 kHz, 16-bit, mono WAV and tested file-to-file only.
- Emotion inference requires a separately trained RAVDESS model; no pretrained model is included.
- The in-memory store loses users, OTP state, logs, conversations, and messages at process restart.
- Browser chat keys are not backed up or synchronized; losing browser data or switching devices makes old messages unreadable.
- No trained emotion model is included. A legacy Python joblib model is not compatible with the Java service.
- Production deployment and HTTPS termination are not configured.
