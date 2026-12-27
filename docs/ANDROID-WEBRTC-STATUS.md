# Android WebRTC integration status

The Android module now declares the WebRTC SDK dependency and the signaling client can send the three allowed signaling message types:
- `webrtc_offer`
- `webrtc_answer`
- `webrtc_ice`

## Still required before a live call works

- Initialize PeerConnectionFactory with application context.
- Create and dispose PeerConnection on a dedicated executor.
- Configure STUN and TURN servers (TURN credentials must be short-lived).
- Convert MediaProjection output into a WebRTC video track using the supported screen-capture capturer flow.
- Exchange SDP offer/answer and ICE candidates through the signaling channel.
- Add a remote video renderer and session lifecycle UI.
- Add explicit microphone permission and call consent for audio.
- Test on physical devices across Wi-Fi and mobile networks.

## Security notes

Only start capture after the Android system consent dialog and a visible in-app action. Do not silently restart capture after consent expires. Never treat a pairing code as device authentication. Production signaling must use WSS, authenticated device identities, per-session authorization, and abuse controls.

## Build status

No Gradle build or device test has been run in this repository yet. Dependency resolution and API compatibility must be verified by Android Studio/CI before claiming this feature works.
