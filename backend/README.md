# XN Remote signaling service

This is an early signaling prototype for an explicit-approval remote assistance flow.

## Run locally

Requires Node.js 20+.

```sh
cd backend
npm install
npm start
```

Health check: `GET /health`

## WebSocket message flow

1. Owner sends `{"type":"create_pairing"}`.
2. Server returns `pairing_created` with a short-lived six-digit code.
3. Peer sends `{"type":"join_pairing","code":"123456","deviceLabel":"My Android"}`.
4. Owner receives `approval_required` and must approve or reject.
5. Only after approval does the server relay WebRTC offer, answer, and ICE messages.
6. Either side can send `end_session`.

## Important prototype limitations

- Pairings and sessions are in memory; restarting the service clears them.
- There is no account/device authentication yet.
- The prototype does not provide end-to-end encryption for signaling payloads.
- Production deployment MUST use HTTPS/WSS behind a correctly configured TLS proxy.
- Add authenticated device identities, persistent revocation, audit events, stronger abuse prevention, and security review before real use.
- The server intentionally does not relay arbitrary remote-control commands.
- A pairing code is temporary and is not a user password.
