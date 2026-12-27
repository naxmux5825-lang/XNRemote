# Implementation status

## Automated build and tests
- GitHub Actions run #50 completed successfully for commit `f61ae278c3c8eda5d15a366307bd09476e889393`.
- `android-debug`: Gradle debug APK build and artifact upload passed.
- `signaling-tests`: backend Node.js signaling integration tests passed.
- These checks verify compilation and backend test cases, not live Android-to-Android behavior.

## Present in repository
- Android pairing UI with six-digit pairing codes and explicit incoming-request approval.
- WebSocket signaling relay for pairing approval and WebRTC offer/answer/ICE.
- WebRTC screen-capture track and remote video renderer.
- Android MediaProjection consent flow and visible foreground screen-sharing notification.
- Bounded tap/swipe remote gesture Data Channel path. It remains disabled until Accessibility is manually enabled in Android Settings and the user arms it for the approved session.
- Stream quality presets (1080p, 720p, 480p, 360p).
- Queued ICE candidates and caller-side ICE restart attempts.
- Signaling reconnect with a prompt to create a new pairing after transport recovery.
- Optional TURN configuration through Gradle properties.

## Still requires real devices or external configuration
- Two-phone end-to-end test: pairing, approval, screen video, remote gestures, stop/end behavior.
- Android 14/15+ MediaProjection and Accessibility lifecycle checks across target devices.
- Network interruption and ICE recovery tests on Wi-Fi/mobile data.
- A real TURN service and valid credentials; TURN code support alone does not provide relay service.
- Production backend deployment with HTTPS/WSS, authenticated device identity, durable pairing/session authorization, and operational monitoring.
- Security review, signed release APK, and release installation test.
- Audio/video calling and participant-consented recording are not complete.
- Firebase push registration/delivery and trusted-device reconnect are not complete.

## Consent and platform constraints
- New MediaProjection sessions require Android's system screen-capture consent.
- Accessibility must be enabled by the device owner and can be revoked.
- Remote touch is off by default and must be explicitly armed on the controlled phone for the approved session.
- Secure lock screens and protected content cannot be bypassed.
- No hidden recording, stealth access, hidden persistence, or covert control is supported.

## Release status
The current verified artifact is a **debug APK**, not a signed production release. Do not distribute it as a production build. A release build needs a signing key and a secure signing configuration.