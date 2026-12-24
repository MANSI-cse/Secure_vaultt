# SecureVault Documentation

## Layout
| Folder | Contents |
|---|---|
| `backend/` | Express API and Socket.io server (`routes`, `models`, `middleware`, `utils`) |
| `frontend/` | React + Vite client (`src`) |
| `ai_engine/` | Flask service for audio and DNA modes |

## Configuration
Copy `.env.example` to `backend/.env` and set your own values. Never commit that file.

## API
| Service | Method | Path |
|---|---|---|
| Express | POST | `/api/auth/register` |
| Express | POST | `/api/auth/login` |
| Express | POST | `/api/auth/verify-otp` |
| Express | POST | `/api/crypto/encrypt` |
| Express | POST | `/api/crypto/decrypt` |
| Express | GET | `/api/logs` |
| Flask | GET | `/api/ai/health` |
| Flask | POST | `/api/stego/emotion-encode` |
| Flask | POST | `/api/stego/ultrasonic-encode` |
| Flask | POST | `/api/stego/dna-encode` |
| Flask | GET | `/api/stego/download/<filename>` |
