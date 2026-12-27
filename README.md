# XN Remote

XN Remote is an Android-to-Android remote assistance project.

## Project goals

- Pair two Android devices using a secure pairing code or QR code.
- Share the remote device's screen with clear on-device consent.
- Provide remote touch and navigation actions only where Android permissions and platform policies allow.
- Support trusted-device reconnect flows without hidden persistence.
- Add optional audio/video calling with clear participant consent.
- Keep the interface modern, accessible, and available in English.

## Important Android limitations

- The device owner must explicitly approve screen capture sessions through Android's system consent dialog.
- Remote control depends on the target device enabling the required Android accessibility capability and granting any other required permissions.
- Android secure lock screens, protected system surfaces, and apps that block capture or remote interaction cannot be bypassed.
- Android may stop background work because of force-stop, battery restrictions, reboot, or revoked permissions. Persistent connectivity cannot be guaranteed.
- Calls or sessions must never be recorded secretly. Any recording feature must clearly notify participants and obtain their consent.

## Current status

This repository is being initialized. The README describes the intended project; it does not claim that pairing, streaming, remote input, calling, or recording is implemented yet.

## Planned implementation stages

1. Establish the Android app structure and permission/onboarding flow.
2. Implement authenticated device pairing and session signaling.
3. Add consent-based screen sharing.
4. Add permitted remote input through Android Accessibility services.
5. Add audio/video calling and transparent, consent-based recording.
6. Test reconnection, lifecycle behavior, and device compatibility.

## Development

The Android application will be built with Android Studio and Gradle. Build instructions will be added when the initial app module and Gradle configuration are committed.
