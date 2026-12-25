# Flowcharts

## Sign-in (email OTP)
```mermaid
flowchart LR
    A[Email and password] --> B{Valid?}
    B -- No --> C[Count failed attempt]
    B -- Yes --> D[Send OTP] --> E{OTP correct?}
    E -- Yes --> F[Issue JWT]
```

## Encryption
```mermaid
flowchart LR
    A[Plain text] --> B[Random 12-byte nonce] --> C[AES-256-GCM] --> D[Ciphertext, tag, and QR code]
```

## End-to-end chat
```mermaid
flowchart LR
    A[Browser ECDH P-256 private key] --> B[Derive shared AES-GCM key]
    C[Recipient public key] --> B
    D[Plaintext] --> E[Encrypt with random nonce] --> F[Persist ciphertext]
    B --> E
    F --> G[Participant browser verifies tag and decrypts]
```
