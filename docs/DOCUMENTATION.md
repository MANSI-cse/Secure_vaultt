# SecureVault Documentation

## Project layout

| Folder | Contents |
|---|---|
| `backend/` | Express API, Socket.IO server, in-memory user and audit-log models |
| `frontend/` | React + Vite client shell; most pages are placeholders |
| `ai_engine/` | Flask APIs for PCM WAV LSB steganography and DNA base encoding |
| `java/` | Standalone AES-256-CBC utility using the Express payload format |

## Configuration

Copy `.env.example` to `backend/.env`. Set fresh values for `JWT_SECRET` and `AES_SECRET`; the AES secret must be exactly 32 UTF-8 bytes. Keep secrets in the untracked `.env` file, never in source or tests. Set `FRONTEND_URL` to the frontend's exact origin. Express and Socket.IO read it from `backend/.env`; Flask reads it from its process environment. All three allow only that origin; the default is `http://localhost:3000`.

`EMAIL_USER` and `EMAIL_PASS` configure OTP email delivery. `MOCK_EMAIL=true` skips delivery but does not expose the OTP, so it is not a usable login flow. The application currently keeps users and logs in memory, so they are lost on restart.

## Upload limits

Express image uploads and Flask audio uploads are limited to 10 MiB. Express generates a random stored filename with a sanitized original-name suffix. Flask stores uploads under random names derived only from a sanitized extension and removes temporary input files after processing.

## HTTP API

Express serves on port 5000. Except where noted, its API routes require a bearer JWT.

| Method | Path | Behavior |
|---|---|---|
| POST | `/api/auth/register` | Register with an email and password |
| POST | `/api/auth/login` | Validate credentials and send an email OTP |
| POST | `/api/auth/verify-otp` | Verify the OTP and issue a JWT |
| POST | `/api/crypto/encrypt` | Encrypt text with AES-256-CBC; returns ciphertext and QR data |
| POST | `/api/crypto/decrypt` | Decrypt an `IV:ciphertext` payload |
| POST | `/api/stego/hide` | Append a text marker to a PNG-derived output file |
| POST | `/api/stego/extract` | Read an appended text marker |
| GET | `/api/logs` | Read recent in-memory audit records |

The Flask service listens on port 5001. Audio requests use `multipart/form-data` with an `audio` WAV file; encode also requires a `message`.

| Method | Path | Behavior |
|---|---|---|
| GET | `/api/ai/health` | Report service health |
| POST | `/api/stego/audio-encode` | Embed UTF-8 text in PCM sample LSBs; returns metrics and a download URL |
| POST | `/api/stego/audio-decode` | Extract text embedded by the audio encoder |
| POST | `/api/stego/dna-encode` | Encode the submitted form `message` as A/C/G/T bases |
| GET | `/api/stego/download/<filename>` | Download an encoded WAV file |

Audio processing rejects invalid, truncated, unsupported, or over-capacity WAV data with an error. WAV chunks are walked according to the RIFF chunk lengths; the implementation does not assume a 44-byte header. DNA encoding is reversible data representation and is not a cryptographic operation.

## Tests

Run the Node tests with `cd backend && npm test`. Run the Python tests from the repository root with `python -m unittest discover -s ai_engine/tests -v`. The GitHub Actions workflow runs both.

## Limitations

- The React client is not connected to the APIs; its login button only invokes a local callback and most pages are placeholders.
- Image routes append a marker rather than changing image pixels, and are not robust steganography.
- Audio LSB supports uncompressed PCM at 8, 16, 24, or 32 bits per sample only. No emotion detection, ultrasonic mode, or trained AI model is implemented.
- DNA encoding is not encryption.
- AES-CBC ciphertext is not authenticated; it is unsuitable for production secrets without an authenticated construction.
- Users, OTP state, and audit logs are in-memory only. Chat is not end-to-end encrypted. Production transport and deployment security are not configured.
