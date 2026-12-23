<div align="center">

<img src="https://capsule-render.vercel.app/api?type=waving&color=0:0F2027,100:2C5364&height=180&section=header&text=SecureVault&fontSize=55&fontColor=ffffff" width="100%" alt="SecureVault"/>

### Cybersecurity & Secure Communication Platform

![React](https://img.shields.io/badge/React-20232A?style=for-the-badge&logo=react&logoColor=61DAFB)
![Node.js](https://img.shields.io/badge/Node.js-339933?style=for-the-badge&logo=nodedotjs&logoColor=white)
![Python](https://img.shields.io/badge/Python-3776AB?style=for-the-badge&logo=python&logoColor=white)
![Socket.io](https://img.shields.io/badge/Socket.io-010101?style=for-the-badge&logo=socketdotio&logoColor=white)

[Screenshots](#screenshots) • [Features](#features) • [Architecture](#architecture) • [Run locally](#run-locally)

</div>

## Overview

SecureVault brings encryption, steganography, audit logging, authentication and real-time chat together in one application.

<a id="screenshots"></a>
## 📸 Screenshots

<p align="center">
  <a href="docs/screenshots/dashboard.jpeg"><img src="docs/screenshots/dashboard.jpeg" width="100%" alt="Command Center dashboard"/></a>
  <br/><b>Command Center</b>: threat analytics, traffic graph and system status
</p>

<table>
  <tr>
    <td width="50%" valign="top">
      <a href="docs/screenshots/encryption.jpeg"><img src="docs/screenshots/encryption.jpeg" width="100%" alt="AES-256 encryption screen"/></a>
      <p align="center"><b>AES-256-CBC</b><br/>Encrypt, decrypt and share by QR</p>
    </td>
    <td width="50%" valign="top">
      <a href="docs/screenshots/steganography.jpeg"><img src="docs/screenshots/steganography.jpeg" width="100%" alt="Image steganography screen"/></a>
      <p align="center"><b>Image Steganography</b><br/>LSB message hiding and extraction</p>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <a href="docs/screenshots/blockchain-logs.jpeg"><img src="docs/screenshots/blockchain-logs.jpeg" width="100%" alt="Blockchain audit logs"/></a>
      <p align="center"><b>Audit Logs</b><br/>SHA-256 hash-chained records</p>
    </td>
    <td width="50%" valign="top">
      <a href="docs/screenshots/secure-chat.jpeg"><img src="docs/screenshots/secure-chat.jpeg" width="100%" alt="Room-based chat"/></a>
      <p align="center"><b>Secure Chat</b><br/>Real-time room-based messaging</p>
    </td>
  </tr>
</table>

<a id="features"></a>
## ✨ Features

| Module | What it does |
|---|---|
| 🔐 Encryption | AES-256-CBC encryption and decryption with QR transfer |
| 🕵️ Steganography | Image, audio and DNA-based message hiding |
| ⛓️ Audit trail | SHA-256 hash chain that makes tampering detectable |
| 💬 Chat | Room-based real-time messaging over Socket.io |
| 🔑 Authentication | JWT with email OTP |

<a id="architecture"></a>
## 🏗️ Architecture

```mermaid
flowchart LR
    UI[React client] -->|REST| API[Node.js + Express]
    UI <-->|Socket.io| API
    API --> AUTH[Auth]
    API --> CRYPTO[Crypto]
    API --> STEGO[Steganography]
    API --> LOGS[Audit logs]
    PY[Python Flask service]
```

<a id="run-locally"></a>
## ⚙️ Run Locally

```bash
git clone https://github.com/MANSI-cse/Secure-Vault.git
cd Secure-Vault
npm install
npm start

# Python service (separate terminal)
pip install -r requirements.txt
python app.py
```
