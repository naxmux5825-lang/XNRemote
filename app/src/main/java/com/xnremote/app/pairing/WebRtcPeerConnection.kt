package com.xnremote.app.pairing

import android.content.Context
import org.json.JSONObject
import org.webrtc.IceCandidate
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription

/**
 * Minimal SDP/ICE negotiation layer.
 *
 * This class intentionally does not create screen/audio tracks or accept remote input.
 * The user must first approve pairing in the app. A production deployment also needs
 * authenticated device identities and a reviewed TURN/STUN configuration.
 */
class WebRtcPeerConnection(
    context: Context,
    private val signaling: SignalingClient,
    private val onState: (String) -> Unit
) {
    private val appContext = context.applicationContext
    private var factory: PeerConnectionFactory? = null
    private var peer: PeerConnection? = null

    fun startAsCaller() {
        ensurePeer()
        val activePeer = peer ?: return
        activePeer.createOffer(object : SdpObserver {
            override fun onCreateSuccess(description: SessionDescription) {
                activePeer.setLocalDescription(object : SdpObserver {
                    override fun onSetSuccess() {
                        signaling.sendWebRtc(
                            "webrtc_offer",
                            JSONObject().put("sdp", description.description)
                        )
                        onState("Offer sent; waiting for answer")
                    }
                    override fun onSetFailure(error: String) = onState("Could not set local offer: $error")
                    override fun onCreateSuccess(description: SessionDescription) {}
                    override fun onCreateFailure(error: String) {}
                }, description)
            }
            override fun onCreateFailure(error: String) = onState("Could not create offer: $error")
            override fun onSetSuccess() {}
            override fun onSetFailure(error: String) {}
        }, MediaConstraintsFactory.basic())
    }

    fun acceptOffer(sdp: String) {
        ensurePeer()
        val activePeer = peer ?: return
        val offer = SessionDescription(SessionDescription.Type.OFFER, sdp)
        activePeer.setRemoteDescription(object : SdpObserver {
            override fun onSetSuccess() {
                activePeer.createAnswer(object : SdpObserver {
                    override fun onCreateSuccess(description: SessionDescription) {
                        activePeer.setLocalDescription(object : SdpObserver {
                            override fun onSetSuccess() {
                                signaling.sendWebRtc(
                                    "webrtc_answer",
                                    JSONObject().put("sdp", description.description)
                                )
                                onState("Answer sent")
                            }
                            override fun onSetFailure(error: String) = onState("Could not set local answer: $error")
                            override fun onCreateSuccess(description: SessionDescription) {}
                            override fun onCreateFailure(error: String) {}
                        }, description)
                    }
                    override fun onCreateFailure(error: String) = onState("Could not create answer: $error")
                    override fun onSetSuccess() {}
                    override fun onSetFailure(error: String) {}
                }, MediaConstraintsFactory.basic())
            }
            override fun onSetFailure(error: String) = onState("Could not apply remote offer: $error")
            override fun onCreateSuccess(description: SessionDescription) {}
            override fun onCreateFailure(error: String) {}
        }, offer)
    }

    fun acceptAnswer(sdp: String) {
        val activePeer = peer ?: run {
            onState("Cannot apply answer: no active peer connection")
            return
        }
        activePeer.setRemoteDescription(object : SdpObserver {
            override fun onSetSuccess() = onState("Remote answer applied")
            override fun onSetFailure(error: String) = onState("Could not apply remote answer: $error")
            override fun onCreateSuccess(description: SessionDescription) {}
            override fun onCreateFailure(error: String) {}
        }, SessionDescription(SessionDescription.Type.ANSWER, sdp))
    }

    fun acceptIce(payload: JSONObject) {
        val candidate = IceCandidate(
            payload.optString("sdpMid").takeIf { it.isNotBlank() },
            payload.optInt("sdpMLineIndex"),
            payload.optString("candidate")
        )
        if (candidate.sdp.isBlank()) {
            onState("Ignored invalid ICE candidate")
            return
        }
        if (peer?.addIceCandidate(candidate) != true) {
            onState("ICE candidate could not be added")
        }
    }

    private fun ensurePeer() {
        if (peer != null) return
        if (factory == null) {
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(appContext)
                    .createInitializationOptions()
            )
            factory = PeerConnectionFactory.builder().createPeerConnectionFactory()
        }
        val iceServers = listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer()
        )
        val config = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
        }
        peer = factory?.createPeerConnection(config, object : PeerConnection.Observer {
            override fun onSignalingChange(state: PeerConnection.SignalingState) {}
            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) {
                onState("ICE connection: $state")
            }
            override fun onIceConnectionReceivingChange(receiving: Boolean) {}
            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState) {}
            override fun onIceCandidate(candidate: IceCandidate) {
                signaling.sendWebRtc(
                    "webrtc_ice",
                    JSONObject()
                        .put("sdpMid", candidate.sdpMid)
                        .put("sdpMLineIndex", candidate.sdpMLineIndex)
                        .put("candidate", candidate.sdp)
                )
            }
            override fun onIceCandidatesRemoved(candidates: Array<IceCandidate>) {}
            override fun onAddStream(stream: org.webrtc.MediaStream) {}
            override fun onRemoveStream(stream: org.webrtc.MediaStream) {}
            override fun onDataChannel(channel: org.webrtc.DataChannel) {}
            override fun onRenegotiationNeeded() {}
            override fun onAddTrack(receiver: org.webrtc.RtpReceiver, streams: Array<out org.webrtc.MediaStream>) {}
        })
        if (peer == null) onState("Could not create peer connection")
    }

    fun close() {
        peer?.close()
        peer?.dispose()
        peer = null
        factory?.dispose()
        factory = null
    }
}

private object MediaConstraintsFactory {
    fun basic() = org.webrtc.MediaConstraints()
}
