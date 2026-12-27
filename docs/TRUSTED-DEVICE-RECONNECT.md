# Trusted-device reconnect (safe implementation plan)

## User-visible behavior

1. A device owner starts a pairing session and approves the other device.
2. Both owners see the peer identity and explicitly choose **Trust this device**.
3. The app stores a revocable trust record locally. A trust record is not a session token and does not grant screen-capture or Accessibility permission.
4. Later, the trusted peer may send a reconnect request through the backend. The receiving device gets a clearly labelled Android notification. The owner taps it and approves the session in XN Remote.
5. A foreground service may keep an already-approved, visible session alive while Android permits it. The persistent notification includes a Stop action.
6. Screen sharing starts only after the device owner grants the Android MediaProjection prompt for that capture session. The secure lock screen is never bypassed.

## Android limits

- Force-stop prevents background delivery/restart until the user launches the app again.
- Android may defer or stop background work due to battery, standby, reboot, or vendor policies.
- FCM can deliver a reconnect *request*; it cannot silently launch the app into remote control.
- Android 14+ MediaProjection consent is session-scoped. Do not cache/reuse a capture Intent as permanent consent.
- A trusted device does not imply permission to view/control the phone. Each reconnect requires an explicit approval notification/action.
- No hidden boot receiver, hidden foreground service, overlay, credential capture, or remote lock-screen unlock is allowed.

## Required production components (not yet implemented)

- Firebase project and Firebase Cloud Messaging configuration for Android.
- Authenticated device identities (for example, account-bound public-key identities); do not use a six-digit pairing code as an identity credential.
- Backend database for revocable device trust records and push-token registration.
- Short-lived, single-use reconnect challenges bound to both device identities; replay protection and rate limiting.
- TLS-only WSS and authenticated signaling. Do not accept unauthenticated peer IDs from clients.
- Push notification containing only an opaque request ID; no remote-control commands in push payloads.
- Owner approval UI, audit history, revoke-trust action, and a visible active-session notification.
- TURN deployment and security review before production WebRTC use.

## Current status

This repository currently has only an in-memory pairing/signaling prototype. It has no account authentication, persistent trusted-device store, FCM setup, push-token registration, reconnect endpoint, or production session authorization. Therefore trusted reconnect is **not functional yet**. The current six-digit code is for initial pairing only and must not be reused as a reconnect secret.

## Suggested implementation order

1. Add authenticated device identity and persistent trust records.
2. Add FCM token registration and a notification-only reconnect request.
3. Add owner approval and one-time reconnect challenge exchange.
4. Add visible foreground-session lifecycle and Stop action.
5. Test force-stop, reboot, battery restrictions, permission revocation, and Android 14/15 behavior on real devices.
