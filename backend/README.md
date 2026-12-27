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


## Deploy with Render

The repository includes a Render Blueprint at the repository root (`render.yaml`) and a Dockerfile for this service.

1. Sign in to Render and choose **New → Blueprint**.
2. Connect the `naxmux5825-lang/XNRemote` GitHub repository.
3. Review the `xnremote-signaling` web service and deploy it.
4. Wait for the service health check at `/health` to pass.
5. Copy the assigned HTTPS service host and change the scheme to `wss://` for the Android app's Secure server URL field.

Render terminates TLS for its public HTTPS endpoint; the Android app must use the resulting `wss://` address. Do not use a plain `ws://` URL.

## Before using with real devices

This remains a prototype signaling relay, not a production-secure remote access service. It currently has no authenticated account/device identity, durable session authorization, or independent security audit. Pairing state is in memory and is lost when the service restarts or sleeps. Do not use it for unattended access or sensitive devices. Only use sessions that the device owner explicitly approves, keep the Android screen-sharing notification visible, and stop sharing when finished.

A public deployment is not created automatically by committing this file. It requires the repository owner to sign in to the hosting provider and authorize the deployment. Hosting availability, sleep behavior, and pricing depend on the provider's current plan.
