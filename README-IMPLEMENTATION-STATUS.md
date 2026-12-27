# Implementation status

## Present in repository (prototype / unverified)
- Android app structure and basic screens.
- Android MediaProjection consent entry points and foreground-service declaration.
- Accessibility service declaration and Settings shortcut.
- Short-lived six-digit pairing-code flow in the signaling prototype.
- WebSocket signaling relay for pairing approval and WebRTC offer/answer/ICE.
- WebRTC peer-connection and screen-video-track experiments.

## Not verified or not implemented as a working feature
- No successful Gradle build or physical-device test has been recorded.
- Remote screen viewing UI on the receiving phone.
- Reliable screen-capture lifecycle on Android 14/15.
- Remote touch/gesture command protocol and authorization.
- Audio/video calling and participant-consented recording.
- Authenticated device identities and persistent trusted-device records.
- Firebase Cloud Messaging registration and push delivery.
- Reconnect request/approval flow.
- Production TLS deployment, TURN service, security review, and signed APK.

## Trusted-device reconnect

A consent-based design is documented in [TRUSTED-DEVICE-RECONNECT.md](docs/TRUSTED-DEVICE-RECONNECT.md). It is not yet functional. A push notification may request reconnection, but the phone owner must approve it. Force-stopped apps cannot be silently restarted. Trust never grants screen-capture consent or secure lock-screen access.

## Safety and platform constraints
- Android's system consent is required for new MediaProjection capture sessions.
- Accessibility must be enabled by the device owner and may be revoked.
- Secure lock screens and protected content cannot be bypassed.
- No hidden recording, stealth access, hidden persistence, or covert control is supported.
