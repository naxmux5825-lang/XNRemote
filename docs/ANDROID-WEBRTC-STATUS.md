# Android WebRTC integration status

## Added in the current prototype

- Android WebRTC SDK dependency is declared in `app/build.gradle.kts`.
- `SignalingClient` sends and receives the approved signaling message types: `webrtc_offer`, `webrtc_answer`, and `webrtc_ice`.
- `WebRtcPeerConnection` now creates a basic PeerConnection, creates an SDP offer/answer, applies remote descriptions, and sends/accepts ICE candidates.
- `PairingActivity` creates the negotiation object only after the signaling server reports an approved pairing. The user must tap **Start WebRTC negotiation** to initiate an offer.
- The PeerConnection is closed when the pairing screen is destroyed.

## Not implemented yet

- A MediaProjection-backed ScreenCapturerAndroid video track is now attached to the approved PeerConnection through the pairing screen. The user must request Android screen-capture consent, start the visible foreground service, and tap Share screen to paired device. This code has not yet been compiled or tested, so runtime compatibility is unverified.
- No microphone/audio track or call UI is implemented.
- No remote video renderer is implemented.
- Remote touch/control commands are not implemented.
- ICE candidates that arrive before a remote description are not queued yet; some network negotiations may fail.
- A public STUN server alone is not sufficient for reliable connections across restrictive NATs. A properly operated TURN service with short-lived credentials is still needed.
- PeerConnection work is not yet confined to a dedicated executor, and resource/lifecycle behavior needs device testing.

## Security and platform constraints

Only start screen capture after Android's system consent dialog and a visible in-app action. Android may require consent again for a new capture session. Do not silently restart capture. A pairing code is not device authentication. The current in-memory signaling prototype has no authenticated device identity or production-grade session authorization and must not be exposed as a production service. Deploy only behind TLS/WSS after authentication, payload validation, abuse controls, and a security review.

Remote control must remain owner-visible and explicitly approved. Do not attempt to bypass Android secure lock screens, protected system surfaces, or permission dialogs.

## Build status

No Gradle build, dependency-resolution check, or physical-device test has been run from this repository. The new WebRTC API calls are therefore unverified for compilation/runtime compatibility. Do not treat this prototype as a working APK or production-ready remote-access tool.
