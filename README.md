# XN Remote

XN Remote is an Android-to-Android remote assistance prototype.

## Project goals

- Pair two Android devices using a short-lived code.
- Share a device screen only with clear owner consent.
- Support permitted remote assistance within Android's permission model.
- Explore trusted-device reconnect requests with explicit owner approval.
- Explore audio/video calling with participant consent.

## Android safety and platform limits

- Android's system screen-capture consent is required for each new MediaProjection session.
- Accessibility access must be enabled by the device owner; remote touch must be explicitly armed for a session.
- Secure lock screens, protected system surfaces, and apps that block capture or interaction cannot be bypassed.
- Force-stop, battery restrictions, reboot, or revoked permissions can stop background operation.
- No hidden persistence, covert recording, or unauthorized remote control is supported.

## Current implementation status

The latest GitHub Actions workflow has successfully completed the Android debug build and backend signaling tests (run 59, commit `8457b3a`). This confirms CI compilation and the included automated signaling tests only. It does **not** prove that screen viewing, remote touch, reconnection, or pairing work end-to-end on physical phones. Those features still require two-device testing.

The signaling backend is an in-memory prototype. It does not provide authenticated device identities, persistent trusted-device records, FCM push notifications, production-grade session authorization, or configured and tested TURN infrastructure. Pairings can be lost when the service restarts or sleeps. Do not use it for unattended or sensitive devices.

## Deployment

A Render Blueprint is provided in `render.yaml`. The repository owner must sign in to Render and authorize deployment. After deployment, use the Render HTTPS/WSS service URL in the app's signaling-server setting. The backend's health endpoint is `/health`.

## Build and test

GitHub Actions produces a debug APK artifact. Install it on two physical Android devices and verify pairing, owner approval, screen capture, remote touch (only after explicitly enabling Accessibility and arming touch), disconnect, and reconnect behavior. Do not treat a successful CI build as a production release.

## Project notes

- [Implementation status](README-IMPLEMENTATION-STATUS.md)
- [Trusted-device reconnect design](docs/TRUSTED-DEVICE-RECONNECT.md)
- [Pairing backend notes](docs/PAIRING-BACKEND.md)
- [WebRTC status](docs/ANDROID-WEBRTC-STATUS.md)
