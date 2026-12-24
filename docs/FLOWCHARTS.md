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
    A[Plain text] --> B[Random IV] --> C[AES-256-CBC] --> D[Cipher text and QR code]
```
