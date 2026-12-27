package com.xnremote.app

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.xnremote.app.pairing.SignalingClient
import org.json.JSONObject

class PairingActivity : Activity() {
    private var signaling: SignalingClient? = null
    private lateinit var status: TextView
    private lateinit var codeInput: EditText
    private var pendingRequestId: String? = null
    private val captureRequestCode = 4102
    private var pendingCaptureIntent: Intent? = null
    private var peerConnection: com.xnremote.app.pairing.WebRtcPeerConnection? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showPairingScreen()
    }

    private fun showPairingScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 32, 28, 32)
            setBackgroundColor(0xFF101522.toInt())
        }

        val title = TextView(this).apply {
            text = "Pair a device"
            textSize = 26f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
        }
        root.addView(title)

        val serverInput = EditText(this).apply {
            hint = "Secure server URL (wss://...)"
            setSingleLine(true)
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFF9AA8C2.toInt())
        }
        root.addView(serverInput, matchWrap())

        status = TextView(this).apply {
            text = "Enter your deployed WSS server address"
            textSize = 14f
            setTextColor(0xFFB8C2D8.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 16, 0, 16)
        }
        root.addView(status, matchWrap())

        root.addView(actionButton("Connect to server") {
            signaling?.close()
            signaling = SignalingClient(
                onEvent = { event -> runOnUiThread { handleEvent(event) } },
                onStatus = { message -> runOnUiThread { status.text = message } }
            )
            signaling?.connect(serverInput.text.toString().trim())
        }, matchWrap())

        root.addView(actionButton("Create pairing code") {
            signaling?.createPairing()
        }, matchWrap())

        codeInput = EditText(this).apply {
            hint = "Enter 6-digit code"
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFF9AA8C2.toInt())
        }
        root.addView(codeInput, matchWrap())

        root.addView(actionButton("Join with code") {
            signaling?.joinPairing(codeInput.text.toString(), android.os.Build.MODEL ?: "Android device")
        }, matchWrap())

        root.addView(actionButton("Approve incoming request") {
            val id = pendingRequestId
            if (id == null) status.text = "No pending request to approve"
            else signaling?.approve(id)
        }, matchWrap())

        root.addView(actionButton("Reject incoming request") {
            val id = pendingRequestId
            if (id == null) status.text = "No pending request to reject"
            else signaling?.reject(id)
        }, matchWrap())

        root.addView(actionButton("Start WebRTC negotiation") {\n            peerConnection?.startAsCaller() ?: run { status.text = "Approve pairing first" }\n        }, matchWrap())\n\n        root.addView(actionButton("Request screen-share permission") {
            val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            startActivityForResult(manager.createScreenCaptureIntent(), captureRequestCode)
        }, matchWrap())

        root.addView(actionButton("Share screen to paired device") {
            val token = pendingCaptureIntent
            val peer = peerConnection
            if (token == null) status.text = "Request screen-share permission first"
            else if (peer == null) status.text = "Approve pairing first"
            else peer.startScreenCapture(token)
        }, matchWrap())

        root.addView(actionButton("Stop screen sharing") {
            peerConnection?.stopScreenCapture()
            pendingCaptureIntent = null
            stopService(Intent(this, ScreenCaptureService::class.java))
        }, matchWrap())
        root.addView(actionButton("End session") {
            signaling?.endSession()
        }, matchWrap())

        root.addView(actionButton("Back") { finish() }, matchWrap())
        setContentView(root)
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
            "paired" -> {\n                status.text = "Pairing approved. Signaling channel is ready."\n                peerConnection?.close()\n                peerConnection = signaling?.let { client ->\n                    com.xnremote.app.pairing.WebRtcPeerConnection(this, client) { message ->\n                        runOnUiThread { status.text = message }\n                    }\n                }\n            }\n            "webrtc_offer" -> {\n                val sdp = event.optJSONObject("payload")?.optString("sdp").orEmpty()\n                if (sdp.isBlank()) status.text = "Received an invalid WebRTC offer"\n                else peerConnection?.acceptOffer(sdp) ?: run { status.text = "Pairing must be approved before negotiation" }\n            }\n            "webrtc_answer" -> {\n                val sdp = event.optJSONObject("payload")?.optString("sdp").orEmpty()\n                if (sdp.isBlank()) status.text = "Received an invalid WebRTC answer"\n                else peerConnection?.acceptAnswer(sdp) ?: run { status.text = "No active WebRTC negotiation" }\n            }\n            "webrtc_ice" -> {\n                val payload = event.optJSONObject("payload")\n                if (payload != null) peerConnection?.acceptIce(payload)\n            }
            "pairing_rejected" -> status.text = "The other device rejected the request"
            "pairing_expired" -> status.text = "Pairing code expired"
            "session_ended" -> status.text = "Session ended"
            "peer_disconnected" -> status.text = "The other device disconnected"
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
                val serviceIntent = Intent(this, ScreenCaptureService::class.java)
                if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(serviceIntent) else startService(serviceIntent)
                status.text = "Permission granted. Pair and approve the other device before sharing."
            } else status.text = "Screen sharing permission was not granted"
        }
    }
    private fun actionButton(label: String, action: () -> Unit) =
        Button(this).apply {
            text = label
            isAllCaps = false
            setOnClickListener { action() }
        }

    private fun matchWrap() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )

    override fun onDestroy() {
        signaling?.close()
        signaling = null
        super.onDestroy()
    }
}
