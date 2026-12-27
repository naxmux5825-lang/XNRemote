# Pairing backend: required design

The Android client now contains a six-digit display-code generator and a backend contract. It does not yet pair two phones.

## Required server responsibilities

1. Authenticate each installation with a device-bound identity.
2. Create pairing requests with cryptographically random identifiers and short expiry.
3. Rate-limit code guesses and invalidate codes after use or expiry.
4. Show the requesting device's identity on the receiving phone.
5. Require explicit approval on the receiving phone before creating a trusted-device relationship.
6. Exchange only short-lived session credentials over authenticated TLS signaling.
7. Revoke sessions and trusted devices on either device's request.
8. Never treat the six-digit display code as a password or long-term secret.

## Recommended next implementation

Deploy a signaling backend (for example, a small HTTPS/WebSocket service with a database) before enabling real pairing. Store only hashed pairing secrets where practical. Use server-side authorization so one authenticated user cannot enumerate or read another user's pending requests.

## Current limitations

- No backend URL or credentials are configured.
- No network pairing or QR generation is active.
- PairingCode.generate() only creates a display code locally.
- PairingRepository is an interface, not a working network implementation.
- Do not use this build for remote access until server authentication, approval, transport encryption, and security testing are implemented.
