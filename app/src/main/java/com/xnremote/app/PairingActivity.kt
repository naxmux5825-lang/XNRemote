package com.xnremote.app

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.projection.MediaProjectionManager
import android.provider.Settings
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.ArrayAdapter
import android.widget.TextView
import com.xnremote.app.pairing.SignalingClient
import org.json.JSONObject
import org.webrtc.SurfaceViewRenderer

class PairingActivity : Activity() {
    companion object {
        const val EXTRA_ROLE = "xnremote.role"\n        const val EXTRA_REMOTE_CODE = "xnremote.remote_code"
        const val ROLE_SHARE = "share"
        const val ROLE_VIEW = "view"
    }

    private val isSharingRole: Boolean
        get() = intent.getStringExtra(EXTRA_ROLE) != ROLE_VIEW
    private var signaling: SignalingClient? = null
    private lateinit var status: TextView
    private lateinit var codeInput: EditText
    private var pendingRequestId: String? = null
    private val captureRequestCode = 4102
    private var pendingCaptureIntent: Intent? = null
    private var peerConnection: com.xnremote.app.pairing.WebRtcPeerConnection? = null
    private lateinit var remoteVideoView: SurfaceViewRenderer
    private var remoteTouchArmed = false
    private lateinit var qualitySpinner: Spinner
    private val qualityLongEdges = intArrayOf(1920, 1280, 854, 640)
    private var touchStartX = 0f
    private var touchStartY = 0f
    private var touchStartAt = 0L

    private val bg = Color.rgb(9, 15, 29)
    private val card = Color.rgb(19, 29, 49)
    private val muted = Color.rgb(157, 174, 199)
    private val blue = Color.rgb(48, 123, 255)
    private val white = Color.WHITE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        showPairingScreen()
    }

    private fun showPairingScreen() {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(24), dp(22), dp(30))
            setBackgroundColor(bg)
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(content)
            setBackgroundColor(bg)
        }

        content.addView(makeText(
            if (isSharingRole) "XN REMOTE  /  SHARE SCREEN" else "XN REMOTE  /  VIEW SCREEN",
            11f, Color.rgb(116, 174, 255), true
        ))
        content.addView(makeText(
            if (isSharingRole) "Share this phone" else "View other phone",
            29f, white, true
        ).apply {
            setPadding(0, dp(15), 0, dp(6))
        })
        content.addView(makeText(
            if (isSharingRole)
                "Create a code. The other phone enters it, then you approve the connection before sharing."
            else
                "Connect to the server and enter the six-digit code shown on the phone being shared.",
            13f, muted, false
        ).apply { setLineSpacing(dp(3).toFloat(), 1f) })

        val serverCard = card()
        serverCard.addView(makeText("1. SECURE SERVER", 11f, muted, true))
        val serverInput = makeInput("Secure server URL (wss://...)").apply {
            setText("wss://xnremote.onrender.com")
            setSelection(text.length)
        }
        serverCard.addView(serverInput, params(top = 12))
        serverCard.addView(button("Connect to server", true) {
            signaling?.close()
            signaling = SignalingClient(
                onEvent = { event -> runOnUiThread { handleEvent(event) } },
                onStatus = { message -> runOnUiThread { status.text = message } }
            )
            signaling?.connect(serverInput.text.toString().trim())
        }, params(top = 12))
        content.addView(serverCard, params(top = 22))

        val pairingCard = card()
        pairingCard.addView(makeText("2. PAIRING CODE", 11f, muted, true))
        pairingCard.addView(makeText("Create a code on one phone, or enter the code shown on the other phone.", 12f, muted, false)
            .apply { setPadding(0, dp(8), 0, dp(12)) })
        val createCodeButton = button("Create pairing code", true) {
            signaling?.createPairing() ?: run { status.text = "Connect to your secure server first" }
        }
        pairingCard.addView(createCodeButton)
        if (!isSharingRole) createCodeButton.visibility = android.view.View.GONE
        codeInput = makeInput("Enter 6-digit code").apply {
            intent.getStringExtra(EXTRA_REMOTE_CODE)?.let { prefill ->
                setText(prefill)
                setSelection(text.length)
            }
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            gravity = Gravity.CENTER
            textSize = 20f
            letterSpacing = 0.18f
        }
        pairingCard.addView(codeInput, params(top = 12))
        val joinCodeButton = button("Join with code", false) {
            if (codeInput.text.length != 6) status.text = "Enter the 6-digit pairing code"
            else signaling?.joinPairing(codeInput.text.toString(), android.os.Build.MODEL ?: "Android device")
                ?: run { status.text = "Connect to your secure server first" }
        }
        pairingCard.addView(joinCodeButton, params(top = 10))
        if (isSharingRole) {
            codeInput.visibility = android.view.View.GONE
            joinCodeButton.visibility = android.view.View.GONE
        }
        content.addView(pairingCard, params(top = 14))

        val approvalCard = card()
        approvalCard.addView(makeText("3. REVIEW CONNECTION REQUEST", 11f, muted, true))
        approvalCard.addView(makeText("Only approve a device you recognize. Reject unexpected requests.", 12f, muted, false)
            .apply { setPadding(0, dp(8), 0, dp(12)) })
        approvalCard.addView(button("Approve incoming request", true) {
            val id = pendingRequestId
            if (id == null) status.text = "No pending request to approve"
            else signaling?.approve(id)
        })
        approvalCard.addView(button("Reject incoming request", false) {
            val id = pendingRequestId
            if (id == null) status.text = "No pending request to reject"
            else signaling?.reject(id)
        }, params(top = 8))
        content.addView(approvalCard, params(top = 14))
        if (!isSharingRole) approvalCard.visibility = android.view.View.GONE

        val shareCard = card()
        shareCard.addView(makeText("4. SCREEN SHARING", 11f, muted, true))
        remoteVideoView = SurfaceViewRenderer(this)
        remoteVideoView.setBackgroundColor(Color.BLACK)
        remoteVideoView.setOnTouchListener { view, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    touchStartX = event.x
                    touchStartY = event.y
                    touchStartAt = android.os.SystemClock.elapsedRealtime()
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val width = view.width.coerceAtLeast(1).toFloat()
                    val height = view.height.coerceAtLeast(1).toFloat()
                    val x1 = (touchStartX / width).coerceIn(0f, 1f).toDouble()
                    val y1 = (touchStartY / height).coerceIn(0f, 1f).toDouble()
                    val x2 = (event.x / width).coerceIn(0f, 1f).toDouble()
                    val y2 = (event.y / height).coerceIn(0f, 1f).toDouble()
                    val swipe = kotlin.math.abs(event.x - touchStartX) + kotlin.math.abs(event.y - touchStartY) > dp(18)
                    val command = JSONObject().put("type", if (swipe) "swipe" else "tap")
                        .put("x", x1).put("y", y1).put("x2", x2).put("y2", y2)
                        .put("durationMs", (android.os.SystemClock.elapsedRealtime() - touchStartAt).coerceIn(100L, 800L))
                    val sent = peerConnection?.sendRemoteGesture(command) == true
                    if (!sent) status.text = "Remote input channel is not ready; ensure the approved session is connected."
                    true
                }
                MotionEvent.ACTION_CANCEL -> true
                else -> true
            }
        }
        shareCard.addView(remoteVideoView, LinearLayout.LayoutParams(-1, dp(220)).apply {
            topMargin = dp(12)
        })

        // The viewer must keep the remote renderer visible even though share-only
        // controls are hidden on this role.
        if (!isSharingRole) {
            shareCard.removeView(remoteVideoView)
            val viewerCard = card()
            viewerCard.addView(makeText("REMOTE SCREEN", 11f, Color.rgb(116, 174, 255), true))
            viewerCard.addView(remoteVideoView, LinearLayout.LayoutParams(-1, dp(300)).apply {
                topMargin = dp(12)
            })
            content.addView(viewerCard, params(top = 14))
        }
        shareCard.addView(makeText("STREAM QUALITY", 11f, Color.rgb(116, 174, 255), true).apply { setPadding(0, dp(16), 0, dp(4)) })
        shareCard.addView(makeText("Choose a lower resolution if the network is slow. You can switch while sharing.", 12f, muted, false))
        qualitySpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@PairingActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("1080p · High quality", "720p · Balanced", "480p · Low data", "360p · Very low data"))
            setSelection(1)
        }
        shareCard.addView(qualitySpinner, params(top = 8))
        shareCard.addView(button("Apply stream quality", false) {
            val edge = qualityLongEdges[qualitySpinner.selectedItemPosition.coerceIn(0, qualityLongEdges.lastIndex)]
            peerConnection?.changeScreenCaptureQuality(edge) ?: run { status.text = "Connect and approve a device first" }
        }, params(top = 8))
        shareCard.addView(makeText("On the sharing phone: grant permission, start sharing, then create the WebRTC offer. On the viewing phone: wait for the incoming offer.", 12f, muted, false)
            .apply { setPadding(0, dp(8), 0, 0) })
        shareCard.addView(makeText("REMOTE TOUCH CONTROL", 11f, Color.rgb(116, 174, 255), true).apply {
            setPadding(0, dp(18), 0, dp(4))
        })
        shareCard.addView(makeText("Remote gestures are off by default. Enable Accessibility manually in Android Settings, then arm control here only when you trust the connected device.", 12f, muted, false))
        shareCard.addView(button("Open Accessibility Settings", false) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }, params(top = 8))
        shareCard.addView(button("Enable remote touch for this session", true) {
            if (RemoteAccessibilityService.isRemoteControlArmed()) {
                RemoteAccessibilityService.setRemoteControlArmed(false)
                remoteTouchArmed = false
                status.text = "Remote touch disabled"
            } else if (RemoteAccessibilityService.isServiceConnected()) {
                RemoteAccessibilityService.setRemoteControlArmed(true)
                remoteTouchArmed = RemoteAccessibilityService.isRemoteControlArmed()
                status.text = if (remoteTouchArmed) "Remote touch enabled for this approved session" else "Could not enable remote touch"
            } else {
                status.text = "First enable XN Remote Accessibility in Android Settings"
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }, params(top = 8))
        shareCard.addView(button("Request screen-share permission", false) {
            val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            startActivityForResult(manager.createScreenCaptureIntent(), captureRequestCode)
        }, params(top = 8))
        shareCard.addView(button("Share screen to paired device", true) {
            val token = pendingCaptureIntent
            val peer = peerConnection
            if (token == null) status.text = "Request screen-share permission first"
            else if (peer == null) status.text = "Approve pairing first"
            else {
                val serviceIntent = Intent(this, ScreenCaptureService::class.java).apply {
                    putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, RESULT_OK)
                    putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, token)
                }
                try {
                    if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(serviceIntent)
                    else startService(serviceIntent)
                    peer.startScreenCapture(token)
                    val selectedEdge = qualityLongEdges[qualitySpinner.selectedItemPosition.coerceIn(0, qualityLongEdges.lastIndex)]
                    peer.changeScreenCaptureQuality(selectedEdge)
                    pendingCaptureIntent = null
                    status.text = "Screen sharing started. Press Stop screen sharing to end it."
                } catch (error: Exception) {
                    stopService(serviceIntent)
                    status.text = "Could not start screen sharing: " + (error.message ?: "unknown error")
                }
            }
        }, params(top = 8))
        shareCard.addView(button("Start WebRTC negotiation / create offer", true) {
            peerConnection?.startAsCaller() ?: run { status.text = "Approve pairing first" }
        }, params(top = 8))
        shareCard.addView(button("Stop screen sharing", false) {
            peerConnection?.stopScreenCapture()
            pendingCaptureIntent = null
            stopService(Intent(this, ScreenCaptureService::class.java))
        }, params(top = 8))
        content.addView(shareCard, params(top = 14))
        if (!isSharingRole) shareCard.visibility = android.view.View.GONE

        val statusCard = card()
        statusCard.addView(makeText("CONNECTION STATUS", 11f, Color.rgb(116, 174, 255), true))
        status = makeText("Connect to your deployed WSS server to begin.", 13f, white, false).apply {
            setPadding(0, dp(8), 0, 0)
        }
        statusCard.addView(status)
        content.addView(statusCard, params(top = 14))
        content.addView(button("End session", false) {
            RemoteAccessibilityService.setRemoteControlArmed(false)
            remoteTouchArmed = false
            peerConnection?.stopScreenCapture()
            pendingCaptureIntent = null
            stopService(Intent(this, ScreenCaptureService::class.java))
            signaling?.endSession()
            peerConnection?.close()
            peerConnection = null
            status.text = "Session ended. Screen sharing stopped."
        }, params(top = 14))
        content.addView(button("Back to home", false) { finish() }, params(top = 8))
        content.addView(makeText("Pairing requires the other device owner's approval.", 11f, muted, false).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, 0)
        })
        setContentView(scroll)
    }

    private fun handleEvent(event: JSONObject) {
        when (event.optString("type")) {
            "pairing_created" -> status.text =
                "Your pairing code: " + event.optString("code") +
                " (expires in " + event.optInt("expiresInSeconds") + " seconds)"
            "approval_required" -> {
                pendingRequestId = event.optString("requestId")
                status.text = "Approval required for: " + event.optString("peerLabel") +
                    ". Check the device identity before approving."
            }
            "waiting_for_approval" -> status.text = "Waiting for the other device owner to approve"
            "paired" -> {
                status.text = "Pairing approved. Signaling channel is ready."
                peerConnection?.close()
                peerConnection = signaling?.let { client ->
                    com.xnremote.app.pairing.WebRtcPeerConnection(this, client) { message ->
                        runOnUiThread { status.text = message }
                    }
                }
                peerConnection?.attachRemoteRenderer(remoteVideoView)
            }
            "webrtc_offer" -> {
                val sdp = event.optJSONObject("payload")?.optString("sdp").orEmpty()
                if (sdp.isBlank()) status.text = "Received an invalid WebRTC offer"
                else peerConnection?.acceptOffer(sdp) ?: run { status.text = "Pairing must be approved before negotiation" }
            }
            "webrtc_answer" -> {
                val sdp = event.optJSONObject("payload")?.optString("sdp").orEmpty()
                if (sdp.isBlank()) status.text = "Received an invalid WebRTC answer"
                else peerConnection?.acceptAnswer(sdp) ?: run { status.text = "No active WebRTC negotiation" }
            }
            "webrtc_ice" -> {
                val payload = event.optJSONObject("payload")
                if (payload != null) peerConnection?.acceptIce(payload)
            }
            "pairing_rejected" -> status.text = "The other device rejected the request"
            "pairing_expired" -> status.text = "Pairing code expired"
            "session_ended" -> {
                RemoteAccessibilityService.setRemoteControlArmed(false)
                remoteTouchArmed = false
                peerConnection?.close()
                peerConnection = null
                pendingCaptureIntent = null
                stopService(Intent(this, ScreenCaptureService::class.java))
                status.text = "Session ended. Remote control and screen sharing stopped."
            }
            "peer_disconnected" -> {
                RemoteAccessibilityService.setRemoteControlArmed(false)
                remoteTouchArmed = false
                peerConnection?.close()
                peerConnection = null
                pendingCaptureIntent = null
                stopService(Intent(this, ScreenCaptureService::class.java))
                status.text = "The other device disconnected. Remote control and screen sharing stopped."
            }
            "error" -> status.text = "Server error: " + event.optString("code")
            else -> status.text = "Server event: " + event.optString("type")
        }
    }

    @Deprecated("Android screen-capture consent callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == captureRequestCode) {
            if (resultCode == RESULT_OK && data != null) {
                pendingCaptureIntent = data
                status.text = "Screen-share permission granted. Pair and approve the other device, then press Share screen."
            } else status.text = "Screen sharing permission was not granted"
        }
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(card, 20)
        setPadding(dp(16), dp(16), dp(16), dp(16))
    }

    private fun makeInput(hintText: String) = EditText(this).apply {
        hint = hintText
        setSingleLine(true)
        textSize = 14f
        setTextColor(white)
        setHintTextColor(muted)
        setPadding(dp(14), dp(13), dp(14), dp(13))
        background = rounded(Color.rgb(11, 19, 34), 13)
    }

    private fun button(label: String, primary: Boolean, action: () -> Unit) =
        Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(white)
            minHeight = dp(52)
            background = rounded(if (primary) blue else Color.rgb(31, 44, 67), 14)
            stateListAnimator = null
            setOnClickListener { action() }
        }

    private fun makeText(value: String, size: Float, color: Int, bold: Boolean) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun params(top: Int = 0) = LinearLayout.LayoutParams(-1, -2).apply {
        topMargin = dp(top)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        RemoteAccessibilityService.setRemoteControlArmed(false)
        remoteTouchArmed = false
        peerConnection?.detachRemoteRenderer()
        signaling?.close()
        signaling = null
        peerConnection?.close()
        peerConnection = null
        stopService(Intent(this, ScreenCaptureService::class.java))
        if (::remoteVideoView.isInitialized) {
            remoteVideoView.release()
        }
        super.onDestroy()
    }
}
