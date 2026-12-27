# Implementation status

## Included in this commit
- Initial Android Gradle/Kotlin project structure.
- Main screen with screen-share consent launch and Accessibility Settings shortcut.
- Foreground service declaration for Android MediaProjection.
- Accessibility service declaration with gesture capability.

## Not implemented yet
- Device identity, QR/code pairing, authentication, and signaling backend.
- Screen frame capture pipeline (VirtualDisplay/ImageReader) and WebRTC transport.
- Remote gesture message protocol and session authorization.
- Audio/video calls, participant consent workflow, and recording.
- Reconnection/push notification service.
- Automated tests, CI build, signed APK.

## Safety and platform constraints
- Screen capture requires Android's system consent flow for each new capture session.
- Accessibility must be enabled by the device owner in Android Settings.
- Secure lock screens and protected content cannot be bypassed.
- No hidden recording, stealth access, or covert persistence is supported.
