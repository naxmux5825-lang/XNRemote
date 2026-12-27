# WebRTC implementation plan

The signaling prototype relays only offer, answer, and ICE signaling messages after explicit pairing approval.

The Android client still needs:
- WebRTC library integration.
- MediaProjection VirtualDisplay/ImageReader frame source.
- Video track creation and lifecycle handling.
- Audio capture with clear system/user permission prompts.
- STUN/TURN configuration and connectivity tests.
- Session teardown when either participant ends the session.

Do not add remote input messages until device authentication, per-session authorization, owner-visible session state, and abuse controls have been implemented and reviewed.
