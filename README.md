# XN Remote

XN Remote is an Android-to-Android remote assistance project.

## Project goals

- Pair two Android devices using a short-lived code or QR code.
- Share a device screen only with clear owner consent.
- Support permitted remote assistance within Android's permission model.
- Offer trusted-device reconnect requests with explicit owner approval.
- Add audio/video calling with participant consent.

## Android safety and platform limits

- Android's system screen-capture consent is required for each new MediaProjection session.
- Accessibility access must be enabled by the device owner.
- Secure lock screens, protected system surfaces, and apps that block capture or interaction cannot be bypassed.
- Force-stop, battery restrictions, reboot, or revoked permissions can stop background operation.
- No hidden persistence, covert recording, or unauthorized remote control is supported.

## Current implementation status

The repository contains an early Android UI, pairing/signaling prototype, and WebRTC negotiation/screen-track experiments. These components have **not been verified by a successful Gradle build or real-device test**. Remote screen viewing, remote touch control, calls, and trusted reconnect must not be considered working features yet.

The signaling backend is an in-memory prototype. It does not yet provide authenticated device identities, persistent trusted-device records, FCM push notifications, production-grade session authorization, or TURN infrastructure.

See:
- [Implementation status](README-IMPLEMENTATION-STATUS.md)
- [Trusted-device reconnect design](docs/TRUSTED-DEVICE-RECONNECT.md)
- [Pairing backend notes](docs/PAIRING-BACKEND.md)
- [WebRTC status](docs/ANDROID-WEBRTC-STATUS.md)

## Build

Open the project in Android Studio and allow Gradle sync. A successful debug APK is produced by the GitHub Actions workflow. The APK artifact is available from the repository Actions run; install and test it on two physical Android devices before treating the app as ready.
