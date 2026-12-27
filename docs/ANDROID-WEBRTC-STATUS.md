# Android WebRTC integration status

## Implemented in the current prototype

- Android WebRTC SDK dependency and signaling for offer, answer, and ICE.
- PeerConnection creation after the signaling server reports an approved pairing.
- MediaProjection-backed screen capture track and remote video renderer.
- Visible foreground screen-sharing service; capture starts only after the Android system consent flow and the in-app Share action.
- Bounded tap/swipe Data Channel path. Remote gestures remain disabled until Accessibility is manually enabled and the user arms the current approved session on the controlled phone.
- Stream quality presets and ICE candidate queuing.
- Caller-side bounded ICE restart attempts and signaling socket reconnect messaging.
- GitHub Actions has successfully built the Android debug APK and run backend signaling tests.

## Known limitations / not verified

- No physical two-device end-to-end test has been recorded. Video, gesture routing, stop behavior, and lifecycle compatibility are not yet verified on actual Android devices.
- A public STUN server is configured. TURN is optional code/configuration only; no real TURN service or credentials are configured or tested.
- ICE restart is a limited recovery attempt, not guaranteed seamless recovery. A signaling reconnect requires creating a new pairing.
- PeerConnection work and renderer/capture lifecycle still require device testing.
- No microphone/audio track or call UI is implemented.
- Firebase token upload, authenticated device identities, persistent trusted-device records, and trusted-device reconnect approval are not implemented.
- The signaling backend is an in-memory prototype with no account authentication. Do not expose it publicly as a production service without TLS/WSS, authentication, durable authorization, monitoring, rate-limit hardening, and security review.
- A debug APK is not a signed production release.

## Consent and Android platform constraints

Only start screen capture after Android's system consent dialog and an explicit in-app action. Android may require consent again for a new capture session. Accessibility must be enabled by the device owner. Remote touch is off by default and must be explicitly armed on the controlled device for the approved session. Do not bypass secure lock screens, protected content, permission dialogs, or owner consent.
