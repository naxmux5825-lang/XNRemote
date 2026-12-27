package com.xnremote.app.pairing

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class SignalingClient(
    private val onEvent: (JSONObject) -> Unit,
    private val onStatus: (String) -> Unit
) {
    private val http = OkHttpClient.Builder()
        .pingInterval(25, TimeUnit.SECONDS)
        .build()
    private var socket: WebSocket? = null

    fun connect(serverUrl: String) {
        if (!serverUrl.startsWith("wss://")) {
            onStatus("Use a secure wss:// server address.")
            return
        }
        val request = Request.Builder().url(serverUrl).build()
        socket = http.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                onStatus("Connected to signaling server")
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    onEvent(JSONObject(text))
                } catch (_: Exception) {
                    onStatus("Received an invalid server message")
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                onStatus("Connection failed: " + (t.message ?: "network error"))
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                onStatus("Disconnected")
            }
        })
    }

    fun createPairing() = send(JSONObject().put("type", "create_pairing"))

    fun joinPairing(code: String, deviceLabel: String) =
        send(JSONObject().put("type", "join_pairing")
            .put("code", code)
            .put("deviceLabel", deviceLabel))

    fun approve(requestId: String) =
        send(JSONObject().put("type", "approve_pairing").put("requestId", requestId))

    fun reject(requestId: String) =
        send(JSONObject().put("type", "reject_pairing").put("requestId", requestId))

    fun sendWebRtc(type: String, payload: JSONObject) {
        require(type == "webrtc_offer" || type == "webrtc_answer" || type == "webrtc_ice")
        send(JSONObject().put("type", type).put("payload", payload))
    }

    fun endSession() = send(JSONObject().put("type", "end_session"))

    private fun send(message: JSONObject) {
        val active = socket
        if (active == null || !active.send(message.toString())) {
            onStatus("Not connected to signaling server")
        }
    }

    fun close() {
        socket?.close(1000, "User closed pairing")
        socket = null
        http.dispatcher.executorService.shutdown()
    }
}
