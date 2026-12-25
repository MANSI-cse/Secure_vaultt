# SecureVault Documentation

## Project layout

| Folder | Contents |
|---|---|
| `backend/` | Express API, Socket.IO server, and MongoDB models |
| `frontend/` | React + Vite client for authentication, crypto, audio hiding, logs, and chat |
| `ai_engine/` | Flask APIs for PCM WAV LSB steganography, encrypted DNA, ultrasonic FSK, and optional emotion inference |
| `java/` | Standalone AES-256-GCM utility using the Express payload format |

## Configuration

Copy `.env.example` to `backend/.env`. Set fresh values for `JWT_SECRET` and `AES_SECRET`; the AES secret must be exactly 32 UTF-8 bytes. Keep secrets in the untracked `.env` file, never in source or tests. Set `FRONTEND_URL` to the frontend's exact origin. Express and Socket.IO read it from `backend/.env`; Flask reads it from its process environment. All three allow only that origin; the default is `http://localhost:3000`.

`MONGO_URI` configures persistent MongoDB storage for users, OTP state, audit logs, conversations, and encrypted messages. `EMAIL_USER` and `EMAIL_PASS` configure OTP delivery. `MOCK_EMAIL=true` skips delivery but does not expose the OTP, so it is not a usable login flow. Express limits API requests to 200 per IP per 15 minutes and authentication requests to 20 per IP per 15 minutes; chat sockets allow 60 messages per connection per minute.

## Upload limits

Express image uploads and Flask audio uploads are limited to 10 MiB. Express generates a random stored filename with a sanitized original-name suffix. Flask stores uploads under random names derived only from a sanitized extension and removes temporary input files after processing.

## HTTP API

Express serves on port 5000. Except where noted, its API routes require a bearer JWT.

| Method | Path | Behavior |
|---|---|---|
| POST | `/api/auth/register` | Register with an email and password |
| POST | `/api/auth/login` | Validate credentials and send an email OTP |
| POST | `/api/auth/verify-otp` | Verify the OTP and issue a JWT |
| POST | `/api/crypto/encrypt` | Encrypt text with AES-256-GCM; returns `IV:tag:ciphertext` and QR data |
| POST | `/api/crypto/decrypt` | Authenticate and decrypt an `IV:tag:ciphertext` payload |
| POST | `/api/stego/hide` | Append a text marker to a PNG-derived output file |
| POST | `/api/stego/extract` | Read an appended text marker |
| GET | `/api/logs` | Read recent MongoDB-backed audit records |
| PUT | `/api/chat/keys` | Publish the authenticated user's P-256 public key |
| GET | `/api/chat/conversations` | List conversations the authenticated user belongs to |
| POST | `/api/chat/conversations` | Create or retrieve a direct conversation by recipient email |
| GET | `/api/chat/conversations/:id/messages` | Read ciphertext history for a conversation member |

Socket.IO chat events are `join_room` (conversation ID) and `send_message` (`conversationId` plus an AES-GCM payload). The server checks membership for both operations and persists only the encrypted payload. The browser derives a shared key using ECDH P-256 and holds its non-extractable private key in IndexedDB.

The Flask service listens on port 5001. Audio requests use `multipart/form-data` with an `audio` WAV file; encode also requires a `message`. Steganography and download requests require the same bearer JWT as Express.

| Method | Path | Behavior |
|---|---|---|
| GET | `/api/ai/health` | Report service health |
| POST | `/api/stego/audio-encode` | Embed UTF-8 text in PCM sample LSBs; returns metrics and a download URL |
| POST | `/api/stego/audio-decode` | Extract text embedded by the audio encoder |
| POST | `/api/stego/dna-encode` | Encode the submitted form `message` as A/C/G/T bases |
| GET | `/api/stego/download/<filename>` | Download an encoded WAV file |

Audio processing rejects invalid, truncated, unsupported, or over-capacity WAV data with an error. WAV chunks are walked according to the RIFF chunk lengths; the implementation does not assume a 44-byte header. DNA encoding first uses password-derived AES-256-GCM, then A/C/G/T representation.

## Tests

Run the Node tests with `cd backend && npm test`. Run the Python tests from the repository root with `python -m unittest discover -s ai_engine/tests -v`. The GitHub Actions workflow runs both.

## Limitations

- Image routes append a marker rather than changing image pixels, and are not robust steganography.
- Audio LSB supports uncompressed PCM at 8, 16, 24, or 32 bits per sample only. Ultrasonic FSK is limited to 48 kHz, 16-bit, mono WAV and tested file-to-file only.
- Emotion inference requires a separately trained RAVDESS model; no pretrained model is included.
- Browser chat keys are not backed up or synchronized; losing browser data or switching devices makes old messages unreadable.
- Production deployment, HTTPS termination, and production MongoDB provisioning are not configured.
