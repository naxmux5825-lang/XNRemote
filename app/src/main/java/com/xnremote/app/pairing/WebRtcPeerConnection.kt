package com.xnremote.app.pairing

import android.content.Context
import android.content.Intent
import android.util.DisplayMetrics
import android.view.WindowManager
import org.webrtc.EglBase
import org.webrtc.ScreenCapturerAndroid
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoSink
import org.json.JSONObject
import org.webrtc.IceCandidate
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.DataChannel
import java.nio.charset.StandardCharsets
import android.os.Handler
import android.os.Looper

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
    private var eglBase: EglBase? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var screenCapturer: ScreenCapturerAndroid? = null
    private var screenVideoSource: VideoSource? = null
    private var screenVideoTrack: VideoTrack? = null
    private var captureWidth = 0
    private var captureHeight = 0
    private var captureFps = 15
    private var remoteVideoSink: VideoSink? = null
    private var remoteVideoTrack: VideoTrack? = null
    private var inputDataChannel: DataChannel? = null
    private val pendingIceCandidates = mutableListOf<IceCandidate>()
    private val recoveryHandler = Handler(Looper.getMainLooper())
    private var isOfferer = false
    private var iceRestartInProgress = false
    private var iceRestartAttempts = 0
    private var iceRecoveryTask: Runnable? = null

    /** Attach a visible renderer owned by the approved viewing activity. */
    fun attachRemoteRenderer(renderer: SurfaceViewRenderer) {
        ensurePeer()
        val egl = eglBase ?: run { onState("Video renderer is not ready"); return }
        try {
            renderer.init(egl.eglBaseContext, null)
            renderer.setEnableHardwareScaler(true)
            renderer.setMirror(false)
            remoteVideoSink = renderer
            remoteVideoTrack?.addSink(renderer)
        } catch (error: Exception) {
            onState("Could not initialize video renderer: " + (error.message ?: "unknown error"))
        }
    }

    fun detachRemoteRenderer() {
        val sink = remoteVideoSink
        if (sink != null) remoteVideoTrack?.removeSink(sink)
        remoteVideoSink = null
    }

    /** Start capture only after Android screen-capture consent and foreground service start. */
    fun startScreenCapture(resultData: Intent) {
        ensurePeer()
        if (screenCapturer != null) { onState("Screen capture is already active"); return }
        val activeFactory = factory ?: run { onState("WebRTC factory is not ready"); return }
        try {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            (appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
            if (eglBase == null) eglBase = EglBase.create()
            surfaceTextureHelper = SurfaceTextureHelper.create("XNRemoteScreenCapture", eglBase!!.eglBaseContext)
            val source = activeFactory.createVideoSource(true)
            screenVideoSource = source
            val capturer = ScreenCapturerAndroid(resultData, object : android.media.projection.MediaProjection.Callback() {
                override fun onStop() {
                    onState("Android stopped screen capture")
                    stopScreenCapture()
                    appContext.stopService(Intent(appContext, com.xnremote.app.ScreenCaptureService::class.java))
                }
            })
            screenCapturer = capturer
            capturer.initialize(surfaceTextureHelper, appContext, source.capturerObserver)
            captureWidth = metrics.widthPixels
            captureHeight = metrics.heightPixels
            captureFps = 15
            capturer.startCapture(captureWidth, captureHeight, captureFps)
            val track = activeFactory.createVideoTrack("xnremote-screen", source)
            screenVideoTrack = track
            if (peer?.addTrack(track, listOf("xnremote-screen-stream")) == null) {
                stopScreenCapture(); onState("Could not attach screen video track"); return
            }
            onState("Screen is being shared to the approved session")
        } catch (error: Exception) {
            stopScreenCapture(); onState("Could not start screen capture: " + (error.message ?: "unknown error"))
        }
    }

    /** Change capture size while sharing; MediaProjection remains active. */
    fun changeScreenCaptureQuality(maxLongEdge: Int, fps: Int = 15) {
        val capturer = screenCapturer ?: run { onState("Start screen sharing before changing quality"); return }
        if (maxLongEdge !in setOf(1920, 1280, 854, 640)) { onState("Unsupported screen resolution preset"); return }
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        (appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
        val sourceLong = maxOf(metrics.widthPixels, metrics.heightPixels).coerceAtLeast(1)
        val sourceShort = minOf(metrics.widthPixels, metrics.heightPixels).coerceAtLeast(1)
        val scale = minOf(1f, maxLongEdge.toFloat() / sourceLong.toFloat())
        var width = (sourceShort * scale).toInt().coerceAtLeast(2)
        var height = (sourceLong * scale).toInt().coerceAtLeast(2)
        width -= width % 2
        height -= height % 2
        try {
            capturer.changeCaptureFormat(width, height, fps.coerceIn(10, 20))
            captureWidth = width
            captureHeight = height
            captureFps = fps.coerceIn(10, 20)
            onState("Screen quality changed to ${width}×${height} at ${captureFps} FPS")
        } catch (error: Exception) { onState("Could not change screen quality: " + (error.message ?: "unknown error")) }
    }

    fun stopScreenCapture() {
        // Clear the reference before stopCapture(): MediaProjection may invoke onStop
        // synchronously, and the callback must not recursively stop the same capturer.
        val capturer = screenCapturer
        screenCapturer = null
        try { capturer?.stopCapture() } catch (_: Exception) {}
        try { capturer?.dispose() } catch (_: Exception) {}
        screenVideoTrack?.setEnabled(false)
        screenVideoTrack?.dispose()
        screenVideoTrack = null
        screenVideoSource?.dispose()
        screenVideoSource = null
        surfaceTextureHelper?.dispose()
        surfaceTextureHelper = null
    }
    fun startAsCaller() {
        ensurePeer()
        isOfferer = true
        val activePeer = peer ?: return
        if (inputDataChannel == null) {
            inputDataChannel = activePeer.createDataChannel("approved-input", DataChannel.Init())
            inputDataChannel?.registerObserver(inputChannelObserver())
        }
        createAndSendOffer(activePeer, iceRestart = false)
    }

    private fun createAndSendOffer(activePeer: PeerConnection, iceRestart: Boolean) {
        val constraints = MediaConstraintsFactory.basic()
        if (iceRestart) constraints.mandatory.add(org.webrtc.MediaConstraints.KeyValuePair("IceRestart", "true"))
        activePeer.createOffer(object : SdpObserver {
            override fun onCreateSuccess(description: SessionDescription) {
                activePeer.setLocalDescription(object : SdpObserver {
                    override fun onSetSuccess() {
                        signaling.sendWebRtc("webrtc_offer", JSONObject().put("sdp", description.description))
                        onState(if (iceRestart) "ICE restart offer sent; restoring connection…" else "Offer sent; waiting for answer")
                    }
                    override fun onSetFailure(error: String) { iceRestartInProgress = false; onState("Could not set local offer: $error") }
                    override fun onCreateSuccess(description: SessionDescription) {}
                    override fun onCreateFailure(error: String) {}
                }, description)
            }
            override fun onCreateFailure(error: String) { iceRestartInProgress = false; onState("Could not create offer: $error") }
            override fun onSetSuccess() {}
            override fun onSetFailure(error: String) {}
        }, constraints)
    }

    private fun scheduleIceRecovery(immediate: Boolean = false) {
        if (!isOfferer || iceRestartInProgress || iceRestartAttempts >= MAX_ICE_RESTARTS || peer == null || iceRecoveryTask != null) return
        val task = Runnable {
            iceRecoveryTask = null
            val activePeer = peer ?: return@Runnable
            val state = activePeer.iceConnectionState()
            if (state == PeerConnection.IceConnectionState.CONNECTED || state == PeerConnection.IceConnectionState.COMPLETED) return@Runnable
            iceRestartAttempts++
            iceRestartInProgress = true
            onState("Network interrupted. Trying ICE recovery ($iceRestartAttempts/$MAX_ICE_RESTARTS)…")
            createAndSendOffer(activePeer, iceRestart = true)
        }
        iceRecoveryTask = task
        recoveryHandler.postDelayed(task, if (immediate) 0L else 5_000L)
    }

    private fun clearIceRecovery() {
        iceRecoveryTask?.let(recoveryHandler::removeCallbacks)
        iceRecoveryTask = null
        iceRestartInProgress = false
        iceRestartAttempts = 0
    }
    fun acceptOffer(sdp: String) {
        ensurePeer()
        val activePeer = peer ?: return
        val offer = SessionDescription(SessionDescription.Type.OFFER, sdp)
        activePeer.setRemoteDescription(object : SdpObserver {
            override fun onSetSuccess() {
                flushPendingIceCandidates()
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
            override fun onSetSuccess() {
                flushPendingIceCandidates()
                onState("Remote answer applied")
            }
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
        val activePeer = peer
        if (activePeer == null || activePeer.remoteDescription == null) {
            // ICE may arrive before the SDP offer/answer over the signaling socket.
            pendingIceCandidates.add(candidate)
            return
        }
        if (!activePeer.addIceCandidate(candidate)) {
            onState("ICE candidate could not be added")
        }
    }

    private fun flushPendingIceCandidates() {
        val activePeer = peer ?: return
        if (activePeer.remoteDescription == null) return
        val queued = pendingIceCandidates.toList()
        pendingIceCandidates.clear()
        queued.forEach { candidate ->
            if (!activePeer.addIceCandidate(candidate)) {
                onState("A queued ICE candidate could not be added")
            }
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
        val iceServers = mutableListOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer()
        )
        val turnUrl = com.xnremote.app.BuildConfig.TURN_URL.trim()
        val turnUsername = com.xnremote.app.BuildConfig.TURN_USERNAME
        val turnCredential = com.xnremote.app.BuildConfig.TURN_CREDENTIAL
        if ((turnUrl.startsWith("turn:") || turnUrl.startsWith("turns:")) &&
            turnUsername.isNotBlank() && turnCredential.isNotBlank()) {
            iceServers.add(
                PeerConnection.IceServer.builder(turnUrl)
                    .setUsername(turnUsername)
                    .setPassword(turnCredential)
                    .createIceServer()
            )
        }
        val config = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
        }
        if (eglBase == null) eglBase = EglBase.create()
        peer = factory?.createPeerConnection(config, object : PeerConnection.Observer {
            override fun onSignalingChange(state: PeerConnection.SignalingState) {}
            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) {
                onState("ICE connection: $state")
                when (state) {
                    PeerConnection.IceConnectionState.CONNECTED,
                    PeerConnection.IceConnectionState.COMPLETED -> clearIceRecovery()
                    PeerConnection.IceConnectionState.DISCONNECTED -> scheduleIceRecovery()
                    PeerConnection.IceConnectionState.FAILED -> scheduleIceRecovery(immediate = true)
                    else -> Unit
                }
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
            override fun onDataChannel(channel: DataChannel) {
                inputDataChannel?.unregisterObserver()
                inputDataChannel?.dispose()
                inputDataChannel = channel
                channel.registerObserver(inputChannelObserver())
                onState("Secure peer data channel received; remote touch remains disabled until enabled on this phone")
            }
            override fun onRenegotiationNeeded() {}
            override fun onAddTrack(receiver: org.webrtc.RtpReceiver, streams: Array<out org.webrtc.MediaStream>) {
                val track = receiver.track() as? VideoTrack
                if (track != null) {
                    remoteVideoTrack?.let { old -> remoteVideoSink?.let(old::removeSink) }
                    remoteVideoTrack = track
                    remoteVideoSink?.let(track::addSink)
                    onState(if (remoteVideoSink != null) "Remote screen video track received" else "Remote video received; viewer renderer is not attached yet")
                }
            }
        })
        if (peer == null) onState("Could not create peer connection")
    }

    private fun inputChannelObserver() = object : DataChannel.Observer {
        override fun onBufferedAmountChange(previousAmount: Long) = Unit
        override fun onStateChange() {
            onState("Remote input channel: " + (inputDataChannel?.state()?.name ?: "closed"))
        }
        override fun onMessage(buffer: DataChannel.Buffer) {
            if (buffer.binary || buffer.data.remaining() > 1024) return
            val bytes = ByteArray(buffer.data.remaining())
            buffer.data.get(bytes)
            val accepted = com.xnremote.app.RemoteAccessibilityService.receiveRemoteGesture(
                String(bytes, StandardCharsets.UTF_8)
            )
            if (!accepted) onState("Remote touch command ignored: control is not enabled on this phone")
        }
    }

    /** Send a normalized tap/swipe only over an open, approved peer data channel. */
    fun sendRemoteGesture(command: JSONObject): Boolean {
        val channel = inputDataChannel ?: return false
        if (channel.state() != DataChannel.State.OPEN || command.toString().length > 1024) return false
        val bytes = java.nio.ByteBuffer.wrap(command.toString().toByteArray(StandardCharsets.UTF_8))
        return channel.send(DataChannel.Buffer(bytes, false))
    }

    fun close() {
        clearIceRecovery()
        recoveryHandler.removeCallbacksAndMessages(null)
        pendingIceCandidates.clear()
        inputDataChannel?.unregisterObserver()
        inputDataChannel?.close()
        inputDataChannel?.dispose()
        inputDataChannel = null
        stopScreenCapture()
        detachRemoteRenderer()
        remoteVideoTrack = null
        peer?.close()
        peer?.dispose()
        peer = null
        factory?.dispose()
        factory = null
        eglBase?.release()
        eglBase = null
    }
}

private object MediaConstraintsFactory {
    fun basic() = org.webrtc.MediaConstraints()
}

private const val MAX_ICE_RESTARTS = 2
